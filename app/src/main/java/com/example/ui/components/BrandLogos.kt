package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.PaymentMethod
import com.example.model.SimNetwork
import com.example.ui.theme.EasyPaisaGreen
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.JazzCashGold
import com.example.ui.theme.JazzCashRed
import com.example.ui.theme.JazzGold
import com.example.ui.theme.JazzRed
import com.example.ui.theme.ScomEmerald
import com.example.ui.theme.TelenorCyan
import com.example.ui.theme.UfoneOrange
import com.example.ui.theme.ZongLime
import com.example.ui.theme.ZongMagenta

@Composable
fun SimNetworkLogo(
    network: SimNetwork,
    size: Dp = 42.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(
                brush = Brush.linearGradient(
                    colors = when (network) {
                        SimNetwork.JAZZ -> listOf(JazzRed, Color(0xFF991B1B))
                        SimNetwork.ZONG -> listOf(ZongLime, Color(0xFF4D7C0F))
                        SimNetwork.UFONE -> listOf(UfoneOrange, Color(0xFFC2410C))
                        SimNetwork.TELENOR -> listOf(TelenorCyan, Color(0xFF0369A1))
                        SimNetwork.SCOM -> listOf(ScomEmerald, Color(0xFF064E3B))
                    }
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            when (network) {
                SimNetwork.JAZZ -> {
                    drawCircle(
                        color = JazzGold.copy(alpha = 0.28f),
                        radius = this.size.minDimension * 0.42f,
                        center = Offset(this.size.width * 0.85f, this.size.height * 0.18f)
                    )
                }
                SimNetwork.ZONG -> {
                    drawCircle(
                        color = ZongMagenta.copy(alpha = 0.35f),
                        radius = this.size.minDimension * 0.36f,
                        center = Offset(this.size.width * 0.8f, this.size.height * 0.8f)
                    )
                }
                SimNetwork.UFONE -> {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.18f),
                        radius = this.size.minDimension * 0.48f,
                        center = Offset(this.size.width * 0.18f, this.size.height * 0.85f)
                    )
                }
                SimNetwork.TELENOR -> {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.22f),
                        radius = this.size.minDimension * 0.35f,
                        center = Offset(this.size.width * 0.82f, this.size.height * 0.2f)
                    )
                }
                SimNetwork.SCOM -> {
                    drawCircle(
                        color = JazzGold.copy(alpha = 0.25f),
                        radius = this.size.minDimension * 0.38f,
                        center = Offset(this.size.width * 0.82f, this.size.height * 0.82f)
                    )
                }
            }
        }
        val shortLabel = when (network) {
            SimNetwork.JAZZ -> "JAZZ"
            SimNetwork.ZONG -> "ZONG"
            SimNetwork.UFONE -> "U"
            SimNetwork.TELENOR -> "T"
            SimNetwork.SCOM -> "SCOM"
        }
        Text(
            text = shortLabel,
            color = Color.White,
            fontWeight = FontWeight.ExtraBold,
            fontSize = when (shortLabel.length) {
                1 -> (size.value * 0.46f).sp
                else -> (size.value * 0.24f).sp
            }
        )
    }
}

@Composable
fun PaymentMethodLogo(
    method: PaymentMethod,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    val bgBrush = when (method) {
        PaymentMethod.EASYPAISA -> Brush.linearGradient(listOf(EasyPaisaGreen, Color(0xFF047857)))
        PaymentMethod.JAZZCASH -> Brush.linearGradient(listOf(JazzCashRed, Color(0xFF881337)))
        PaymentMethod.WALLET -> Brush.linearGradient(listOf(EmeraldPrimary, Color(0xFF064E3B)))
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bgBrush),
        contentAlignment = Alignment.Center
    ) {
        if (method == PaymentMethod.JAZZCASH) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(
                    color = JazzCashGold.copy(alpha = 0.35f),
                    radius = this.size.minDimension * 0.3f,
                    center = Offset(this.size.width * 0.8f, this.size.height * 0.25f)
                )
            }
        }
        val code = when (method) {
            PaymentMethod.EASYPAISA -> "EP"
            PaymentMethod.JAZZCASH -> "JC"
            PaymentMethod.WALLET -> "PKR"
        }
        Text(
            text = code,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.32f).sp
        )
    }
}
