package app.klabs.permivia.engine

enum class Language(val code: String) { ENGLISH("en"), SPANISH("es") }

/** [file] is the question file in resources/permivia. The order is the order on screen. */
enum class Topic(val file: String) {
    SIGNS("signs"),
    LIGHTS("lights"),
    RIGHT_OF_WAY("rightofway"),
    TURNS("turns"),
    SPEED("speed"),
    PARKING("parking"),
    SHARING("sharing"),
    ALCOHOL("alcohol"),
    SAFETY("safety"),
}

/** Where the fact behind a question can be checked. The app links to [url]. */
enum class Source(val key: String, val url: String) {
    PERMIT("permit", "$HANDBOOK/getting-an-instruction-permit-and-drivers-license/"),
    TESTING("testing", "$HANDBOOK/the-testing-process/"),
    ROADS("nav1", "$HANDBOOK/navigating-the-roads/"),
    PARKING("nav2", "$HANDBOOK/navigating-the-roads-cont1/"),
    SIGNALS("laws1", "$HANDBOOK/laws-and-rules-of-the-road/"),
    SHARING("laws2", "$HANDBOOK/laws-and-rules-of-the-road-cont1/"),
    PENALTIES("laws3", "$HANDBOOK/laws-and-rules-of-the-road-cont2/"),
    AWARENESS("safe1", "$HANDBOOK/safe-driving/"),
    SEAT_BELTS("safe2", "$HANDBOOK/safe-driving-cont1/"),
    HAZARDS("safe3", "$HANDBOOK/safe-driving-cont2/"),
    ALCOHOL("alc", "$HANDBOOK/alcohol-and-drugs/"),
    INSURANCE("fin", "$HANDBOOK/financial-responsibility-insurance-requirements-and-collisions/"),
    MOVE_OVER("vc21809", "https://leginfo.legislature.ca.gov/faces/codes_displaySection.xhtml?lawCode=VEH&sectionNum=21809"),
    SIGN_MANUAL("mutcd", "https://mutcd.fhwa.dot.gov/"),
}

private const val HANDBOOK = "https://www.dmv.ca.gov/portal/handbook/california-driver-handbook"

/** One language's text. The right answer is always [answers]`[0]`; a [Session] decides the order shown. */
data class Wording(val prompt: String, val answers: List<String>, val why: String)

data class Question(
    val id: String,
    val topic: Topic,
    val source: Source,
    /** The road sign drawn above the question, if it has one. */
    val sign: String?,
    val english: Wording,
    val spanish: Wording,
) {
    fun wording(language: Language) = if (language == Language.SPANISH) spanish else english
}

/** Every question in the app, read once from the text files. */
class QuestionBank(val questions: List<Question>) {
    private val byId = questions.associateBy { it.id }

    operator fun get(id: String): Question? = byId[id]
    fun of(topic: Topic): List<Question> = questions.filter { it.topic == topic }

    companion object {
        fun load(): QuestionBank = QuestionBank(
            Topic.entries.flatMap { topic ->
                val path = "/permivia/${topic.file}.txt"
                val stream = checkNotNull(QuestionBank::class.java.getResourceAsStream(path)) { "Missing $path" }
                parse(topic, stream.bufferedReader(Charsets.UTF_8).use { it.readText() })
            },
        )

        /** Each question is a line `@id source sign`, then an `e` and an `s` line of fields split by `|`. */
        fun parse(topic: Topic, text: String): List<Question> =
            text.lineSequence().filter { it.isNotBlank() && !it.startsWith("#") }.chunked(3).map { lines ->
                require(lines.size == 3 && lines[0].startsWith("@")) { "Broken question near: ${lines[0]}" }
                val (id, source, sign) = lines[0].drop(1).split(" ")
                Question(
                    id = id,
                    topic = topic,
                    source = Source.entries.first { it.key == source },
                    sign = sign.takeIf { it != "-" },
                    english = wording(id, "e ", lines[1]),
                    spanish = wording(id, "s ", lines[2]),
                )
            }.toList()

        private fun wording(id: String, prefix: String, line: String): Wording {
            require(line.startsWith(prefix)) { "$id: expected a line starting with '$prefix'" }
            val fields = line.removePrefix(prefix).split("|")
            require(fields.size == 5) { "$id: ${fields.size} fields instead of 5" }
            return Wording(fields[0], fields.subList(1, 4), fields[4])
        }
    }
}
