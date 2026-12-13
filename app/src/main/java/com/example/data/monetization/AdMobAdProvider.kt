package com.example.data.monetization

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.AdNetworkConfig
import com.example.data.model.AdPlacementConfig
import com.example.data.model.AdPlacementId
import com.example.data.model.MembershipTier
import org.json.JSONArray
import org.json.JSONObject

/**
 * Abstraction layer for future Google AdMob SDK integration (`com.google.android.gms:play-services-ads`).
 * Manages Banner and Native ad placement configuration without serving fake ads or fake revenue.
 */
interface AdConfigStore {
    fun loadConfig(): AdNetworkConfig?
    fun saveConfig(config: AdNetworkConfig)
}

class InMemoryAdConfigStore(
    private var config: AdNetworkConfig? = null
) : AdConfigStore {
    override fun loadConfig(): AdNetworkConfig? = config
    override fun saveConfig(config: AdNetworkConfig) {
        this.config = config
    }
}

class SharedPreferencesAdConfigStore(context: Context) : AdConfigStore {
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    override fun loadConfig(): AdNetworkConfig? {
        val raw = prefs.getString(KEY_AD_CONFIG_JSON, null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            val placementsArr = obj.optJSONArray("placements")
            val defaultsById = AdNetworkConfig.defaultPlacements().associateBy { it.placementId }
            val parsedMap = mutableMapOf<AdPlacementId, AdPlacementConfig>()
            if (placementsArr != null) {
                for (i in 0 until placementsArr.length()) {
                    val item = placementsArr.getJSONObject(i)
                    val id = AdPlacementId.entries.firstOrNull {
                        it.name == item.optString("placementId")
                    } ?: continue
                    val fallback = defaultsById[id] ?: continue
                    parsedMap[id] = AdPlacementConfig(
                        placementId = id,
                        enabled = item.optBoolean("enabled", fallback.enabled),
                        showToFreeUsers = item.optBoolean("showToFreeUsers", true),
                        showToPremiumUsers = item.optBoolean("showToPremiumUsers", true),
                        adMobUnitIdPlaceholder = item.optString("adMobUnitIdPlaceholder", fallback.adMobUnitIdPlaceholder)
                    )
                }
            }
            val orderedPlacements = AdPlacementId.entries.map { id ->
                parsedMap[id] ?: defaultsById.getValue(id)
            }
            AdNetworkConfig(
                adsGloballyEnabled = obj.optBoolean("adsGloballyEnabled", true),
                adMobAppIdPlaceholder = obj.optString(
                    "adMobAppIdPlaceholder",
                    "ca-app-pub-XXXXXXXXXXXXXXXX~YYYYYYYYYY"
                ),
                sdkConnected = false,
                placements = orderedPlacements
            )
        }.getOrNull()
    }

    override fun saveConfig(config: AdNetworkConfig) {
        val obj = JSONObject().apply {
            put("adsGloballyEnabled", config.adsGloballyEnabled)
            put("adMobAppIdPlaceholder", config.adMobAppIdPlaceholder)
            put(
                "placements",
                JSONArray().apply {
                    config.placements.forEach { placement ->
                        put(
                            JSONObject().apply {
                                put("placementId", placement.placementId.name)
                                put("enabled", placement.enabled)
                                put("showToFreeUsers", placement.showToFreeUsers)
                                put("showToPremiumUsers", placement.showToPremiumUsers)
                                put("adMobUnitIdPlaceholder", placement.adMobUnitIdPlaceholder)
                            }
                        )
                    }
                }
            )
        }
        prefs.edit().putString(KEY_AD_CONFIG_JSON, obj.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "talentverse_local_store"
        private const val KEY_AD_CONFIG_JSON = "admob_config_json_v1"
    }
}

interface AdMobAdController {
    val isSdkConnected: Boolean
    fun shouldRenderSlot(
        config: AdNetworkConfig,
        placementId: AdPlacementId,
        membershipTier: MembershipTier
    ): Boolean
}

class AdMobReadyController : AdMobAdController {
    override val isSdkConnected: Boolean = false

    override fun shouldRenderSlot(
        config: AdNetworkConfig,
        placementId: AdPlacementId,
        membershipTier: MembershipTier
    ): Boolean = config.isPlacementActive(placementId, membershipTier)
}
