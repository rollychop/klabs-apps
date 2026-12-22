package app.klabs.hourtally.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.res.ResourcesCompat
import app.klabs.hourtally.R
import app.klabs.hourtally.engine.PeriodSummary
import app.klabs.hourtally.ui.TimeText
import app.klabs.hourtally.ui.clockHours
import app.klabs.hourtally.ui.dateYear
import app.klabs.hourtally.ui.money
import app.klabs.hourtally.ui.rangeYear
import java.io.OutputStream
import java.math.BigDecimal

/** A plain US Letter time sheet that a payroll office can read. */
class TimesheetPdf(private val context: Context, private val time: TimeText) {
    private val regular = ResourcesCompat.getFont(context, R.font.barlow_regular) ?: Typeface.DEFAULT
    private val bold = ResourcesCompat.getFont(context, R.font.barlow_semibold) ?: Typeface.DEFAULT_BOLD
    private fun paint(size: Float, face: Typeface, color: Int = INK, right: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        typeface = face
        this.color = color
        textAlign = if (right) Paint.Align.RIGHT else Paint.Align.LEFT
    }
    private val title = paint(22f, bold)
    private val head = paint(10f, bold, MUTED)
    private val headRight = paint(10f, bold, MUTED, right = true)
    private val body = paint(11f, regular)
    private val bodyRight = paint(11f, regular, right = true)
    private val strong = paint(12f, bold)
    private val note = paint(9f, regular, MUTED)
    private val rule = Paint().apply { color = LINE; strokeWidth = 0.7f }

    fun write(sheet: Timesheet, out: OutputStream) {
        val doc = PdfDocument()
        try {
            Pages(doc).draw(sheet)
            doc.writeTo(out)
        } finally {
            doc.close()
        }
    }

