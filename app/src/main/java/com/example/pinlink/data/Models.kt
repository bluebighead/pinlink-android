package com.example.pinlink.data

const val MAX_MODULE_COUNT = 4
const val CORE_OWNER_ID = "@core"

enum class DeviceKind(val label: String) {
    CORE("核心板"),
    MODULE("模块"),
}

enum class PinType(val label: String) {
    POWER("电源"),
    GROUND("地线"),
    SIGNAL("信号"),
}

enum class ModuleCategory(val label: String) {
    SENSOR("传感器"),
    DISPLAY("显示"),
    ACTUATOR("执行器"),
    COMMUNICATION("通信"),
    OTHER("其他"),
}

data class PinDef(
    val id: String,
    val name: String,
    val type: PinType,
    val group: String = "",
    val note: String = "",
)

data class DeviceDef(
    val id: String,
    val kind: DeviceKind,
    val name: String,
    val subtitle: String,
    val badge: String,
    val pins: List<PinDef>,
    val category: ModuleCategory? = null,
    val builtIn: Boolean = false,
)

data class Connection(
    val corePinId: String,
    val moduleInstanceId: String,
    val modulePinId: String,
    val colorIndex: Int,
) {
    val key: String get() = "$corePinId|$moduleInstanceId|$modulePinId"

    fun coreRef(): PinRef = PinRef(CORE_OWNER_ID, corePinId)

    fun moduleRef(): PinRef = PinRef(moduleInstanceId, modulePinId)
}

data class ProjectState(
    val coreId: String? = null,
    val moduleCounts: Map<String, Int> = emptyMap(),
    val connections: List<Connection> = emptyList(),
)

data class PinRef(
    val ownerId: String,
    val pinId: String,
) {
    val isCore: Boolean get() = ownerId == CORE_OWNER_ID
}

data class ModuleInstance(
    val instanceId: String,
    val def: DeviceDef,
    val index: Int,
    val total: Int,
) {
    val shortName: String
        get() = if (total > 1) "${def.name} #${index + 1}" else def.name

    val exportToken: String
        get() = def.name.replace(" ", "") + if (total > 1) "#${index + 1}" else ""
}

fun moduleInstanceId(defId: String, index: Int): String = "$defId#$index"
