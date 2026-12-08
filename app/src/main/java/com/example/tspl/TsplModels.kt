package com.example.tspl

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class TsplConfig(
    val sizeW: String = "50",
    val sizeH: String = "40",
    val gapMm: String = "3",
    val gapOffset: String = "0",
    val direction: String = "0",
    val empX: String = "14",
    val empY: String = "12",
    val fontEmp: String = "2",
    val modX: String = "14",
    val modY: String = "40",
    val fontMod: String = "2",
    val pecaX: String = "14",
    val pecaY: String = "66",
    val fontPeca: String = "2",
    val dataX: String = "14",
    val dataY: String = "92",
    val fontData: String = "2",
    val bmpX: String = "280",
    val bmpY: String = "24",
    val bmpW: String = "16",
    val bmpH: String = "128",
    val bmpMode: String = "0",
    val barX: String = "14",
    val barY: String = "126",
    val barType: String = "EAN13",
    val barH: String = "60",
    val barRead: String = "1",
    val barNarrow: String = "0",
    val barWide: String = "2",
    val barWide2: String = "2",
    val copies: String = "1"
) {
    companion object {
        val DEFAULT = TsplConfig()
    }
}

data class LabelData(
    val empresa: String = "Drabatec Service Assistencia",
    val modelo: String = "Fab:LG",
    val peca: String = "Mod:WD5245RA",
    val data: String = "Data:${SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date())}",
    val ean: String = "9767809879602",
    val comLogo: Boolean = true,
    val qtdFila: String = "1"
)

data class MonochromeBitmap(
    val bytes: ByteArray,
    val widthBytes: Int,
    val heightDots: Int,
    val isCustom: Boolean = false
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MonochromeBitmap) return false
        return widthBytes == other.widthBytes &&
            heightDots == other.heightDots &&
            isCustom == other.isCustom &&
            bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int {
        var result = bytes.contentHashCode()
        result = 31 * result + widthBytes
        result = 31 * result + heightDots
        result = 31 * result + isCustom.hashCode()
        return result
    }
}
