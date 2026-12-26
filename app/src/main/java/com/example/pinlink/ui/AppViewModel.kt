package com.example.pinlink.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.example.pinlink.data.AppStore
import com.example.pinlink.data.BuiltInLibrary
import com.example.pinlink.data.Connection
import com.example.pinlink.data.DeviceDef
import com.example.pinlink.data.DeviceKind
import com.example.pinlink.data.MAX_MODULE_COUNT
import com.example.pinlink.data.ModuleInstance
import com.example.pinlink.data.PinDef
import com.example.pinlink.data.PinRef
import com.example.pinlink.data.ProjectState
import com.example.pinlink.data.WiringRules
import com.example.pinlink.data.addConnection
import com.example.pinlink.data.buildModuleInstances
import com.example.pinlink.data.sanitizeProject

data class UserMessage(val id: Long, val text: String)

data class UiState(
    val customDevices: List<DeviceDef> = emptyList(),
    val project: ProjectState = ProjectState(),
    val selectedPin: PinRef? = null,
    val message: UserMessage? = null,
)

data class SelectedPinUi(
    val ref: PinRef,
    val pin: PinDef,
    val ownerLabel: String,
    val isCore: Boolean,
)

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val store = AppStore(application)

    var uiState by mutableStateOf(UiState())
        private set

    private var messageCounter = 0L

    init {
        val custom = store.loadCustomDevices()
        val project = sanitizeProject(store.loadProject(), BuiltInLibrary.allDevices + custom)
        uiState = UiState(customDevices = custom, project = project)
    }

    fun allDefinitions(): List<DeviceDef> = BuiltInLibrary.allDevices + uiState.customDevices

    fun coreBoards(): List<DeviceDef> = allDefinitions().filter { it.kind == DeviceKind.CORE }

    fun moduleDefinitions(): List<DeviceDef> = allDefinitions().filter { it.kind == DeviceKind.MODULE }

    fun coreDef(): DeviceDef? =
        coreBoards().firstOrNull { it.id == uiState.project.coreId }

    fun moduleInstances(): List<ModuleInstance> =
        buildModuleInstances(uiState.project, moduleDefinitions())

    fun findDevice(id: String): DeviceDef? = allDefinitions().firstOrNull { it.id == id }

    fun customDevice(id: String): DeviceDef? = uiState.customDevices.firstOrNull { it.id == id }

    fun selectCore(id: String) {
        val state = uiState
        if (state.project.coreId == id || coreBoards().none { it.id == id }) return
        val hadConnections = state.project.connections.isNotEmpty()
        uiState = state.copy(
            project = state.project.copy(coreId = id, connections = emptyList()),
            selectedPin = null,
        )
        persist()
        if (hadConnections) postMessage("已切换核心板，原有连线已清空")
    }

    fun setModuleCount(defId: String, count: Int) {
        val state = uiState
        val target = count.coerceIn(0, MAX_MODULE_COUNT)
        val counts = state.project.moduleCounts.toMutableMap()
        if (target == 0) counts.remove(defId) else counts[defId] = target
        val updated = sanitizeProject(
            state.project.copy(moduleCounts = counts),
            allDefinitions(),
        )
        uiState = state.copy(project = updated, selectedPin = null)
        persist()
    }

    fun onPinClick(ref: PinRef) {
        val state = uiState
        val clicked = resolvePin(ref) ?: return
        val current = state.selectedPin
        if (current == null) {
            uiState = state.copy(selectedPin = ref)
            return
        }
        if (current == ref) {
            uiState = state.copy(selectedPin = null)
            return
        }
        if (current.isCore && ref.isCore) {
            uiState = state.copy(selectedPin = ref)
            return
        }
        if (!current.isCore && !ref.isCore) {
            if (current.ownerId == ref.ownerId) {
                uiState = state.copy(selectedPin = ref)
            } else {
                postMessage("模块之间不能直接连线，请分别连接到核心板")
            }
            return
        }

        val currentResolved = resolvePin(current)
        if (currentResolved == null) {
            uiState = state.copy(selectedPin = ref)
            return
        }
        val coreRef = if (current.isCore) current else ref
        val moduleRef = if (current.isCore) ref else current
        val coreResolved = if (current.isCore) currentResolved else clicked
        val moduleResolved = if (current.isCore) clicked else currentResolved
        val moduleInstance = moduleResolved.instance ?: return

        val error = WiringRules.validate(coreResolved.pin, moduleResolved.pin)
        if (error != null) {
            postMessage(error)
            return
        }

        val oldConnections = state.project.connections.filter {
            it.coreRef() == coreRef || it.moduleRef() == moduleRef
        }
        val updatedConnections = addConnection(
            connections = state.project.connections,
            corePinId = coreResolved.pin.id,
            moduleInstanceId = moduleRef.ownerId,
            modulePinId = moduleResolved.pin.id,
            colorCount = WIRE_COLOR_COUNT,
        )
        uiState = state.copy(
            project = state.project.copy(connections = updatedConnections),
            selectedPin = null,
        )
        persist()

        val verb = if (oldConnections.isNotEmpty()) "已改接" else "已连接"
        val suffix = if (oldConnections.size > 1) "（替换了 ${oldConnections.size} 条旧连线）" else ""
        postMessage("$verb：${coreResolved.pin.name} → ${moduleInstance.shortName} · ${moduleResolved.pin.name}$suffix")
    }

    fun removeConnection(connection: Connection) {
        val state = uiState
        if (state.project.connections.none { it.key == connection.key }) return
        val description = describeConnection(connection)
        val remaining = state.project.connections.filterNot { it.key == connection.key }
        val selected = state.selectedPin?.takeIf {
            it != connection.coreRef() && it != connection.moduleRef()
        }
        uiState = state.copy(
            project = state.project.copy(connections = remaining),
            selectedPin = selected,
        )
        persist()
        postMessage("已删除连线：$description")
    }

    fun clearConnections() {
        val state = uiState
        if (state.project.connections.isEmpty()) return
        uiState = state.copy(
            project = state.project.copy(connections = emptyList()),
            selectedPin = null,
        )
        persist()
        postMessage("已清空全部连线")
    }

    fun saveCustomDevice(device: DeviceDef) {
        val state = uiState
        val existing = state.customDevices.any { it.id == device.id }
        val custom = if (existing) {
            state.customDevices.map { if (it.id == device.id) device else it }
        } else {
            state.customDevices + device
        }
        val updated = sanitizeProject(state.project, BuiltInLibrary.allDevices + custom)
        val removedConnections = state.project.connections.size - updated.connections.size
        uiState = state.copy(customDevices = custom, project = updated, selectedPin = null)
        persist()
        val base = if (existing) "已更新「${device.name}」" else "已添加「${device.name}」"
        postMessage(if (removedConnections > 0) "$base，$removedConnections 条受影响的连线已移除" else base)
    }

    fun deleteCustomDevice(id: String) {
        val state = uiState
        val existing = state.customDevices.firstOrNull { it.id == id } ?: return
        val custom = state.customDevices.filterNot { it.id == id }
        val updated = sanitizeProject(state.project, BuiltInLibrary.allDevices + custom)
        val removedConnections = state.project.connections.size - updated.connections.size
        uiState = state.copy(customDevices = custom, project = updated, selectedPin = null)
        persist()
        val suffix = if (removedConnections > 0) "，并清除了 $removedConnections 条相关连线" else ""
        postMessage("已删除「${existing.name}」$suffix")
    }

    fun selectedPinUi(): SelectedPinUi? {
        val ref = uiState.selectedPin ?: return null
        val resolved = resolvePin(ref) ?: return null
        val ownerLabel = resolved.instance?.shortName ?: resolved.def.name
        return SelectedPinUi(
            ref = ref,
            pin = resolved.pin,
            ownerLabel = ownerLabel,
            isCore = ref.isCore,
        )
    }

    fun clearSelection() {
        if (uiState.selectedPin != null) {
            uiState = uiState.copy(selectedPin = null)
        }
    }

    fun notify(text: String) = postMessage(text)

    fun consumeMessage(id: Long) {
        if (uiState.message?.id == id) {
            uiState = uiState.copy(message = null)
        }
    }

    private data class ResolvedPin(
        val pin: PinDef,
        val def: DeviceDef,
        val instance: ModuleInstance?,
    )

    private fun resolvePin(ref: PinRef): ResolvedPin? {
        val defs = allDefinitions()
        if (ref.isCore) {
            val core = defs.firstOrNull { it.id == uiState.project.coreId && it.kind == DeviceKind.CORE }
                ?: return null
            val pin = core.pins.firstOrNull { it.id == ref.pinId } ?: return null
            return ResolvedPin(pin, core, null)
        }
        val instance = buildModuleInstances(uiState.project, defs.filter { it.kind == DeviceKind.MODULE })
            .firstOrNull { it.instanceId == ref.ownerId } ?: return null
        val pin = instance.def.pins.firstOrNull { it.id == ref.pinId } ?: return null
        return ResolvedPin(pin, instance.def, instance)
    }

    private fun describeConnection(connection: Connection): String {
        val corePinName = coreDef()?.pins?.firstOrNull { it.id == connection.corePinId }?.name
            ?: connection.corePinId
        val instance = moduleInstances().firstOrNull { it.instanceId == connection.moduleInstanceId }
        val modulePinName = instance?.def?.pins?.firstOrNull { it.id == connection.modulePinId }?.name
            ?: connection.modulePinId
        val owner = instance?.shortName ?: connection.moduleInstanceId
        return "$corePinName → $owner · $modulePinName"
    }

    private fun persist() {
        store.saveCustomDevices(uiState.customDevices)
        store.saveProject(uiState.project)
    }

    private fun postMessage(text: String) {
        messageCounter += 1
        uiState = uiState.copy(message = UserMessage(messageCounter, text))
    }

    companion object {
        const val WIRE_COLOR_COUNT = 8
    }
}
