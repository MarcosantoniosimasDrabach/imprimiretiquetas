package com.example.data

import android.content.Context
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.tspl.LabelData
import com.example.tspl.MonochromeBitmap
import com.example.tspl.TsplConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "goldensky_tspl_prefs")

class PrinterPreferencesRepository(private val context: Context) {

    private object Keys {
        val TSPL_CONFIG_JSON = stringPreferencesKey("tspl_config_json")
        val ALIASES_JSON = stringPreferencesKey("bt_aliases_json")

        val LABEL_EMPRESA = stringPreferencesKey("label_empresa")
        val LABEL_MODELO = stringPreferencesKey("label_modelo")
        val LABEL_PECA = stringPreferencesKey("label_peca")
        val LABEL_EAN = stringPreferencesKey("label_ean")
        val LABEL_COM_LOGO = booleanPreferencesKey("label_com_logo")
        val LABEL_QTD_FILA = stringPreferencesKey("label_qtd_fila")

        val ACTIVE_BMP_B64 = stringPreferencesKey("active_bmp_b64")
        val ACTIVE_BMP_W = intPreferencesKey("active_bmp_w")
        val ACTIVE_BMP_H = intPreferencesKey("active_bmp_h")

        val BACKUP_BMP_B64 = stringPreferencesKey("backup_bmp_b64")
        val BACKUP_BMP_W = intPreferencesKey("backup_bmp_w")
        val BACKUP_BMP_H = intPreferencesKey("backup_bmp_h")
    }

    val tsplConfigFlow: Flow<TsplConfig> = context.dataStore.data.map { prefs ->
        decodeConfig(prefs[Keys.TSPL_CONFIG_JSON])
    }

    val deviceAliasesFlow: Flow<Map<String, String>> = context.dataStore.data.map { prefs ->
        decodeAliases(prefs[Keys.ALIASES_JSON])
    }

    val activeCustomBitmapFlow: Flow<MonochromeBitmap?> = context.dataStore.data.map { prefs ->
        val b64 = prefs[Keys.ACTIVE_BMP_B64] ?: return@map null
        val w = prefs[Keys.ACTIVE_BMP_W] ?: return@map null
        val h = prefs[Keys.ACTIVE_BMP_H] ?: return@map null
        runCatching {
            MonochromeBitmap(
                bytes = Base64.decode(b64, Base64.NO_WRAP),
                widthBytes = w,
                heightDots = h,
                isCustom = true
            )
        }.getOrNull()
    }

