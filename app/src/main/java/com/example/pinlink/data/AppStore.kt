package com.example.pinlink.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class AppStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadCustomDevices(): List<DeviceDef> {
        val raw = prefs.getString(KEY_CUSTOM_DEVICES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                array.optJSONObject(index)?.let(::parseDevice)
            }
        }.getOrDefault(emptyList())
    }

    fun saveCustomDevices(devices: List<DeviceDef>) {
        val array = JSONArray()
        devices.forEach { array.put(deviceToJson(it)) }
        prefs.edit().putString(KEY_CUSTOM_DEVICES, array.toString()).apply()
    }

    fun loadProject(): ProjectState {
        val raw = prefs.getString(KEY_PROJECT, null) ?: return ProjectState()
        return runCatching { parseProject(JSONObject(raw)) }.getOrDefault(ProjectState())
    }

    fun saveProject(project: ProjectState) {
        val connections = JSONArray()
        project.connections.forEach { connection ->
            connections.put(
                JSONObject()
                    .put("corePinId", connection.corePinId)
                    .put("moduleInstanceId", connection.moduleInstanceId)
                    .put("modulePinId", connection.modulePinId)
                    .put("colorIndex", connection.colorIndex),
            )
        }
        val counts = JSONObject()
        project.moduleCounts.forEach { (id, count) -> counts.put(id, count) }
        val json = JSONObject()
            .put("coreId", project.coreId ?: JSONObject.NULL)
            .put("moduleCounts", counts)
            .put("connections", connections)
        prefs.edit().putString(KEY_PROJECT, json.toString()).apply()
    }

    private fun deviceToJson(device: DeviceDef): JSONObject {
        val pins = JSONArray()
        device.pins.forEach { pin ->
            pins.put(
                JSONObject()
                    .put("id", pin.id)
                    .put("name", pin.name)
                    .put("type", pin.type.name)
                    .put("group", pin.group)
                    .put("note", pin.note),
            )
        }
        return JSONObject()
            .put("id", device.id)
            .put("kind", device.kind.name)
            .put("name", device.name)
            .put("subtitle", device.subtitle)
            .put("badge", device.badge)
            .put("category", device.category?.name ?: JSONObject.NULL)
            .put("pins", pins)
    }

    private fun parseDevice(json: JSONObject?): DeviceDef? {
        if (json == null) return null
        val id = json.optString("id").trim()
        val name = json.optString("name").trim()
        if (id.isBlank() || name.isBlank()) return null
        val kind = runCatching { DeviceKind.valueOf(json.optString("kind")) }.getOrNull() ?: return null
        val category = if (json.isNull("category")) {
            null
        } else {
            runCatching { ModuleCategory.valueOf(json.optString("category")) }.getOrNull()
        }
        val pinsArray = json.optJSONArray("pins") ?: return null
        val pins = (0 until pinsArray.length()).mapNotNull { index ->
            val pinJson = pinsArray.optJSONObject(index) ?: return@mapNotNull null
            val pinId = pinJson.optString("id").trim()
            val pinName = pinJson.optString("name").trim()
            val type = runCatching { PinType.valueOf(pinJson.optString("type")) }.getOrNull()
            if (pinId.isBlank() || pinName.isBlank() || type == null) return@mapNotNull null
            PinDef(
                id = pinId,
                name = pinName,
                type = type,
                group = pinJson.optString("group"),
                note = pinJson.optString("note"),
            )
        }
        if (pins.isEmpty()) return null
        return DeviceDef(
            id = id,
            kind = kind,
            name = name,
            subtitle = json.optString("subtitle"),
            badge = json.optString("badge").ifBlank { name.take(4) },
            pins = pins,
            category = if (kind == DeviceKind.MODULE) category ?: ModuleCategory.OTHER else null,
            builtIn = false,
        )
    }

    private fun parseProject(json: JSONObject): ProjectState {
        val coreId = if (json.isNull("coreId")) null else json.optString("coreId").takeIf { it.isNotBlank() }
        val counts = mutableMapOf<String, Int>()
        json.optJSONObject("moduleCounts")?.let { countsJson ->
            val keys = countsJson.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val count = countsJson.optInt(key, 0)
                if (count > 0) counts[key] = count
            }
        }
        val connections = mutableListOf<Connection>()
        json.optJSONArray("connections")?.let { array ->
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val corePinId = item.optString("corePinId")
                val instanceId = item.optString("moduleInstanceId")
                val modulePinId = item.optString("modulePinId")
                if (corePinId.isBlank() || instanceId.isBlank() || modulePinId.isBlank()) continue
                connections += Connection(
                    corePinId = corePinId,
                    moduleInstanceId = instanceId,
                    modulePinId = modulePinId,
                    colorIndex = item.optInt("colorIndex", 0).coerceAtLeast(0),
                )
            }
        }
        return ProjectState(coreId = coreId, moduleCounts = counts, connections = connections)
    }

    private companion object {
        const val PREFS_NAME = "pinlink_store"
        const val KEY_CUSTOM_DEVICES = "custom_devices_v1"
        const val KEY_PROJECT = "project_v1"
    }
}
