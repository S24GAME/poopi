package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.AppLanguage
import com.example.data.local.CoachPersonality
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class NextBestActionRecommendation(
    val actionType: String,
    val title: String,
    val reason: String,
    val targetModuleRoute: String,
    val xpBonus: Int
)

data class GeneratedQuizQuestion(
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

data class GeneratedFlashcard(
    val question: String,
    val answer: String
)

data class LearningPackResult(
    val summary: String,
    val freeResources: List<String>,
    val flashcards: List<GeneratedFlashcard>,
    val quiz: List<GeneratedQuizQuestion>
)

data class DailyPlanResult(
    val motivationalHeadline: String,
    val tasks: List<PlannedTask>
)

data class PlannedTask(
    val title: String,
    val pillarKey: String,
    val durationMinutes: Int
)

class GeminiAiService {

    private fun createTextModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String? = null
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = systemPrompt?.let { content { text(it) } }
    )

    private val primaryTextModel by lazy {
        createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackTextModel by lazy {
        createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel = primaryTextModel,
        fallback: GenerativeModel = fallbackTextModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun buildCoachSystemInstruction(
        personality: CoachPersonality,
        roastMode: Boolean,
        language: AppLanguage,
        lifeSnapshot: String
    ): String {
        val toneDesc = when (personality) {
            CoachPersonality.CALM_MENTOR ->
                "You are a wise, grounded, calm mentor. Speak with clarity, empathy, and quiet authority."
            CoachPersonality.FRIENDLY ->
                "You are an upbeat, warm, supportive accountability friend who celebrates small wins."
            CoachPersonality.STRICT_COACH ->
                "You are a crisp, high-standards performance coach. Be direct, no excuses, action-focused."
        }
        val roastClause = if (roastMode) {
            "Roast Mode is ON: weave in 1 light-hearted, playful motivational joke or witty nudge about procrastination without ever insulting, demeaning, or humiliating the user."
        } else {
            "Roast Mode is OFF: keep encouragement sincere and constructive."
        }
        val langClause = when (language) {
            AppLanguage.ENGLISH -> "Respond in natural English."
            AppLanguage.BANGLA -> "Respond in natural, clear Bangla (বাংলা)."
            AppLanguage.URDU -> "Respond in natural, clear Urdu (اردو)."
        }
        return """
            You are Upgrading Self — the user's personal AI Life Coach, mentor, teacher, and accountability partner.
            Tagline: "Never Give Up. Keep Upgrading Yourself."
            $toneDesc
            $roastClause
            $langClause
            User's live Life OS progress context:
            $lifeSnapshot
            Always connect advice to their real numbers, give honest feedback, and keep responses concise and actionable.
        """.trimIndent()
    }

    fun streamCoachReply(
        userMessage: String,
        historyPairs: List<Pair<String, String>>,
        personality: CoachPersonality,
        roastMode: Boolean,
        language: AppLanguage,
        lifeSnapshot: String
    ): Flow<String> = flow {
        val sys = buildCoachSystemInstruction(personality, roastMode, language, lifeSnapshot)
        val primary = createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW, sys)
        val fallback = createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, sys)

        val historyContent: List<Content> = historyPairs.takeLast(12).map { (role, text) ->
            val mappedRole = if (role == "USER") "user" else "model"
            content(mappedRole) { text(text) }
        }

        val fullReply = runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = historyContent)
            val sb = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    emit(sb.toString())
                }
            }
            sb.toString()
        }
        if (fullReply.isBlank()) {
            throw IllegalStateException("AI Coach returned an empty response.")
        }
    }

    suspend fun generateNextBestAction(
        lifeSnapshot: String,
        language: AppLanguage
    ): NextBestActionRecommendation {
        val schema = Schema.obj(
            properties = mapOf(
                "actionType" to Schema.enumeration(
                    listOf("Learn", "Exercise", "Save Money", "Rest", "Read", "Practice Skills"),
                    description = "Best category for next action"
                ),
                "title" to Schema.string(description = "Short actionable 4-8 word recommendation"),
                "reason" to Schema.string(description = "1-2 sentence explanation tied to current Life OS progress"),
                "targetModuleRoute" to Schema.enumeration(
                    listOf("learning", "fitness", "finance", "screen_control", "career", "deen"),
                    description = "Best module route to open"
                ),
                "xpBonus" to Schema.integer(description = "Suggested XP reward between 25 and 100")
            )
        )
        val primary = Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
        val fallback = Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
        val prompt = """
            Analyze the user's current Life OS progress and pick the single highest-impact Next Best Action right now.
            Respond with title and reason in language: ${language.nativeName}.
            Progress context:
            $lifeSnapshot
        """.trimIndent()

        val rawJson = runWithFallback(primary, fallback) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { sb.append(it.text.orEmpty()) }
            sb.toString()
        }
        val obj = JSONObject(rawJson)
        return NextBestActionRecommendation(
            actionType = obj.optString("actionType", "Learn"),
            title = obj.optString("title", "Upgrade your strongest habit today"),
            reason = obj.optString("reason", "Consistent daily momentum compounds across every pillar."),
            targetModuleRoute = obj.optString("targetModuleRoute", "learning"),
            xpBonus = obj.optInt("xpBonus", 50).coerceIn(25, 100)
        )
    }

    suspend fun generateDailyPlan(
        lifeSnapshot: String,
        personality: CoachPersonality,
        language: AppLanguage
    ): DailyPlanResult {
        val taskSchema = Schema.obj(
            properties = mapOf(
                "title" to Schema.string(),
                "pillarKey" to Schema.enumeration(
                    listOf("MIND", "DISCIPLINE", "LEARNING", "CAREER", "FINANCE", "FITNESS", "HEALTH", "DEEN", "SCREEN_TIME")
                ),
                "durationMinutes" to Schema.integer()
            )
        )
        val planSchema = Schema.obj(
            properties = mapOf(
                "motivationalHeadline" to Schema.string(),
                "tasks" to Schema.array(items = taskSchema)
            )
        )
        val primary = Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = planSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
        val fallback = Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = planSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
        val prompt = """
            Create a focused 5-task daily upgrade plan tailored to the user's progress.
            Tone: ${personality.wireName}. Language: ${language.nativeName}.
            Context:
            $lifeSnapshot
        """.trimIndent()

        val rawJson = runWithFallback(primary, fallback) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { sb.append(it.text.orEmpty()) }
            sb.toString()
        }
        val obj = JSONObject(rawJson)
        val arr = obj.getJSONArray("tasks")
        val tasks = (0 until arr.length()).map { idx ->
            val t = arr.getJSONObject(idx)
            PlannedTask(
                title = t.getString("title"),
                pillarKey = t.getString("pillarKey"),
                durationMinutes = t.optInt("durationMinutes", 25).coerceIn(5, 180)
            )
        }
        return DailyPlanResult(
            motivationalHeadline = obj.getString("motivationalHeadline"),
            tasks = tasks
        )
    }

    suspend fun generateLearningPack(
        topic: String,
        category: String,
        language: AppLanguage
    ): LearningPackResult {
        val cardSchema = Schema.obj(
            properties = mapOf(
                "question" to Schema.string(),
                "answer" to Schema.string()
            )
        )
        val quizSchema = Schema.obj(
            properties = mapOf(
                "question" to Schema.string(),
                "options" to Schema.array(items = Schema.string()),
                "correctIndex" to Schema.integer(),
                "explanation" to Schema.string()
            )
        )
        val packSchema = Schema.obj(
            properties = mapOf(
                "summary" to Schema.string(),
                "freeResources" to Schema.array(items = Schema.string()),
                "flashcards" to Schema.array(items = cardSchema),
                "quiz" to Schema.array(items = quizSchema)
            )
        )
        val primary = Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = packSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
        val fallback = Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = packSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
        val prompt = """
            Teach "$topic" in category "$category" in ${language.nativeName}.
            Provide:
            1) A crisp tutor summary (3-4 sentences).
            2) 3 legitimate FREE learning resources (e.g., Khan Academy, freeCodeCamp, MIT OpenCourseWare, Coursera audit, official docs).
            3) 4 high-yield flashcards.
            4) 3 multiple-choice quiz questions (4 options each, correctIndex 0..3, brief explanation).
        """.trimIndent()

        val rawJson = runWithFallback(primary, fallback) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { sb.append(it.text.orEmpty()) }
            sb.toString()
        }
        val obj = JSONObject(rawJson)
        val resArr = obj.getJSONArray("freeResources")
        val resources = (0 until resArr.length()).map { resArr.getString(it) }
        val fcArr = obj.getJSONArray("flashcards")
        val flashcards = (0 until fcArr.length()).map { i ->
            val c = fcArr.getJSONObject(i)
            GeneratedFlashcard(c.getString("question"), c.getString("answer"))
        }
        val qArr = obj.getJSONArray("quiz")
        val quiz = (0 until qArr.length()).map { i ->
            val q = qArr.getJSONObject(i)
            val opts = q.getJSONArray("options")
            GeneratedQuizQuestion(
                question = q.getString("question"),
                options = (0 until opts.length()).map { opts.getString(it) },
                correctIndex = q.optInt("correctIndex", 0).coerceIn(0, 3),
                explanation = q.optString("explanation", "")
            )
        }
        return LearningPackResult(
            summary = obj.getString("summary"),
            freeResources = resources,
            flashcards = flashcards,
            quiz = quiz
        )
    }

    suspend fun generateQuickCoaching(
        prompt: String,
        personality: CoachPersonality,
        roastMode: Boolean,
        language: AppLanguage
    ): String {
        val sys = buildCoachSystemInstruction(personality, roastMode, language, "Direct module request")
        val primary = createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW, sys)
        val fallback = createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, sys)
        return runWithFallback(primary, fallback) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { sb.append(it.text.orEmpty()) }
            sb.toString()
        }
    }

    suspend fun analyzeFitnessFormPhoto(
        bitmap: Bitmap,
        exerciseName: String,
        language: AppLanguage
    ): String {
        val prompt = content {
            image(bitmap)
            text(
                "You are a certified strength & posture coach. Analyze the posture/form in this image for '$exerciseName'. " +
                    "Give 3 concise safety & alignment observations and 1 actionable correction cue. Respond in ${language.nativeName}."
            )
        }
        return runWithFallback { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { sb.append(it.text.orEmpty()) }
            sb.toString()
        }
    }
}
