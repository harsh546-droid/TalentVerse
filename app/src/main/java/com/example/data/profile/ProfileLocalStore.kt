package com.example.data.profile

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import com.example.data.model.AchievementCertificate
import com.example.data.model.CompetitionCategory
import com.example.data.model.CreatorProfile
import com.example.data.model.MembershipTier
import com.example.data.model.ProfileThemePreset
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.util.Locale

/**
 * Local storage abstraction for user Creator Profiles, including avatar image copying
 * to app-private storage, username, bio, creative interests, and certificates.
 * Structured for future Firebase Firestore (`users/{uid}`) & Storage sync.
 */
interface ProfileLocalStore {
    fun loadProfile(): CreatorProfile?
    fun saveProfile(profile: CreatorProfile)
    fun persistAvatarImage(sourceUri: String): Result<String>
}

class InMemoryProfileStore(
    private var stored: CreatorProfile? = null
) : ProfileLocalStore {
    override fun loadProfile(): CreatorProfile? = stored
    override fun saveProfile(profile: CreatorProfile) {
        stored = profile
    }

    override fun persistAvatarImage(sourceUri: String): Result<String> {
        if (sourceUri.isBlank()) return Result.failure(IllegalArgumentException("Avatar URI is empty."))
        return Result.success(sourceUri)
    }
}

class SharedPreferencesProfileStore(
    context: Context,
    userId: String? = null
) : ProfileLocalStore {
    private val appContext = context.applicationContext
    private val safeUid = userId?.replace(Regex("[^A-Za-z0-9_-]"), "_")?.takeIf { it.isNotBlank() }
    private val prefs: SharedPreferences = appContext.getSharedPreferences(
        if (safeUid != null) "${PREFS_NAME}_$safeUid" else PREFS_NAME,
        Context.MODE_PRIVATE
    )
    private val avatarDir = File(
        appContext.filesDir,
        if (safeUid != null) "${AVATAR_DIR_NAME}_$safeUid" else AVATAR_DIR_NAME
    )

    override fun loadProfile(): CreatorProfile? {
        val raw = prefs.getString(KEY_PROFILE_JSON, null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            val discipline = CompetitionCategory.entries.firstOrNull {
                it.name == obj.optString("primaryDiscipline")
            } ?: CompetitionCategory.DRAWING
            val interestsArr = obj.optJSONArray("creativeInterests")
            val interests = buildList {
                if (interestsArr != null) {
                    for (i in 0 until interestsArr.length()) {
                        val item = interestsArr.optString(i)
                        if (item.isNotBlank()) add(item)
                    }
                }
            }
            val certsArr = obj.optJSONArray("certificates")
            val certs = buildList {
                if (certsArr != null) {
                    for (i in 0 until certsArr.length()) {
                        val c = certsArr.getJSONObject(i)
                        val cat = CompetitionCategory.entries.firstOrNull {
                            it.name == c.optString("category")
                        } ?: CompetitionCategory.DRAWING
                        add(
                            AchievementCertificate(
                                id = c.getString("id"),
                                title = c.getString("title"),
                                competitionTitle = c.getString("competitionTitle"),
                                category = cat,
                                issuedDateLabel = c.optString("issuedDateLabel", ""),
                                badgeLabel = c.optString("badgeLabel", "Honoree"),
                                verificationCode = c.optString("verificationCode", "")
                            )
                        )
                    }
                }
            }
            // Membership tier is always verified by billing provider (never blindly trusted from local prefs)
            CreatorProfile(
                displayName = obj.optString("displayName", "Aarav Sen"),
                handle = obj.optString("handle", "@aarav.creates"),
                bio = obj.optString("bio", ""),
                primaryDiscipline = discipline,
                city = obj.optString("city", "Bengaluru, IN"),
                joinedLabel = obj.optString("joinedLabel", "Member since Season 4"),
                avatarUri = obj.optString("avatarUri").ifBlank { null },
                creativeInterests = interests.ifEmpty {
                    listOf("Digital Illustration", "Acoustic Vocals", "Spoken Stories")
                },
                profileBannerTagline = obj.optString("profileBannerTagline", "Creating across canvas and sound"),
                membershipTier = MembershipTier.FREE,
                selectedProfileTheme = ProfileThemePreset.CLASSIC_STUDIO,
                certificates = certs
            )
        }.getOrNull()
    }

    override fun saveProfile(profile: CreatorProfile) {
        val obj = JSONObject().apply {
            put("displayName", profile.displayName)
            put("handle", profile.handle)
            put("bio", profile.bio)
            put("primaryDiscipline", profile.primaryDiscipline.name)
            put("city", profile.city)
            put("joinedLabel", profile.joinedLabel)
            put("avatarUri", profile.avatarUri.orEmpty())
            put("creativeInterests", JSONArray(profile.creativeInterests))
            put("profileBannerTagline", profile.profileBannerTagline)
            put(
                "certificates",
                JSONArray().apply {
                    profile.certificates.forEach { cert ->
                        put(
                            JSONObject().apply {
                                put("id", cert.id)
                                put("title", cert.title)
                                put("competitionTitle", cert.competitionTitle)
                                put("category", cert.category.name)
                                put("issuedDateLabel", cert.issuedDateLabel)
                                put("badgeLabel", cert.badgeLabel)
                                put("verificationCode", cert.verificationCode)
                            }
                        )
                    }
                }
            )
        }
        prefs.edit().putString(KEY_PROFILE_JSON, obj.toString()).apply()
    }

    override fun persistAvatarImage(sourceUri: String): Result<String> = runCatching {
        if (!avatarDir.exists()) avatarDir.mkdirs()
        val destFile = File(avatarDir, "avatar_${System.currentTimeMillis()}.jpg")
        val parsed = Uri.parse(sourceUri)
        val stream: InputStream = when (parsed.scheme?.lowercase(Locale.US)) {
            "file" -> FileInputStream(File(parsed.path ?: error("Invalid avatar path")))
            null, "" -> FileInputStream(File(sourceUri))
            else -> appContext.contentResolver.openInputStream(parsed)
                ?: error("Unable to read selected profile picture.")
        }
        val bytes = stream.use { input ->
            destFile.outputStream().use { out -> input.copyTo(out) }
        }
        if (bytes <= 0L) {
            destFile.delete()
            error("Selected profile picture was empty.")
        }
        Uri.fromFile(destFile).toString()
    }

    companion object {
        private const val PREFS_NAME = "talentverse_local_store"
        private const val KEY_PROFILE_JSON = "creator_profile_json_v1"
        private const val AVATAR_DIR_NAME = "talentverse_avatars"
    }
}
