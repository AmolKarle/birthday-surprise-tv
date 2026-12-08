package com.birthday.tv

import android.app.Service
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.IBinder
import java.util.concurrent.Executors

class RemoteMonitorService : Service() {

    companion object {

        const val CHANNEL_ID =
            "birthday_remote_monitor"

        const val NOTIFICATION_ID = 2102

        const val ACTION_REFRESH =
            "com.birthday.tv.REFRESH_REMOTE"

        const val ACTION_STOP =
            "com.birthday.tv.STOP_REMOTE"
    }

    private val handler =
        Handler(Looper.getMainLooper())

    private val executor =
        Executors.newSingleThreadExecutor()

    private lateinit var remoteConfig:
        RemoteConfigManager

    private lateinit var remoteCommands:
        RemoteCommandManager

    private lateinit var prefs:
        android.content.SharedPreferences

    @Volatile
    private var running = false

    @Volatile
    private var busy = false

    override fun onBind(
        intent: Intent?
    ): IBinder? = null

    override fun onCreate() {

        super.onCreate()

        remoteConfig =
            RemoteConfigManager(this)

        remoteCommands =
            RemoteCommandManager(this)

        prefs = getSharedPreferences(
            "birthday_remote",
            Context.MODE_PRIVATE
        )

        val manager = getSystemService(
            NotificationManager::class.java
        )

        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "Celebration Remote Control",
                NotificationManager.IMPORTANCE_LOW
            )
        )
    }

    private fun notification(): Notification {

        return Notification.Builder(
            this,
            CHANNEL_ID
        )
            .setContentTitle(
                "Celebration remote monitoring"
            )
            .setContentText(
                "Checking online configuration"
            )
            .setSmallIcon(
                android.R.drawable.ic_popup_sync
            )
            .setOngoing(true)
            .build()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        if (intent?.action == ACTION_STOP) {

            stopSelf()

            return START_NOT_STICKY
        }

        startForeground(
            NOTIFICATION_ID,
            notification()
        )

        running = true

        prefs.edit()
            .putBoolean(
                "monitor_running",
                true
            )
            .apply()

        handler.removeCallbacks(pollTask)

        handler.post(pollTask)

        return START_NOT_STICKY
    }

    private val pollTask = object : Runnable {

        override fun run() {

            if (!running || busy) return

            busy = true

            executor.execute {

                var delay = 15000L

                try {

                    val result =
                        remoteConfig.loadConfig()

                    val online =
                        result.source == "GITHUB"

                    val onlineQuotes = if (online) {
                        remoteConfig.loadQuotes()
                    } else {
                        null
                    }

                    prefs.edit()
                        .putBoolean(
                            "online_available",
                            online
                        )
                        .putString(
                            "online_config",
                            if (online) {
                                result.json.toString()
                            } else {
                                null
                            }
                        )
                        .putString(
                            "config_source",
                            result.source
                        )
                        .putLong(
                            "last_sync",
                            System.currentTimeMillis()
                        )
                        .putString(
                            "online_quotes",
                            onlineQuotes?.toString()
                        )
                        .commit()

                    val config =
                        CelebrationConfig(
                            this@RemoteMonitorService
                        )

                    delay =
                        config.pollIntervalSeconds *
                            1000L

                    val command = if (
                        online && config.remoteEnabled
                    ) {
                        remoteConfig.loadCommand()
                    } else {
                        null
                    }

                    handler.post {

                        if (running) {

                            if (online && config.remoteEnabled) {

                                OnlineScheduleManager(
                                    this@RemoteMonitorService
                                ).sync(config)
                            }

                            if (command != null) {

                                remoteCommands.process(command)
                            }
                        }
                    }

                } catch (e: Exception) {

                    prefs.edit()
                        .putBoolean(
                            "online_available",
                            false
                        )
                        .remove("online_config")
                        .remove("online_quotes")
                        .putString(
                            "config_source",
                            "LOCAL_FALLBACK"
                        )
                        .putString(
                            "monitor_error",
                            e.message
                        )
                        .apply()

                } finally {

                    busy = false

                    handler.post {

                        if (running) {

                            handler.removeCallbacks(
                                pollTask
                            )

                            handler.postDelayed(
                                pollTask,
                                delay
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {

        running = false

        handler.removeCallbacksAndMessages(null)

        executor.shutdownNow()

        prefs.edit()
            .putBoolean(
                "monitor_running",
                false
            )
            .putBoolean(
                "online_available",
                false
            )
            .remove("online_config")
            .remove("online_quotes")
            .apply()

        super.onDestroy()
    }
}
