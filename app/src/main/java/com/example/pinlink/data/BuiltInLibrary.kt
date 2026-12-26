package com.example.pinlink.data

object BuiltInLibrary {

    private fun power(id: String, name: String = id, group: String = "电源", note: String = "") =
        PinDef(id = id, name = name, type = PinType.POWER, group = group, note = note)

    private fun ground(id: String, group: String = "电源") =
        PinDef(id = id, name = "GND", type = PinType.GROUND, group = group, note = "公共地")

    private fun signal(name: String, group: String, note: String = "") =
        PinDef(id = name, name = name, type = PinType.SIGNAL, group = group, note = note)

    private fun numbered(prefix: String, count: Int, group: String, note: String = ""): List<PinDef> =
        (0 until count).map { signal("$prefix$it", group, note) }

    private fun pwrModule(note: String = "") = power("VCC", group = "电源", note = note)

    private fun gndModule() = PinDef(id = "GND", name = "GND", type = PinType.GROUND, group = "电源", note = "公共地")

    private fun sigModule(name: String, note: String = "") =
        PinDef(id = name, name = name, type = PinType.SIGNAL, group = "信号", note = note)

    private fun module(
        id: String,
        name: String,
        badge: String,
        subtitle: String,
        category: ModuleCategory,
        pins: List<PinDef>,
    ) = DeviceDef(
        id = id,
        kind = DeviceKind.MODULE,
        name = name,
        subtitle = subtitle,
        badge = badge,
        pins = pins,
        category = category,
        builtIn = true,
    )

