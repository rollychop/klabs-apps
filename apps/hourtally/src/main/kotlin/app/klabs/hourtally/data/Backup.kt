package app.klabs.hourtally.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.time.DateTimeException
import java.time.ZoneId

@Serializable
data class Backup(
    val app: String = APP,
    val version: Int = VERSION,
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
            json.decodeFromString(Backup.serializer(), text)
        } catch (e: SerializationException) {
            throw BadBackupException("not a HourTally backup")
        } catch (e: IllegalArgumentException) {
            throw BadBackupException("not a HourTally backup")
        }
        if (b.app != Backup.APP) throw BadBackupException("not a HourTally backup")
        if (b.version > Backup.VERSION) throw BadBackupException("made by a newer version")
        val ids = b.jobs.map { it.id }.toSet()
        val zonesOk = try {
            (b.shifts.map { it.zone } + listOfNotNull(b.open?.zone)).distinct().forEach(ZoneId::of)
            true
        } catch (e: DateTimeException) {
            false
        }
        val valid = zonesOk && ids.size == b.jobs.size &&
            b.shifts.map { it.id }.toSet().size == b.shifts.size &&
            b.jobs.all { it.id > 0 && it.weekStart in 1..7 && it.rateMilli >= 0 && it.differentialMilli >= 0 } &&
            b.shifts.all { it.id > 0 && it.jobId in ids && it.endMillis > it.startMillis && it.breakMinutes >= 0 && it.rateMilli >= 0 } &&
            (b.open == null || b.open.jobId in ids)
        if (!valid) throw BadBackupException("damaged file")
        return b
    }
}
