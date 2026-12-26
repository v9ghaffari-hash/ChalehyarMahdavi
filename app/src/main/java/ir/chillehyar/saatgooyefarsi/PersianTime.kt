package ir.chillehyar.saatgooyefarsi

object PersianTime {
    private val units = arrayOf(
        "صفر", "یک", "دو", "سه", "چهار", "پنج", "شش", "هفت", "هشت", "نه",
        "ده", "یازده", "دوازده", "سیزده", "چهارده", "پانزده", "شانزده", "هفده", "هجده", "نوزده"
    )
    private val tens = arrayOf("", "", "بیست", "سی", "چهل", "پنجاه")

    fun number(value: Int): String {
        val safe = value.coerceIn(0, 59)
        return when {
            safe < 20 -> units[safe]
            safe % 10 == 0 -> tens[safe / 10]
            else -> "${tens[safe / 10]} و ${units[safe % 10]}"
        }
    }

    fun spokenTime(hour24: Int, minute: Int): String {
        val hour12 = when (hour24 % 12) {
            0 -> 12
            else -> hour24 % 12
        }
        val period = when (hour24) {
            in 0..4 -> "بامداد"
            in 5..10 -> "صبح"
            11 -> "پیش از ظهر"
            12 -> "ظهر"
            in 13..17 -> "بعدازظهر"
            else -> "شب"
        }
        val hourText = number(hour12)
        return if (minute == 0) {
            "ساعت $hourText $period"
        } else {
            "ساعت $hourText و ${number(minute)} دقیقه $period"
        }
    }
}
