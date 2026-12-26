package ir.chillehyar.saatgooyefarsi

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.speech.tts.TextToSpeech
import java.util.Calendar
import java.util.Locale

class TimeAnnouncerService : Service(), TextToSpeech.OnInitListener {
    private val handler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var wakeLock: PowerManager.WakeLock? = null
    private var lastAnnouncedKey: String? = null

    private val tick = object : Runnable {
        override fun run() {
            checkTimeAndSpeak()
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        val powerManager = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SaatGooyeFarsi:Announcer")
        acquireWakeLock()
        tts = TextToSpeech(this, this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            getSharedPreferences(MainActivity.PREFS_NAME, MODE_PRIVATE)
                .edit().putBoolean(MainActivity.KEY_ACTIVE, false).apply()
            stopAnnouncer()
            return START_NOT_STICKY
        }

        getSharedPreferences(MainActivity.PREFS_NAME, MODE_PRIVATE)
            .edit().putBoolean(MainActivity.KEY_ACTIVE, true).apply()

        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        acquireWakeLock()
        handler.removeCallbacks(tick)
        handler.post(tick)
        return START_STICKY
    }

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            ttsReady = false
            updateNotification("راه‌اندازی صدای گوشی ناموفق بود")
            return
        }
        val engine = tts ?: return
        val languageStatus = engine.isLanguageAvailable(Locale("fa", "IR"))
        if (languageStatus < TextToSpeech.LANG_AVAILABLE) {
            ttsReady = false
            updateNotification("صدای فارسی نصب نیست؛ زبان فارسی را در تنظیمات TTS نصب کنید")
            return
        }
        engine.language = Locale("fa", "IR")
        engine.setSpeechRate(0.92f)
        ttsReady = true
        updateNotification("فعال؛ اعلام در دقیقه‌های انتخاب‌شده")
    }

    private fun checkTimeAndSpeak() {
        val lock = wakeLock
        if (lock != null && !lock.isHeld) acquireWakeLock()

        val prefs = getSharedPreferences(MainActivity.PREFS_NAME, MODE_PRIVATE)
        val rawMinutes = prefs.getString(MainActivity.KEY_MINUTES, MainActivity.DEFAULT_MINUTES)
            ?: MainActivity.DEFAULT_MINUTES
        val selectedMinutes = rawMinutes.split(',').mapNotNull { it.trim().toIntOrNull() }.toSet()

        val now = Calendar.getInstance()
        val minute = now.get(Calendar.MINUTE)
        if (minute !in selectedMinutes) return

        val key = "${now.get(Calendar.YEAR)}-${now.get(Calendar.DAY_OF_YEAR)}-${now.get(Calendar.HOUR_OF_DAY)}-$minute"
        if (key == lastAnnouncedKey || !ttsReady) return

        val sentence = PersianTime.spokenTime(now.get(Calendar.HOUR_OF_DAY), minute)
        val result = tts?.speak(sentence, TextToSpeech.QUEUE_FLUSH, null, "time_$key")
        if (result == TextToSpeech.SUCCESS) {
            lastAnnouncedKey = key
        }
    }

    private fun acquireWakeLock() {
        try {
            val lock = wakeLock ?: return
            if (!lock.isHeld) lock.acquire(6 * 60 * 60 * 1000L)
        } catch (_: Exception) {
            // The foreground service can still run when a wake lock is unavailable.
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "اعلام ساعت فارسی",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "اعلان دائمی هنگام فعال بودن اعلام ساعت"
                setShowBadge(false)
            }
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
                .createNotificationChannel(channel)
        }
    }

    private fun buildNotification(message: String = "اعلام ساعت در پس‌زمینه فعال است"): Notification {
        val stopIntent = Intent(this, TimeAnnouncerService::class.java).setAction(ACTION_STOP)
        val stopPendingIntent = PendingIntent.getService(
            this,
            741,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val contentIntent = PendingIntent.getActivity(
            this,
            742,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("ساعت‌گوی فارسی")
            .setContentText(message)
            .setContentIntent(contentIntent)
            .setCategory(Notification.CATEGORY_SERVICE)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_media_pause, "توقف", stopPendingIntent)
            .build()
    }

    private fun updateNotification(message: String) {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, buildNotification(message))
    }

    private fun stopAnnouncer() {
        handler.removeCallbacks(tick)
        ttsReady = false
        tts?.stop()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        tts?.stop()
        tts?.shutdown()
        tts = null
        ttsReady = false
        try {
            wakeLock?.let { if (it.isHeld) it.release() }
        } catch (_: Exception) {
            // Ignore release errors during service teardown.
        }
        wakeLock = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "ir.chillehyar.saatgooyefarsi.START"
        const val ACTION_STOP = "ir.chillehyar.saatgooyefarsi.STOP"
        private const val CHANNEL_ID = "saat_gooye_farsi_channel"
        private const val NOTIFICATION_ID = 741
    }
}
