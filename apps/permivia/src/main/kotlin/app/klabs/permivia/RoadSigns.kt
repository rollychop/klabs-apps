package app.klabs.permivia

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import kotlin.math.min

/*
 * Road signs drawn from the shapes and colours of the federal sign manual (MUTCD), which is in the
 * public domain. Everything is laid out on a 100 by 100 grid. No sign pictures are copied.
 */

private val Red = Color(0xFFBF1E2E)
private val Yellow = Color(0xFFFFCB05)
private val Lime = Color(0xFFCBE51F)
private val Orange = Color(0xFFFF8B1F)
private val Green = Color(0xFF00694E)
private val Blue = Color(0xFF0B4EA2)
private val Black = Color(0xFF14171A)
private val White = Color.White

enum class SignKind { RULE, WARNING, WORK, GUIDE }

/** The plate a sign is painted on. [outline] is an SVG path; [look] helps describe it to TalkBack. */
private enum class Plate(val outline: String) {
    OCTAGON("M31,3H69L97,31V69L69,97H31L3,69V31z"),
    TRIANGLE("M8,9H92Q98,9 95,15L54,91Q50,97 46,91L5,15Q2,9 8,9z"),
    DIAMOND("M46,3Q50,-1 54,3L97,46Q101,50 97,54L54,97Q50,101 46,97L3,54Q-1,50 3,46z"),
    HOUSE("M47,5Q50,3 53,5L92,37Q95,40 95,43V92Q95,96 91,96H9Q5,96 5,92V43Q5,40 8,37z"),
    TALL("M22,3H78Q82,3 82,7V93Q82,97 78,97H22Q18,97 18,93V7Q18,3 22,3z"),
    SQUARE("M9,4H91Q96,4 96,9V91Q96,96 91,96H9Q4,96 4,91V9Q4,4 9,4z"),
    WIDE("M7,24H93Q97,24 97,28V72Q97,76 93,76H7Q3,76 3,72V28Q3,24 7,24z"),
    DISC("M2,50a48,48 0 1 0 96,0a48,48 0 1 0 -96,0z"),
    PENNANT("M5,17Q5,13 9,15L95,48Q98,50 95,52L9,85Q5,87 5,83z"),
    CROSSBUCK(""),
    SLOW("M44,7H56L95,75L89,87H11L5,75z"),
}

/** One painted shape: filled, or drawn as a line [stroke] wide. */
private class Mark(val path: String, val stroke: Float = 0f, val color: Color? = null, val dash: Boolean = false)

private class Words(val text: String, val y: Float, val size: Float, val x: Float = 50f, val color: Color? = null)

private class Art(
    val plate: Plate,
    val fill: Color,
    val ink: Color,
    val marks: List<Mark> = emptyList(),
    val words: List<Words> = emptyList(),
    /** Paints the red circle and slash over the marks. */
    val banned: Boolean = false,
)

/** An arrow head with its tip at ([x], [y]). [turn] is degrees clockwise from pointing up. */
private fun head(x: Int, y: Int, turn: Int = 0, size: Int = 11): Mark {
    fun point(dx: Float, dy: Float): String {
        val a = Math.toRadians(turn.toDouble())
        val px = x + dx * Math.cos(a) - dy * Math.sin(a)
        val py = y + dx * Math.sin(a) + dy * Math.cos(a)
        return "%.1f,%.1f".format(java.util.Locale.ROOT, px, py)
    }
    return Mark("M${point(0f, 0f)}L${point(size.toFloat(), size * 1.35f)}L${point(-size.toFloat(), size * 1.35f)}z")
}

private fun line(path: String, width: Float = 8f) = Mark(path, width)
private fun dot(x: Int, y: Int, r: Int, color: Color? = null) =
    Mark("M${x - r},${y}a$r,$r 0 1 0 ${2 * r},0a$r,$r 0 1 0 ${-2 * r},0z", color = color)

private fun warning(vararg marks: Mark, words: List<Words> = emptyList(), fill: Color = Yellow) =
    Art(Plate.DIAMOND, fill, Black, marks.toList(), words)

private fun ban(vararg marks: Mark) = Art(Plate.SQUARE, White, Black, marks.toList(), banned = true)

private fun rule(vararg marks: Mark, words: List<Words> = emptyList(), plate: Plate = Plate.TALL) =
    Art(plate, White, Black, marks.toList(), words)

