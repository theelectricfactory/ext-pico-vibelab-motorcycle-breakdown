package com.pico.theelectricfactory.vibelab.content

import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Every word the panels show about a part, one file per language in `app/src/main/assets/`. The
 * files share one structure; only the words differ, so the quiz answers must match across them.
 */
private val Language.contentFile: String
    get() =
        when (this) {
            Language.ENGLISH -> "parts_content.json"
            Language.CHINESE -> "parts_content_zh.json"
        }

private const val TAG = "PartContent"

/** The copy for one part, as written in its language's content file. */
internal class PartContent(
    val name: String,
    val eyebrow: String,
    val whatItDoes: String,
    val madeOf: String,
    val didYouKnow: String,
    val quizQuestion: String,
    val quizOptions: List<String>,
    val quizAnswer: Int,
    val ifWrong: String,
)

/**
 * The parts' copy in every language, loaded once from the content files. The files are the single
 * source of the text: edit them to change what the panels say, no code change needed. Parts are
 * matched by their model node name (`"node"` in the files), the same key [MOTORCYCLE_PARTS] uses.
 */
internal object PartContentStore {
    private var byLanguage: Map<Language, Map<String, PartContent>> by mutableStateOf(emptyMap())

    /** The copy in [AppSettings.language], by node name. */
    val byNode: Map<String, PartContent>
        get() = byLanguage[AppSettings.language].orEmpty()

    suspend fun load(context: Context) {
        if (byLanguage.isNotEmpty()) return
        byLanguage =
            withContext(Dispatchers.IO) {
                Language.entries.associateWith { language ->
                    val json = context.assets.open(language.contentFile).bufferedReader().use { it.readText() }
                    parse(JSONObject(json))
                }
            }
        for ((language, copy) in byLanguage) {
            val missing = MOTORCYCLE_PARTS.map { it.nodeName }.filter { it !in copy }
            if (missing.isNotEmpty()) Log.w(TAG, "No copy in ${language.contentFile} for: $missing")
            val english = byLanguage.getValue(Language.ENGLISH)
            val mismatched = copy.filter { (node, part) -> english[node]?.quizAnswer?.let { it != part.quizAnswer } == true }
            if (mismatched.isNotEmpty()) Log.w(TAG, "Quiz answers in ${language.contentFile} differ for: ${mismatched.keys}")
        }
    }

    private fun parse(root: JSONObject): Map<String, PartContent> {
        val result = mutableMapOf<String, PartContent>()
        val systems = root.getJSONArray("systems")
        for (i in 0 until systems.length()) {
            val system = systems.getJSONObject(i)
            val eyebrow = system.getString("eyebrow")
            val parts = system.getJSONArray("parts")
            for (j in 0 until parts.length()) {
                val part = parts.getJSONObject(j)
                val quiz = part.getJSONObject("quiz")
                val options = quiz.getJSONArray("options")
                result[part.getString("node")] =
                    PartContent(
                        name = part.getString("name"),
                        eyebrow = eyebrow,
                        whatItDoes = part.getString("whatItDoes"),
                        madeOf = part.getString("madeOf"),
                        didYouKnow = part.getString("didYouKnow"),
                        quizQuestion = quiz.getString("question"),
                        quizOptions = List(options.length()) { options.getString(it) },
                        quizAnswer = quiz.getInt("answer"),
                        ifWrong = quiz.getString("ifWrong"),
                    )
            }
        }
        return result
    }
}

/** This part's copy, or null until [PartContentStore.load] has run. */
internal val MotorcyclePart.content: PartContent?
    get() = PartContentStore.byNode[nodeName]

/** The name to show for this part; the node name stands in until the copy has loaded. */
internal val MotorcyclePart.title: String
    get() = content?.name ?: nodeName.replace('_', ' ')
