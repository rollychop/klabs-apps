package app.klabs.hourtally.ui

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import app.klabs.hourtally.engine.PayPeriod
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The app is for US pay, so money is always US dollars. */
fun money(value: BigDecimal): String = NumberFormat.getCurrencyInstance(Locale.US).format(value)

fun wholeMoney(value: BigDecimal): String =
    NumberFormat.getCurrencyInstance(Locale.US).apply { maximumFractionDigits = 0 }
        .format(value.setScale(0, RoundingMode.HALF_UP))

fun rate(milli: Long): String {
    val v = BigDecimal(milli).movePointLeft(3)
    return if (milli % 10 == 0L) money(v) else "$" + v.toPlainString()
}

fun cents(value: Long): BigDecimal = BigDecimal(value).movePointLeft(2)

/** 8:05, the way a time card shows it. */
fun clockHours(minutes: Int): String = "%d:%02d".format(Locale.US, minutes / 60, minutes % 60)

private val DAY = DateTimeFormatter.ofPattern("EEE d", Locale.US)
private val MONTH_DAY = DateTimeFormatter.ofPattern("MMM d", Locale.US)
private val FULL = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US)
private val FULL_YEAR = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US)
private val SPOKEN = DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.US)

fun shortDay(d: LocalDate): String = DAY.format(d)
fun monthDay(d: LocalDate): String = MONTH_DAY.format(d)
fun fullDate(d: LocalDate): String = if (d.year == LocalDate.now().year) FULL.format(d) else FULL_YEAR.format(d)
fun spokenDate(d: LocalDate): String = SPOKEN.format(d)
fun range(start: LocalDate, end: LocalDate): String =
    if (start.year == LocalDate.now().year) "${monthDay(start)} \u2013 ${monthDay(end)}"
    else "${monthDay(start)} \u2013 ${monthDay(end)}, ${end.year}"
fun dateYear(d: LocalDate): String = FULL_YEAR.format(d)
fun rangeYear(start: LocalDate, end: LocalDate): String =
    if (start.year == end.year) "${monthDay(start)} \u2013 ${monthDay(end)}, ${end.year}"
    else "${monthDay(start)}, ${start.year} \u2013 ${monthDay(end)}, ${end.year}"
fun range(p: PayPeriod): String = range(p.start, p.end)

class TimeText(is24: Boolean) {
    private val f = DateTimeFormatter.ofPattern(if (is24) "HH:mm" else "h:mm a", Locale.US)
    operator fun invoke(t: LocalTime): String = f.format(t)
    operator fun invoke(millis: Long, zone: String): String =
        invoke(Instant.ofEpochMilli(millis).atZone(ZoneId.of(zone)).toLocalTime())
}

@Composable
fun rememberTimeText(): TimeText {
    val context = LocalContext.current
    return remember(context) { TimeText(DateFormat.is24HourFormat(context)) }
}

/** Reads "1,234.5" or "$20" as thousandths of a dollar. Null when it is not a sane amount. */
fun parseMilli(text: String, max: Long = 100_000_000_000): Long? {
    val clean = text.trim().removePrefix("$").replace(",", "")
    if (clean.isEmpty() || !Regex("""\d{0,9}(\.\d{0,3})?""").matches(clean) || clean == ".") return null
    return BigDecimal(clean).movePointRight(3).toLong().takeIf { it in 0..max }
}

fun milliToField(milli: Long): String =
    if (milli == 0L) "" else BigDecimal(milli).movePointLeft(3).let {
        if (milli % 10 == 0L) it.setScale(2).toPlainString() else it.toPlainString()
    }