/** A person walking. */
private val walker = arrayOf(
    dot(52, 24, 6),
    line("M51,35L48,54L57,64L60,80", 7f), line("M48,54L42,66L35,79", 7f),
    line("M50,38L39,46L36,56", 5f), line("M51,38L60,47L67,50", 5f),
)

class RoadSign private constructor(
    val id: String,
    val kind: SignKind,
    val english: String,
    val spanish: String,
    private val art: Art,
) {
    internal val plateName get() = art.plate.name
    internal val colourName get() = when (art.fill) {
        Red -> "RED"
        Yellow -> "YELLOW"
        Lime -> "LIME"
        Orange -> "ORANGE"
        Green -> "GREEN"
        Blue -> "BLUE"
        Black -> "BLACK"
        else -> "WHITE"
    }
    internal val isBan get() = art.banned
    internal val text get() = art.words.joinToString(" ") { it.text }

    internal fun draw(scope: DrawScope, measurer: TextMeasurer, type: TextStyle) = scope.paint(art, measurer, type)

    companion object {
        private fun s(id: String, kind: SignKind, en: String, es: String, art: Art) = RoadSign(id, kind, en, es, art)

        /** In the order the signs page lists them. */
        val all: List<RoadSign> = listOf(
            s("stop", SignKind.RULE, "Stop", "Alto", Art(Plate.OCTAGON, Red, White, words = listOf(Words("STOP", 50f, 31f)))),
            s(
                "yield", SignKind.RULE, "Yield", "Ceda el paso",
                Art(
                    Plate.TRIANGLE, Red, Red,
                    listOf(Mark("M21,20H79Q82,20 80.5,23L52,71Q50,74 48,71L19.5,23Q18,20 21,20z", color = White)),
                    listOf(Words("YIELD", 33f, 15f)),
                ),
            ),
            s(
                "do_not_enter", SignKind.RULE, "Do not enter", "No entre",
                Art(
                    Plate.SQUARE, White, White,
                    listOf(dot(50, 50, 42, Red), Mark("M20,44H80V56H20z", color = White)),
                    listOf(Words("DO NOT", 32f, 13f), Words("ENTER", 70f, 13f)),
                ),
            ),
            s(
                "wrong_way", SignKind.RULE, "Wrong way", "Sentido contrario",
                Art(Plate.WIDE, Red, White, words = listOf(Words("WRONG", 41f, 19f), Words("WAY", 61f, 19f))),
            ),
            s("no_left", SignKind.RULE, "No left turn", "No dar vuelta a la izquierda", ban(line("M58,76V48Q58,40 50,40H40"), head(27, 40, -90))),
            s("no_right", SignKind.RULE, "No right turn", "No dar vuelta a la derecha", ban(line("M42,76V48Q42,40 50,40H60"), head(73, 40, 90))),
            s("no_uturn", SignKind.RULE, "No U-turn", "No dar vuelta en U", ban(line("M63,76V44Q63,30 50,30Q37,30 37,44V58"), head(37, 73, 180))),
            s("no_parking", SignKind.RULE, "No parking", "No estacionarse", Art(Plate.SQUARE, White, Black, words = listOf(Words("P", 52f, 62f)), banned = true)),
            s(
                "no_turn_on_red", SignKind.RULE, "No turn on red", "No dar vuelta en rojo",
                rule(dot(50, 76, 10, Red), words = listOf(Words("NO", 18f, 17f), Words("TURN", 36f, 17f), Words("ON RED", 54f, 13.5f))),
            ),
            s(
                "one_way", SignKind.RULE, "One way", "Un solo sentido",
                Art(
                    Plate.WIDE, Black, Black,
                    listOf(Mark("M10,38H66V29L92,50L66,71V62H10z", color = White)),
                    listOf(Words("ONE WAY", 50.5f, 14f, x = 45f)),
                ),
            ),
            s("speed_65", SignKind.RULE, "Speed limit", "Límite de velocidad", rule(words = listOf(Words("SPEED", 18f, 16f), Words("LIMIT", 34f, 16f), Words("65", 68f, 46f)))),
            s(
                "school_speed_25", SignKind.RULE, "School speed limit", "Límite de velocidad escolar",
                rule(
                    Mark("M22,3H78Q82,3 82,7V23H18V7Q18,3 22,3z", color = Lime),
                    words = listOf(
                        Words("SCHOOL", 14f, 13f), Words("SPEED LIMIT", 31f, 8.5f), Words("25", 56f, 38f),
                        Words("WHEN CHILDREN", 79f, 6.3f), Words("ARE PRESENT", 87f, 6.3f),
                    ),
                ),
            ),
            s("do_not_pass", SignKind.RULE, "Do not pass", "No rebasar", rule(words = listOf(Words("DO", 24f, 21f), Words("NOT", 50f, 21f), Words("PASS", 76f, 21f)))),
            s(
                "keep_right", SignKind.RULE, "Keep right", "Manténgase a la derecha",
                rule(Mark("M34,44Q40,38 46,44V86H34z"), line("M34,24V28Q34,36 46,40Q64,46 64,58V72", 7f), head(64, 87, 180, 10)),
            ),
            s(
                "right_must_turn", SignKind.RULE, "Right lane must turn right", "El carril derecho debe dar vuelta",
                rule(
                    line("M42,46V34Q42,27 49,27H56", 7f), head(71, 27, 90, 10),
                    words = listOf(Words("RIGHT LANE", 58f, 8.8f), Words("MUST", 71f, 13f), Words("TURN RIGHT", 85f, 8.8f)),
                ),
            ),
            s(
                "center_turn", SignKind.RULE, "Center lane for left turns", "Carril central para vuelta a la izquierda",
                rule(
                    line("M58,69V62Q58,55 50,55H46", 6f), head(34, 55, -90, 8),
                    line("M42,21V28Q42,35 50,35H54", 6f), head(66, 35, 90, 8),
                    words = listOf(Words("CENTER", 14f, 10f), Words("LANE", 77f, 10f), Words("ONLY", 87.5f, 10f)),
                ),
            ),
            s(
                "left_yield_green", SignKind.RULE, "Left turn yield on green", "Vuelta a la izquierda: ceda con luz verde",
                rule(dot(50, 78, 11, Color(0xFF00995E)), words = listOf(Words("LEFT TURN", 17f, 9.6f), Words("YIELD", 33f, 17f), Words("ON GREEN", 53f, 10f))),
            ),
            s(
                "hov", SignKind.RULE, "Carpool lane", "Carril para autos compartidos",
                Art(
                    Plate.SQUARE, White, Black,
                    listOf(
                        Mark("M9,4H91Q96,4 96,9V32H4V9Q4,4 9,4z", color = Black),
                        Mark("M17,8L25,18L17,28L9,18z", 3f, White),
                    ),
                    listOf(
                        Words("CARPOOLS", 18f, 12f, x = 60f, color = White), Words("2 OR MORE", 45f, 13f),
                        Words("PERSONS", 60f, 13f), Words("6AM - 10AM", 80f, 13f),
                    ),
                ),
            ),
            s(
                "crossbuck", SignKind.RULE, "Railroad crossing", "Cruce de ferrocarril",
                Art(Plate.CROSSBUCK, White, Black),
            ),
            s("school", SignKind.WARNING, "School zone", "Zona escolar", Art(
                Plate.HOUSE, Lime, Black,
                listOf(
                    dot(40, 34, 6), line("M40,46V62", 9f), line("M38,62L33,82M42,62L46,82", 6f), line("M40,46L52,56", 5f),
                    dot(64, 42, 5), line("M64,52V66", 8f), line("M62,66L58,82M66,66L69,82", 5f), line("M64,53L54,57", 4f),
                ),
            )),
            s("ped", SignKind.WARNING, "Pedestrian crossing", "Cruce de peatones", warning(*walker, fill = Lime)),
            s(
                "bike", SignKind.WARNING, "Bicycle crossing", "Cruce de bicicletas",
                warning(
                    Mark("M20,59a12,12 0 1 0 24,0a12,12 0 1 0 -24,0z", 4f), Mark("M56,59a12,12 0 1 0 24,0a12,12 0 1 0 -24,0z", 4f),
                    line("M32,59L42,41H62L68,59M42,41L50,59L62,41M32,59H50", 4f), line("M38,36H46M62,41L60,33H67", 4f),
                    fill = Lime,
                ),
            ),
            s(
                "deer", SignKind.WARNING, "Deer crossing", "Cruce de venados",
                warning(
                    Mark("M27,56Q34,44 50,47L62,37L66,28L73,31L76,37L70,40L64,54L62,60L68,66L72,78L67,79L62,69L53,62L42,63L36,72L38,82L33,82L30,71L33,62L27,66L21,76L17,73L24,62z"),
                    line("M67,29L62,18M65,23L57,22M69,29L71,17M70,23L77,18", 3f),
                ),
            ),
            s(
                "rr_advance", SignKind.WARNING, "Railroad crossing ahead", "Cruce de ferrocarril adelante",
                Art(Plate.DISC, Yellow, Black, listOf(line("M19,19L81,81M81,19L19,81", 9f)), listOf(Words("R", 51f, 31f, x = 21f), Words("R", 51f, 31f, x = 79f))),
            ),
            s(
                "signal_ahead", SignKind.WARNING, "Traffic light ahead", "Semáforo adelante",
                warning(
                    Mark("M41,20H59Q64,20 64,25V75Q64,80 59,80H41Q36,80 36,75V25Q36,20 41,20z"),
                    dot(50, 32, 7, Red), dot(50, 50, 7, Yellow), dot(50, 68, 7, Color(0xFF00995E)),
                ),
            ),
            s(
                "stop_ahead", SignKind.WARNING, "Stop sign ahead", "Señal de alto adelante",
                warning(
                    Mark("M42,42H58L69,53V69L58,80H42L31,69V53z", color = Red), line("M50,38V28", 8f), head(50, 14),
                    words = listOf(Words("STOP", 61f, 12f, color = White)),
                ),
            ),
            s(
                "yield_ahead", SignKind.WARNING, "Yield sign ahead", "Ceda el paso adelante",
                warning(
                    Mark("M28,44H72L50,80z", color = Red), Mark("M37,49.5H63L50,70.5z", color = White),
                    line("M50,40V28", 8f), head(50, 14),
                ),
            ),
            s("merge", SignKind.WARNING, "Merging traffic", "Incorporación de tráfico", warning(line("M44,80V32"), head(44, 17), line("M68,76Q68,62 45,50", 7f))),
            s(
                "lane_ends", SignKind.WARNING, "Right lane ends", "Termina el carril derecho",
                warning(line("M36,80V22", 5f), line("M66,80V58L52,40V22", 5f), Mark("M50,80V52", 4f, dash = true)),
            ),
            s(
                "divided_begins", SignKind.WARNING, "Divided road begins", "Empieza carretera dividida",
                warning(
                    Mark("M44,36Q50,28 56,36V46H44z"),
                    line("M36,20V36Q36,44 32,48V64", 6f), head(32, 79, 180, 9), line("M64,80V64Q64,56 68,50V38", 6f), head(68, 23, 0, 9),
                ),
            ),
            s(
                "divided_ends", SignKind.WARNING, "Divided road ends", "Termina carretera dividida",
                warning(
                    Mark("M44,64Q50,72 56,64V54H44z"),
                    line("M31,28V46Q31,54 37,60V66", 6f), head(37, 81, 180, 9), line("M69,74V54Q69,46 63,40V34", 6f), head(63, 19, 0, 9),
                ),
            ),
            s("two_way", SignKind.WARNING, "Two-way traffic", "Tráfico en ambos sentidos", warning(line("M38,28V62"), head(38, 78, 180), line("M62,72V38"), head(62, 22))),
            s(
                "slippery", SignKind.WARNING, "Slippery when wet", "Resbaloso cuando está mojado",
                warning(
                    Mark("M36,32L40,22H60L64,32V46H36z"), Mark("M41,31L43,26H57L59,31z", color = Yellow),
                    line("M40,46V50M60,46V50", 6f), line("M40,54Q28,62 40,68Q52,74 40,82M60,54Q48,62 60,68Q72,74 60,82", 4f),
                ),
            ),
            s("curve", SignKind.WARNING, "Curve", "Curva", warning(line("M42,80V62Q42,44 56,34"), head(68, 24, 50))),
            s("sharp_turn", SignKind.WARNING, "Sharp turn", "Curva cerrada", warning(line("M38,78V40H60"), head(75, 40, 90))),
            s("winding", SignKind.WARNING, "Winding road", "Camino con curvas", warning(line("M50,84Q50,72 42,66Q34,59 44,52Q56,46 56,40Q56,35 51,30", 7f), head(43, 19, -38, 10))),
            s(
                "curve_35", SignKind.WARNING, "Curve with advised speed", "Curva con velocidad sugerida",
                warning(
                    line("M44,56V44Q44,32 54,26", 7f), head(65, 19, 55, 9),
                    Mark("M36,60H64V84H36z", 2.5f), words = listOf(Words("35", 68f, 14f), Words("MPH", 79f, 7.5f)),
                ),
            ),
            s(
                "hill", SignKind.WARNING, "Steep hill", "Pendiente pronunciada",
                warning(Mark("M20,46L80,70V74H20z"), Mark("M30,28L52,37L45,54L23,45zM54,41L64,45L66,53L62,61L48,55z"), dot(31, 50, 5), dot(56, 60, 5)),
            ),
            s("crossroad", SignKind.WARNING, "Crossroad", "Cruce de caminos", warning(line("M50,20V80M22,50H78", 9f))),
            s("side_road", SignKind.WARNING, "Side road", "Camino lateral", warning(line("M44,20V80", 10f), line("M46,50H74", 7f))),
            s("t_int", SignKind.WARNING, "T-intersection", "Intersección en T", warning(line("M24,38H76M50,40V80", 9f))),
            s(
                "roundabout", SignKind.WARNING, "Roundabout", "Glorieta",
                warning(
                    line("M67,40A20,20 0 0 0 42,31.7", 6f), head(31, 38, -118, 8),
                    line("M33,60.5A20,20 0 0 0 50,70", 6f), line("M30.5,46A20,20 0 0 0 33,60.5", 6f), head(62, 67, 72, 8),
                    line("M70,52A20,20 0 0 0 69,44", 6f), head(66, 33, -30, 8),
                ),
            ),
            s("narrow_bridge", SignKind.WARNING, "Narrow bridge", "Puente angosto", warning(words = listOf(Words("NARROW", 43f, 13.5f), Words("BRIDGE", 59f, 13.5f)))),
            s(
                "low_clearance", SignKind.WARNING, "Low clearance", "Altura limitada",
                warning(Mark("M50,16L60,28H40zM50,84L60,72H40z"), words = listOf(Words("12'-6\"", 51f, 23f))),
            ),
            s(
                "no_passing", SignKind.WARNING, "No passing zone", "Zona de no rebasar",
                Art(Plate.PENNANT, Yellow, Black, words = listOf(Words("NO", 36f, 10f, x = 24f), Words("PASSING", 50f, 10f, x = 34f), Words("ZONE", 64f, 10f, x = 27f))),
            ),
            s(
                "slow_vehicle", SignKind.WARNING, "Slow-moving vehicle", "Vehículo lento",
                Art(Plate.SLOW, Red, Red, listOf(Mark("M50,27L77,75H23z", color = Orange))),
            ),
            s(
                "workers", SignKind.WORK, "Workers ahead", "Trabajadores adelante",
                warning(
                    dot(44, 24, 6), line("M43,34L38,54", 9f), line("M38,54L46,64L44,80M37,54L32,66L26,79", 6f),
                    line("M44,37L54,47L62,46", 5f), line("M48,40L70,66", 3.5f), Mark("M62,80Q72,62 82,80z"), fill = Orange,
                ),
            ),
            s(
                "flagger", SignKind.WORK, "Flagger ahead", "Banderero adelante",
                warning(
                    dot(46, 26, 6), line("M46,37V58", 10f), line("M43,58L39,80M49,58L53,80", 6f), line("M48,40L62,44", 5f),
                    line("M43,40L36,54", 5f), line("M62,56V28", 3f), Mark("M57,14H67L72,19V27L67,32H57L52,27V19z"), fill = Orange,
                ),
            ),
            s(
                "detour", SignKind.WORK, "Detour", "Desviación",
                Art(
                    Plate.WIDE, Orange, Black, listOf(Mark("M12,37H66V29L90,50L66,71V63H12z", color = Black)),
                    listOf(Words("DETOUR", 50.5f, 14f, x = 44f, color = Orange)),
                ),
            ),
            s("road_closed", SignKind.WORK, "Road closed", "Camino cerrado", rule(words = listOf(Words("ROAD", 41f, 19f), Words("CLOSED", 61f, 19f)), plate = Plate.WIDE)),
            s(
                "exit_guide", SignKind.GUIDE, "Freeway exit", "Salida de autopista",
                Art(Plate.WIDE, Green, White, listOf(line("M78,64L86,44", 4f), head(90, 34, 22, 6)), listOf(Words("Ocean Ave", 41f, 11.5f, x = 41f), Words("EXIT 24", 60f, 11.5f, x = 41f))),
            ),
            s("hospital", SignKind.GUIDE, "Hospital", "Hospital", Art(Plate.SQUARE, Blue, White, words = listOf(Words("H", 52f, 70f)))),
            s(
                "disabled_parking", SignKind.GUIDE, "Disabled parking", "Estacionamiento para discapacitados",
                Art(
                    Plate.SQUARE, Blue, White,
                    listOf(dot(45, 20, 7), line("M45,32V54H63L71,74H78", 7f), line("M46,42H61", 6f), Mark("M38,46A19,19 0 1 0 62,68", 6f)),
                ),
            ),
        )

        private val byId = all.associateBy { it.id }
        operator fun get(id: String): RoadSign? = byId[id]
    }
}

