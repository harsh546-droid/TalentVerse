package com.example.data.feed

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local persistence state for Activity Feed interactions and Admin spotlight curation:
 * - likedArtworkIds: prevents the same user from liking an artwork more than once.
 * - featuredArtistIds / featuredArtworkIds: persists admin featured artist & artwork toggles.
 */
data class ActivityFeedPersistedState(
    val likedArtworkIds: Set<String> = emptySet(),
    val featuredArtistIds: Set<String>? = null,
    val featuredArtworkIds: Set<String>? = null
)

interface ActivityFeedLocalStore {
    fun loadState(): ActivityFeedPersistedState
    fun saveState(state: ActivityFeedPersistedState)
}

class InMemoryActivityFeedStore(
    initialState: ActivityFeedPersistedState = ActivityFeedPersistedState()
) : ActivityFeedLocalStore {
    private var state: ActivityFeedPersistedState = initialState

    override fun loadState(): ActivityFeedPersistedState = state

    override fun saveState(state: ActivityFeedPersistedState) {
        this.state = state
    }
}

class SharedPreferencesActivityFeedStore(
    context: Context,
    userId: String? = null
) : ActivityFeedLocalStore {

    private val safeUid = userId?.replace(Regex("[^A-Za-z0-9_-]"), "_")?.takeIf { it.isNotBlank() }
    private val prefs = context.applicationContext.getSharedPreferences(
        if (safeUid != null) "${PREFS_NAME}_$safeUid" else PREFS_NAME,
        Context.MODE_PRIVATE
    )

    override fun loadState(): ActivityFeedPersistedState {
        val raw = prefs.getString(KEY_STATE, null) ?: return ActivityFeedPersistedState()
        return runCatching {
            val obj = JSONObject(raw)
            ActivityFeedPersistedState(
                likedArtworkIds = obj.optJSONArray("likedArtworkIds").toStringSet() ?: emptySet(),
                featuredArtistIds = if (obj.has("featuredArtistIds") && !obj.isNull("featuredArtistIds")) {
                    obj.optJSONArray("featuredArtistIds").toStringSet()
                } else {
                    null
                },
                featuredArtworkIds = if (obj.has("featuredArtworkIds") && !obj.isNull("featuredArtworkIds")) {
                    obj.optJSONArray("featuredArtworkIds").toStringSet()
                } else {
                    null
                }
            )
        }.getOrDefault(ActivityFeedPersistedState())
    }

    override fun saveState(state: ActivityFeedPersistedState) {
        val obj = JSONObject().apply {
            put("likedArtworkIds", JSONArray(state.likedArtworkIds.toList()))
            if (state.featuredArtistIds != null) {
                put("featuredArtistIds", JSONArray(state.featuredArtistIds.toList()))
            }
            if (state.featuredArtworkIds != null) {
                put("featuredArtworkIds", JSONArray(state.featuredArtworkIds.toList()))
            }
        }
        prefs.edit().putString(KEY_STATE, obj.toString()).apply()
    }

    private fun JSONArray?.toStringSet(): Set<String>? {
        if (this == null) return null
        return buildSet {
            for (i in 0 until length()) {
                add(getString(i))
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "talentverse_activity_feed_store"
        private const val KEY_STATE = "activity_feed_state_json_v1"
    }
}
