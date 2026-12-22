package app.klabs.hourtally

import android.content.Context
import androidx.work.testing.WorkManagerTestInitHelper
import app.klabs.core.ads.FakeAds
import app.klabs.hourtally.data.Backup
import app.klabs.hourtally.data.AppPrefs
import app.klabs.hourtally.data.Job
import app.klabs.hourtally.data.OpenShift
import app.klabs.hourtally.data.Shift
import app.klabs.hourtally.engine.Eligibility
import kotlinx.coroutines.runBlocking
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** Sample records for journeys. Everything is relative to today, so the current week is never empty. */
object Seed {
    private val zone = ZoneId.systemDefault()
    private val today = LocalDate.now()
    private val thisWeek = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
    val warehouse = Job(
        id = 1, name = "Warehouse", rateMilli = 22_500, differentialMilli = 2_000, eligibility = Eligibility.YES,
        periodAnchorDay = thisWeek.minusWeeks(1).toEpochDay(),
    )
    val cafe = Job(id = 2, name = "Cafe", rateMilli = 16_000, periodAnchorDay = thisWeek.toEpochDay())

    /** An empty app with fake ads, or none, as after install. */
    fun nothing(context: Context, ads: Boolean = true) {
        // The reminder needs WorkManager, which a JVM test doesn't start by itself.
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        val app = context.applicationContext as App
        app.ads = FakeAds(showPlaceholders = ads)
        runBlocking { app.repository.deleteEverything() }
    }

    /** One job and only the given records. */
    fun with(context: Context, shifts: List<Shift> = emptyList(), open: OpenShift? = null, jobs: List<Job> = listOf(warehouse), prefs: AppPrefs = AppPrefs(onboarded = true, currentJobId = 1)) {
        nothing(context)
        runBlocking { (context.applicationContext as App).repository.restore(Backup(jobs = jobs, shifts = shifts, open = open, prefs = prefs)) }
    }

    /** Eight weeks at the warehouse, most of them past 40 hours, and a second job. */
    fun worker(context: Context, running: Boolean = false, ads: Boolean = true) {
        nothing(context, ads)
        val shifts = mutableListOf<Shift>()
        fun add(day: LocalDate, hour: Int, minutes: Int, night: Boolean = false, note: String = "", job: Job = warehouse) {
            val start = day.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
            shifts += Shift(
                shifts.size + 1L, job.id, start, start + minutes * 60_000L, zone.id, 30, job.rateMilli,
                if (night) job.differentialMilli else 0, note,
            )
        }
        for (week in 8 downTo 1) {
            val sunday = thisWeek.minusWeeks(week.toLong())
            for (d in 1L..5L) add(sunday.plusDays(d), if (week % 3 == 0) 22 else 7, if (d == 5L) 660 else 570, night = week % 3 == 0, note = if (d == 5L) "Truck late" else "")
        }
        var day = thisWeek
        while (day < today) {
            add(day, 6, 690)
            day = day.plusDays(1)
        }
        add(thisWeek.minusDays(1), 8, 360, job = cafe)
        val open = if (running) OpenShift(jobId = 1, startMillis = System.currentTimeMillis() - 200 * 60_000L, zone = zone.id, breakMillis = 12 * 60_000L) else null
        runBlocking {
            (context.applicationContext as App).repository.restore(
                Backup(jobs = listOf(warehouse, cafe), shifts = shifts, open = open, prefs = AppPrefs(onboarded = true, currentJobId = 1)),
            )
        }
    }
}
