package com.example.pinlink.data

data class RecognizedPin(
    val name: String,
    val type: PinType,
)

data class OcrMergeResult(
    val added: List<RecognizedPin>,
    val duplicateCount: Int,
    val overflowCount: Int,
)

object PinOcrParser {
    private val TOKEN_REGEX = Regex("""[A-Za-z0-9]+(?:\.[A-Za-z0-9]+)?(?:_[A-Za-z0-9]+)*""")
    private val IO_SLASH_REGEX = Regex("""(?i)I\s*/\s*O""")
    private val VOLTAGE_REGEX = Regex("""^[1-9]\d?(?:\.\d+)?V\d*$""")
    private val GROUND_SUFFIX_REGEX = Regex("""^(?:A|D|P|S)?(?:GND|VSS)_?\d+$""")
    private val POWER_SUFFIX_REGEX = Regex("""^(?:VCC|VDD|AVDD|DVDD|VIO|VBAT|VREF|AREF|IOREF)_?\d+$""")
    private val PORT_PATTERNS = listOf(
        Regex("""^P[A-H](?:[0-9]|1[0-5])$"""),
        Regex("""^P[0-7]\.[0-7]$"""),
        Regex("""^[AD](?:[0-9]|[1-4][0-9]|5[0-3])$"""),
        Regex("""^GP(?:[0-9]|[12][0-9]|3[01])$"""),
        Regex("""^GPIO(?:[0-9]|[1-3][0-9]|4[0-8])$"""),
        Regex("""^IO(?:[0-9]|[1-3][0-9]|4[0-8])$"""),
        Regex("""^ADC\d{1,2}$"""),
    )
    private val SIGNAL_SUFFIX_REGEX = Regex(
        """^(?:TRIG|ECHO|DATA|SCL|SDA|SCK|SCLK|MISO|MOSI|CS|SS|CE|CSN|EN|RST|RESET|NRST|IRQ|INT|OUT|IN|DO|AO|DI|AI|PWM|TXD|RXD|TX|RX|CLK|DT|SW|KEY|LED|SIG|AIN|AOUT|DIN|DOUT|NTC|PIR|TCH|VIB|STEP|DIR|ENA|ENB|FAULT|BUSY|STROBE|CT|RT)_?\d{1,2}$""",
    )

    private val GROUND_EXACT = setOf(
        "GND", "AGND", "DGND", "PGND", "SGND", "GNDA", "GNDD", "VSS", "VSSA", "VSSD",
    )
    private val POWER_EXACT = setOf(
        "VCC", "VDD", "AVDD", "DVDD", "VIN", "VBUS", "VSYS", "VBAT", "VREF", "AREF",
        "IOREF", "ADC_VREF", "VIO", "VPP", "VTT", "3V3", "3V", "3V0", "5V", "5V0", "1V8",
    )
    private val SIGNAL_EXACT = setOf(
        "TRIG", "ECHO", "DATA", "DAT", "DQ", "SCL", "SDA", "SCK", "SCLK", "CS", "SS",
        "CE", "CSN", "MISO", "MOSI", "RST", "RESET", "NRST", "EN", "IN", "OUT", "DO",
        "AO", "DI", "AI", "IO", "PWM", "TXD", "RXD", "TX", "RX", "IRQ", "INT", "CLK",
        "DT", "SW", "KEY", "LED", "SIG", "AIN", "AOUT", "DIN", "DOUT", "REF", "NTC",
        "PIR", "TCH", "TOUCH", "VIB", "STEP", "DIR", "ENA", "ENB", "FAULT", "CURR",
        "VOLT", "TEMP", "HUM", "LIGHT", "SOUND", "MIC", "SPK", "GAS", "SMOKE", "FLAME",
        "RAIN", "WATER", "LEVEL", "HALL", "REC", "REMOTE", "BUZZER", "BEEP", "BUTTON",
        "RUN", "BOOT0", "BOOT1", "XTAL1", "XTAL2", "3V3_EN", "EA",
    )

    fun parse(text: String): List<RecognizedPin> {
        if (text.isBlank()) return emptyList()
        val normalized = text.replace(IO_SLASH_REGEX, "IO")
        val found = LinkedHashMap<String, RecognizedPin>()
        TOKEN_REGEX.findAll(normalized).forEach { match ->
            val token = match.value
            val result = classify(token) ?: return@forEach
            val (name, type) = result
            if (type == PinType.SIGNAL && token.length <= 4 && token.none { it.isUpperCase() }) {
                return@forEach
            }
            val key = name.lowercase()
            if (key !in found) {
                found[key] = RecognizedPin(name, type)
            }
        }
        return found.values.toList()
    }

    fun mergeRecognizedPins(
        existingNames: List<String>,
        recognized: List<RecognizedPin>,
        maxCount: Int,
    ): OcrMergeResult {
        val seen = HashSet<String>()
        existingNames.forEach { raw ->
            val key = raw.trim().lowercase()
            if (key.isNotEmpty()) seen.add(key)
        }
        val added = mutableListOf<RecognizedPin>()
        var duplicates = 0
        var overflow = 0
        recognized.forEach { pin ->
            val key = pin.name.trim().lowercase()
            if (key.isEmpty()) return@forEach
            when {
                key in seen -> duplicates++
                seen.size >= maxCount -> overflow++
                else -> {
                    seen.add(key)
                    added.add(pin)
                }
            }
        }
        return OcrMergeResult(added = added, duplicateCount = duplicates, overflowCount = overflow)
    }

    private fun classify(token: String): Pair<String, PinType>? {
        val upper = token.uppercase()
        classifyNormalized(upper)?.let { return upper to it }
        val corrected = correctOcrConfusions(upper)
        if (corrected != upper) {
            classifyNormalized(corrected)?.let { return corrected to it }
        }
        return null
    }

    private fun classifyNormalized(token: String): PinType? {
        if (token in GROUND_EXACT || GROUND_SUFFIX_REGEX.matches(token)) return PinType.GROUND
        if (token in POWER_EXACT || POWER_SUFFIX_REGEX.matches(token) || VOLTAGE_REGEX.matches(token)) {
            return PinType.POWER
        }
        if (PORT_PATTERNS.any { it.matches(token) }) return PinType.SIGNAL
        if (token in SIGNAL_EXACT || SIGNAL_SUFFIX_REGEX.matches(token)) return PinType.SIGNAL
        return null
    }

    private fun correctOcrConfusions(token: String): String {
        Regex("""^P([A-H])O$""").matchEntire(token)?.let { return "P${it.groupValues[1]}0" }
        Regex("""^P([A-H])I$""").matchEntire(token)?.let { return "P${it.groupValues[1]}1" }
        Regex("""^P([O0-7])\.([O0-7])$""").matchEntire(token)?.let {
            val port = it.groupValues[1].replace('O', '0')
            val bit = it.groupValues[2].replace('O', '0')
            return "P$port.$bit"
        }
        return token
    }
}
