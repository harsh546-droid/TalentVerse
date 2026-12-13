package com.example.data.registration

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.CompetitionCategory
import com.example.data.model.CompetitionRegistration
import com.example.data.model.RegistrationStatus
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local storage abstraction for user competition registrations so registrations
 * survive navigation, configuration changes, and app restarts.
 * Structured to pair cleanly with future Firebase Firestore synchronization.
 */
interface RegistrationLocalStore {
    /**
     * Returns null when storage has never been initialized (allowing initial sample seeding),
     * or the persisted list of registrations otherwise.
     */
    fun loadRegistrations(): List<CompetitionRegistration>?
    fun saveRegistrations(registrations: List<CompetitionRegistration>)
    fun clear()
}

class InMemoryRegistrationStore(
    private var stored: List<CompetitionRegistration>? = null
) : RegistrationLocalStore {
    override fun loadRegistrations(): List<CompetitionRegistration>? = stored

    override fun saveRegistrations(registrations: List<CompetitionRegistration>) {
        stored = registrations
    }

    override fun clear() {
        stored = null
    }
}

class SharedPreferencesRegistrationStore(
    context: Context,
    userId: String? = null
) : RegistrationLocalStore {

    private val safeUid = userId?.replace(Regex("[^A-Za-z0-9_-]"), "_")?.takeIf { it.isNotBlank() }
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        if (safeUid != null) "${PREFS_NAME}_$safeUid" else PREFS_NAME,
        Context.MODE_PRIVATE
    )

    override fun loadRegistrations(): List<CompetitionRegistration>? {
        val raw = prefs.getString(KEY_REGISTRATIONS_JSON, null) ?: return null
        return runCatching {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val category = CompetitionCategory.entries.firstOrNull {
                        it.name == obj.optString("competitionCategory")
                    } ?: CompetitionCategory.DRAWING
                    val status = RegistrationStatus.entries.firstOrNull {
                        it.name == obj.optString("status")
                    } ?: RegistrationStatus.CONFIRMED
                    add(
                        CompetitionRegistration(
                            registrationId = obj.getString("registrationId"),
                            competitionId = obj.getString("competitionId"),
                            competitionName = obj.getString("competitionName"),
                            competitionCategory = category,
                            competitionTopic = obj.getString("competitionTopic"),
                            participantName = obj.getString("participantName"),
                            emailAddress = obj.getString("emailAddress"),
                            phoneNumber = obj.getString("phoneNumber"),
                            registrationDateLabel = obj.getString("registrationDateLabel"),
                            registeredAtEpochMillis = obj.optLong("registeredAtEpochMillis", 0L),
                            submissionDeadline = obj.getString("submissionDeadline"),
                            status = status,
                            rulesAccepted = obj.optBoolean("rulesAccepted", true)
                        )
                    )
                }
            }
        }.getOrNull()
    }

    override fun saveRegistrations(registrations: List<CompetitionRegistration>) {
        val array = JSONArray()
        registrations.forEach { item ->
            val obj = JSONObject().apply {
                put("registrationId", item.registrationId)
                put("competitionId", item.competitionId)
                put("competitionName", item.competitionName)
                put("competitionCategory", item.competitionCategory.name)
                put("competitionTopic", item.competitionTopic)
                put("participantName", item.participantName)
                put("emailAddress", item.emailAddress)
                put("phoneNumber", item.phoneNumber)
                put("registrationDateLabel", item.registrationDateLabel)
                put("registeredAtEpochMillis", item.registeredAtEpochMillis)
                put("submissionDeadline", item.submissionDeadline)
                put("status", item.status.name)
                put("rulesAccepted", item.rulesAccepted)
            }
            array.put(obj)
        }
        prefs.edit().putString(KEY_REGISTRATIONS_JSON, array.toString()).apply()
    }

    override fun clear() {
        prefs.edit().remove(KEY_REGISTRATIONS_JSON).apply()
    }

    companion object {
        private const val PREFS_NAME = "talentverse_local_store"
        private const val KEY_REGISTRATIONS_JSON = "registrations_json_v1"
    }
}
