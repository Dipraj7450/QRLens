package com.qrlens.dip.barcode

data class Gs1Field(
    val ai: String,
    val label: String,
    val value: String,
    val formattedValue: String = value
)

data class Gs1ParseResult(
    val fields: List<Gs1Field>,
    val primaryGtin: String? = null
)

object Gs1Parser {

    private val FNC1 = '\u001D'

    private val fixedLengthAiSpecs = mapOf(
        "00" to ("SSCC" to 18),
        "01" to ("GTIN" to 14),
        "02" to ("Content GTIN" to 14),
        "11" to ("Production Date" to 6),
        "12" to ("Due Date" to 6),
        "13" to ("Packaging Date" to 6),
        "15" to ("Best Before" to 6),
        "16" to ("Sell By" to 6),
        "17" to ("Expiration Date" to 6),
        "20" to ("Product Variant" to 2),
        "410" to ("Ship-To GLN" to 13),
        "411" to ("Bill-To GLN" to 13),
        "412" to ("Purchased From GLN" to 13),
        "413" to ("Ship For GLN" to 13),
        "414" to ("Location GLN" to 13),
        "415" to ("Invoicing Party GLN" to 13),
        "8005" to ("Price Per Unit" to 6)
    )

    private val variableLengthAiLabels = mapOf(
        "10" to "Batch / Lot",
        "21" to "Serial Number",
        "22" to "Consumer Product Variant",
        "240" to "Additional Product ID",
        "241" to "Customer Part Number",
        "250" to "Secondary Serial",
        "30" to "Variable Count",
        "37" to "Item Count",
        "400" to "Purchase Order",
        "420" to "Ship-To Postal Code",
        "8020" to "Payment Slip Ref",
        "90" to "Internal Partner Info",
        "91" to "Company Internal"
    )

    fun parse(rawValue: String, format: BarcodeFormatType): Gs1ParseResult? {
        val cleaned = stripSymbologyId(rawValue.trim())
        if (cleaned.isEmpty()) return null

        // Case 1: Parenthesized AI notation, e.g., (01)04912345678904(17)261231(10)LOT9
        if (cleaned.startsWith("(") && cleaned.contains(")")) {
            val fields = parseParenthesized(cleaned)
            if (fields.isNotEmpty()) {
                return Gs1ParseResult(
                    fields = fields,
                    primaryGtin = fields.firstOrNull { it.ai == "01" || it.ai == "02" }?.value
                )
            }
        }

        // Case 2: Raw GS1 element string (either FNC1-delimited or GS1_DATABAR / starts with 01 + 14 digits)
        val hasGs = cleaned.contains(FNC1)
        val looksLikeGs101 = cleaned.length >= 16 && cleaned.startsWith("01") && cleaned.substring(2, 16).all { it.isDigit() }
        val looksLikeGs100 = cleaned.length == 20 && cleaned.startsWith("00") && cleaned.substring(2).all { it.isDigit() }
        if (hasGs || looksLikeGs101 || looksLikeGs100 || format == BarcodeFormatType.GS1_DATABAR) {
            val fields = parseRawElementString(cleaned)
            if (fields.isNotEmpty()) {
                return Gs1ParseResult(
                    fields = fields,
                    primaryGtin = fields.firstOrNull { it.ai == "01" || it.ai == "02" }?.value
                )
            }
        }

        return null
    }

    private fun stripSymbologyId(raw: String): String {
        val prefixes = listOf("]C1", "]e0", "]d2", "]Q3")
        for (prefix in prefixes) {
            if (raw.startsWith(prefix)) return raw.removePrefix(prefix)
        }
        return raw.trimStart(FNC1)
    }

    private fun parseParenthesized(input: String): List<Gs1Field> {
        val regex = Regex("""\((\d{2,4})\)([^(]+)""")
        val matches = regex.findAll(input).toList()
        if (matches.isEmpty()) return emptyList()
        return matches.map { m ->
            val ai = m.groupValues[1]
            val value = m.groupValues[2].trim(FNC1)
            buildField(ai, value)
        }
    }