    val hasBackupBitmapFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        !prefs[Keys.BACKUP_BMP_B64].isNullOrEmpty()
    }

    suspend fun loadInitialLabelData(defaultLabel: LabelData): LabelData {
        val prefs = context.dataStore.data.first()
        return defaultLabel.copy(
            empresa = prefs[Keys.LABEL_EMPRESA] ?: defaultLabel.empresa,
            modelo = prefs[Keys.LABEL_MODELO] ?: defaultLabel.modelo,
            peca = prefs[Keys.LABEL_PECA] ?: defaultLabel.peca,
            ean = prefs[Keys.LABEL_EAN] ?: defaultLabel.ean,
            comLogo = prefs[Keys.LABEL_COM_LOGO] ?: defaultLabel.comLogo,
            qtdFila = prefs[Keys.LABEL_QTD_FILA] ?: defaultLabel.qtdFila
        )
    }

    suspend fun saveLabelData(label: LabelData) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LABEL_EMPRESA] = label.empresa
            prefs[Keys.LABEL_MODELO] = label.modelo
            prefs[Keys.LABEL_PECA] = label.peca
            prefs[Keys.LABEL_EAN] = label.ean
            prefs[Keys.LABEL_COM_LOGO] = label.comLogo
            prefs[Keys.LABEL_QTD_FILA] = label.qtdFila
        }
    }

    suspend fun saveTsplConfig(config: TsplConfig) {
        context.dataStore.edit { prefs ->
            prefs[Keys.TSPL_CONFIG_JSON] = encodeConfig(config)
        }
    }

    suspend fun saveDeviceAlias(address: String, alias: String) {
        context.dataStore.edit { prefs ->
            val current = decodeAliases(prefs[Keys.ALIASES_JSON]).toMutableMap()
            current[address] = alias
            prefs[Keys.ALIASES_JSON] = JSONObject(current as Map<*, *>).toString()
        }
    }

    suspend fun clearAllDeviceAliases() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.ALIASES_JSON)
        }
    }

    suspend fun saveCustomBitmapWithBackup(bitmap: MonochromeBitmap) {
        context.dataStore.edit { prefs ->
            val prevB64 = prefs[Keys.ACTIVE_BMP_B64]
            val prevW = prefs[Keys.ACTIVE_BMP_W]
            val prevH = prefs[Keys.ACTIVE_BMP_H]
            if (!prevB64.isNullOrEmpty() && prevW != null && prevH != null) {
                prefs[Keys.BACKUP_BMP_B64] = prevB64
                prefs[Keys.BACKUP_BMP_W] = prevW
                prefs[Keys.BACKUP_BMP_H] = prevH
            } else {
                // Mark backup as "default logo" sentinel so restoring reverts cleanly
                prefs[Keys.BACKUP_BMP_B64] = "__DEFAULT__"
                prefs[Keys.BACKUP_BMP_W] = 16
                prefs[Keys.BACKUP_BMP_H] = 128
            }

            prefs[Keys.ACTIVE_BMP_B64] = Base64.encodeToString(bitmap.bytes, Base64.NO_WRAP)
            prefs[Keys.ACTIVE_BMP_W] = bitmap.widthBytes
            prefs[Keys.ACTIVE_BMP_H] = bitmap.heightDots
        }
    }

    suspend fun restoreBackupBitmap(): Result<Unit> {
        var restored = false
        context.dataStore.edit { prefs ->
            val backupB64 = prefs[Keys.BACKUP_BMP_B64]
            val backupW = prefs[Keys.BACKUP_BMP_W]
            val backupH = prefs[Keys.BACKUP_BMP_H]
            if (backupB64.isNullOrEmpty()) {
                restored = false
                return@edit
            }
            if (backupB64 == "__DEFAULT__") {
                prefs.remove(Keys.ACTIVE_BMP_B64)
                prefs.remove(Keys.ACTIVE_BMP_W)
                prefs.remove(Keys.ACTIVE_BMP_H)
            } else if (backupW != null && backupH != null) {
                prefs[Keys.ACTIVE_BMP_B64] = backupB64
                prefs[Keys.ACTIVE_BMP_W] = backupW
                prefs[Keys.ACTIVE_BMP_H] = backupH
            }
            restored = true
        }
        return if (restored) {
            Result.success(Unit)
        } else {
            Result.failure(IllegalStateException("Nenhum backup anterior encontrado."))
        }
    }

    private fun encodeConfig(c: TsplConfig): String {
        return JSONObject().apply {
            put("sizeW", c.sizeW)
            put("sizeH", c.sizeH)
            put("gapMm", c.gapMm)
            put("gapOffset", c.gapOffset)
            put("direction", c.direction)
            put("empX", c.empX)
            put("empY", c.empY)
            put("fontEmp", c.fontEmp)
            put("modX", c.modX)
            put("modY", c.modY)
            put("fontMod", c.fontMod)
            put("pecaX", c.pecaX)
            put("pecaY", c.pecaY)
            put("fontPeca", c.fontPeca)
            put("dataX", c.dataX)
            put("dataY", c.dataY)
            put("fontData", c.fontData)
            put("bmpX", c.bmpX)
            put("bmpY", c.bmpY)
            put("bmpW", c.bmpW)
            put("bmpH", c.bmpH)
            put("bmpMode", c.bmpMode)
            put("barX", c.barX)
            put("barY", c.barY)
            put("barType", c.barType)
            put("barH", c.barH)
            put("barRead", c.barRead)
            put("barNarrow", c.barNarrow)
            put("barWide", c.barWide)
            put("barWide2", c.barWide2)
            put("copies", c.copies)
        }.toString()
    }

    private fun decodeConfig(jsonStr: String?): TsplConfig {
        if (jsonStr.isNullOrBlank()) return TsplConfig.DEFAULT
        return runCatching {
            val j = JSONObject(jsonStr)
            val d = TsplConfig.DEFAULT
            TsplConfig(
                sizeW = j.optString("sizeW", d.sizeW),
                sizeH = j.optString("sizeH", d.sizeH),
                gapMm = j.optString("gapMm", d.gapMm),
                gapOffset = j.optString("gapOffset", d.gapOffset),
                direction = j.optString("direction", d.direction),
                empX = j.optString("empX", d.empX),
                empY = j.optString("empY", d.empY),
                fontEmp = j.optString("fontEmp", d.fontEmp),
                modX = j.optString("modX", d.modX),
                modY = j.optString("modY", d.modY),
                fontMod = j.optString("fontMod", d.fontMod),
                pecaX = j.optString("pecaX", d.pecaX),
                pecaY = j.optString("pecaY", d.pecaY),
                fontPeca = j.optString("fontPeca", d.fontPeca),
                dataX = j.optString("dataX", d.dataX),
                dataY = j.optString("dataY", d.dataY),
                fontData = j.optString("fontData", d.fontData),
                bmpX = j.optString("bmpX", d.bmpX),
                bmpY = j.optString("bmpY", d.bmpY),
                bmpW = j.optString("bmpW", d.bmpW),
                bmpH = j.optString("bmpH", d.bmpH),
                bmpMode = j.optString("bmpMode", d.bmpMode),
                barX = j.optString("barX", d.barX),
                barY = j.optString("barY", d.barY),
                barType = j.optString("barType", d.barType),
                barH = j.optString("barH", d.barH),
                barRead = j.optString("barRead", d.barRead),
                barNarrow = j.optString("barNarrow", d.barNarrow),
                barWide = j.optString("barWide", d.barWide),
                barWide2 = j.optString("barWide2", d.barWide2),
                copies = j.optString("copies", d.copies)
            )
        }.getOrDefault(TsplConfig.DEFAULT)
    }

    private fun decodeAliases(jsonStr: String?): Map<String, String> {
        if (jsonStr.isNullOrBlank()) return emptyMap()
        return runCatching {
            val j = JSONObject(jsonStr)
            val map = mutableMapOf<String, String>()
            val keys = j.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = j.optString(k, "")
            }
            map
        }.getOrDefault(emptyMap())
    }
}
