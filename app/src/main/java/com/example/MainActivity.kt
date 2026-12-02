package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.PakLoadRepository
import com.example.data.PreferencesRepository
import com.example.data.attemptAutoSignIn
import com.example.data.signOutUser
import com.example.localization.AppLanguage
import com.example.localization.LocalStrings
import com.example.model.UiState
import com.example.ui.components.DigitalReceiptDialog
import com.example.ui.components.OtpVerificationDialog
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.LoadScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.PakLoadTheme
import com.example.ui.theme.ThemeMode
import com.example.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

enum class MainTab(
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    LOAD(Icons.Filled.Bolt, Icons.Outlined.Bolt),
    HISTORY(Icons.Filled.History, Icons.Outlined.History),
    REPORTS(Icons.Filled.BarChart, Icons.Outlined.BarChart),
    ADMIN(Icons.Filled.AdminPanelSettings, Icons.Outlined.AdminPanelSettings),
    SETTINGS(Icons.Filled.Settings, Icons.Outlined.Settings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PakLoadRoot()
        }
    }
}

@Composable
fun PakLoadRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preferencesRepo = remember(context) { PreferencesRepository(context.applicationContext) }
    val themeMode by preferencesRepo.themeModeFlow.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
    val language by preferencesRepo.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.EN)

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            val credentialManager = CredentialManager.create(context)
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    PakLoadTheme(themeMode = themeMode, language = language) {
        val user = currentUser
        if (user == null) {
            AuthScreen(
                onLanguageChange = { lang ->
                    scope.launch { preferencesRepo.setLanguage(lang) }
                },
                onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                }
            )
        } else {
            key(user.uid) {
                AuthenticatedAppShell(user = user)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthenticatedAppShell(user: FirebaseUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val strings = LocalStrings.current

    val viewModel: MainViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val repo = PakLoadRepository(db)
                val prefs = PreferencesRepository(app)
                MainViewModel(
                    repository = repo,
                    preferencesRepository = prefs,
                    currentUserId = user.uid,
                    currentUserEmail = user.email,
                    isEmailVerified = user.isEmailVerified
                )
            }
        }
    )

    val userProfileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val networkConfigs by viewModel.networkConfigs.collectAsStateWithLifecycle()
    val userRechargesState by viewModel.userRechargesState.collectAsStateWithLifecycle()
    val userTicketsState by viewModel.userTicketsState.collectAsStateWithLifecycle()
    val isAdminEligible by viewModel.isAdminEligible.collectAsStateWithLifecycle()
    val isAdminUnlocked by viewModel.isAdminUnlocked.collectAsStateWithLifecycle()
    val adminPinError by viewModel.adminPinError.collectAsStateWithLifecycle()
    val allUsersAdminState by viewModel.allUsersAdminState.collectAsStateWithLifecycle()
    val allRechargesAdminState by viewModel.allRechargesAdminState.collectAsStateWithLifecycle()
    val allTicketsAdminState by viewModel.allTicketsAdminState.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val pendingOtp by viewModel.pendingOtp.collectAsStateWithLifecycle()
    val isProcessingRecharge by viewModel.isProcessingRecharge.collectAsStateWithLifecycle()
    val activeReceipt by viewModel.activeReceipt.collectAsStateWithLifecycle()
    val actionError by viewModel.actionError.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val reportSummary by viewModel.userReportSummary.collectAsStateWithLifecycle()

    val userProfile = (userProfileState as? UiState.Success)?.data
    val userRecharges = (userRechargesState as? UiState.Success)?.data ?: emptyList()

    var currentTab by rememberSaveable { mutableStateOf(MainTab.LOAD) }
    var pendingFormReset by remember { mutableStateOf<(() -> Unit)?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    if (currentTab != MainTab.LOAD) {
        BackHandler { currentTab = MainTab.LOAD }
    }

    fun tabLabel(tab: MainTab): String = when (tab) {
        MainTab.LOAD -> strings.navLoad
        MainTab.HISTORY -> strings.navHistory
        MainTab.REPORTS -> strings.navReports
        MainTab.ADMIN -> strings.navAdmin
        MainTab.SETTINGS -> strings.navSettings
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = if (currentTab == MainTab.LOAD) strings.appTitle else tabLabel(currentTab),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tabLabel(tab)
                                    )
                                },
                                label = { Text(tabLabel(tab), maxLines = 1) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tabLabel(tab)
                                    )
                                },
                                label = { Text(tabLabel(tab)) },
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                when (currentTab) {
                    MainTab.LOAD -> LoadScreen(
                        userProfile = userProfile,
                        networkConfigs = networkConfigs,
                        recentRecharges = userRecharges,
                        isLiveGatewayConfigured = viewModel.isLiveGatewayConfigured,
                        isProcessing = isProcessingRecharge,
                        actionError = actionError,
                        onProceedToOtp = { mobile, net, amount, method, acct, resetFn ->
                            pendingFormReset = resetFn
                            viewModel.initiateOtpChallenge(mobile, net, amount, method, acct)
                        },
                        onClearError = { viewModel.clearFeedback() }
                    )

                    MainTab.HISTORY -> HistoryScreen(
                        rechargesState = userRechargesState,
                        onOpenReceipt = { viewModel.openReceipt(it) }
                    )

                    MainTab.REPORTS -> ReportsScreen(
                        summary = reportSummary,
                        onPeriodSelected = { viewModel.setReportPeriod(it) }
                    )

                    MainTab.ADMIN -> AdminScreen(
                        isAdminEligible = isAdminEligible,
                        isAdminUnlocked = isAdminUnlocked,
                        adminProfile = userProfile,
                        adminPinError = adminPinError,
                        networkConfigs = networkConfigs,
                        allUsersState = allUsersAdminState,
                        allRechargesState = allRechargesAdminState,
                        allTicketsState = allTicketsAdminState,
                        onSwitchGoogleAccount = {
                            signOutUser(credentialManager, scope)
                        },
                        onSubmitAdminPin = { viewModel.setupOrVerifyAdminPin(it) },
                        onLockAdmin = { viewModel.lockAdminPanel() },
                        onSeedNetworks = { viewModel.seedDefaultNetworks() },
                        onUpdateNetwork = { code, pct, min, max, active ->
                            viewModel.updateNetworkCommission(code, pct, min, max, active)
                        },
                        onUpdateUser = { targetUid, status, wallet, bonus ->
                            viewModel.updateUserControls(targetUid, status, wallet, bonus)
                        },
                        onUpdateTransactionStatus = { id, status, payStatus ->
                            viewModel.updateTransactionStatus(id, status, payStatus)
                        },
                        onResolveTicket = { id, status, reply ->
                            viewModel.resolveTicket(id, status, reply)
                        },
                        onOpenReceipt = { viewModel.openReceipt(it) }
                    )

                    MainTab.SETTINGS -> SettingsScreen(
                        userProfile = userProfile,
                        userEmail = user.email,
                        themeMode = themeMode,
                        ticketsState = userTicketsState,
                        onThemeChange = { viewModel.setThemeMode(it) },
                        onLanguageChange = { viewModel.setLanguage(it) },
                        onSubmitTicket = { subj, msg, txId, done ->
                            viewModel.submitSupportTicket(subj, msg, txId, done)
                        },
                        onSignOut = {
                            signOutUser(credentialManager, scope)
                        }
                    )
                }
            }
        }
    }

    pendingOtp?.let { challenge ->
        OtpVerificationDialog(
            challenge = challenge,
            isLiveGateway = viewModel.isLiveGatewayConfigured,
            errorMessage = actionError,
            onResend = { viewModel.regenerateOtp() },
            onDismiss = { viewModel.dismissOtp() },
            onConfirm = { enteredCode ->
                viewModel.verifyOtpAndRecharge(enteredCode) {
                    pendingFormReset?.invoke()
                    pendingFormReset = null
                }
            }
        )
    }

    activeReceipt?.let { receipt ->
        DigitalReceiptDialog(
            transaction = receipt,
            onDismiss = { viewModel.closeReceipt() }
        )
    }
}
