package com.ehan.phoneguardian.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persists the action history as a JSON array in SharedPreferences.
 *
 * Entries are stored newest-first so the log screen can render them directly.
 * The history is capped to avoid unbounded growth.
 */
class ActionLogRepository(context: Context) {
    private val preferences = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun load(): List<ActionEntry> = parse(preferences.getString(KEY_ENTRIES, null))

    @Synchronized
    fun append(entry: ActionEntry): List<ActionEntry> {
        val updated = (listOf(entry) + load()).take(MAX_ENTRIES)
        save(updated)
        return updated
    }

    @Synchronized
    fun markReverted(entryId: String): List<ActionEntry> {
        val updated = load().map { entry ->
            if (entry.id == entryId) entry.copy(reverted = true) else entry
        }
        save(updated)
        return updated
    }

    @Synchronized
    fun markRevertedForPackages(packageNames: Set<String>): List<ActionEntry> {
        val updated = load().map { entry ->
            if (entry.type == ActionType.DISABLE &&
                entry.packageName in packageNames &&
                !entry.reverted
            ) {
                entry.copy(reverted = true)
            } else {
                entry
            }
        }
        save(updated)
        return updated
    }

    @Synchronized
    fun clear(): List<ActionEntry> {
        preferences.edit().remove(KEY_ENTRIES).apply()
        return emptyList()
    }

    private fun save(entries: List<ActionEntry>) {
        preferences.edit().putString(KEY_ENTRIES, toJson(entries)).apply()
    }

    private fun toJson(entries: List<ActionEntry>): String {
        val array = JSONArray()
        for (entry in entries) {
            array.put(
                JSONObject().apply {
                    put("id", entry.id)
                    put("timestamp", entry.timestamp)
                    put("type", entry.type.name)
                    put("packageName", entry.packageName)
                    put("label", entry.label)
                    put("success", entry.success)
                    put("output", entry.output)
                    put("reverted", entry.reverted)
                },
            )
        }
        return array.toString()
    }

    private fun parse(raw: String?): List<ActionEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val json = array.optJSONObject(index) ?: continue
                    val type = runCatching {
                        ActionType.valueOf(json.optString("type"))
                    }.getOrDefault(ActionType.FORCE_STOP)
                    add(
                        ActionEntry(
                            id = json.optString("id"),
                            timestamp = json.optLong("timestamp"),
                            type = type,
                            packageName = json.optString("packageName"),
                            label = json.optString("label"),
                            success = json.optBoolean("success"),
                            output = json.optString("output"),
                            reverted = json.optBoolean("reverted"),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private companion object {
        const val PREFERENCES_NAME = "guardian_action_log"
        const val KEY_ENTRIES = "entries"
        const val MAX_ENTRIES = 300
    }
}
