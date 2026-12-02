package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.localization.LocalStrings
import com.example.model.NetworkConfig
import com.example.model.RechargeTransaction
import com.example.model.ReportPeriod
import com.example.model.SimNetwork
import com.example.model.SupportTicket
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.components.SimNetworkLogo
import com.example.ui.components.StatusBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusError
import com.example.viewmodel.MainViewModel
import java.util.Locale

private enum class AdminSubTab {
    SALES,
    TRANSACTIONS,
    USERS,
    COMMISSIONS,
    SUPPORT
}

@Composable
fun AdminScreen(
    isAdminEligible: Boolean,
    isAdminUnlocked: Boolean,
    adminProfile: UserProfile?,
    adminPinError: String?,
    networkConfigs: List<NetworkConfig>,
    allUsersState: UiState<List<UserProfile>>,
    allRechargesState: UiState<List<RechargeTransaction>>,
    allTicketsState: UiState<List<SupportTicket>>,
    onSwitchGoogleAccount: () -> Unit,
    onSubmitAdminPin: (String) -> Unit,
    onLockAdmin: () -> Unit,
    onSeedNetworks: () -> Unit,
    onUpdateNetwork: (String, Double, Long, Long, Boolean) -> Unit,
    onUpdateUser: (String, String, Double, Double) -> Unit,
    onUpdateTransactionStatus: (String, String, String) -> Unit,
    onResolveTicket: (String, String, String) -> Unit,
    onOpenReceipt: (RechargeTransaction) -> Unit
) {
    val strings = LocalStrings.current

    if (!isAdminEligible) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.errorContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                    }
                    Text(strings.adminRestrictedTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        strings.adminRestrictedBody,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = onSwitchGoogleAccount,
                        modifier = Modifier.fillMaxWidth().testTag("admin_switch_account_button")
                    ) {
                        Text(strings.switchAccount)
                    }
                }
            }
        }
        return
    }

    if (!isAdminUnlocked) {
        var pin by remember { mutableStateOf("") }
        val isFirstSetup = adminProfile?.adminPinHash.isNullOrBlank()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.AdminPanelSettings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Text(
                        text = if (isFirstSetup) strings.adminPinSetupTitle else strings.adminPinUnlockTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pin = it },
                        label = { Text(strings.adminPinHint) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_pin_input")
                    )
                    if (!adminPinError.isNullOrBlank()) {
                        Text(adminPinError, color = StatusError, style = MaterialTheme.typography.bodySmall)
                    }
                    Button(
                        onClick = { onSubmitAdminPin(pin) },
                        enabled = pin.length == 4,
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("admin_unlock_button")
                    ) {
                        Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.adminPinUnlockBtn)
                    }
                }
            }
        }
        return
    }

    var activeTab by remember { mutableStateOf(AdminSubTab.SALES) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.adminPanelTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onLockAdmin, modifier = Modifier.testTag("admin_lock_button")) {
                    Icon(Icons.Default.Lock, contentDescription = "Lock Admin Panel")
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AdminSubTab.entries.forEach { tab ->
                    val label = when (tab) {
                        AdminSubTab.SALES -> strings.adminTabSales
                        AdminSubTab.TRANSACTIONS -> strings.adminTabTransactions
                        AdminSubTab.USERS -> strings.adminTabUsers
                        AdminSubTab.COMMISSIONS -> strings.adminTabCommissions
                        AdminSubTab.SUPPORT -> strings.adminTabSupport
                    }
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        label = { Text(label, fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier.testTag("admin_tab_${tab.name.lowercase()}")
                    )
                }
            }

            when (activeTab) {
                AdminSubTab.SALES -> AdminSalesSection(allRechargesState)
                AdminSubTab.TRANSACTIONS -> AdminTransactionsSection(
                    allRechargesState = allRechargesState,
                    onUpdateStatus = onUpdateTransactionStatus,
                    onOpenReceipt = onOpenReceipt
                )
                AdminSubTab.USERS -> AdminUsersSection(
                    allUsersState = allUsersState,
                    onUpdateUser = onUpdateUser
                )
                AdminSubTab.COMMISSIONS -> AdminCommissionsSection(
                    configs = networkConfigs,
                    onSeedDefaults = onSeedNetworks,
                    onUpdateNetwork = onUpdateNetwork
                )
                AdminSubTab.SUPPORT -> AdminSupportSection(
                    ticketsState = allTicketsState,
                    onResolve = onResolveTicket
                )
            }
        }
    }
}

@Composable
private fun AdminSalesSection(allRechargesState: UiState<List<RechargeTransaction>>) {
    var period by remember { mutableStateOf(ReportPeriod.DAILY) }
    when (allRechargesState) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
        is UiState.Error -> Box(Modifier.fillMaxSize(), Alignment.Center) { Text(allRechargesState.message, color = StatusError) }
        is UiState.Success -> {
            val summary = remember(allRechargesState.data, period) {
                MainViewModel.computeReportSummary(allRechargesState.data, period)
            }
            ReportsScreen(summary = summary, onPeriodSelected = { period = it })
        }
    }
}

