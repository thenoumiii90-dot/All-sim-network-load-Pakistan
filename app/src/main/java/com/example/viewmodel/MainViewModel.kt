package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PakLoadRepository
import com.example.data.PreferencesRepository
import com.example.localization.AppLanguage
import com.example.model.DefaultNetworkConfigs
import com.example.model.NetworkConfig
import com.example.model.PaymentMethod
import com.example.model.RechargeTransaction
import com.example.model.ReportPeriod
import com.example.model.SimNetwork
import com.example.model.SupportTicket
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.theme.ThemeMode
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Date

data class NetworkBreakdownItem(
    val network: SimNetwork,
    val totalAmountPkr: Long,
    val count: Int,
    val commissionPkr: Double
)

data class PaymentBreakdownItem(
    val method: PaymentMethod,
    val totalAmountPkr: Long,
    val count: Int
)

data class ReportSummary(
    val period: ReportPeriod,
    val totalAmountPkr: Long,
    val totalCommissionPkr: Double,
    val totalCount: Int,
    val successRatePercent: Int,
    val networkBreakdown: List<NetworkBreakdownItem>,
    val paymentBreakdown: List<PaymentBreakdownItem>
)

data class OtpChallenge(
    val mobileNumber: String,
    val network: SimNetwork,
    val amountPkr: Long,
    val paymentMethod: PaymentMethod,
    val paymentAccount: String,
    val generatedCode: String
)