    val coreBoards: List<DeviceDef> = listOf(
        DeviceDef(
            id = "core-stm32f103c8t6",
            kind = DeviceKind.CORE,
            name = "STM32F103C8T6 最小系统板",
            subtitle = "Blue Pill · Cortex-M3 · 72MHz · 3.3V",
            badge = "STM32",
            builtIn = true,
            pins = listOf(
                power("5V", note = "USB 5V 输出"),
                power("3V3", note = "3.3V 输出"),
                ground("GND1"),
                ground("GND2"),
                ground("GND3"),
                power("VBAT", note = "备用电池供电"),
            ) + numbered("PA", 16, "PA 端口") +
                numbered("PB", 16, "PB 端口") +
                listOf(
                    signal("PC13", "PC 端口", "板载 LED"),
                    signal("PC14", "PC 端口"),
                    signal("PC15", "PC 端口"),
                ) +
                listOf(
                    signal("NRST", "系统", "复位"),
                    signal("BOOT0", "系统", "启动选择"),
                    signal("BOOT1", "系统", "启动选择"),
                ),
        ),
        DeviceDef(
            id = "core-arduino-uno",
            kind = DeviceKind.CORE,
            name = "Arduino UNO R3",
            subtitle = "ATmega328P · 5V · 14 数字 / 6 模拟",
            badge = "UNO",
            builtIn = true,
            pins = listOf(
                power("VIN", note = "外部 7–12V 输入"),
                power("5V", note = "5V 输出"),
                power("3V3", note = "3.3V 输出"),
                ground("GND1"),
                ground("GND2"),
                ground("GND3"),
            ) + listOf(
                signal("A0", "模拟 A", "ADC0"),
                signal("A1", "模拟 A", "ADC1"),
                signal("A2", "模拟 A", "ADC2"),
                signal("A3", "模拟 A", "ADC3"),
                signal("A4", "模拟 A", "ADC4 / SDA"),
                signal("A5", "模拟 A", "ADC5 / SCL"),
            ) + (0..13).map { index ->
                val note = when (index) {
                    0 -> "RX"
                    1 -> "TX"
                    10 -> "SS"
                    11 -> "MOSI"
                    12 -> "MISO"
                    13 -> "SCK / 板载 LED"
                    else -> ""
                }
                signal("D$index", "数字 D", note)
            },
        ),
        DeviceDef(
            id = "core-esp32-devkit",
            kind = DeviceKind.CORE,
            name = "ESP32 DevKit V1",
            subtitle = "30 引脚 · Wi-Fi + 蓝牙 · 3.3V 逻辑",
            badge = "ESP32",
            builtIn = true,
            pins = listOf(
                power("3V3", note = "3.3V 输出"),
                power("VIN", note = "5V 输入"),
                ground("GND1"),
                ground("GND2"),
            ) + listOf(signal("EN", "控制", "使能 / 复位")) + listOf(
                signal("IO36", "GPIO", "仅输入 / ADC"),
                signal("IO39", "GPIO", "仅输入 / ADC"),
                signal("IO34", "GPIO", "仅输入 / ADC"),
                signal("IO35", "GPIO", "仅输入 / ADC"),
                signal("IO32", "GPIO", "ADC / 触摸"),
                signal("IO33", "GPIO", "ADC / 触摸"),
                signal("IO25", "GPIO", "DAC"),
                signal("IO26", "GPIO", "DAC"),
                signal("IO27", "GPIO", "ADC / 触摸"),
                signal("IO14", "GPIO", "SPI SCK"),
                signal("IO12", "GPIO", "SPI MISO"),
                signal("IO13", "GPIO", "SPI MOSI"),
                signal("IO23", "GPIO", "SPI CS"),
                signal("IO22", "GPIO", "I2C SCL"),
                signal("IO1", "GPIO", "TX0"),
                signal("IO3", "GPIO", "RX0"),
                signal("IO21", "GPIO", "I2C SDA"),
                signal("IO19", "GPIO", "SPI MISO"),
                signal("IO18", "GPIO", "SPI SCK"),
                signal("IO5", "GPIO", "SPI CS"),
                signal("IO17", "GPIO", "UART2 TX"),
                signal("IO16", "GPIO", "UART2 RX"),
                signal("IO4", "GPIO", "ADC / 触摸"),
                signal("IO2", "GPIO", "板载 LED"),
                signal("IO15", "GPIO", "ADC / 触摸"),
            ),
        ),
        DeviceDef(
            id = "core-51-stc89c52",
            kind = DeviceKind.CORE,
            name = "51 单片机最小系统板",
            subtitle = "STC89C52RC · 8051 · 5V",
            badge = "51",
            builtIn = true,
            pins = listOf(
                power("VCC1", name = "VCC", note = "5V 主电源"),
                power("VCC2", name = "VCC", note = "5V 主电源"),
                ground("GND1"),
                ground("GND2"),
            ) + numbered("P0.", 8, "P0 端口") + numbered("P1.", 8, "P1 端口") +
                numbered("P2.", 8, "P2 端口") + listOf(
                signal("P3.0", "P3 端口", "RXD"),
                signal("P3.1", "P3 端口", "TXD"),
                signal("P3.2", "P3 端口", "INT0"),
                signal("P3.3", "P3 端口", "INT1"),
                signal("P3.4", "P3 端口", "T0"),
                signal("P3.5", "P3 端口", "T1"),
                signal("P3.6", "P3 端口", "WR"),
                signal("P3.7", "P3 端口", "RD"),
            ) + listOf(
                signal("RST", "系统", "复位"),
                signal("EA", "系统", "程序存储器选择"),
                signal("XTAL1", "系统", "晶振"),
                signal("XTAL2", "系统", "晶振"),
            ),
        ),
        DeviceDef(
            id = "core-esp8266-nodemcu",
            kind = DeviceKind.CORE,
            name = "ESP8266 NodeMCU",
            subtitle = "ESP-12E · Wi-Fi · 3.3V 逻辑",
            badge = "8266",
            builtIn = true,
            pins = listOf(
                power("VIN", note = "5V 输入"),
                power("3V3", note = "3.3V 输出"),
                ground("GND1"),
                ground("GND2"),
                ground("GND3"),
                signal("EN", "控制", "使能"),
                signal("RST", "控制", "复位"),
                signal("A0", "模拟", "ADC 0–1V"),
                signal("D0", "数字 D", "GPIO16 / 唤醒"),
                signal("D1", "数字 D", "GPIO5 / SCL"),
                signal("D2", "数字 D", "GPIO4 / SDA"),
                signal("D3", "数字 D", "GPIO0 / FLASH"),
                signal("D4", "数字 D", "GPIO2 / 板载 LED"),
                signal("D5", "数字 D", "GPIO14 / SCK"),
                signal("D6", "数字 D", "GPIO12 / MISO"),
                signal("D7", "数字 D", "GPIO13 / MOSI"),
                signal("D8", "数字 D", "GPIO15 / CS"),
                signal("D9", "数字 D", "GPIO3 / RX"),
                signal("D10", "数字 D", "GPIO1 / TX"),
            ),
        ),
        DeviceDef(
            id = "core-rpi-pico",
            kind = DeviceKind.CORE,
            name = "Raspberry Pi Pico",
            subtitle = "RP2040 · 双核 Cortex-M0+ · 3.3V",
            badge = "PICO",
            builtIn = true,
            pins = listOf(
                power("VBUS", note = "USB 5V"),
                power("VSYS", note = "系统电源输入 1.8–5.5V"),
                power("3V3", note = "3.3V 输出"),
                ground("GND1"),
                ground("GND2"),
                ground("GND3"),
                ground("GND4"),
                ground("GND5"),
                ground("GND6"),
                ground("GND7"),
                ground("GND8"),
            ) + numbered("GP", 23, "GPIO") + listOf(
                signal("GP26", "GPIO / ADC", "ADC0"),
                signal("GP27", "GPIO / ADC", "ADC1"),
                signal("GP28", "GPIO / ADC", "ADC2"),
                signal("RUN", "系统", "复位 / 使能"),
                signal("ADC_VREF", "系统", "ADC 参考电压"),
                signal("3V3_EN", "系统", "3.3V 稳压器使能"),
            ),
        ),
    )