    private fun parseRawElementString(input: String): List<Gs1Field> {
        val result = mutableListOf<Gs1Field>()
        var idx = 0
        var guard = 0
        while (idx < input.length && guard < 24) {
            guard++
            while (idx < input.length && input[idx] == FNC1) idx++
            if (idx >= input.length) break

            val remaining = input.substring(idx)

            // Fixed-length 2, 3, or 4 digit AIs
            val fixedMatch = matchPrefix(remaining, fixedLengthAiSpecs.keys)
            if (fixedMatch != null) {
                val (_, len) = fixedLengthAiSpecs.getValue(fixedMatch)
                val start = idx + fixedMatch.length
                val end = (start + len).coerceAtMost(input.length)
                if (end > start) {
                    val value = input.substring(start, end)
                    result += buildField(fixedMatch, value)
                    idx = end
                    continue
                }
            }

            // 4-digit fixed decimal AIs (e.g., 310n net weight kg, 320n lb)
            if (remaining.length >= 10 &&
                (remaining.startsWith("310") || remaining.startsWith("320")) &&
                remaining[3].isDigit()
            ) {
                val ai = remaining.substring(0, 4)
                val rawDigits = remaining.substring(4, 10)
                if (rawDigits.all { it.isDigit() }) {
                    val decimals = ai[3].digitToInt()
                    val num = rawDigits.toLong()
                    val divisor = Math.pow(10.0, decimals.toDouble())
                    val unit = if (ai.startsWith("310")) "kg" else "lb"
                    val formatted = String.format(java.util.Locale.US, "%.${decimals}f %s", num / divisor, unit)
                    val label = if (ai.startsWith("310")) "Net Weight (kg)" else "Net Weight (lb)"
                    result += Gs1Field(ai, label, rawDigits, formatted)
                    idx += 10
                    continue
                }
            }

            // Variable-length AIs delimited by FNC1 or end of string
            val varMatch = matchPrefix(remaining, variableLengthAiLabels.keys)
            if (varMatch != null) {
                val start = idx + varMatch.length
                val gsPos = input.indexOf(FNC1, start)
                val end = if (gsPos >= 0) gsPos else input.length
                val value = input.substring(start, end)
                if (value.isNotEmpty()) {
                    result += buildField(varMatch, value)
                }
                idx = if (gsPos >= 0) gsPos + 1 else input.length
                continue
            }

            // Unknown AI: consume to next FNC1 or abort safely
            val nextGs = input.indexOf(FNC1, idx)
            if (nextGs < 0) break
            idx = nextGs + 1
        }
        return result
    }

    private fun matchPrefix(text: String, keys: Set<String>): String? {
        for (len in listOf(4, 3, 2)) {
            if (text.length >= len) {
                val candidate = text.substring(0, len)
                if (candidate in keys) return candidate
            }
        }
        return null
    }

    private fun buildField(ai: String, value: String): Gs1Field {
        val label = fixedLengthAiSpecs[ai]?.first
            ?: variableLengthAiLabels[ai]
            ?: when {
                ai.startsWith("310") -> "Net Weight (kg)"
                ai.startsWith("320") -> "Net Weight (lb)"
                else -> "GS1 AI ($ai)"
            }
        val formatted = when (ai) {
            "11", "12", "13", "15", "16", "17" -> formatGs1Date(value)
            else -> if (ai.startsWith("310") && value.length == 6 && value.all { it.isDigit() }) {
                val dec = ai.getOrNull(3)?.digitToIntOrNull() ?: 0
                String.format(java.util.Locale.US, "%.${dec}f kg", value.toLong() / Math.pow(10.0, dec.toDouble()))
            } else {
                value
            }
        }
        return Gs1Field(ai = ai, label = label, value = value, formattedValue = formatted)
    }

    private fun formatGs1Date(yymmdd: String): String {
        if (yymmdd.length != 6 || !yymmdd.all { it.isDigit() }) return yymmdd
        val yy = yymmdd.substring(0, 2)
        val mm = yymmdd.substring(2, 4)
        val dd = yymmdd.substring(4, 6)
        return if (dd == "00") "20$yy-$mm" else "20$yy-$mm-$dd"
    }
}
