package app.klabs.hourtally.engine

data class CsvRow(val job: String, val shift: WorkShift, val note: String)

object CsvExport {
    private const val HEADER = "Job,Date,Start,End date,End,Unpaid break (min),Hours,Base rate,Extra per hour,Straight pay,Note"

    fun write(rows: List<CsvRow>): String = buildString {
        append(HEADER).append("\r\n")
        for (r in rows.sortedBy { it.shift.start }) {
            val start = r.shift.start.atZone(r.shift.zone)
            val end = r.shift.end.atZone(r.shift.zone)
            val worked = PayEngine.workedMinutes(r.shift)
            val hours = worked.toBigDecimal().divide(60.toBigDecimal(), 2, java.math.RoundingMode.HALF_UP)
            val pay = PayEngine.straightPay(r.shift, worked)
            append(
                listOf(
                    text(r.job), start.toLocalDate().toString(), start.toLocalTime().withNano(0).withSecond(0).toString(),
                    end.toLocalDate().toString(), end.toLocalTime().withNano(0).withSecond(0).toString(), r.shift.breakMinutes.toString(),
                    hours.toPlainString(), r.shift.baseRate.toPlainString(), r.shift.differentialRate.toPlainString(),
                    pay.toPlainString(), text(r.note),
                ).joinToString(","),
            ).append("\r\n")
        }
    }

    /** Quotes text, and stops a spreadsheet from running a note that starts like a formula. */
    private fun text(value: String): String {
        val safe = if (value.firstOrNull() in setOf('=', '+', '-', '@', '\t', '\r')) "'$value" else value
        return if (safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"${safe.replace("\"", "\"\"")}\"" else safe
    }
}
