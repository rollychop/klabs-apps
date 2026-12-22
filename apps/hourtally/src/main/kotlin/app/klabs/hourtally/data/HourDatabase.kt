package app.klabs.hourtally.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface HourDao {
    @Query("SELECT * FROM jobs ORDER BY archived, id") fun jobs(): Flow<List<Job>>
    @Query("SELECT * FROM jobs ORDER BY id") suspend fun allJobs(): List<Job>
    @Query("SELECT * FROM jobs WHERE id = :id") suspend fun job(id: Long): Job?
    @Insert suspend fun insertJob(job: Job): Long
    @Update suspend fun updateJob(job: Job)
    @Delete suspend fun deleteJob(job: Job)

    @Query("SELECT * FROM shifts ORDER BY startMillis DESC") fun shifts(): Flow<List<Shift>>
    @Query("SELECT * FROM shifts ORDER BY id") suspend fun allShifts(): List<Shift>
    @Query("SELECT * FROM shifts WHERE id = :id") suspend fun shift(id: Long): Shift?
    @Insert suspend fun insertShift(shift: Shift): Long
    @Update suspend fun updateShift(shift: Shift)
    @Query("DELETE FROM shifts WHERE id = :id") suspend fun deleteShift(id: Long)
    @Query("UPDATE shifts SET rateMilli = :rateMilli WHERE jobId = :jobId AND rateMilli = 0") suspend fun fillMissingRates(jobId: Long, rateMilli: Long)
    @Query("SELECT COUNT(*) FROM shifts WHERE jobId = :jobId AND startMillis < :end AND endMillis > :start") suspend fun countOverlapping(jobId: Long, start: Long, end: Long): Int

    @Query("SELECT * FROM open_shift WHERE id = 1") fun openShift(): Flow<OpenShift?>
    @Query("SELECT * FROM open_shift WHERE id = 1") suspend fun openShiftNow(): OpenShift?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun setOpenShift(open: OpenShift)
    /** Returns -1 when a clock is already running, so a double tap can't restart it. */
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun startOpenShift(open: OpenShift): Long
    @Query("DELETE FROM open_shift") suspend fun clearOpenShift(): Int

    @Insert suspend fun insertJobs(jobs: List<Job>)
    @Insert suspend fun insertShifts(shifts: List<Shift>)
    @Query("DELETE FROM jobs") suspend fun deleteAllJobs()

    /** Returns the new shift's id, or null when the clock was already stopped. */
    @Transaction
    suspend fun finish(shift: Shift): Long? = if (clearOpenShift() == 0) null else insertShift(shift)

    /** All or nothing: a failed restore leaves the old records in place. */
    @Transaction
    suspend fun replaceAll(jobs: List<Job>, shifts: List<Shift>, open: OpenShift?) {
        deleteAllJobs()
        insertJobs(jobs)
        insertShifts(shifts)
        open?.let { setOpenShift(it) }
    }
}

@Database(entities = [Job::class, Shift::class, OpenShift::class], version = 1)
abstract class HourDatabase : RoomDatabase() {
    abstract fun dao(): HourDao

    companion object {
        fun open(context: Context): HourDatabase =
            Room.databaseBuilder(context, HourDatabase::class.java, "hourtally.db").build()
    }
}
