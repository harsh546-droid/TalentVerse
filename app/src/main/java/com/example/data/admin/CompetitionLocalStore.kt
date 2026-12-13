package com.example.data.admin

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import com.example.data.model.Competition
import com.example.data.model.CompetitionCategory
import com.example.data.model.CompetitionSpec
import com.example.data.model.CompetitionStatus
import com.example.data.model.JudgingCriterion
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.util.Locale

/**
 * Local persistent store for shared free competitions created/edited by Admin and read across
 * Home, Explore, and Competition Details. Designed for direct swap to Firestore `competitions` collection.
 */
interface CompetitionLocalStore {
    fun loadCompetitions(): List<Competition>?
    fun saveCompetitions(competitions: List<Competition>)
    fun persistBannerImage(sourceUri: String, competitionId: String): Result<String>
    fun clear()
}

class InMemoryCompetitionStore(
    private var stored: List<Competition>? = null
) : CompetitionLocalStore {
    override fun loadCompetitions(): List<Competition>? = stored

    override fun saveCompetitions(competitions: List<Competition>) {
        stored = competitions
    }

    override fun persistBannerImage(sourceUri: String, competitionId: String): Result<String> {
        if (sourceUri.isBlank()) {
            return Result.failure(IllegalArgumentException("Banner image URI is empty."))
        }
        return Result.success(sourceUri)
    }

    override fun clear() {
        stored = null
    }
}