    val modules: List<DeviceDef> = listOf(
        module(
            id = "mod-hc-sr04",
            name = "HC-SR04 超声波模块",
            badge = "SR04",
            subtitle = "2cm–400cm 测距 · 5V",
            category = ModuleCategory.SENSOR,
            pins = listOf(
                pwrModule("5V 供电"),
                sigModule("TRIG", "触发输入"),
                sigModule("ECHO", "回波输出"),
                gndModule(),
            ),
        ),
        module(
            id = "mod-dht11",
            name = "DHT11 温湿度传感器",
            badge = "DHT",
            subtitle = "温度 ±2℃ · 湿度 ±5% · 单总线",
            category = ModuleCategory.SENSOR,
            pins = listOf(
                pwrModule("3.3–5V"),
                sigModule("DATA", "单总线数据"),
                gndModule(),
            ),
        ),
        module(
            id = "mod-oled-ssd1306",
            name = "0.96 寸 OLED 显示屏",
            badge = "OLED",
            subtitle = "SSD1306 · 128×64 · I2C",
            category = ModuleCategory.DISPLAY,
            pins = listOf(
                pwrModule("3.3–5V"),
                gndModule(),
                sigModule("SCL", "I2C 时钟"),
                sigModule("SDA", "I2C 数据"),
            ),
        ),
        module(
            id = "mod-lcd1602-i2c",
            name = "LCD1602 液晶屏",
            badge = "LCD",
            subtitle = "16×2 字符 · PCF8574 · I2C",
            category = ModuleCategory.DISPLAY,
            pins = listOf(
                pwrModule("5V"),
                gndModule(),
                sigModule("SDA", "I2C 数据"),
                sigModule("SCL", "I2C 时钟"),
            ),
        ),
        module(
            id = "mod-sg90",
            name = "SG90 舵机",
            badge = "SG90",
            subtitle = "180° 微型舵机 · 5V",
            category = ModuleCategory.ACTUATOR,
            pins = listOf(
                pwrModule("5V 供电"),
                gndModule(),
                sigModule("PWM", "角度控制信号"),
            ),
        ),
        module(
            id = "mod-relay-1ch",
            name = "1 路继电器模块",
            badge = "RLY",
            subtitle = "5V · 高低电平触发",
            category = ModuleCategory.ACTUATOR,
            pins = listOf(
                pwrModule("5V 供电"),
                gndModule(),
                sigModule("IN", "控制输入"),
            ),
        ),
        module(
            id = "mod-buzzer",
            name = "有源蜂鸣器模块",
            badge = "BEEP",
            subtitle = "3.3–5V · 高电平触发",
            category = ModuleCategory.ACTUATOR,
            pins = listOf(
                pwrModule("3.3–5V"),
                gndModule(),
                sigModule("I/O", "高电平发声"),
            ),
        ),
        module(
            id = "mod-led",
            name = "单色 LED 模块",
            badge = "LED",
            subtitle = "3.3–5V · 高电平点亮",
            category = ModuleCategory.ACTUATOR,
            pins = listOf(
                pwrModule("3.3–5V"),
                gndModule(),
                sigModule("IN", "高电平点亮"),
            ),
        ),
        module(
            id = "mod-ir-receiver",
            name = "红外接收模块",
            badge = "IR",
            subtitle = "VS1838B · 38kHz 遥控",
            category = ModuleCategory.SENSOR,
            pins = listOf(
                pwrModule("3.3–5V"),
                gndModule(),
                sigModule("OUT", "解调信号输出"),
            ),
        ),
        module(
            id = "mod-mq2",
            name = "MQ-2 烟雾传感器",
            badge = "MQ2",
            subtitle = "烟雾 / 可燃气体 · 5V",
            category = ModuleCategory.SENSOR,
            pins = listOf(
                pwrModule("5V 供电"),
                gndModule(),
                sigModule("DO", "数字阈值输出"),
                sigModule("AO", "模拟输出"),
            ),
        ),
        module(
            id = "mod-soil-moisture",
            name = "土壤湿度传感器",
            badge = "SOIL",
            subtitle = "电阻式 · 数字 + 模拟输出",
            category = ModuleCategory.SENSOR,
            pins = listOf(
                pwrModule("3.3–5V"),
                gndModule(),
                sigModule("DO", "数字阈值输出"),
                sigModule("AO", "模拟输出"),
            ),
        ),
        module(
            id = "mod-rc522",
            name = "RC522 RFID 读卡模块",
            badge = "RFID",
            subtitle = "13.56MHz · SPI 接口 · 3.3V",
            category = ModuleCategory.COMMUNICATION,
            pins = listOf(
                pwrModule("3.3V 供电"),
                gndModule(),
                sigModule("SDA", "SPI 片选 CS"),
                sigModule("SCK", "SPI 时钟"),
                sigModule("MOSI", "SPI 主出从入"),
                sigModule("MISO", "SPI 主入从出"),
                sigModule("IRQ", "中断输出"),
            ),
        ),
        module(
            id = "mod-hc05",
            name = "HC-05 蓝牙模块",
            badge = "HC05",
            subtitle = "蓝牙串口 · 3.3V 逻辑电平",
            category = ModuleCategory.COMMUNICATION,
            pins = listOf(
                pwrModule("3.6–6V"),
                gndModule(),
                sigModule("TXD", "串口发送 → MCU RX"),
                sigModule("RXD", "串口接收 ← MCU TX"),
            ),
        ),
    )

    val allDevices: List<DeviceDef> = coreBoards + modules
}
