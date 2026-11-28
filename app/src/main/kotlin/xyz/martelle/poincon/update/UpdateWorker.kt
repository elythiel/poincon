package xyz.martelle.poincon.update

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.first
import xyz.martelle.poincon.poincon
import xyz.martelle.poincon.sync.TicketNotifier
import java.util.concurrent.TimeUnit

private val Context.updatesDataStore: DataStore<Preferences> by preferencesDataStore(name = "updates")
private val NOTIFIED_TAG = stringPreferencesKey("notified_tag")

/** Once a day: is a newer release out? Notifies once per release. */
class UpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val release = applicationContext.poincon.updates.check() ?: return Result.success()
        val store = applicationContext.updatesDataStore
        if (store.data.first()[NOTIFIED_TAG] == release.tag) return Result.success()
        TicketNotifier.notifyUpdate(applicationContext, release.version)
        store.edit { it[NOTIFIED_TAG] = release.tag }
        return Result.success()
    }

    companion object {
        private const val NAME = "update-check"

        fun schedule(context: Context) {
            if (!context.poincon.updates.enabled) return
            val request = PeriodicWorkRequestBuilder<UpdateWorker>(1, TimeUnit.DAYS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