class SharedPreferencesCompetitionStore(
    context: Context
) : CompetitionLocalStore {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences = appContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )
    private val bannerDir: File = File(appContext.filesDir, BANNERS_DIR_NAME)

    override fun loadCompetitions(): List<Competition>? {
        val raw = prefs.getString(KEY_COMPETITIONS_JSON, null) ?: return null
        return runCatching {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    add(parseCompetition(array.getJSONObject(i)))
                }
            }
        }.getOrNull()
    }

    override fun saveCompetitions(competitions: List<Competition>) {
        val array = JSONArray()
        competitions.forEach { comp ->
            array.put(serializeCompetition(comp))
        }
        prefs.edit().putString(KEY_COMPETITIONS_JSON, array.toString()).apply()
    }

    override fun persistBannerImage(sourceUri: String, competitionId: String): Result<String> = runCatching {
        if (!bannerDir.exists()) {
            bannerDir.mkdirs()
        }
        val safeId = competitionId.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val destFile = File(bannerDir, "banner_${safeId}_${System.currentTimeMillis()}.jpg")
        val parsedUri = Uri.parse(sourceUri)
        val inputStream: InputStream = when (parsedUri.scheme?.lowercase(Locale.US)) {
            "file" -> FileInputStream(File(parsedUri.path ?: error("Invalid banner file path")))
            null, "" -> FileInputStream(File(sourceUri))
            else -> appContext.contentResolver.openInputStream(parsedUri)
                ?: error("Unable to read selected banner image.")
        }
        val copied = inputStream.use { input ->
            destFile.outputStream().use { output -> input.copyTo(output) }
        }
        if (copied <= 0L) {
            destFile.delete()
            error("Selected banner image was empty.")
        }
        Uri.fromFile(destFile).toString()
    }

    override fun clear() {
        prefs.edit().remove(KEY_COMPETITIONS_JSON).apply()
        if (bannerDir.exists()) {
            bannerDir.listFiles()?.forEach { it.delete() }
        }
    }

    private fun serializeCompetition(comp: Competition): JSONObject = JSONObject().apply {
        put("id", comp.id)
        put("title", comp.title)
        put("subtitle", comp.subtitle)
        put("category", comp.category.name)
        put("description", comp.description)
        put("topic", comp.topic)
        put("totalSlots", comp.totalSlots)
        put("availableSlots", comp.availableSlots)
        put("registrationDeadline", comp.registrationDeadline)
        put("submissionDeadline", comp.submissionDeadline)
        put("registrationDeadlineEpochMillis", comp.registrationDeadlineEpochMillis ?: -1L)
        put("submissionDeadlineEpochMillis", comp.submissionDeadlineEpochMillis ?: -1L)
        put("rules", JSONArray(comp.rules))
        put("eligibility", JSONArray(comp.eligibility))
        put("recognitionHighlight", comp.recognitionHighlight)
        put("recognitionHighlights", JSONArray(comp.recognitionHighlights))
        put("status", comp.status.name)
        val bannerPresetName = CompetitionCategory.entries
            .firstOrNull { it.defaultBannerRes == comp.bannerImage }
            ?.name
            ?: comp.category.name
        put("bannerPreset", bannerPresetName)
        put("bannerImageUrl", comp.bannerImageUrl.orEmpty())
        put("isFeatured", comp.isFeatured)
        put("isPublished", comp.isPublished)
        put("createdAtEpochMillis", comp.createdAtEpochMillis)
        put("hostName", comp.hostName)
        put("deadlineLabel", comp.deadlineLabel)
        put("scheduleDateLabel", comp.scheduleDateLabel)
        put(
            "specs",
            JSONArray().apply {
                comp.specs.forEach { spec ->
                    put(
                        JSONObject().apply {
                            put("label", spec.label)
                            put("value", spec.value)
                        }
                    )
                }
            }
        )
        put(
            "judgingCriteria",
            JSONArray().apply {
                comp.judgingCriteria.forEach { crit ->
                    put(
                        JSONObject().apply {
                            put("title", crit.title)
                            put("weightPercent", crit.weightPercent)
                            put("detail", crit.detail)
                        }
                    )
                }
            }
        )
        put("tags", JSONArray(comp.tags))
        put("creativePrompt", comp.creativePrompt.orEmpty())
        put("sampleScript", comp.sampleScript.orEmpty())
        put("mediumOptions", JSONArray(comp.mediumOptions))
        put("vocalKeyOrGenre", comp.vocalKeyOrGenre.orEmpty())
    }

    private fun parseCompetition(obj: JSONObject): Competition {
        val category = CompetitionCategory.entries.firstOrNull {
            it.name == obj.optString("category")
        } ?: CompetitionCategory.DRAWING
        val status = CompetitionStatus.entries.firstOrNull {
            it.name == obj.optString("status")
        } ?: CompetitionStatus.REGISTRATION_OPEN
        val specsArray = obj.optJSONArray("specs")
        val specs = buildList {
            if (specsArray != null) {
                for (i in 0 until specsArray.length()) {
                    val sObj = specsArray.getJSONObject(i)
                    add(CompetitionSpec(sObj.optString("label"), sObj.optString("value")))
                }
            }
        }
        val criteriaArray = obj.optJSONArray("judgingCriteria")
        val criteria = buildList {
            if (criteriaArray != null) {
                for (i in 0 until criteriaArray.length()) {
                    val cObj = criteriaArray.getJSONObject(i)
                    add(
                        JudgingCriterion(
                            title = cObj.optString("title"),
                            weightPercent = cObj.optInt("weightPercent", 25),
                            detail = cObj.optString("detail")
                        )
                    )
                }
            }
        }
        val regEpoch = obj.optLong("registrationDeadlineEpochMillis", -1L).takeIf { it > 0L }
        val subEpoch = obj.optLong("submissionDeadlineEpochMillis", -1L).takeIf { it > 0L }

        val parsedRecognitionList = obj.optStringList("recognitionHighlights").ifEmpty {
            listOf(
                "Verified Digital Achievement Certificate for top creators & finalists",
                "Permanent feature in the TalentVerse Winners Gallery",
                "Community spotlight badge on your Creator Profile"
            )
        }
        val recognitionHighlight = obj.optString("recognitionHighlight")
            .takeIf { it.isNotBlank() }
            ?: "Official Digital Certificate & Winners Gallery Spotlight"

        return Competition(
            id = obj.getString("id"),
            title = obj.getString("title"),
            subtitle = obj.optString("subtitle", ""),
            category = category,
            description = obj.optString("description", ""),
            topic = obj.optString("topic", ""),
            totalSlots = obj.optInt("totalSlots", 100),
            availableSlots = obj.optInt("availableSlots", 100),
            registrationDeadline = obj.optString("registrationDeadline", ""),
            submissionDeadline = obj.optString("submissionDeadline", ""),
            registrationDeadlineEpochMillis = regEpoch,
            submissionDeadlineEpochMillis = subEpoch,
            rules = obj.optStringList("rules"),
            eligibility = obj.optStringList("eligibility"),
            recognitionHighlight = recognitionHighlight,
            recognitionHighlights = parsedRecognitionList,
            status = status,
            bannerImage = resolveSafeBannerDrawable(obj, category),
            bannerImageUrl = obj.optString("bannerImageUrl").ifBlank { null },
            isFeatured = obj.optBoolean("isFeatured", false),
            isPublished = obj.optBoolean("isPublished", true),
            createdAtEpochMillis = obj.optLong("createdAtEpochMillis", 0L),
            hostName = obj.optString("hostName", "TalentVerse Curatorial Board"),
            deadlineLabel = obj.optString("deadlineLabel", ""),
            scheduleDateLabel = obj.optString("scheduleDateLabel", ""),
            specs = specs,
            judgingCriteria = criteria,
            tags = obj.optStringList("tags"),
            creativePrompt = obj.optString("creativePrompt").ifBlank { null },
            sampleScript = obj.optString("sampleScript").ifBlank { null },
            mediumOptions = obj.optStringList("mediumOptions"),
            vocalKeyOrGenre = obj.optString("vocalKeyOrGenre").ifBlank { null }
        )
    }

    private fun resolveSafeBannerDrawable(
        obj: JSONObject,
        fallbackCategory: CompetitionCategory
    ): Int {
        val presetName = obj.optString("bannerPreset")
        if (presetName.isNotBlank()) {
            val matched = CompetitionCategory.entries.firstOrNull { it.name == presetName }
            if (matched != null) return matched.defaultBannerRes
        }
        val legacyResId = obj.optInt("bannerImage", 0)
        val validBannerIds = CompetitionCategory.entries.map { it.defaultBannerRes }.toSet()
        return if (legacyResId in validBannerIds) {
            legacyResId
        } else {
            fallbackCategory.defaultBannerRes
        }
    }

    private fun JSONObject.optStringList(key: String): List<String> {
        val arr = optJSONArray(key) ?: return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val item = arr.optString(i)
                if (item.isNotBlank()) add(item)
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "talentverse_local_store"
        private const val KEY_COMPETITIONS_JSON = "competitions_json_v2_free"
        private const val BANNERS_DIR_NAME = "talentverse_banners"
    }
}
