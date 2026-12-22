package app.klabs.hourtally.data

import kotlinx.serialization.Required
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.time.DateTimeException
import java.time.ZoneId

@Serializable
data class Backup(
    // Required, so another app's file with the same list names is refused.
    @Required val app: String = APP,
    @Required val version: Int = VERSION,
    val jobs: List<Job>,
    val shifts: List<Shift>,
    val open: OpenShift? = null,
    val prefs: AppPrefs = AppPrefs(),
) {
    companion object {
        const val APP = "hourtally"
        const val VERSION = 1
    }
}

class BadBackupException(message: String) : Exception(message)

object BackupCodec {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }

    fun encode(backup: Backup): String = json.encodeToString(Backup.serializer(), backup)

    /** Checks everything before the caller touches the current records. */
    fun decode(text: String): Backup {
        val b = try {
            json.decodeFromString(Backup.serializer(), text.removePrefix("\uFEFF"))
        } catch (e: SerializationException) {
            throw BadBackupException("not a HourTally backup")
        } catch (e: IllegalArgumentException) {
            throw BadBackupException("not a HourTally backup")
        }
        if (b.app != Backup.APP) throw BadBackupException("not a HourTally backup")
        if (b.version > Backup.VERSION) throw BadBackupException("made by a newer version")
        if (!valid(b)) throw BadBackupException("damaged file")
        return b
    }

    /** Anything the app itself could not have written is refused: one bad value could stop it from opening. */
    private fun valid(b: Backup): Boolean {
        val ids = b.jobs.map { it.id }.toSet()
        return b.jobs.isNotEmpty() && ids.size == b.jobs.size && b.jobs.all(::valid) &&
            b.shifts.map { it.id }.toSet().size == b.shifts.size && b.shifts.all { it.jobId in ids && valid(it) } &&
            b.shifts.groupBy { it.jobId }.values.none(::overlap) &&
            (b.open == null || b.open.jobId in ids && valid(b.open)) && valid(b.prefs)
    }

    private fun valid(j: Job) = j.id > 0 && j.name.isNotBlank() && j.weekStart in 1..7 && j.rateMilli in MONEY && j.differentialMilli in MONEY &&
        j.periodAnchorDay in DAYS && j.paydayLagDays in 0..31 &&
        j.weeklyAfterMinutes in 0..7 * DAY_MINUTES && j.dailyAfterMinutes in 0..DAY_MINUTES && j.dailySecondAfterMinutes in 0..DAY_MINUTES &&
        listOf(j.weeklyMultiplier, j.dailyMultiplier, j.dailySecondMultiplier).all { it in 100..1000 }

    private fun valid(s: Shift) = s.id > 0 && s.startMillis in TIMES && s.endMillis in TIMES && zone(s.zone) &&
        s.endMillis - s.startMillis in 1..LONGEST && s.breakMinutes >= 0 && s.breakMinutes * 60_000L < s.endMillis - s.startMillis &&
        s.rateMilli in MONEY && s.differentialMilli in MONEY

    private fun valid(o: OpenShift) = o.id == 1 && zone(o.zone) && o.startMillis in TIMES && o.breakMillis in 0..LONGEST &&
        (o.breakStartMillis == null || o.breakStartMillis in TIMES)

    private fun valid(p: AppPrefs) = p.reminderHours in 0..24 && p.workerName.length <= 200 && p.deduction.bracket in 0..100 &&
        (listOfNotNull(p.deduction.incomeCents, p.deduction.spouseCents) + p.deduction.w2Cents.values).all { it in MONEY }

    private fun overlap(shifts: List<Shift>) = shifts.sortedBy { it.startMillis }.zipWithNext().any { (a, b) -> b.startMillis < a.endMillis }

    private fun zone(id: String) = try {
        ZoneId.of(id)
        true
    } catch (_: DateTimeException) {
        false
    }

    private const val DAY_MINUTES = 24 * 60
    /** 1970 to 2199. */
    private val DAYS = 0L..84_000L
    private val TIMES = 0L..84_000L * DAY_MINUTES * 60_000
    /** Five years: far past any forgotten clock, and still quick to add up. */
    private const val LONGEST = 5L * 366 * DAY_MINUTES * 60_000
    private val MONEY = 0L..100_000_000_000L
}