    private inner class Pages(private val doc: PdfDocument) {
        private var number = 0
        private var page: PdfDocument.Page? = null
        private lateinit var canvas: Canvas
        private var y = 0f

        fun draw(sheet: Timesheet) {
            next()
            canvas.drawText(context.getString(R.string.pdf_title), LEFT, y + 10, title)
            y += 34
            canvas.drawText(rangeYear(sheet.from, sheet.to), LEFT, y, strong)
            y += 20
            val name = context.getString(R.string.pdf_name)
            canvas.drawText(name, LEFT, y, body)
            val after = LEFT + body.measureText(name) + 6
            // Without a name there is a line to write it on.
            if (sheet.worker.isBlank()) canvas.drawLine(after, y + 2, after + 200, y + 2, rule)
            else canvas.drawText(fit(sheet.worker, body, RIGHT - after), after, y, body)
            y += 28
            columns()
            for (r in sheet.rows) {
                val s = r.shift
                val notes = listOfNotNull(context.getString(R.string.pdf_partial).takeIf { r.partial }, s.note.takeIf { it.isNotBlank() })
                room(18f + 13f * notes.size) { columns() }
                canvas.drawText(dateYear(startDate(s)), X_DATE, y, body)
                canvas.drawText(fit(sheet.jobOf(s).name, body, X_START - X_JOB - 8), X_JOB, y, body)
                canvas.drawText(time(s.startMillis, s.zone), X_START, y, body)
                canvas.drawText(time(s.endMillis, s.zone), X_END, y, body)
                canvas.drawText(s.breakMinutes.toString(), X_BREAK, y, bodyRight)
                canvas.drawText(clockHours(r.minutes), X_HOURS, y, bodyRight)
                canvas.drawText(money(r.pay), RIGHT, y, bodyRight)
                for (n in notes) {
                    y += 13
                    canvas.drawText(fit(n, note, RIGHT - X_JOB), X_JOB, y, note)
                }
                line()
            }
            if (sheet.rows.any { it.pay.signum() > 0 }) {
                canvas.drawText(context.getString(R.string.pdf_rounding), LEFT, y, note)
                y += 14
            }
            for (j in sheet.perJob) {
                room(150f) {}
                y += 16
                canvas.drawText(context.getString(R.string.pdf_totals, fit(j.job.name, strong, 260f)), LEFT, y, strong)
                y += 18
                totals(j.total)
                if (j.weeks.isEmpty()) continue
                y += 8
                weekColumns()
                for (w in j.weeks) {
                    room(20f) { weekColumns() }
                    canvas.drawText(rangeYear(w.start, w.end), X_DATE, y, body)
                    canvas.drawText(clockHours(w.totalMinutes), X_W_HOURS, y, bodyRight)
                    canvas.drawText(clockHours(w.overtimeMinutes), X_W_OVER, y, bodyRight)
                    canvas.drawText(money(w.premiumPay), RIGHT, y, bodyRight)
                    line()
                }
                if (j.weeks.any { it.start < sheet.from }) {
                    canvas.drawText(context.getString(R.string.pdf_week_note), LEFT, y, note)
                    y += 14
                }
            }
            if (sheet.perJob.size > 1) {
                room(60f) {}
                y += 16
                amount(R.string.pdf_all_hours, clockHours(sheet.perJob.sumOf { it.total.totalMinutes }), strong)
                val gross = sheet.perJob.fold(BigDecimal.ZERO) { a, j -> a + j.total.gross }
                if (gross.signum() > 0) amount(R.string.pdf_all_gross, money(gross), strong)
            }
            finish()
        }

        private fun totals(t: PeriodSummary) {
            amount(R.string.pdf_total_hours, clockHours(t.totalMinutes), strong)
            amount(R.string.overtime_hours, clockHours(t.overtimeMinutes), body)
            if (t.straightPay.signum() > 0) {
                amount(R.string.straight_pay_all, money(t.straightPay), body)
                amount(R.string.overtime_premium, money(t.premiumPay), body)
                amount(R.string.gross_estimate, money(t.gross), strong)
                if (t.unratedMinutes > 0) {
                    canvas.drawText(context.getString(R.string.unrated_hours, clockHours(t.unratedMinutes)), LEFT, y, note)
                    y += 14
                }
            }
        }

        private fun amount(label: Int, value: String, paint: Paint) {
            canvas.drawText(context.getString(label), LEFT, y, paint)
            canvas.drawText(value, X_TOTAL - paint.measureText(value), y, paint)
            y += 16
        }

        private fun line() {
            y += 6
            canvas.drawLine(LEFT, y, RIGHT, y, rule)
            y += 13
        }

        private fun columns() {
            canvas.drawText(context.getString(R.string.pdf_date), X_DATE, y, head)
            canvas.drawText(context.getString(R.string.pdf_job), X_JOB, y, head)
            canvas.drawText(context.getString(R.string.pdf_start), X_START, y, head)
            canvas.drawText(context.getString(R.string.pdf_end), X_END, y, head)
            canvas.drawText(context.getString(R.string.pdf_break), X_BREAK, y, headRight)
            canvas.drawText(context.getString(R.string.pdf_hours), X_HOURS, y, headRight)
            canvas.drawText(context.getString(R.string.pdf_straight), RIGHT, y, headRight)
            underline()
        }

        private fun weekColumns() {
            canvas.drawText(context.getString(R.string.pdf_week), X_DATE, y, head)
            canvas.drawText(context.getString(R.string.pdf_hours), X_W_HOURS, y, headRight)
            canvas.drawText(context.getString(R.string.pdf_overtime), X_W_OVER, y, headRight)
            canvas.drawText(context.getString(R.string.pdf_premium), RIGHT, y, headRight)
            underline()
        }

        private fun underline() {
            y += 6
            canvas.drawLine(LEFT, y, RIGHT, y, rule)
            y += 14
        }

        private fun room(height: Float, header: () -> Unit) {
            if (y + height <= BOTTOM) return
            next()
            header()
        }

        private fun next() {
            finish()
            number++
            val p = doc.startPage(PdfDocument.PageInfo.Builder(WIDTH, HEIGHT, number).create())
            page = p
            canvas = p.canvas
            y = 56f
        }

        private fun finish() {
            val p = page ?: return
            canvas.drawText(context.getString(R.string.pdf_footer), LEFT, HEIGHT - 30f, note)
            canvas.drawText(number.toString(), RIGHT - note.measureText(number.toString()), HEIGHT - 30f, note)
            doc.finishPage(p)
            page = null
        }
    }

    private fun fit(text: String, paint: Paint, width: Float): String {
        if (paint.measureText(text) <= width) return text
        return text.take(paint.breakText(text, true, width - paint.measureText("\u2026"), null)).trimEnd() + "\u2026"
    }

    private companion object {
        const val WIDTH = 612
        const val HEIGHT = 792
        const val LEFT = 44f
        const val RIGHT = 568f
        const val BOTTOM = 738f
        const val X_DATE = LEFT
        const val X_JOB = 150f
        const val X_START = 268f
        const val X_END = 332f
        const val X_BREAK = 436f
        const val X_HOURS = 490f
        const val X_W_HOURS = 270f
        const val X_W_OVER = 400f
        const val X_TOTAL = 270f
        const val INK = 0xFF1B2559.toInt()
        const val MUTED = 0xFF4A5075.toInt()
        const val LINE = 0xFFCFC9BC.toInt()
    }
}
