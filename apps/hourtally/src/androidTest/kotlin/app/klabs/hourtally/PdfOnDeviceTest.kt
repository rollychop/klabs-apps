package app.klabs.hourtally

import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.klabs.hourtally.data.Shift
import app.klabs.hourtally.export.Timesheet
import app.klabs.hourtally.export.TimesheetPdf
import app.klabs.hourtally.ui.TimeText
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

/** Android's own PDF reader has to open what the app writes. Needs a device: the JVM has no PDF writer. */
@RunWith(AndroidJUnit4::class)
class PdfOnDeviceTest {
    @Test fun theFileOpens() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val zone = ZoneId.of("America/New_York")
        val start = LocalDate.of(2026, 11, 16).atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
        val shift = Shift(1, 1, start, start + 8 * 3_600_000, zone.id, 30, 20_000)
        val file = File(context.cacheDir, "sheet.pdf")
        val sheet = Timesheet(listOf(Seed.warehouse), listOf(shift), LocalDate.of(2026, 11, 16), LocalDate.of(2026, 11, 30))
        file.outputStream().use { TimesheetPdf(context, TimeText(false)).write(sheet, it) }
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            PdfRenderer(fd).use { assertEquals(1, it.pageCount) }
        }
        file.delete()
    }
}