private val paths = HashMap<String, Path>()
private fun path(data: String) = paths.getOrPut(data) { PathParser().parsePathString(data).toPath() }

private fun DrawScope.paint(art: Art, measurer: TextMeasurer, type: TextStyle) {
    val unit = min(size.width, size.height) / 100f
    scale(unit, unit, Offset.Zero) {
        if (art.plate == Plate.CROSSBUCK) crossbuck(measurer, type) else {
            val outline = path(art.plate.outline)
            drawPath(outline, art.fill)
            border(art, outline)
        }
        fun mark(m: Mark) {
            val color = m.color ?: art.ink
            if (m.stroke == 0f) drawPath(path(m.path), color) else {
                val dash = if (m.dash) PathEffect.dashPathEffect(floatArrayOf(6f, 6f)) else null
                drawPath(path(m.path), color, style = Stroke(m.stroke, cap = StrokeCap.Butt, join = StrokeJoin.Round, pathEffect = dash))
            }
        }
        art.marks.forEach(::mark)
        art.words.forEach { words(measurer, type, it, it.color ?: art.ink) }
        if (art.banned) {
            drawCircle(Red, 38f, Offset(50f, 50f), style = Stroke(8f))
            drawLine(Red, Offset(23.5f, 23.5f), Offset(76.5f, 76.5f), 8f)
        }
    }
}

