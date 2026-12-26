package com.example.pinlink

import com.example.pinlink.data.BuiltInLibrary
import com.example.pinlink.data.Connection
import com.example.pinlink.data.DeviceDef
import com.example.pinlink.data.DeviceKind
import com.example.pinlink.data.ModuleCategory
import com.example.pinlink.data.PinDef
import com.example.pinlink.data.PinType
import com.example.pinlink.data.ProjectState
import com.example.pinlink.data.WiringRules
import com.example.pinlink.data.addConnection
import com.example.pinlink.data.buildExportContent
import com.example.pinlink.data.buildModuleInstances
import com.example.pinlink.data.defaultLabeled
import com.example.pinlink.data.sanitizeProject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WiringLogicTest {

    private val power = PinDef("VCC", "VCC", PinType.POWER)
    private val ground = PinDef("GND", "GND", PinType.GROUND)
    private val trig = PinDef("TRIG", "TRIG", PinType.SIGNAL)
    private val echo = PinDef("ECHO", "ECHO", PinType.SIGNAL)
    private val core3v3 = PinDef("3V3", "3V3", PinType.POWER)
    private val coreGnd = PinDef("GND1", "GND", PinType.GROUND)
    private val coreA0 = PinDef("A0", "A0", PinType.SIGNAL)
    private val coreA1 = PinDef("A1", "A1", PinType.SIGNAL)

    private val coreDef = DeviceDef(
        id = "core-test",
        kind = DeviceKind.CORE,
        name = "Test Core",
        subtitle = "",
        badge = "CORE",
        pins = listOf(core3v3, coreGnd, coreA0, coreA1),
    )

    private val sr04Def = DeviceDef(
        id = "mod-sr04",
        kind = DeviceKind.MODULE,
        name = "HC-SR04",
        subtitle = "",
        badge = "SR04",
        category = ModuleCategory.SENSOR,
        pins = listOf(power, trig, echo, ground),
    )

    private val servoDef = DeviceDef(
        id = "mod-servo",
        kind = DeviceKind.MODULE,
        name = "SG90",
        subtitle = "",
        badge = "SG90",
        category = ModuleCategory.ACTUATOR,
        pins = listOf(
            PinDef("VCC", "VCC", PinType.POWER),
            PinDef("GND", "GND", PinType.GROUND),
            PinDef("PWM", "PWM", PinType.SIGNAL),
        ),
    )

    @Test
    fun validate_allowsMatchingPinTypes() {
        assertNull(WiringRules.validate(core3v3, power))
        assertNull(WiringRules.validate(coreGnd, ground))
        assertNull(WiringRules.validate(coreA0, trig))
        assertNull(WiringRules.validate(coreA1, echo))
    }

    @Test
    fun validate_rejectsMismatchedPinTypes() {
        assertNotNull(WiringRules.validate(coreGnd, trig))
        assertNotNull(WiringRules.validate(coreGnd, power))
        assertNotNull(WiringRules.validate(coreA0, ground))
        assertNotNull(WiringRules.validate(core3v3, ground))
        assertNotNull(WiringRules.validate(coreA0, power))
        assertNotNull(WiringRules.validate(core3v3, trig))
    }

    @Test
    fun addConnection_replacesBothOccupiedEndpointsAndReusesColor() {
        val initial = listOf(
            Connection("A0", "mod-sr04#0", "TRIG", 0),
            Connection("A1", "mod-sr04#0", "ECHO", 1),
            Connection("3V3", "mod-sr04#0", "VCC", 2),
        )
        val result = addConnection(initial, "A0", "mod-sr04#0", "ECHO", 8)

        assertEquals(2, result.size)
        assertTrue(result.any { it.corePinId == "3V3" && it.modulePinId == "VCC" })
        val replaced = result.single { it.corePinId == "A0" }
        assertEquals("ECHO", replaced.modulePinId)
        // Old connections on A0 and ECHO are removed, so color 0 is free again.
        assertEquals(0, replaced.colorIndex)
        assertFalse(result.any { it.modulePinId == "TRIG" })
        assertFalse(result.any { it.corePinId == "A1" })
    }

    @Test
    fun addConnection_assignsNextFreeColor() {
        val initial = listOf(
            Connection("3V3", "mod-sr04#0", "VCC", 0),
            Connection("GND1", "mod-sr04#0", "GND", 1),
        )
        val result = addConnection(initial, "A0", "mod-sr04#0", "TRIG", 8)
        assertEquals(setOf(0, 1, 2), result.map { it.colorIndex }.toSet())
    }

    @Test
    fun exportContent_matchesRequestedSimpleFormat() {
        val project = ProjectState(
            coreId = "core-test",
            moduleCounts = mapOf("mod-sr04" to 1),
        )
        val instances = buildModuleInstances(project, listOf(coreDef, sr04Def, servoDef))
        val connections = listOf(
            Connection("3V3", "mod-sr04#0", "VCC", 0),
            Connection("GND1", "mod-sr04#0", "GND", 1),
            Connection("A0", "mod-sr04#0", "TRIG", 2),
            Connection("A1", "mod-sr04#0", "ECHO", 3),
        )

        val simple = buildExportContent(connections, coreDef, instances, labeled = false)
        assertEquals("3V3-VCC\nGND-GND\nA0-TRIG\nA1-ECHO", simple)

        val labeled = buildExportContent(connections, coreDef, instances, labeled = true)
        assertEquals(
            "3V3-HC-SR04.VCC\nGND-HC-SR04.GND\nA0-HC-SR04.TRIG\nA1-HC-SR04.ECHO",
            labeled,
        )
    }

    @Test
    fun exportContent_numbersDuplicateModules() {
        val project = ProjectState(
            coreId = "core-test",
            moduleCounts = mapOf("mod-sr04" to 2, "mod-servo" to 1),
        )
        val instances = buildModuleInstances(project, listOf(coreDef, sr04Def, servoDef))
        assertEquals(3, instances.size)
        assertEquals(listOf("HC-SR04 #1", "HC-SR04 #2", "SG90"), instances.map { it.shortName })
        assertTrue(defaultLabeled(instances))
        assertFalse(defaultLabeled(instances.take(1)))

        val connections = listOf(
            Connection("3V3", "mod-sr04#0", "VCC", 0),
            Connection("A0", "mod-sr04#1", "TRIG", 1),
            Connection("A1", "mod-servo#0", "PWM", 2),
        )
        val labeled = buildExportContent(connections, coreDef, instances, labeled = true)
        assertEquals(
            "3V3-HC-SR04#1.VCC\nA0-HC-SR04#2.TRIG\nA1-SG90.PWM",
            labeled,
        )
        val simple = buildExportContent(connections, coreDef, instances, labeled = false)
        assertEquals("3V3-VCC\nA0-TRIG\nA1-PWM", simple)
    }

    @Test
    fun sanitizeProject_dropsInvalidAndDuplicateConnections() {
        val project = ProjectState(
            coreId = "core-test",
            moduleCounts = mapOf("mod-sr04" to 2, "mod-servo" to 1, "ghost-module" to 3),
            connections = listOf(
                Connection("3V3", "mod-sr04#0", "VCC", 0),
                Connection("3V3", "mod-sr04#0", "TRIG", 1),
                Connection("A0", "mod-sr04#0", "VCC", 2),
                Connection("A1", "mod-sr04#1", "GND", 3),
                Connection("GND1", "mod-sr04#2", "GND", 4),
                Connection("GND1", "mod-sr04#0", "GND", 5),
                Connection("GND1", "mod-sr04#1", "GND", 6),
                Connection("A0", "mod-sr04#1", "ECHO", 7),
            ),
        )

        val cleaned = sanitizeProject(project, listOf(coreDef, sr04Def, servoDef))

        assertEquals("core-test", cleaned.coreId)
        assertEquals(mapOf("mod-sr04" to 2, "mod-servo" to 1), cleaned.moduleCounts)
        assertEquals(
            listOf(
                Connection("3V3", "mod-sr04#0", "VCC", 0),
                Connection("GND1", "mod-sr04#0", "GND", 5),
                Connection("A0", "mod-sr04#1", "ECHO", 7),
            ),
            cleaned.connections,
        )
    }

    @Test
    fun sanitizeProject_clearsConnectionsButKeepsModulesWhenCoreMissing() {
        val project = ProjectState(
            coreId = "deleted-core",
            moduleCounts = mapOf("mod-sr04" to 2, "ghost" to 1),
            connections = listOf(Connection("3V3", "mod-sr04#0", "VCC", 0)),
        )
        val cleaned = sanitizeProject(project, listOf(coreDef, sr04Def))
        assertNull(cleaned.coreId)
        assertEquals(mapOf("mod-sr04" to 2), cleaned.moduleCounts)
        assertTrue(cleaned.connections.isEmpty())
    }

    @Test
    fun builtInLibrary_hasUniqueIdsAndUsablePins() {
        val all = BuiltInLibrary.allDevices
        assertEquals(all.size, all.map { it.id }.toSet().size)
        assertEquals(6, BuiltInLibrary.coreBoards.size)
        assertTrue(BuiltInLibrary.modules.size >= 10)

        all.forEach { def ->
            assertTrue("${def.name} has no pins", def.pins.isNotEmpty())
            assertEquals(
                "${def.name} has duplicate pin ids",
                def.pins.size,
                def.pins.map { it.id }.toSet().size,
            )
            assertTrue("${def.name} badge too long", def.badge.length <= 5)
            assertTrue("${def.name} needs power/GND", def.pins.any { it.type == PinType.POWER } && def.pins.any { it.type == PinType.GROUND })
            assertTrue("${def.name} needs signals", def.pins.any { it.type == PinType.SIGNAL })
            if (def.kind == DeviceKind.MODULE) {
                assertNotNull("${def.name} needs a category", def.category)
            }
        }
    }

    @Test
    fun builtInStm32AndHcSr04_exampleWiring() {
        val stm32 = BuiltInLibrary.coreBoards.first { it.id == "core-stm32f103c8t6" }
        val hcSr04 = BuiltInLibrary.modules.first { it.id == "mod-hc-sr04" }
        assertEquals(44, stm32.pins.size)
        val instance = buildModuleInstances(
            ProjectState(coreId = stm32.id, moduleCounts = mapOf(hcSr04.id to 1)),
            listOf(stm32, hcSr04),
        ).single()
        val connections = listOf(
            Connection("PA0", instance.instanceId, "TRIG", 0),
            Connection("PA1", instance.instanceId, "ECHO", 1),
            Connection("3V3", instance.instanceId, "VCC", 2),
            Connection("GND1", instance.instanceId, "GND", 3),
        )
        val content = buildExportContent(connections, stm32, listOf(instance), labeled = false)
        assertEquals("PA0-TRIG\nPA1-ECHO\n3V3-VCC\nGND-GND", content)
    }
}
