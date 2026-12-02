package com.example.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.JazzGold
import com.example.ui.theme.JazzRed
import com.example.ui.theme.ScomEmerald
import com.example.ui.theme.TelenorCyan
import com.example.ui.theme.UfoneOrange
import com.example.ui.theme.ZongLime
import com.example.ui.theme.ZongMagenta

enum class SimNetwork(
    val code: String,
    val displayName: String,
    val urduName: String,
    val primaryColor: Color,
    val secondaryColor: Color,
    val prefixSummary: String
) {
    JAZZ(
        code = "JAZZ",
        displayName = "Jazz",
        urduName = "جاز",
        primaryColor = JazzRed,
        secondaryColor = JazzGold,
        prefixSummary = "0300–0309, 0320–0329"
    ),
    ZONG(
        code = "ZONG",
        displayName = "Zong 4G",
        urduName = "زونگ 4G",
        primaryColor = ZongLime,
        secondaryColor = ZongMagenta,
        prefixSummary = "0310–0319"
    ),
    UFONE(
        code = "UFONE",
        displayName = "Ufone",
        urduName = "یوفون",
        primaryColor = UfoneOrange,
        secondaryColor = Color(0xFF1F2937),
        prefixSummary = "0330–0339"
    ),
    TELENOR(
        code = "TELENOR",
        displayName = "Telenor",
        urduName = "ٹیلی نار",
        primaryColor = TelenorCyan,
        secondaryColor = Color(0xFF005596),
        prefixSummary = "0340–0349"
    ),
    SCOM(
        code = "SCOM",
        displayName = "SCOM",
        urduName = "ایس کام",
        primaryColor = ScomEmerald,
        secondaryColor = Color(0xFFD4A017),
        prefixSummary = "0355"
    );

    companion object {
        fun fromCode(code: String?): SimNetwork? =
            entries.firstOrNull { it.name.equals(code, ignoreCase = true) }
    }
}

object PakistanSimDetector {

    /**
     * Normalizes inputs like "+92 300 1234567", "923001234567", or "0300-1234567" to "03XXXXXXXXX".
     */
    fun normalizePhone(rawInput: String): String {
        val digits = rawInput.filter { it.isDigit() }
        return when {
            digits.startsWith("923") && digits.length >= 12 -> "0" + digits.substring(2).take(10)
            digits.startsWith("03") -> digits.take(11)
            digits.startsWith("3") && digits.length <= 10 -> "0$digits".take(11)
            else -> digits.take(11)
        }
    }

    fun isValidPakistaniMobile(normalized: String): Boolean {
        return normalized.matches(Regex("^03[0-9]{9}$"))
    }

    fun formatDisplay(normalized: String): String {
        return if (normalized.length > 4) {
            "${normalized.substring(0, 4)}-${normalized.substring(4)}"
        } else {
            normalized
        }
    }

    /**
     * Detects original Pakistani SIM network based on PTA 4-digit prefix allocation.
     */
    fun detectNetwork(rawInput: String): SimNetwork? {
        val normalized = normalizePhone(rawInput)
        if (normalized.length < 4 || !normalized.startsWith("03")) return null
        val prefix4 = normalized.substring(0, 4)
        return when {
            prefix4 == "0355" -> SimNetwork.SCOM
            prefix4.startsWith("030") || prefix4.startsWith("032") -> SimNetwork.JAZZ
            prefix4.startsWith("031") -> SimNetwork.ZONG
            prefix4.startsWith("033") -> SimNetwork.UFONE
            prefix4.startsWith("034") -> SimNetwork.TELENOR
            else -> null
        }
    }
}