/** The thin line just inside the edge. A smaller copy of the outline keeps the gap even. */
private fun DrawScope.border(art: Art, outline: Path) {
    val (shrink, pivot) = when (art.plate) {
        Plate.TRIANGLE, Plate.SLOW -> return
        Plate.PENNANT -> 0.88f to Offset(36f, 50f)
        Plate.HOUSE -> 0.91f to Offset(50f, 55f)
        else -> (if (art.plate == Plate.TALL || art.plate == Plate.WIDE) 0.93f else 0.92f) to Offset(50f, 50f)
    }
    val color = if (art.plate == Plate.SQUARE && art.fill == White && art.ink == White) return else if (art.fill == Black) White else art.ink
    scale(shrink, shrink, pivot) { drawPath(outline, color, style = Stroke(2.2f, join = StrokeJoin.Round)) }
}

private fun DrawScope.crossbuck(measurer: TextMeasurer, type: TextStyle) {
    fun board(turn: Float, text: Boolean) = rotate(turn, Offset(50f, 50f)) {
        val at = Offset(-4f, 39f)
        val board = Size(108f, 22f)
        drawRect(White, at, board)
        drawRect(Black, at, board, style = Stroke(1.8f))
        if (text) {
            words(measurer, type, Words("RAIL", 50.5f, 15f, x = 20f), Black)
            words(measurer, type, Words("ROAD", 50.5f, 15f, x = 80f), Black)
        } else {
            // The other board covers the middle, so the word is split around it.
            words(measurer, type, Words("CROSS", 50.5f, 11.5f, x = 19f), Black)
            words(measurer, type, Words("ING", 50.5f, 11.5f, x = 77f), Black)
        }
    }
    board(-40f, false)
    board(40f, true)
}

private fun DrawScope.words(measurer: TextMeasurer, type: TextStyle, words: Words, color: Color) {
    // Measured large and scaled down, so small lettering keeps its shape.
    val big = 8f
    val layout = measurer.measure(words.text, type.copy(fontSize = (words.size * big).toSp(), lineHeight = (words.size * big).toSp()), softWrap = false)
    scale(1 / big, 1 / big, Offset.Zero) {
        // Capitals sit between the baseline and about 0.7 of the size above it.
        val top = words.y * big + words.size * big * 0.35f - layout.firstBaseline
        drawText(layout, color, Offset(words.x * big - layout.size.width / 2f, top))
    }
}

@Composable
fun RoadSignImage(sign: RoadSign, description: String, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer(cacheSize = 24)
    val type = remember { TextStyle(fontFamily = overpass(760)) }
    Canvas(
        modifier.aspectRatio(1f).semantics {
            contentDescription = description
            role = Role.Image
        },
    ) { sign.draw(this, measurer, type) }
}
