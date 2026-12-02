package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.localization.AppLanguage
import com.example.localization.LocalAppLanguage
import com.example.localization.LocalStrings
import com.example.model.DefaultNetworkConfigs
import com.example.model.NetworkConfig
import com.example.model.PakistanSimDetector
import com.example.model.PaymentMethod
import com.example.model.RechargeTransaction
import com.example.model.SimNetwork
import com.example.model.UserProfile
import com.example.ui.components.PaymentMethodLogo
import com.example.ui.components.SimNetworkLogo
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import java.util.Locale
import kotlin.math.roundToInt

private val QUICK_LOAD_AMOUNTS = listOf(50L, 100L, 200L, 300L, 500L, 1000L)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LoadScreen(
    userProfile: UserProfile?,
    networkConfigs: List<NetworkConfig>,
    recentRecharges: List<RechargeTransaction>,
    isLiveGatewayConfigured: Boolean,
    isProcessing: Boolean,
    actionError: String?,
    onProceedToOtp: (
        mobileNumber: String,
        selectedNetwork: SimNetwork,
        amountPkr: Long,
        paymentMethod: PaymentMethod,
        paymentAccount: String,
        resetForm: () -> Unit
    ) -> Unit,
    onClearError: () -> Unit
) {
    val strings = LocalStrings.current
    val language = LocalAppLanguage.current

    var rawMobile by rememberSaveable { mutableStateOf("") }
    var selectedNetwork by rememberSaveable { mutableStateOf(SimNetwork.JAZZ) }
    var userManuallyOverrode by rememberSaveable { mutableStateOf(false) }
    var selectedQuickAmount by rememberSaveable { mutableStateOf<Long?>(100L) }
    var customAmountText by rememberSaveable { mutableStateOf("") }
    var selectedPayment by rememberSaveable { mutableStateOf(PaymentMethod.EASYPAISA) }
    var paymentAccount by rememberSaveable { mutableStateOf(userProfile?.phoneNumber ?: "") }
    var localValidationError by rememberSaveable { mutableStateOf<String?>(null) }

    val normalizedMobile = remember(rawMobile) { PakistanSimDetector.normalizePhone(rawMobile) }
    val detectedNetwork = remember(normalizedMobile) { PakistanSimDetector.detectNetwork(normalizedMobile) }

    LaunchedEffect(detectedNetwork, rawMobile) {
        if (detectedNetwork != null && !userManuallyOverrode) {
            selectedNetwork = detectedNetwork
        }
        if (normalizedMobile.length < 4) {
            userManuallyOverrode = false
        }
    }

    LaunchedEffect(userProfile?.phoneNumber) {
        val phone = userProfile?.phoneNumber
        if (paymentAccount.isBlank() && !phone.isNullOrBlank()) {
            paymentAccount = phone
        }
    }

    val activeConfig = remember(networkConfigs, selectedNetwork) {
        networkConfigs.firstOrNull { it.networkCode == selectedNetwork.code }
            ?: DefaultNetworkConfigs.defaults.first { it.networkCode == selectedNetwork.code }
    }

    val effectiveAmount = remember(selectedQuickAmount, customAmountText) {
        if (customAmountText.isNotBlank()) customAmountText.toLongOrNull() ?: 0L
        else selectedQuickAmount ?: 0L
    }

    val totalCommissionPct = remember(activeConfig, userProfile) {
        (activeConfig.commissionPercent + (userProfile?.customCommissionBonus ?: 0.0)).coerceIn(0.0, 20.0)
    }
    val estCommissionPkr = remember(effectiveAmount, totalCommissionPct) {
        ((effectiveAmount * totalCommissionPct / 100.0) * 100.0).roundToInt() / 100.0
    }

    val todaySuccessLoad = remember(recentRecharges) {
        val cal = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        recentRecharges
            .filter { it.status == "SUCCESS" && (it.createdAt?.toDate()?.time ?: 0L) >= cal.timeInMillis }
            .sumOf { it.amountPkr }
    }
    val totalEarnedCommission = remember(recentRecharges) {
        recentRecharges.filter { it.status == "SUCCESS" }.sumOf { it.commissionPkr }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Wallet & KPI Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_fintech),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(EmeraldDeep.copy(alpha = 0.92f), EmeraldDeep.copy(alpha = 0.78f))
                            )
                        )
                )
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = strings.walletBalance,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                            Text(
                                text = "Rs. ${String.format(Locale.US, "%,.0f", userProfile?.walletBalancePkr ?: 0.0)}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.16f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Security,
                                    contentDescription = null,
                                    tint = Color(0xFFFBBF24),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "OTP Protected",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.14f),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = strings.todayLoad,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                                Text(
                                    text = "Rs. $todaySuccessLoad",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.14f),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = strings.totalCommission,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                                Text(
                                    text = "Rs. ${String.format(Locale.US, "%.2f", totalEarnedCommission)}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFA7F3D0)
                                )
                            }
                        }
                    }
                }
            }

            // Telecom API Mode Notice
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = if (isLiveGatewayConfigured) StatusSuccess.copy(alpha = 0.12f) else MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isLiveGatewayConfigured) Icons.Default.CheckCircle else Icons.Default.Info,
                        contentDescription = null,
                        tint = if (isLiveGatewayConfigured) StatusSuccess else MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (isLiveGatewayConfigured) strings.liveGatewayNotice else strings.sandboxNoticeTitle,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (isLiveGatewayConfigured) StatusSuccess else MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        if (!isLiveGatewayConfigured) {
                            Text(
                                text = strings.sandboxNoticeBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }
            }

            // Step 1: Mobile Number + Auto SIM Detect
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.mobileNumberLabel,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        AnimatedVisibility(visible = detectedNetwork != null) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (detectedNetwork != selectedNetwork) strings.portedNetworkHint
                                        else "${strings.autoDetected}: ${detectedNetwork?.displayName ?: ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = rawMobile,
                        onValueChange = { input ->
                            onClearError()
                            localValidationError = null
                            val clean = input.filter { it.isDigit() || it == '+' || it == '-' || it == ' ' }
                            if (clean.length <= 15) {
                                rawMobile = clean
                            }
                        },
                        placeholder = { Text(strings.mobileNumberHint) },
                        leadingIcon = {
                            Icon(Icons.Default.PhoneAndroid, contentDescription = strings.mobileNumberLabel)
                        },
                        trailingIcon = {
                            SimNetworkLogo(network = selectedNetwork, size = 32.dp)
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        textStyle = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mobile_number_input")
                    )

                    Text(
                        text = strings.selectNetwork,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // All 5 SIM Network Selector Tiles
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SimNetwork.entries.forEach { net ->
                            val cfg = networkConfigs.firstOrNull { it.networkCode == net.code }
                            val isSelected = selectedNetwork == net
                            val isEnabled = cfg?.active ?: true
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) net.primaryColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) net.primaryColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable(enabled = isEnabled) {
                                        selectedNetwork = net
                                        userManuallyOverrode = detectedNetwork != null && detectedNetwork != net
                                    }
                                    .testTag("network_card_${net.code.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SimNetworkLogo(network = net, size = 30.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = if (language == AppLanguage.UR) net.urduName else net.displayName,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (isEnabled) "${cfg?.commissionPercent ?: 2.5}%" else "Paused",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isEnabled) MaterialTheme.colorScheme.onSurfaceVariant else StatusError
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Step 2: Load Amount Selection (Rs. 50, 100, 200, 300, 500, 1000 + Custom)
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = strings.selectAmount,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QUICK_LOAD_AMOUNTS.forEach { amt ->
                            val isSelected = selectedQuickAmount == amt && customAmountText.isBlank()
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedQuickAmount = amt
                                    customAmountText = ""
                                    localValidationError = null
                                },
                                label = {
                                    Text(
                                        text = "Rs. $amt",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.testTag("amount_chip_$amt")
                            )
                        }
                    }

                    OutlinedTextField(
                        value = customAmountText,
                        onValueChange = { input ->
                            val digits = input.filter(Char::isDigit).take(5)
                            customAmountText = digits
                            if (digits.isNotBlank()) selectedQuickAmount = null
                            localValidationError = null
                        },
                        label = { Text(strings.customAmountLabel) },
                        prefix = { Text("Rs. ", fontWeight = FontWeight.Bold) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_amount_input")
                    )
                }
            }

            // Step 3: Payment Integration (EasyPaisa, JazzCash, Agent Wallet)
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = strings.paymentMethodLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PaymentMethod.entries.forEach { method ->
                            val selected = selectedPayment == method
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = if (selected) method.brandColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(MaterialTheme.shapes.medium)
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) method.brandColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                        shape = MaterialTheme.shapes.medium
                                    )
                                    .clickable {
                                        selectedPayment = method
                                        localValidationError = null
                                    }
                                    .testTag("payment_method_${method.code.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    PaymentMethodLogo(method = method, size = 32.dp)
                                    Text(
                                        text = if (language == AppLanguage.UR) method.urduName else method.displayName,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    if (selectedPayment != PaymentMethod.WALLET) {
                        OutlinedTextField(
                            value = paymentAccount,
                            onValueChange = { input ->
                                localValidationError = null
                                paymentAccount = input.filter { it.isDigit() || it == '-' || it == '+' }.take(15)
                            },
                            label = { Text("${selectedPayment.displayName} ${strings.paymentAccountLabel}") },
                            placeholder = { Text(strings.paymentAccountHint) },
                            leadingIcon = {
                                Icon(Icons.Default.AccountBalanceWallet, contentDescription = null)
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("payment_account_input")
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(strings.commissionEarned, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "+ Rs. ${String.format(Locale.US, "%.2f", estCommissionPkr)} (${String.format(Locale.US, "%.1f", totalCommissionPct)}%)",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = StatusSuccess
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(strings.netPayable, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Rs. $effectiveAmount",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    val combinedError = localValidationError ?: actionError
                    if (!combinedError.isNullOrBlank()) {
                        Text(
                            text = combinedError,
                            color = StatusError,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Button(
                        onClick = {
                            onClearError()
                            if (userProfile?.status == "SUSPENDED") {
                                localValidationError = strings.accountSuspendedError
                                return@Button
                            }
                            if (!activeConfig.active) {
                                localValidationError = strings.networkDisabledError
                                return@Button
                            }
                            if (!PakistanSimDetector.isValidPakistaniMobile(normalizedMobile)) {
                                localValidationError = strings.invalidMobileError
                                return@Button
                            }
                            if (effectiveAmount !in activeConfig.minAmount..activeConfig.maxAmount) {
                                localValidationError = "${strings.amountRangeError} (Rs. ${activeConfig.minAmount} - ${activeConfig.maxAmount})"
                                return@Button
                            }
                            if (selectedPayment == PaymentMethod.WALLET && (userProfile?.walletBalancePkr ?: 0.0) < effectiveAmount) {
                                localValidationError = strings.insufficientWalletError
                                return@Button
                            }
                            val normalizedAcct = PakistanSimDetector.normalizePhone(paymentAccount)
                            if (selectedPayment != PaymentMethod.WALLET && !PakistanSimDetector.isValidPakistaniMobile(normalizedAcct)) {
                                localValidationError = "${selectedPayment.displayName}: ${strings.invalidMobileError}"
                                return@Button
                            }
                            onProceedToOtp(
                                normalizedMobile,
                                selectedNetwork,
                                effectiveAmount,
                                selectedPayment,
                                if (selectedPayment == PaymentMethod.WALLET) "WALLET" else normalizedAcct
                            ) {
                                rawMobile = ""
                                customAmountText = ""
                                selectedQuickAmount = 100L
                                userManuallyOverrode = false
                            }
                        },
                        enabled = !isProcessing,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("proceed_to_otp_button")
                    ) {
                        if (isProcessing) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(strings.processingLoad)
                        } else {
                            Icon(Icons.Default.Bolt, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = strings.proceedToOtp,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}
