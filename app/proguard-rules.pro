# Angus Mail (Jakarta Mail) finds its IMAP store, content handlers and stream provider by class
# name, from META-INF/javamail.providers, mailcap files and ServiceLoader entries: R8 cannot see
# those uses, so the classes it would strip or rename are kept whole.
-keep class org.eclipse.angus.mail.** { *; }
-keep class org.eclipse.angus.activation.** { *; }
-keep class jakarta.mail.** { *; }
-keep class jakarta.activation.** { *; }

# Referenced by Angus Mail code paths the app never takes, and absent from Android:
# - java.awt: the image/gif and image/jpeg content handlers (the app reads text parts only);
# - javax.security.sasl: SASL login, off unless mail.imap.sasl.enable is set (the app logs in with LOGIN/PLAIN);
# - org.graalvm.nativeimage: GraalVM native-image support.
-dontwarn java.awt.**
-dontwarn javax.security.auth.callback.NameCallback
-dontwarn javax.security.sasl.**
-dontwarn org.graalvm.nativeimage.**
