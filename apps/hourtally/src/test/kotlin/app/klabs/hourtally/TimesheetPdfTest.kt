package app.klabs.hourtally

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.pdf.PdfDocument
import androidx.test.core.app.ApplicationProvider
import app.klabs.hourtally.data.Shift
import app.klabs.hourtally.engine.PayPeriodType
import app.klabs.hourtally.export.Timesheet
import app.klabs.hourtally.export.TimesheetPdf
import app.klabs.hourtally.ui.TimeText
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.time.LocalDate
import java.time.ZoneId

/** Draws each PDF page into a picture, because Robolectric has no PDF writer. */
@Implements(PdfDocument::class)
class PdfPagesAsPictures {
    companion object {
        val pages = mutableListOf<Bitmap>()
    }

    @Implementation fun __constructor__() = Unit

    @Implementation fun startPage(info: PdfDocument.PageInfo): PdfDocument.Page {
        val picture = Bitmap.createBitmap(info.pageWidth * 2, info.pageHeight * 2, Bitmap.Config.ARGB_8888).apply { eraseColor(-1) }
        pages += picture
        val page = PdfDocument.Page::class.java.declaredConstructors.first { it.parameterCount == 2 }.apply { isAccessible = true }
        return page.newInstance(Canvas(picture).apply { scale(2f, 2f) }, info) as PdfDocument.Page
    }

    @Implementation fun finishPage(page: PdfDocument.Page) = Unit
    @Implementation fun writeTo(out: OutputStream) = Unit
    @Implementation fun close() = Unit
}

/** Saves the pages in build/e2e/time-sheet, to look at. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], shadows = [PdfPagesAsPictures::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TimesheetPdfTest {
    private val ny = ZoneId.of("America/New_York")
    private val dock = Seed.warehouse.copy(name = "Caf\u00e9, North warehouse and distribution", rateMilli = 20_125, payPeriod = PayPeriodType.SEMI_MONTHLY)
    private val shifts = (0L until 40).map { d ->
        val start = LocalDate.of(2026, 11, 2).plusDays(d).atTime(22, 0).atZone(ny).toInstant().toEpochMilli()
        Shift(d + 1, 1, start, start + 9 * 3_600_000, ny.id, 30, if (d == 20L) 0 else 20_125, note = if (d % 9 == 0L) "Truck late" else "")
    }

    private fun draw(name: String, sheet: Timesheet): Int {
        PdfPagesAsPictures.pages.clear()
        TimesheetPdf(ApplicationProvider.getApplicationContext<Context>(), TimeText(false)).write(sheet, ByteArrayOutputStream())
        val folder = File("build/e2e/time-sheet").apply { mkdirs() }
        PdfPagesAsPictures.pages.forEachIndexed { i, page ->
            File(folder, "$name-${i + 1}.png").outputStream().use { page.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        return PdfPagesAsPictures.pages.size
    }

    @Test fun pages() {
        assertEquals(1, draw("half-month", Timesheet(listOf(dock), shifts, LocalDate.of(2026, 11, 16), LocalDate.of(2026, 11, 30), "Sam Rivera")))
        val cafe = Shift(99, 2, shifts[3].startMillis - 9 * 3_600_000, shifts[3].startMillis - 4 * 3_600_000, ny.id, rateMilli = 16_000)
        assertEquals(3, draw("two-jobs", Timesheet(listOf(dock, Seed.cafe), shifts + cafe, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 15))))
    }
}