class MainViewModel(
    private val repository: PakLoadRepository,
    private val preferencesRepository: PreferencesRepository,
    private val currentUserId: String,
    private val currentUserEmail: String?,
    private val isEmailVerified: Boolean
) : ViewModel() {

    val isLiveGatewayConfigured: Boolean = repository.isLiveGatewayConfigured()

    val themeMode: StateFlow<ThemeMode> = preferencesRepository.themeModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ThemeMode.SYSTEM)

    val language: StateFlow<AppLanguage> = preferencesRepository.languageFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppLanguage.EN)

    val userProfileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .toUiStateFlow("UserProfile")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val networkConfigs: StateFlow<List<NetworkConfig>> = repository.observeNetworkConfigs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DefaultNetworkConfigs.defaults)

    val userRechargesState: StateFlow<UiState<List<RechargeTransaction>>> = repository.observeUserRecharges(currentUserId)
        .toUiStateFlow("UserRecharges")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val userTicketsState: StateFlow<UiState<List<SupportTicket>>> = repository.observeUserTickets(currentUserId)
        .toUiStateFlow("UserTickets")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val isAdminEligible: StateFlow<Boolean> = userProfileState
        .map { state ->
            val profileRole = (state as? UiState.Success)?.data?.role
            val isBootstrapped = isEmailVerified &&
                currentUserEmail.equals(PakLoadRepository.BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
            isBootstrapped || profileRole == "ADMIN"
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    private val _isAdminUnlocked = MutableStateFlow(false)
    val isAdminUnlocked: StateFlow<Boolean> = _isAdminUnlocked.asStateFlow()

    private val _adminPinError = MutableStateFlow<String?>(null)
    val adminPinError: StateFlow<String?> = _adminPinError.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val allUsersAdminState: StateFlow<UiState<List<UserProfile>>> =
        combine(isAdminEligible, isAdminUnlocked) { eligible, unlocked -> eligible && unlocked }
            .flatMapLatest { active ->
                if (!active) flowOf<UiState<List<UserProfile>>>(UiState.Success(emptyList()))
                else repository.observeAllUsersAdmin().toUiStateFlow("AllUsersAdmin")
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val allRechargesAdminState: StateFlow<UiState<List<RechargeTransaction>>> =
        combine(isAdminEligible, isAdminUnlocked) { eligible, unlocked -> eligible && unlocked }
            .flatMapLatest { active ->
                if (!active) flowOf<UiState<List<RechargeTransaction>>>(UiState.Success(emptyList()))
                else repository.observeAllRechargesAdmin().toUiStateFlow("AllRechargesAdmin")
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val allTicketsAdminState: StateFlow<UiState<List<SupportTicket>>> =
        combine(isAdminEligible, isAdminUnlocked) { eligible, unlocked -> eligible && unlocked }
            .flatMapLatest { active ->
                if (!active) flowOf<UiState<List<SupportTicket>>>(UiState.Success(emptyList()))
                else repository.observeAllTicketsAdmin().toUiStateFlow("AllTicketsAdmin")
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _pendingOtp = MutableStateFlow<OtpChallenge?>(null)
    val pendingOtp: StateFlow<OtpChallenge?> = _pendingOtp.asStateFlow()

    private val _isProcessingRecharge = MutableStateFlow(false)
    val isProcessingRecharge: StateFlow<Boolean> = _isProcessingRecharge.asStateFlow()

    private val _activeReceipt = MutableStateFlow<RechargeTransaction?>(null)
    val activeReceipt: StateFlow<RechargeTransaction?> = _activeReceipt.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _reportPeriod = MutableStateFlow(ReportPeriod.DAILY)
    val reportPeriod: StateFlow<ReportPeriod> = _reportPeriod.asStateFlow()

    val userReportSummary: StateFlow<ReportSummary> =
        combine(userRechargesState, _reportPeriod) { state, period ->
            val list = (state as? UiState.Success)?.data ?: emptyList()
            computeReportSummary(list, period)
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            computeReportSummary(emptyList(), ReportPeriod.DAILY)
        )

    init {
        val current = Firebase.auth.currentUser
        if (current != null && current.uid == currentUserId) {
            viewModelScope.launch {
                repository.ensureUserProfile(current)
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch {
            preferencesRepository.setLanguage(lang)
            repository.updatePreferredLanguage(currentUserId, lang.code)
        }
    }

    fun setReportPeriod(period: ReportPeriod) {
        _reportPeriod.value = period
    }

    fun clearFeedback() {
        _actionError.value = null
        _actionMessage.value = null
    }

    fun openReceipt(tx: RechargeTransaction) {
        _activeReceipt.value = tx
    }

    fun closeReceipt() {
        _activeReceipt.value = null
    }

    fun initiateOtpChallenge(
        mobileNumber: String,
        network: SimNetwork,
        amountPkr: Long,
        paymentMethod: PaymentMethod,
        paymentAccount: String
    ) {
        val otp = (100000..999999).random().toString()
        _pendingOtp.value = OtpChallenge(
            mobileNumber = mobileNumber,
            network = network,
            amountPkr = amountPkr,
            paymentMethod = paymentMethod,
            paymentAccount = paymentAccount,
            generatedCode = otp
        )
    }

    fun regenerateOtp() {
        val current = _pendingOtp.value ?: return
        _pendingOtp.value = current.copy(generatedCode = (100000..999999).random().toString())
    }

    fun dismissOtp() {
        _pendingOtp.value = null
    }

    fun verifyOtpAndRecharge(enteredCode: String, onSuccessResetForm: () -> Unit) {
        val challenge = _pendingOtp.value ?: return
        if (enteredCode.trim() != challenge.generatedCode) {
            _actionError.value = "Invalid OTP code"
            return
        }
        val profile = (userProfileState.value as? UiState.Success)?.data ?: UserProfile(
            userId = currentUserId,
            email = currentUserEmail ?: "user@pakload.pk"
        )
        val config = networkConfigs.value.firstOrNull { it.networkCode == challenge.network.code }
            ?: DefaultNetworkConfigs.defaults.first { it.networkCode == challenge.network.code }

        _pendingOtp.value = null
        _isProcessingRecharge.value = true
        _actionError.value = null

        viewModelScope.launch {
            val result = repository.executeRecharge(
                profile = profile,
                networkConfig = config,
                rawMobileNumber = challenge.mobileNumber,
                selectedNetwork = challenge.network,
                amountPkr = challenge.amountPkr,
                paymentMethod = challenge.paymentMethod,
                rawPaymentAccount = challenge.paymentAccount
            )
            _isProcessingRecharge.value = false
            result.onSuccess { savedTx ->
                _activeReceipt.value = savedTx
                onSuccessResetForm()
            }.onFailure { err ->
                _actionError.value = err.localizedMessage ?: "Recharge failed"
            }
        }
    }

    fun submitSupportTicket(subject: String, message: String, relatedTxId: String?, onDone: () -> Unit) {
        viewModelScope.launch {
            val res = repository.createSupportTicket(subject, message, relatedTxId)
            res.onSuccess {
                _actionMessage.value = "Support ticket submitted"
                onDone()
            }.onFailure { err ->
                _actionError.value = err.localizedMessage ?: "Failed to submit ticket"
            }
        }
    }

    // --- ADMIN ACTIONS ---

    fun setupOrVerifyAdminPin(pin: String) {
        val profile = (userProfileState.value as? UiState.Success)?.data
        val storedHash = profile?.adminPinHash
        if (storedHash.isNullOrBlank()) {
            if (!pin.matches(Regex("^[0-9]{4}$"))) {
                _adminPinError.value = "PIN must be 4 digits"
                return
            }
            viewModelScope.launch {
                val res = repository.saveAdminPin(currentUserId, pin)
                res.onSuccess {
                    _adminPinError.value = null
                    _isAdminUnlocked.value = true
                }.onFailure { err ->
                    _adminPinError.value = err.localizedMessage ?: "Failed to save PIN"
                }
            }
        } else {
            if (repository.verifyAdminPin(currentUserId, pin, storedHash)) {
                _adminPinError.value = null
                _isAdminUnlocked.value = true
            } else {
                _adminPinError.value = "Incorrect Admin PIN"
            }
        }
    }

    fun lockAdminPanel() {
        _isAdminUnlocked.value = false
    }

    fun seedDefaultNetworks() {
        viewModelScope.launch {
            repository.seedDefaultNetworkConfigs()
                .onSuccess { _actionMessage.value = "5 SIM networks initialized" }
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun updateNetworkCommission(
        networkCode: String,
        commissionPercent: Double,
        minAmount: Long,
        maxAmount: Long,
        active: Boolean
    ) {
        viewModelScope.launch {
            repository.updateNetworkConfig(networkCode, commissionPercent, minAmount, maxAmount, active)
                .onSuccess { _actionMessage.value = "$networkCode commission updated" }
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun updateUserControls(
        targetUserId: String,
        newStatus: String,
        newWalletBalancePkr: Double,
        customBonus: Double
    ) {
        viewModelScope.launch {
            repository.updateUserAdminControls(targetUserId, newStatus, newWalletBalancePkr, customBonus)
                .onSuccess { _actionMessage.value = "User updated" }
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun updateTransactionStatus(rechargeId: String, status: String, paymentStatus: String) {
        viewModelScope.launch {
            repository.updateRechargeStatusAdmin(rechargeId, status, paymentStatus)
                .onSuccess { _actionMessage.value = "Transaction updated to $status" }
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun resolveTicket(ticketId: String, status: String, reply: String) {
        viewModelScope.launch {
            repository.resolveSupportTicketAdmin(ticketId, status, reply)
                .onSuccess { _actionMessage.value = "Ticket updated" }
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    companion object {
        private const val TAG = "MainViewModel"

        fun computeReportSummary(transactions: List<RechargeTransaction>, period: ReportPeriod): ReportSummary {
            val cutoffMillis = cutoffStartMillis(period)
            val filtered = transactions.filter { tx ->
                val ts = tx.createdAt ?: Timestamp.now()
                ts.toDate().time >= cutoffMillis
            }
            val successful = filtered.filter { it.status == "SUCCESS" }
            val totalAmount = successful.sumOf { it.amountPkr }
            val totalCommission = successful.sumOf { it.commissionPkr }
            val successRate = if (filtered.isEmpty()) 100 else ((successful.size * 100.0) / filtered.size).toInt()

            val byNetwork = SimNetwork.entries.map { net ->
                val netTxs = successful.filter { it.selectedNetwork == net.code }
                NetworkBreakdownItem(
                    network = net,
                    totalAmountPkr = netTxs.sumOf { it.amountPkr },
                    count = netTxs.size,
                    commissionPkr = netTxs.sumOf { it.commissionPkr }
                )
            }

            val byPayment = PaymentMethod.entries.map { method ->
                val pTxs = successful.filter { it.paymentMethod == method.code }
                PaymentBreakdownItem(
                    method = method,
                    totalAmountPkr = pTxs.sumOf { it.amountPkr },
                    count = pTxs.size
                )
            }

            return ReportSummary(
                period = period,
                totalAmountPkr = totalAmount,
                totalCommissionPkr = totalCommission,
                totalCount = filtered.size,
                successRatePercent = successRate,
                networkBreakdown = byNetwork,
                paymentBreakdown = byPayment
            )
        }

        private fun cutoffStartMillis(period: ReportPeriod): Long {
            val cal = Calendar.getInstance()
            cal.time = Date()
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            when (period) {
                ReportPeriod.DAILY -> Unit
                ReportPeriod.WEEKLY -> cal.add(Calendar.DAY_OF_YEAR, -6)
                ReportPeriod.MONTHLY -> cal.add(Calendar.DAY_OF_YEAR, -29)
            }
            return cal.timeInMillis
        }
    }

    private fun <T> Flow<T>.toUiStateFlow(tagSuffix: String): Flow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w("$TAG:$tagSuffix", "Stream error", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Data sync error"))
            }
}
