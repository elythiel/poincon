#!/usr/bin/env bash
# Prepares a release: bumps versionCode, sets versionName, runs the tests, builds the signed APK,
# copies it to build/poincon-<version>.apk, commits « chore: 🔖 release <version> » and tags v<version>
# (signed). Pushing and the GitHub release stay manual: the script prints the next steps.
#
#   scripts/release.sh 1.0.2            # the real thing
#   scripts/release.sh --dry-run 1.0.2  # everything but the commit and the tag, then puts the version back
set -euo pipefail

cd "$(dirname "$0")/.."
GRADLE_FILE=app/build.gradle.kts
REPOSITORY=elythiel/poincon

DRY_RUN=false
if [[ "${1:-}" == "--dry-run" ]]; then DRY_RUN=true; shift; fi
VERSION="${1:-}"

fail() { echo "✗ $*" >&2; exit 1; }
step() { echo "→ $*"; }

[[ "$VERSION" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || fail "usage: scripts/release.sh [--dry-run] x.y.z"

# --- Preconditions -----------------------------------------------------------------------------
[[ -z "$(git status --porcelain)" ]] || fail "the working tree has uncommitted changes"
[[ "$(git branch --show-current)" == "main" ]] || fail "not on main"
git fetch --quiet origin main
# Unpushed commits are fine (they leave with the release); missing ones from GitHub are not.
git merge-base --is-ancestor origin/main HEAD || fail "main is behind or diverged from origin/main: pull first"
! git rev-parse -q --verify "refs/tags/v$VERSION" >/dev/null || fail "tag v$VERSION already exists"

CURRENT_NAME=$(sed -nE 's/^ *versionName = "([^"]+)".*/\1/p' "$GRADLE_FILE")
CURRENT_CODE=$(sed -nE 's/^ *versionCode = ([0-9]+).*/\1/p' "$GRADLE_FILE")
[[ -n "$CURRENT_NAME" && -n "$CURRENT_CODE" ]] || fail "versionName or versionCode not found in $GRADLE_FILE"
newest=$(printf '%s\n%s\n' "$CURRENT_NAME" "$VERSION" | sort -t. -k1,1n -k2,2n -k3,3n | tail -1)
[[ "$VERSION" != "$CURRENT_NAME" && "$newest" == "$VERSION" ]] || fail "$VERSION is not newer than $CURRENT_NAME"
NEW_CODE=$((CURRENT_CODE + 1))

# --- Version bump, put back if anything below fails (or after a dry run) ------------------------
cp "$GRADLE_FILE" "$GRADLE_FILE.release-backup"
restore() { mv "$GRADLE_FILE.release-backup" "$GRADLE_FILE"; }
trap 'echo "✗ failed: version put back to $CURRENT_NAME" >&2; restore' ERR

step "version $CURRENT_NAME ($CURRENT_CODE) → $VERSION ($NEW_CODE)"
perl -pi -e "s/^( *versionCode = )\d+/\${1}$NEW_CODE/; s/^( *versionName = )\"[^\"]+\"/\${1}\"$VERSION\"/" "$GRADLE_FILE"
grep -q "versionCode = $NEW_CODE" "$GRADLE_FILE" && grep -q "versionName = \"$VERSION\"" "$GRADLE_FILE" || false

# --- Tests and signed build --------------------------------------------------------------------
step "tests and signed release build"
./gradlew --quiet :app:testDebugUnitTest :app:assembleRelease

APK=app/build/outputs/apk/release/app-release.apk
SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
BUILD_TOOLS=$(ls -d "$SDK"/build-tools/* | sort -V | tail -1)
step "checking the APK"
# Outputs captured before matching: with pipefail, « tool | grep -q » fails when grep stops reading early.
badging=$("$BUILD_TOOLS/aapt2" dump badging "$APK")
[[ "$badging" == *"versionCode='$NEW_CODE' versionName='$VERSION'"* ]] || { echo "✗ the APK does not carry $VERSION ($NEW_CODE)" >&2; false; }
certificates=$("$BUILD_TOOLS/apksigner" verify --print-certs "$APK" 2>/dev/null)
[[ "$certificates" == *"certificate DN: CN=Poincon"* ]] || { echo "✗ the APK is not signed with the Poinçon key" >&2; false; }

mkdir -p build
OUTPUT="build/poincon-$VERSION.apk"
cp "$APK" "$OUTPUT"
step "APK ready: $OUTPUT"

if $DRY_RUN; then
    trap - ERR
    restore
    rm "$OUTPUT"
    echo "✓ dry run done: version put back to $CURRENT_NAME, nothing committed, tagged or kept"
    exit 0
fi

# --- Commit and signed tag ---------------------------------------------------------------------
trap - ERR
rm "$GRADLE_FILE.release-backup"
git add "$GRADLE_FILE"
git commit --quiet -m "chore: 🔖 release $VERSION"
git tag -s "v$VERSION" -m "v$VERSION"
step "committed and tagged v$VERSION"

cat <<NEXT

Next:
  git push && git push origin v$VERSION
  then create the release, attaching $OUTPUT:
  https://github.com/$REPOSITORY/releases/new?tag=v$VERSION
NEXT
