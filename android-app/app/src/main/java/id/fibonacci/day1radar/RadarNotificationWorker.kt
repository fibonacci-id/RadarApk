package id.fibonacci.day1radar

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.Constraints
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

class RadarNotificationWorker(
    private val appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val db = GitHubRadarClient.api.getLatestItems()
            val prefs = appContext.getSharedPreferences("day1_radar_prefs", Context.MODE_PRIVATE)
            val notifiedIds = prefs.getStringSet("notified_keys", emptySet())?.toMutableSet() ?: mutableSetOf()
            val isFirstRun = !prefs.getBoolean("initialized", false)

            val semuaEntri = mutableListOf<Triple<String, String, RadarItem>>()

            db.game.baruRilis.forEach { semuaEntri.add(Triple("🎮 GAME", "Baru Rilis", it)) }
            db.game.preRegister.forEach { semuaEntri.add(Triple("🎮 GAME", "Pre-Register", it)) }
            db.game.earlyAccess.forEach { semuaEntri.add(Triple("🎮 GAME", "Early Access", it)) }

            db.aplikasi.baruRilis.forEach { semuaEntri.add(Triple("📱 APLIKASI", "Baru Rilis", it)) }
            db.aplikasi.preRegister.forEach { semuaEntri.add(Triple("📱 APLIKASI", "Pre-Register", it)) }
            db.aplikasi.earlyAccess.forEach { semuaEntri.add(Triple("📱 APLIKASI", "Early Access", it)) }

            var notifTerkirim = 0

            for ((kategoriUtama, subKategori, item) in semuaEntri) {
                val uniqueKey = "${kategoriUtama}_${subKategori}_${item.appId}"
                if (uniqueKey !in notifiedIds) {
                    notifiedIds.add(uniqueKey)
                    // Saat pertama kali instal, catat item lama agar HP tidak langsung dibanjiri notifikasi
                    if (!isFirstRun && notifTerkirim < 5) {
                        tampilkanNotifikasi(kategoriUtama, subKategori, item)
                        notifTerkirim++
                    }
                }
            }

            prefs.edit()
                .putStringSet("notified_keys", notifiedIds)
                .putBoolean("initialized", true)
                .apply()

            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    private fun tampilkanNotifikasi(kategoriUtama: String, subKategori: String, item: RadarItem) {
        buatChannelNotifikasi()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(
                    appContext,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
        }

        val bukaAppIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            item.appId.hashCode(),
            bukaAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("$kategoriUtama • $subKategori")
            .setContentText("${item.title} (${item.genre}) — Rilis: ${item.releasedDate}")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("${item.title} oleh ${item.developer}\nRilis: ${item.releasedDate} • Open Beta: ${item.openBeta}\n${item.summary}")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        NotificationManagerCompat.from(appContext).notify(item.appId.hashCode(), builder.build())
    }

    private fun buatChannelNotifikasi() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Day-1 Radar Rilis Baru",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifikasi otomatis saat ada Game atau Aplikasi baru di Play Store"
            }
            val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        private const val CHANNEL_ID = "day1_radar_channel"
        private const val WORK_NAME = "day1_radar_periodic_sync"

        fun jadwalkanRadarOtomatis(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val workRequest = PeriodicWorkRequestBuilder<RadarNotificationWorker>(30, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                workRequest
            )
        }
    }
}