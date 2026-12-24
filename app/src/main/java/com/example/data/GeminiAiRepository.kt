package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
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

private const val AI_TAG = "GeminiAiRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

class GeminiAiRepository {

    private val systemPrompt = content {
        text(
            "तुम्ही पवनराजे फाउंडेशन, धाराशिव (महाराष्ट्र) चे सहाय्यक आहात. " +
                "सर्व उत्तरे नेहमी स्पष्ट, आदरयुक्त, सोप्या व व्यावहारिक मराठीत द्या. " +
                "फाउंडेशनची सेवा पूर्णपणे निःशुल्क असून अधिकृत हेल्पलाईन 9145066909 / 9158066909 आहे."
        )
    }

    private val adviceSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(description = "Short 2-3 sentence Marathi case guidance summary"),
            "recommendedSchemes" to Schema.array(
                items = Schema.string(),
                description = "Recommended scheme names matching Maharashtra / India welfare schemes"
            ),
            "documentTips" to Schema.array(
                items = Schema.string(),
                description = "Key missing document tips and where to obtain them locally in Marathi"
            ),
            "suggestedPriority" to Schema.enumeration(
                values = listOf("नियमित", "मध्यम", "तातडीचे"),
                description = "Recommended urgency level"
            ),
            "nextSteps" to Schema.array(
                items = Schema.string(),
                description = "2 to 4 concrete Marathi follow-up action steps"
            )
        )
    )

    private fun createTextModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private fun createAdviceModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = adviceSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primaryTextModel by lazy {
        createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }
    private val fallbackTextModel by lazy {
        createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val primaryAdviceModel by lazy {
        createAdviceModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }
    private val fallbackAdviceModel by lazy {
        createAdviceModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(AI_TAG, "Primary model timed out; failing over to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(AI_TAG, "Primary model transient error; failing over to flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun analyzeBeneficiary(
        ageText: String,
        gender: String,
        taluka: String,
        priorityGroups: Collection<String>,
        problemDesc: String,
        selectedSchemes: Collection<String>,
        docs: Map<String, String>
    ): Result<AiSchemeAdvice> = try {
        val docsSummary = AppConstants.DOC_ITEMS.joinToString("; ") {
            "${it.label}: ${docs[it.key] ?: "लागू नाही"}"
        }
        val prompt = """
खालील लाभार्थीच्या माहितीचे विश्लेषण करून योग्य शासकीय योजना, आवश्यक/अपूर्ण कागदपत्रांचे मार्गदर्शन, प्राधान्य स्तर आणि पुढील कृती मराठीत सुचवा.
उपलब्ध योजना यादी: ${AppConstants.SCHEME_LIST.joinToString(", ")}

लाभार्थी माहिती:
- वय: ${ageText.ifBlank { "नमूद नाही" }}, लिंग: $gender, तालुका: $taluka
- प्राधान्य गट: ${priorityGroups.joinToString(", ").ifBlank { "कोणताही नाही" }}
- समस्या / गरज: ${problemDesc.ifBlank { "शासकीय योजना मार्गदर्शन" }}
- निवडलेल्या योजना: ${selectedSchemes.joinToString(", ").ifBlank { "अजून निवडल्या नाहीत" }}
- कागदपत्र स्थिती: $docsSummary
        """.trimIndent()

        val jsonStr = runWithFallback(primaryAdviceModel, fallbackAdviceModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }

        if (jsonStr.isBlank()) {
            return Result.failure(IllegalStateException("AI कडून प्रतिसाद मिळाला नाही. पुन्हा प्रयत्न करा."))
        }

        val json = JSONObject(jsonStr)
        val recArr = json.optJSONArray("recommendedSchemes")
        val docArr = json.optJSONArray("documentTips")
        val stepArr = json.optJSONArray("nextSteps")

        val advice = AiSchemeAdvice(
            summary = json.optString("summary", ""),
            recommendedSchemes = recArr?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList(),
            documentTips = docArr?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList(),
            suggestedPriority = json.optString("suggestedPriority", "नियमित")
                .takeIf { it in AppConstants.PRIORITY_LEVELS } ?: "नियमित",
            nextSteps = stepArr?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()
        )
        Result.success(advice)
    } catch (e: TimeoutCancellationException) {
        Log.e(AI_TAG, "Scheme advice timed out", e)
        Result.failure(Exception("AI विश्लेषणास जास्त वेळ लागला. कृपया पुन्हा प्रयत्न करा."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(AI_TAG, "Scheme advice failed", e)
        Result.failure(e)
    }

    fun streamWhatsAppDraft(b: Beneficiary, isThirtyDay: Boolean): Flow<String> = flow {
        val schemes = (b.schemes + listOfNotNull(b.otherScheme.takeIf { it.isNotBlank() }))
            .joinToString(", ")
            .ifBlank { "शासकीय योजना मार्गदर्शन" }
        val missingDocs = b.missingDocsLabels().joinToString(", ").ifBlank { "कोणतेही अपूर्ण नाही" }
        val modeDesc = if (isThirtyDay) {
            "३०-दिवसांचा फॉलोअप, प्रकृतीची विचारपूस व १ ते ५ मधील समाधान अभिप्राय मागवणारा"
        } else {
            "नोंदणी झाल्याची पुष्टी व अपूर्ण कागदपत्रे पाठवण्याचे स्मरणपत्र देणारा"
        }

        val prompt = """
खालील लाभार्थीसाठी व्हॉट्सॲपवर पाठवण्यासाठी एक संक्षिप्त, आदरयुक्त व आपुलकीचा मराठी संदेश तयार करा ($modeDesc).
फक्त थेट पाठवण्याचा संदेशच लिहा (कोणतेही अतिरिक्त स्पष्टीकरण किंवा कोट्स नकोत).
- लाभार्थी: ${b.fullName}
- संदर्भ क्र.: ${b.refId}
- गाव / तालुका: ${b.village}, ता. ${b.taluka}
- योजना: $schemes
- समस्या: ${b.problemDesc.ifBlank { "—" }}
- अपूर्ण कागदपत्रे: $missingDocs
- अनिवार्य ओळ: ही सेवा पूर्णपणे निःशुल्क आहे. हेल्पलाईन: ${AppConstants.OFFICIAL_HELPLINE}
        """.trimIndent()

        val accumulated = StringBuilder()
        runWithFallback(primaryTextModel, fallbackTextModel) { model ->
            accumulated.clear()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    emit(accumulated.toString())
                }
            }
        }
        if (accumulated.isBlank()) {
            throw IllegalStateException("AI कडून संदेश तयार झाला नाही.")
        }
    }

    fun streamDashboardBrief(statsText: String): Flow<String> = flow {
        val prompt = """
खालील पवनराजे फाउंडेशन, धाराशिवच्या डॅशबोर्ड आकडेवारीवर आधारित मुख्य अधिकाऱ्यांसाठी संक्षिप्त, मुद्देसूद मराठी कार्यकारी सारांश (४ ते ६ बुलेट पॉइंट्स) लिहा.
आजच्या दिवसाचे ३ ठोस प्राधान्यक्रम सुचवा.

आकडेवारी:
$statsText
        """.trimIndent()

        val accumulated = StringBuilder()
        runWithFallback(primaryTextModel, fallbackTextModel) { model ->
            accumulated.clear()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    emit(accumulated.toString())
                }
            }
        }
        if (accumulated.isBlank()) {
            throw IllegalStateException("AI सारांश तयार झाला नाही.")
        }
    }
}
