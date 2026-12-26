package com.example.pinlink

import com.example.pinlink.data.OcrMergeResult
import com.example.pinlink.data.PinOcrParser
import com.example.pinlink.data.PinType
import com.example.pinlink.data.RecognizedPin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinOcrParserTest {

    @Test
    fun parse_extractsCommonCoreAndModulePinsInOrder() {
        val text = """
            STM32F103C8T6 最小系统板
            3V3 GND
            PA0 PA1 PA2 PB12
            P0.0 P1.7
            A0 D13
            GPIO25 GP5 IO0
            TRIG ECHO DATA SCL SDA
        """.trimIndent()

        val pins = PinOcrParser.parse(text)

        assertEquals(
            listOf(
                "3V3", "GND", "PA0", "PA1", "PA2", "PB12", "P0.0", "P1.7",
                "A0", "D13", "GPIO25", "GP5", "IO0", "TRIG", "ECHO", "DATA", "SCL", "SDA",
            ),
            pins.map { it.name },
        )
        assertEquals(PinType.POWER, pins.first { it.name == "3V3" }.type)
        assertEquals(PinType.GROUND, pins.first { it.name == "GND" }.type)
        assertEquals(PinType.SIGNAL, pins.first { it.name == "PA0" }.type)
        assertEquals(PinType.SIGNAL, pins.first { it.name == "TRIG" }.type)
    }

    @Test
    fun parse_deduplicatesAndInfersPinTypes() {
        val text = """
            HC-SR04 引脚表
            1. VCC 电源
            2. TRIG 触发
            3. ECHO 回波
            4. GND 地线
            5. vcc
            6. VIN VBAT VBUS VSYS VSS AGND
        """.trimIndent()

        val pins = PinOcrParser.parse(text)

        assertEquals(
            listOf("VCC", "TRIG", "ECHO", "GND", "VIN", "VBAT", "VBUS", "VSYS", "VSS", "AGND"),
            pins.map { it.name },
        )
        assertEquals(PinType.POWER, pins.first { it.name == "VCC" }.type)
        assertEquals(PinType.POWER, pins.first { it.name == "VIN" }.type)
        assertEquals(PinType.GROUND, pins.first { it.name == "GND" }.type)
        assertEquals(PinType.GROUND, pins.first { it.name == "VSS" }.type)
        assertEquals(PinType.GROUND, pins.first { it.name == "AGND" }.type)
        assertEquals(PinType.SIGNAL, pins.first { it.name == "TRIG" }.type)
    }

    @Test
    fun parse_ignoresModelNamesAndNoiseTokens() {
        val text = """
            HC-SR04 Ultrasonic Module
            DHT11 SG90 OLED LCD1602 ESP32 UNO PICO
            STM32F103C8T6 NRF24L01 RC522
            in the module do not use
        """.trimIndent()

        assertTrue(PinOcrParser.parse(text).isEmpty())
    }

    @Test
    fun parse_handlesOcrConfusionsAndSpecialPins() {
        val pins = PinOcrParser.parse("PAO PBI P0.O VCC1 GND_2 3V3_EN ADC_VREF I/O XTAL1 BOOT0")

        assertEquals(
            listOf("PA0", "PB1", "P0.0", "VCC1", "GND_2", "3V3_EN", "ADC_VREF", "IO", "XTAL1", "BOOT0"),
            pins.map { it.name },
        )
        assertEquals(PinType.POWER, pins.first { it.name == "VCC1" }.type)
        assertEquals(PinType.POWER, pins.first { it.name == "ADC_VREF" }.type)
        assertEquals(PinType.GROUND, pins.first { it.name == "GND_2" }.type)
        assertEquals(PinType.SIGNAL, pins.first { it.name == "PA0" }.type)
        assertEquals(PinType.SIGNAL, pins.first { it.name == "3V3_EN" }.type)
        assertEquals(PinType.SIGNAL, pins.first { it.name == "IO" }.type)
    }

    @Test
    fun parse_handlesVoltageLabels() {
        val pins = PinOcrParser.parse("3.3V 5V0 1V8 12V 0V")

        assertEquals(listOf("3.3V", "5V0", "1V8", "12V"), pins.map { it.name })
        assertTrue(pins.all { it.type == PinType.POWER })
    }

    @Test
    fun merge_addsOnlyNewPinsAndReportsDuplicatesAndOverflow() {
        val recognized = PinOcrParser.parse("VCC GND TRIG ECHO PWM PA0 PA1")

        val result = PinOcrParser.mergeRecognizedPins(
            existingNames = listOf("vcc", "PA0", ""),
            recognized = recognized,
            maxCount = 6,
        )

        assertEquals(
            OcrMergeResult(
                added = listOf(
                    RecognizedPin("GND", PinType.GROUND),
                    RecognizedPin("TRIG", PinType.SIGNAL),
                    RecognizedPin("ECHO", PinType.SIGNAL),
                    RecognizedPin("PWM", PinType.SIGNAL),
                ),
                duplicateCount = 2,
                overflowCount = 1,
            ),
            result,
        )
    }

    @Test
    fun merge_countsDuplicatesWithinRecognizedList() {
        val recognized = listOf(
            RecognizedPin("VCC", PinType.POWER),
            RecognizedPin("vcc", PinType.POWER),
            RecognizedPin("GND", PinType.GROUND),
        )
        val result = PinOcrParser.mergeRecognizedPins(emptyList(), recognized, maxCount = 10)

        assertEquals(listOf("VCC", "GND"), result.added.map { it.name })
        assertEquals(1, result.duplicateCount)
        assertEquals(0, result.overflowCount)
    }

    @Test
    fun merge_reportsNoAddedPinsWhenAllAlreadyExist() {
        val recognized = PinOcrParser.parse("VCC TRIG ECHO GND")
        val result = PinOcrParser.mergeRecognizedPins(
            existingNames = listOf("VCC", "TRIG", "ECHO", "GND"),
            recognized = recognized,
            maxCount = 48,
        )

        assertTrue(result.added.isEmpty())
        assertEquals(4, result.duplicateCount)
        assertEquals(0, result.overflowCount)
    }
}
