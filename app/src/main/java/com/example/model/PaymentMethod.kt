package com.example.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.EasyPaisaGreen
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.JazzCashRed

enum class PaymentMethod(
    val code: String,
    val displayName: String,
    val urduName: String,
    val brandColor: Color
) {
    EASYPAISA(
        code = "EASYPAISA",
        displayName = "EasyPaisa",
        urduName = "ایزی پیسہ",
        brandColor = EasyPaisaGreen
    ),
    JAZZCASH(
        code = "JAZZCASH",
        displayName = "JazzCash",
        urduName = "جاز کیش",
        brandColor = JazzCashRed
    ),
    WALLET(
        code = "WALLET",
        displayName = "Agent Wallet",
        urduName = "ایجنٹ والیٹ",
        brandColor = EmeraldPrimary
    );

    companion object {
        fun fromCode(code: String?): PaymentMethod =
            entries.firstOrNull { it.name.equals(code, ignoreCase = true) } ?: EASYPAISA
    }
}
