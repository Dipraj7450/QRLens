package com.qrlens.dip.barcode

data class ChecksumValidationResult(
    val isApplicable: Boolean,
    val isValid: Boolean,
    val expectedCheckDigit: Int? = null,
    val message: String = ""
)

/**
 * GS1 / Mod-10 check-digit calculator and validator for EAN-8, EAN-13, UPC-A, UPC-E, and ITF-14.
 */
object BarcodeChecksumValidator {

    fun validate(code: String, format: BarcodeFormatType): ChecksumValidationResult {
        val trimmed = code.trim()
        return when (format) {
            BarcodeFormatType.EAN_8 -> validateMod10(trimmed, expectedLength = 8, label = "EAN-8")
            BarcodeFormatType.EAN_13 -> validateMod10(trimmed, expectedLength = 13, label = "EAN-13")
            BarcodeFormatType.UPC_A -> validateMod10(trimmed, expectedLength = 12, label = "UPC-A")
            BarcodeFormatType.UPC_E -> validateUpcE(trimmed)
            BarcodeFormatType.ITF -> {
                if (trimmed.length == 14 && trimmed.all { it.isDigit() }) {
                    validateMod10(trimmed, expectedLength = 14, label = "ITF-14")
                } else {
                    val even = trimmed.isNotEmpty() && trimmed.all { it.isDigit() } && trimmed.length % 2 == 0
                    ChecksumValidationResult(
                        isApplicable = true,
                        isValid = even,
                        message = if (even) "Valid even-length ITF digits" else "ITF requires an even number of digits"
                    )
                }
            }
            else -> ChecksumValidationResult(isApplicable = false, isValid = true)
        }
    }

    fun computeMod10CheckDigit(dataDigitsWithoutCheck: String): Int? {
        if (dataDigitsWithoutCheck.isEmpty() || !dataDigitsWithoutCheck.all { it.isDigit() }) return null
        var sum = 0
        val len = dataDigitsWithoutCheck.length
        for (i in 0 until len) {
            val digit = dataDigitsWithoutCheck[len - 1 - i] - '0'
            val weight = if (i % 2 == 0) 3 else 1
            sum += digit * weight
        }
        return (10 - (sum % 10)) % 10
    }

    fun expandUpcEToUpcA(upcE: String): String? {
        if (upcE.length !in listOf(7, 8) || !upcE.all { it.isDigit() }) return null
        val numberSystem = if (upcE.length == 8) upcE[0] else '0'
        if (numberSystem != '0' && numberSystem != '1') return null
        val body = if (upcE.length == 8) upcE.substring(1, 7) else upcE.substring(0, 6)
        val d1 = body[0]
        val d2 = body[1]
        val d3 = body[2]
        val d4 = body[3]
        val d5 = body[4]
        val d6 = body[5]
        val base11 = when (d6) {
            '0', '1', '2' -> "$numberSystem$d1$d2${d6}0000$d3$d4$d5"
            '3' -> "$numberSystem$d1$d2$d3" + "00000$d4$d5"
            '4' -> "$numberSystem$d1$d2$d3$d4" + "00000$d5"
            else -> "$numberSystem$d1$d2$d3$d4$d5" + "0000$d6"
        }
        val check = computeMod10CheckDigit(base11) ?: return null
        return "$base11$check"
    }

    private fun validateMod10(code: String, expectedLength: Int, label: String): ChecksumValidationResult {
        if (code.length != expectedLength || !code.all { it.isDigit() }) {
            return ChecksumValidationResult(
                isApplicable = true,
                isValid = false,
                message = "$label must be $expectedLength digits"
            )
        }
        val expected = computeMod10CheckDigit(code.dropLast(1))
        val actual = code.last() - '0'
        val valid = expected == actual
        return ChecksumValidationResult(
            isApplicable = true,
            isValid = valid,
            expectedCheckDigit = expected,
            message = if (valid) "$label check digit valid ($actual)" else "Invalid check digit: expected $expected, found $actual"
        )
    }

    private fun validateUpcE(code: String): ChecksumValidationResult {
        if (code.length != 8 || !code.all { it.isDigit() }) {
            return ChecksumValidationResult(
                isApplicable = true,
                isValid = false,
                message = "UPC-E must be 8 digits"
            )
        }
        val expanded = expandUpcEToUpcA(code) ?: return ChecksumValidationResult(
            isApplicable = true,
            isValid = false,
            message = "UPC-E must start with 0 or 1"
        )
        val expected = expanded.last() - '0'
        val actual = code.last() - '0'
        val valid = expected == actual
        return ChecksumValidationResult(
            isApplicable = true,
            isValid = valid,
            expectedCheckDigit = expected,
            message = if (valid) "UPC-E check digit valid ($actual)" else "Invalid UPC-E check digit: expected $expected"
        )
    }
}
