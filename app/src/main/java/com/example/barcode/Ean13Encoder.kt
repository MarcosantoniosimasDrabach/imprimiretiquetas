package com.example.barcode

enum class BarcodeStatus {
    EMPTY,
    VALID,
    INVALID,
    GENERIC
}

data class BarcodeAnalysis(
    val bits: String?,
    val digits: String,
    val status: BarcodeStatus,
    val message: String
)

object Ean13Encoder {
    private val EAN_L = arrayOf(
        "0001101", "0011001", "0010011", "0111101", "0100011",
        "0110001", "0101111", "0111011", "0110111", "0001011"
    )
    private val EAN_G = arrayOf(
        "0100111", "0110011", "0011011", "0100001", "0011101",
        "0111001", "0000101", "0010001", "0001001", "0010111"
    )
    private val EAN_R = arrayOf(
        "1110010", "1100110", "1101100", "1000010", "1011100",
        "1001110", "1010000", "1000100", "1001000", "1110100"
    )
    private val EAN_PARITY = arrayOf(
        "LLLLLL", "LLGLGG", "LLGGLG", "LLGGGL", "LGLLGG",
        "LGGLLG", "LGGGLL", "LGLGLG", "LGLGGL", "LGGLGL"
    )

    fun calculateCheckDigit(digits12: String): Int {
        var sum = 0
        for (i in 0 until 12) {
            val d = digits12[i].digitToInt()
            sum += d * if (i % 2 == 0) 1 else 3
        }
        return (10 - (sum % 10)) % 10
    }

    private fun prepareEan12(code: String): Triple<String, BarcodeStatus, String> {
        var raw = code.filter { it.isDigit() }
        if (raw.length > 13) raw = raw.substring(0, 13)
        if (raw.isEmpty()) return Triple("", BarcodeStatus.EMPTY, "Sem código")
        if (raw.length == 13) {
            val expected = calculateCheckDigit(raw.substring(0, 12))
            val actual = raw[12].digitToInt()
            return if (actual != expected) {
                Triple(
                    raw.substring(0, 12),
                    BarcodeStatus.INVALID,
                    "EAN-13 inválido (verificador deveria ser $expected)"
                )
            } else {
                Triple(raw.substring(0, 12), BarcodeStatus.VALID, "EAN-13 válido")
            }
        }
        if (raw.length == 12) {
            return Triple(raw, BarcodeStatus.VALID, "EAN-13 válido (12 dígitos)")
        }
        return Triple(
            raw,
            BarcodeStatus.GENERIC,
            "Código genérico (${raw.length} dígitos, não padronizado)"
        )
    }

    private fun bitsEan13(digits12: String): String {
        val dig13 = digits12 + calculateCheckDigit(digits12)
        val first = dig13[0].digitToInt()
        val parity = EAN_PARITY[first]
        val sb = StringBuilder(95)
        sb.append("101")
        for (i in 0 until 6) {
            val d = dig13[i + 1].digitToInt()
            sb.append(if (parity[i] == 'L') EAN_L[d] else EAN_G[d])
        }
        sb.append("01010")
        for (i in 0 until 6) {
            val d = dig13[i + 7].digitToInt()
            sb.append(EAN_R[d])
        }
        sb.append("101")
        return sb.toString()
    }

    fun analyze(code: String): BarcodeAnalysis {
        val (digits, status, msg) = prepareEan12(code)
        return when (status) {
            BarcodeStatus.EMPTY -> BarcodeAnalysis(null, "", BarcodeStatus.EMPTY, msg)
            BarcodeStatus.VALID -> BarcodeAnalysis(bitsEan13(digits), digits, BarcodeStatus.VALID, msg)
            BarcodeStatus.INVALID -> BarcodeAnalysis(null, digits, BarcodeStatus.INVALID, msg)
            BarcodeStatus.GENERIC -> {
                val sb = StringBuilder()
                sb.append("11110")
                for (ch in digits) {
                    val width = maxOf(1, ch.digitToInt() + 1)
                    repeat(width) { sb.append('1') }
                    sb.append('0')
                }
                sb.append("01111")
                BarcodeAnalysis(sb.toString(), digits, BarcodeStatus.GENERIC, msg)
            }
        }
    }
}
