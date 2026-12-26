package ir.chillehyar.saatgooyefarsi

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences(PREFS_NAME, MODE_PRIVATE) }
    private lateinit var minutesInput: EditText
    private lateinit var statusText: TextView
    private lateinit var startButton: Button
    private var startAfterPermission = false
    private var testTts: TextToSpeech? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
        refreshStatus()
    }

    override fun onResume() {
        super.onResume()
        if (::statusText.isInitialized) refreshStatus()
    }

    private fun buildScreen() {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.rgb(246, 248, 246))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(22), dp(28), dp(22), dp(28))
        }

        val title = TextView(this).apply {
            text = "🕰️ ساعت‌گوی فارسی"
            textSize = 27f
            setTextColor(Color.rgb(22, 75, 54))
            gravity = Gravity.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        root.addView(title, matchWrap())

        val subtitle = TextView(this).apply {
            text = "در دقیقه‌های انتخابی، ساعت را با صدای فارسی اعلام می‌کند."
            textSize = 16f
            setTextColor(Color.rgb(65, 75, 68))
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(22))
        }
        root.addView(subtitle, matchWrap())

        val instruction = TextView(this).apply {
            text = "دقیقه‌های اعلام در هر ساعت"
            textSize = 18f
            setTextColor(Color.rgb(30, 55, 42))
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            gravity = Gravity.RIGHT
        }
        root.addView(instruction, matchWrap())

        minutesInput = EditText(this).apply {
            textSize = 18f
            singleLine = true
            gravity = Gravity.CENTER
            setText(prefs.getString(KEY_MINUTES, DEFAULT_MINUTES))
            hint = "مثلاً: 0, 15, 30, 45"
            setTextColor(Color.rgb(25, 45, 35))
            setHintTextColor(Color.GRAY)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            setBackgroundColor(Color.WHITE)
        }
        val inputParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56))
        inputParams.topMargin = dp(8)
        root.addView(minutesInput, inputParams)

        val examples = TextView(this).apply {
            text = "مثال: 0,15,30,45 یعنی اعلام ساعت در شروع هر ربع ساعت.\nاعداد مجاز از 0 تا 59 هستند؛ چند دقیقه را با ویرگول جدا کنید."
            textSize = 13f
            setTextColor(Color.rgb(95, 105, 98))
            gravity = Gravity.RIGHT
            setPadding(0, dp(8), 0, dp(18))
        }
        root.addView(examples, matchWrap())

        val saveButton = makeButton("ذخیره دقیقه‌ها")
        saveButton.setOnClickListener { saveMinutes(showToast = true) }
        root.addView(saveButton, buttonParams())

        val testButton = makeButton("🔊 آزمایش صدای اعلام ساعت")
        testButton.setOnClickListener { speakTestTime() }
        root.addView(testButton, buttonParams())

        startButton = makeButton("▶ شروع اعلام ساعت")
        startButton.setOnClickListener { requestPermissionThenStart() }
        root.addView(startButton, buttonParams())

        val stopButton = makeButton("■ توقف اعلام ساعت").apply {
            setBackgroundColor(Color.rgb(150, 65, 58))
        }
        stopButton.setOnClickListener { stopAnnouncer() }
        root.addView(stopButton, buttonParams())

        statusText = TextView(this).apply {
            textSize = 15f
            setTextColor(Color.rgb(22, 75, 54))
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(18), dp(12), dp(14))
        }
        root.addView(statusText, matchWrap())

        val note = TextView(this).apply {
            text = "نکته: برای شنیدن صدا باید موتور تبدیل متن به گفتار گوشی، زبان فارسی را پشتیبانی کند. برای ادامه اعلام در حالت خاموش بودن صفحه، اعلان دائمی برنامه را خاموش نکنید."
            textSize = 13f
            setTextColor(Color.rgb(105, 105, 105))
            gravity = Gravity.RIGHT
            setPadding(0, dp(12), 0, 0)
        }
        root.addView(note, matchWrap())

        scroll.addView(root)
        setContentView(scroll)
    }

    private fun makeButton(label: String): Button = Button(this).apply {
        text = label
        textSize = 16f
        isAllCaps = false
        setTextColor(Color.WHITE)
        setBackgroundColor(Color.rgb(34, 111, 77))
        minHeight = dp(52)
    }

    private fun buttonParams(): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(54)).apply {
            topMargin = dp(8)
        }

    private fun matchWrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    )

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun normalizeDigits(value: String): String {
        val out = StringBuilder(value.length)
        for (ch in value) {
            val mapped = when (ch) {
                in '۰'..'۹' -> ('0'.code + (ch.code - '۰'.code)).toChar()
                in '٠'..'٩' -> ('0'.code + (ch.code - '٠'.code)).toChar()
                '،', '؛', ';' -> ','
                else -> ch
            }
            out.append(mapped)
        }
        return out.toString()
    }

    private fun parseMinutes(raw: String): List<Int>? {
        val normalized = normalizeDigits(raw)
        val pieces = normalized.split(',', ' ', '\n', '\t').filter { it.isNotBlank() }
        if (pieces.isEmpty()) return null
        val values = pieces.map { it.toIntOrNull() ?: return null }
        if (values.any { it !in 0..59 }) return null
        return values.distinct().sorted()
    }

    private fun saveMinutes(showToast: Boolean): List<Int>? {
        val values = parseMinutes(minutesInput.text.toString())
        if (values == null) {
            Toast.makeText(this, "دقیقه‌ها را از ۰ تا ۵۹ و با ویرگول وارد کنید.", Toast.LENGTH_LONG).show()
            return null
        }
        val stored = values.joinToString(",")
        prefs.edit().putString(KEY_MINUTES, stored).apply()
        if (showToast) Toast.makeText(this, "تنظیمات ذخیره شد.", Toast.LENGTH_SHORT).show()
        val active = prefs.getBoolean(KEY_ACTIVE, false)
        if (active) {
            // The foreground service reads the saved list continuously; no restart is needed.
        }
        return values
    }

    private fun requestPermissionThenStart() {
        if (saveMinutes(showToast = false) == null) return
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            startAfterPermission = true
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_NOTIFICATIONS)
            return
        }
        startAnnouncer()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_NOTIFICATIONS && startAfterPermission) {
            startAfterPermission = false
            // Foreground services can run without notification permission, but asking first
            // makes the persistent status notification visible on Android 13 and newer.
            startAnnouncer()
        }
    }

    private fun startAnnouncer() {
        prefs.edit().putBoolean(KEY_ACTIVE, true).apply()
        val intent = Intent(this, TimeAnnouncerService::class.java).setAction(TimeAnnouncerService.ACTION_START)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent) else startService(intent)
        refreshStatus()
        Toast.makeText(this, "اعلام ساعت فعال شد.", Toast.LENGTH_SHORT).show()
    }

    private fun stopAnnouncer() {
        prefs.edit().putBoolean(KEY_ACTIVE, false).apply()
        startService(Intent(this, TimeAnnouncerService::class.java).setAction(TimeAnnouncerService.ACTION_STOP))
        refreshStatus()
        Toast.makeText(this, "اعلام ساعت متوقف شد.", Toast.LENGTH_SHORT).show()
    }

    private fun refreshStatus() {
        val active = prefs.getBoolean(KEY_ACTIVE, false)
        if (::statusText.isInitialized) {
            val minutes = prefs.getString(KEY_MINUTES, DEFAULT_MINUTES) ?: DEFAULT_MINUTES
            statusText.text = if (active) {
                "🟢 وضعیت: فعال\nدقایق انتخاب‌شده: $minutes"
            } else {
                "⚪ وضعیت: متوقف\nدقایق انتخاب‌شده: $minutes"
            }
        }
        if (::startButton.isInitialized) {
            startButton.text = if (active) "▶ فعال‌سازی دوباره / به‌روزرسانی" else "▶ شروع اعلام ساعت"
        }
    }

    private fun speakTestTime() {
        val calendar = java.util.Calendar.getInstance()
        val sentence = PersianTime.spokenTime(
            calendar.get(java.util.Calendar.HOUR_OF_DAY),
            calendar.get(java.util.Calendar.MINUTE)
        )
        testSpeech(sentence)
    }

    private fun testSpeech(sentence: String) {
        val current = testTts
        if (current != null) {
            speakWithEngine(current, sentence)
            return
        }
        lateinit var engine: TextToSpeech
        engine = TextToSpeech(this) { result ->
            if (result != TextToSpeech.SUCCESS) {
                Toast.makeText(this, "راه‌اندازی صدای گوشی ناموفق بود.", Toast.LENGTH_LONG).show()
                return@TextToSpeech
            }
            testTts = engine
            speakWithEngine(engine, sentence)
        }
        testTts = engine
    }

    private fun speakWithEngine(engine: TextToSpeech, sentence: String) {
        val languageResult = engineLanguageCheck(engine)
        if (languageResult < TextToSpeech.LANG_AVAILABLE) {
            Toast.makeText(this, "صدای فارسی روی گوشی نصب یا پشتیبانی نمی‌شود. از تنظیمات تبدیل متن به گفتار، زبان فارسی را نصب کنید.", Toast.LENGTH_LONG).show()
            try {
                startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
            } catch (_: Exception) {
                // The TTS data installer may not exist on every device.
            }
            return
        }
        engine.setSpeechRate(0.92f)
        engine.speak(sentence, TextToSpeech.QUEUE_FLUSH, null, "persian_time_test")
    }

    private fun engineLanguageCheck(engine: TextToSpeech): Int =
        engine.isLanguageAvailable(Locale("fa", "IR")).also { availability ->
            if (availability >= TextToSpeech.LANG_AVAILABLE) engine.language = Locale("fa", "IR")
        }

    override fun onDestroy() {
        testTts?.stop()
        testTts?.shutdown()
        testTts = null
        super.onDestroy()
    }

    companion object {
        const val PREFS_NAME = "saat_gooye_farsi_prefs"
        const val KEY_MINUTES = "announcement_minutes"
        const val KEY_ACTIVE = "announcer_active"
        const val DEFAULT_MINUTES = "0,15,30,45"
        private const val REQUEST_NOTIFICATIONS = 4102
    }
}
