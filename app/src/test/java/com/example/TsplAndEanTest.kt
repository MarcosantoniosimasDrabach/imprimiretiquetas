package com.example

import com.example.barcode.BarcodeStatus
import com.example.barcode.Ean13Encoder
import com.example.tspl.LabelData
import com.example.tspl.TsplCommandBuilder
import com.example.tspl.TsplConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TsplAndEanTest {

    @Test
    fun ean13CheckDigitAndBits_matchStandard() {
        val analysis = Ean13Encoder.analyze("9767809879602")
        assertEquals(BarcodeStatus.VALID, analysis.status)
        assertEquals("976780987960", analysis.digits)
        assertNotNull(analysis.bits)
        assertEquals(95, analysis.bits!!.length)
    }

    @Test
    fun tsplPrintCommand_containsExpectedHeadersAndBinaryBitmap() {
        val label = LabelData(
            empresa = "Drabatec Service",
            modelo = "Fab:LG",
            peca = "Mod:WD5245RA",
            data = "Data:08.12.2026",
            ean = "9767809879602",
            comLogo = true
        )
        val bmp = TsplCommandBuilder.createDefaultLogoBitmap()
        val result = TsplCommandBuilder.buildPrintCommand(label, TsplConfig.DEFAULT, bmp, 1)
        assertTrue(result.isSuccess)
        val bytes = result.getOrThrow()
        val ascii = String(bytes, Charsets.US_ASCII)
        assertTrue(ascii.contains("SIZE 50 mm, 38 mm\r\n"))
        assertTrue(ascii.contains("GAP 3 mm, 0 mm\r\n"))
        assertTrue(ascii.contains("BITMAP 280,24,15,128,0,"))
        assertTrue(ascii.contains("BARCODE 14,126,\"EAN13\",60,1,0,2,2,\"976780987960\"\r\n"))
        assertTrue(ascii.contains("PRINT 1,1\r\n"))
    }
}
