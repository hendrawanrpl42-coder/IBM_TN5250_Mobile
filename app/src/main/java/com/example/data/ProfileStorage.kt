package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class ProfileStorage(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadProfiles(): List<ConnectionProfile> {
        val raw = prefs.getString(KEY_PROFILES, null) ?: return defaultProfiles()
        return try {
            val array = JSONArray(raw)
            val result = mutableListOf<ConnectionProfile>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                result.add(
                    ConnectionProfile(
                        id = obj.getString("id"),
                        name = obj.getString("name"),
                        host = obj.getString("host"),
                        port = obj.optInt("port", 23),
                        user = obj.optString("user", ""),
                        deviceName = obj.optString("deviceName", ""),
                        ssl = obj.optBoolean("ssl", false),
                        trustAllCerts = obj.optBoolean("trustAllCerts", false),
                        terminalType = obj.optString("terminalType", "IBM-3179-2"),
                        codePage = obj.optString("codePage", "CP037"),
                        description = obj.optString("description", "")
                    )
                )
            }
            if (result.isEmpty()) defaultProfiles() else result
        } catch (_: Exception) {
            defaultProfiles()
        }
    }

    fun saveProfiles(profiles: List<ConnectionProfile>) {
        val array = JSONArray()
        profiles.forEach { p ->
            val obj = JSONObject()
            obj.put("id", p.id)
            obj.put("name", p.name)
            obj.put("host", p.host)
            obj.put("port", p.port)
            obj.put("user", p.user)
            obj.put("deviceName", p.deviceName)
            obj.put("ssl", p.ssl)
            obj.put("trustAllCerts", p.trustAllCerts)
            obj.put("terminalType", p.terminalType)
            obj.put("codePage", p.codePage)
            obj.put("description", p.description)
            array.put(obj)
        }
        prefs.edit().putString(KEY_PROFILES, array.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "acs_ibm_profiles"
        private const val KEY_PROFILES = "profiles_json"

        fun defaultProfiles(): List<ConnectionProfile> = listOf(
            ConnectionProfile(
                id = "pub400-tls",
                name = "PUB400.COM (TLS)",
                host = "pub400.com",
                port = 992,
                user = "",
                deviceName = "",
                ssl = true,
                trustAllCerts = false,
                terminalType = "IBM-3179-2",
                codePage = "CP037",
                description = "Real public IBM i server (TN5250 over TLS/SSL)"
            ),
            ConnectionProfile(
                id = "pub400-plain",
                name = "PUB400.COM (Plain)",
                host = "pub400.com",
                port = 23,
                user = "",
                deviceName = "",
                ssl = false,
                trustAllCerts = false,
                terminalType = "IBM-3179-2",
                codePage = "CP037",
                description = "Real public IBM i server (TN5250 TCP port 23)"
            )
        )
    }
}
