package app.klabs.core.testing

import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

internal data class StepResult(
    val name: String,
    val screenshot: String?,
    val findings: List<Finding>,
    val error: String?,
)

/** Writes `journey.json` for one journey and rebuilds the `index.html` that shows them all. */
internal class JourneyReport(private val journey: String, private val variant: JourneyVariant) {
    private val root = outputRoot()
    val directory = File(root, "${journey.slug()}/${variant.name.slug()}").apply {
        deleteRecursively()
        check(mkdirs()) { "Can't create $this" }
    }

    fun write(steps: List<StepResult>) {
        val json = JSONObject()
            .put("journey", journey)
            .put("variant", variant.name)
            .put("passed", steps.none { it.error != null })
            .put("steps", JSONArray(steps.map(::stepJson)))
        File(directory, REPORT_FILE).writeText(json.toString(2))
        writeIndex()
    }

    private fun stepJson(step: StepResult) = JSONObject()
        .put("name", step.name)
        .put("screenshot", step.screenshot)
        .put("error", step.error)
        .put("findings", JSONArray(step.findings.map {
            JSONObject().put("issue", it.issue.name).put("title", it.issue.title).put("detail", it.detail)
        }))

    private fun writeIndex() {
        val reports = root.walkTopDown().filter { it.name == REPORT_FILE }.sortedBy { it.path }
        val body = reports.joinToString("\n") { file ->
            journeyHtml(JSONObject(file.readText()), file.parentFile!!.relativeTo(root).invariantSeparatorsPath)
        }
        // Rename into place, so that a parallel test process never leaves a half-written page.
        val temporary = File.createTempFile("index", ".tmp", root)
        temporary.writeText(PAGE_START + body + "</main></html>")
        temporary.renameTo(File(root, "index.html"))
    }

    private fun journeyHtml(report: JSONObject, path: String): String {
        val steps = report.getJSONArray("steps").objects().withIndex().joinToString("") { (index, step) ->
            val image = step.optString("screenshot").takeIf { it.isNotEmpty() }
                ?.let { "<a href=\"$path/$it\"><img loading=\"lazy\" src=\"$path/$it\" alt=\"\"></a>" }.orEmpty()
            val error = step.optString("error").takeIf { it.isNotEmpty() }
                ?.let { "<p class=\"error\">${it.escape()}</p>" }.orEmpty()
            val findings = step.getJSONArray("findings").objects().joinToString("") {
                "<p class=\"finding\">${it.getString("title").escape()}: ${it.getString("detail").escape()}</p>"
            }
            "<li><h3>${index + 1}. ${step.getString("name").escape()}</h3>$image$error$findings</li>"
        }
        val outcome = if (report.getBoolean("passed")) "passed" else "failed"
        return "<section><h2>${report.getString("journey").escape()} <small>${report.getString("variant")}</small>" +
            " <span class=\"$outcome\">$outcome</span></h2><ol>$steps</ol></section>"
    }

    private companion object {
        const val REPORT_FILE = "journey.json"
        const val PAGE_START = """<!doctype html><html lang="en"><meta charset="utf-8">
<meta name="viewport" content="width=device-width"><title>Test journeys</title><style>
:root{color-scheme:light dark;font:15px/1.45 system-ui,sans-serif}body{margin:0}main{padding:24px}
h2{font-size:20px}h2 small{font-weight:400;opacity:.7}h3{font-size:14px;margin:0 0 8px}
ol{display:flex;gap:20px;overflow-x:auto;list-style:none;padding:0 0 16px}li{flex:0 0 240px}
img{width:100%;border:1px solid #8886;border-radius:8px}p{font-size:13px;margin:8px 0;overflow-wrap:anywhere}
.failed,.error{color:#d33a2c}.passed{color:#2a8a4a}.finding{color:#b26a00}
</style><main><h1>Test journeys</h1>"""
    }
}

/**
 * On a device this is the folder that the Android Gradle plugin copies back to
 * `build/outputs/connected_android_test_additional_output`; on the JVM it is `build/e2e` in the app module.
 */
private fun outputRoot(): File {
    if (isRobolectric) return File("build/e2e")
    val pulled = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    return File(pulled ?: checkNotNull(context.getExternalFilesDir(null)).path, "e2e")
}

private fun JSONArray.objects() = (0 until length()).map(::getJSONObject)

internal fun String.slug() = lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')

private fun String.escape() = replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
