package com.example.pinlink.data

object WiringRules {
    fun validate(corePin: PinDef, modulePin: PinDef): String? {
        val coreIsGround = corePin.type == PinType.GROUND
        val moduleIsGround = modulePin.type == PinType.GROUND
        if (coreIsGround && !moduleIsGround) {
            return "GND 只能连接到模块的 GND 引脚"
        }
        if (!coreIsGround && moduleIsGround) {
            return if (corePin.type == PinType.POWER) {
                "${corePin.name} 是电源引脚，不能连接到 GND"
            } else {
                "${corePin.name} 是信号引脚，不能连接到 GND"
            }
        }
        return when {
            corePin.type == PinType.POWER && modulePin.type == PinType.SIGNAL ->
                "${corePin.name} 是电源引脚，只能连接模块的电源引脚（VCC）"
            corePin.type == PinType.SIGNAL && modulePin.type == PinType.POWER ->
                "${corePin.name} 是信号引脚，不能连接模块的电源引脚（VCC）"
            else -> null
        }
    }
}

fun buildModuleInstances(project: ProjectState, moduleDefs: List<DeviceDef>): List<ModuleInstance> {
    val result = mutableListOf<ModuleInstance>()
    for (def in moduleDefs) {
        if (def.kind != DeviceKind.MODULE) continue
        val total = (project.moduleCounts[def.id] ?: 0).coerceIn(0, MAX_MODULE_COUNT)
        for (index in 0 until total) {
            result += ModuleInstance(
                instanceId = moduleInstanceId(def.id, index),
                def = def,
                index = index,
                total = total,
            )
        }
    }
    return result
}

fun sanitizeProject(project: ProjectState, allDefs: List<DeviceDef>): ProjectState {
    val core = allDefs.firstOrNull { it.id == project.coreId && it.kind == DeviceKind.CORE }
    val moduleIds = allDefs.filter { it.kind == DeviceKind.MODULE }.map { it.id }.toSet()
    val counts = project.moduleCounts
        .filter { (id, count) -> id in moduleIds && count > 0 }
        .mapValues { (_, count) -> count.coerceAtMost(MAX_MODULE_COUNT) }
    if (core == null) {
        return ProjectState(coreId = null, moduleCounts = counts, connections = emptyList())
    }

    val instances = buildModuleInstances(ProjectState(coreId = core.id, moduleCounts = counts), allDefs)
    val instanceById = instances.associateBy { it.instanceId }
    val corePins = core.pins.associateBy { it.id }

    val usedCorePins = mutableSetOf<String>()
    val usedModulePins = mutableSetOf<String>()
    val validConnections = project.connections.filter { connection ->
        val corePin = corePins[connection.corePinId] ?: return@filter false
        val instance = instanceById[connection.moduleInstanceId] ?: return@filter false
        val modulePin = instance.def.pins.firstOrNull { it.id == connection.modulePinId }
            ?: return@filter false
        WiringRules.validate(corePin, modulePin) == null &&
            usedCorePins.add(connection.corePinId) &&
            usedModulePins.add("${connection.moduleInstanceId}|${connection.modulePinId}")
    }

    return ProjectState(coreId = core.id, moduleCounts = counts, connections = validConnections)
}

fun addConnection(
    connections: List<Connection>,
    corePinId: String,
    moduleInstanceId: String,
    modulePinId: String,
    colorCount: Int,
): List<Connection> {
    val newRefModule = PinRef(moduleInstanceId, modulePinId)
    val newRefCore = PinRef(CORE_OWNER_ID, corePinId)
    val remaining = connections.filterNot {
        it.coreRef() == newRefCore || it.moduleRef() == newRefModule
    }
    val usedColors = remaining.map { it.colorIndex }.toSet()
    val colorIndex = (0 until colorCount).firstOrNull { it !in usedColors }
        ?: (0 until colorCount).minByOrNull { color -> remaining.count { it.colorIndex == color } }
        ?: 0
    return remaining + Connection(
        corePinId = corePinId,
        moduleInstanceId = moduleInstanceId,
        modulePinId = modulePinId,
        colorIndex = colorIndex,
    )
}

fun defaultLabeled(instances: List<ModuleInstance>): Boolean = instances.size > 1

data class ResolvedConnection(
    val connection: Connection,
    val corePin: PinDef,
    val instance: ModuleInstance,
    val modulePin: PinDef,
)

fun resolveConnections(
    connections: List<Connection>,
    coreDef: DeviceDef,
    instances: List<ModuleInstance>,
): List<ResolvedConnection> {
    val corePins = coreDef.pins.associateBy { it.id }
    val instanceById = instances.associateBy { it.instanceId }
    return connections.mapNotNull { connection ->
        val corePin = corePins[connection.corePinId] ?: return@mapNotNull null
        val instance = instanceById[connection.moduleInstanceId] ?: return@mapNotNull null
        val modulePin = instance.def.pins.firstOrNull { it.id == connection.modulePinId }
            ?: return@mapNotNull null
        ResolvedConnection(connection, corePin, instance, modulePin)
    }
}

fun buildExportContent(
    connections: List<Connection>,
    coreDef: DeviceDef,
    instances: List<ModuleInstance>,
    labeled: Boolean,
): String {
    return resolveConnections(connections, coreDef, instances).joinToString("\n") { resolved ->
        if (labeled) {
            "${resolved.corePin.name}-${resolved.instance.exportToken}.${resolved.modulePin.name}"
        } else {
            "${resolved.corePin.name}-${resolved.modulePin.name}"
        }
    }
}