@Composable
private fun AdminTransactionsSection(
    allRechargesState: UiState<List<RechargeTransaction>>,
    onUpdateStatus: (String, String, String) -> Unit,
    onOpenReceipt: (RechargeTransaction) -> Unit
) {
    val strings = LocalStrings.current
    when (allRechargesState) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
        is UiState.Error -> Box(Modifier.fillMaxSize(), Alignment.Center) { Text(allRechargesState.message, color = StatusError) }
        is UiState.Success -> {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
                items(allRechargesState.data, key = { it.id.ifBlank { it.transactionId } }) { tx ->
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            RechargeHistoryCard(tx = tx, onClick = { onOpenReceipt(tx) })
                            Text(
                                text = "User: ${tx.userEmail} • Gateway: ${tx.paymentStatus}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onUpdateStatus(tx.id, "SUCCESS", "SETTLED") },
                                    enabled = tx.id.isNotBlank() && tx.status != "SUCCESS",
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(strings.markSuccess)
                                }
                                OutlinedButton(
                                    onClick = { onUpdateStatus(tx.id, "REFUNDED", "REFUNDED") },
                                    enabled = tx.id.isNotBlank() && tx.status != "REFUNDED",
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(strings.markRefunded, color = StatusError)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminUsersSection(
    allUsersState: UiState<List<UserProfile>>,
    onUpdateUser: (String, String, Double, Double) -> Unit
) {
    val strings = LocalStrings.current
    when (allUsersState) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
        is UiState.Error -> Box(Modifier.fillMaxSize(), Alignment.Center) { Text(allUsersState.message, color = StatusError) }
        is UiState.Success -> {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
                items(allUsersState.data, key = { it.userId }) { u ->
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(u.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(u.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusBadge(u.role)
                                    StatusBadge(u.status)
                                }
                            }
                            Text(
                                text = "Wallet: Rs. ${String.format(Locale.US, "%,.0f", u.walletBalancePkr)} • Bonus: +${u.customCommissionBonus}%",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        onUpdateUser(u.userId, u.status, u.walletBalancePkr + 1000.0, u.customCommissionBonus)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(strings.addWalletCredit, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = {
                                        val nextStatus = if (u.status == "ACTIVE") "SUSPENDED" else "ACTIVE"
                                        onUpdateUser(u.userId, nextStatus, u.walletBalancePkr, u.customCommissionBonus)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(strings.toggleStatus, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminCommissionsSection(
    configs: List<NetworkConfig>,
    onSeedDefaults: () -> Unit,
    onUpdateNetwork: (String, Double, Long, Long, Boolean) -> Unit
) {
    val strings = LocalStrings.current
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
        item {
            OutlinedButton(
                onClick = onSeedDefaults,
                modifier = Modifier.fillMaxWidth().testTag("seed_networks_button")
            ) {
                Text(strings.seedDefaultNetworks)
            }
        }
        items(configs, key = { it.networkCode }) { cfg ->
            val net = SimNetwork.fromCode(cfg.networkCode) ?: SimNetwork.JAZZ
            var rateText by remember(cfg.networkCode, cfg.commissionPercent) {
                mutableStateOf(cfg.commissionPercent.toString())
            }
            var active by remember(cfg.networkCode, cfg.active) { mutableStateOf(cfg.active) }

            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SimNetworkLogo(network = net, size = 34.dp)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(cfg.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("Min Rs. ${cfg.minAmount} • Max Rs. ${cfg.maxAmount}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Switch(checked = active, onCheckedChange = { active = it })
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = rateText,
                            onValueChange = { rateText = it },
                            label = { Text("Commission %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val parsed = rateText.toDoubleOrNull() ?: cfg.commissionPercent
                                onUpdateNetwork(cfg.networkCode, parsed, cfg.minAmount, cfg.maxAmount, active)
                            }
                        ) {
                            Text(strings.updateCommission)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminSupportSection(
    ticketsState: UiState<List<SupportTicket>>,
    onResolve: (String, String, String) -> Unit
) {
    val strings = LocalStrings.current
    when (ticketsState) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
        is UiState.Error -> Box(Modifier.fillMaxSize(), Alignment.Center) { Text(ticketsState.message, color = StatusError) }
        is UiState.Success -> {
            if (ticketsState.data.isEmpty()) {
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.SupportAgent, contentDescription = null, modifier = Modifier.size(48.dp))
                        Spacer(Modifier.height(8.dp))
                        Text("No customer support tickets yet")
                    }
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
                    items(ticketsState.data, key = { it.id }) { ticket ->
                        var replyText by remember(ticket.id, ticket.adminReply) {
                            mutableStateOf(ticket.adminReply ?: "")
                        }
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(ticket.subject, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    StatusBadge(ticket.status)
                                }
                                Text(ticket.userEmail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(ticket.message, style = MaterialTheme.typography.bodyMedium)
                                if (!ticket.relatedTransactionId.isNullOrBlank()) {
                                    Text(
                                        text = "Ref: ${ticket.relatedTransactionId}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                OutlinedTextField(
                                    value = replyText,
                                    onValueChange = { replyText = it },
                                    label = { Text(strings.adminReplyHint) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = { onResolve(ticket.id, "RESOLVED", replyText) },
                                    enabled = ticket.id.isNotBlank() && replyText.isNotBlank(),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(strings.resolveTicket)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
