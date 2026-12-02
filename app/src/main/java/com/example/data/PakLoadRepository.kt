package com.example.data

import android.content.Context
import com.example.R
import com.example.model.DefaultNetworkConfigs
import com.example.model.NetworkConfig
import com.example.model.PakistanSimDetector
import com.example.model.PaymentMethod
import com.example.model.RechargeTransaction
import com.example.model.SimNetwork
import com.example.model.SupportTicket
import com.example.model.UserProfile
import com.example.network.CryptoUtil
import com.example.network.TelecomGatewayClient
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.roundToInt

class PakLoadRepository(
    private val db: FirebaseFirestore,
    private val gatewayClient: TelecomGatewayClient = TelecomGatewayClient()
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    companion object {
        const val BOOTSTRAPPED_ADMIN_EMAIL = "thenoumiii90@gmail.com"
    }

    fun isLiveGatewayConfigured(): Boolean = gatewayClient.isLiveConfigured()

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val docPath = "users/${user.uid}"
        return try {
            val uid = requireUserId()
            check(uid == user.uid) { "Authenticated user mismatch" }
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val isPrimaryAdmin = user.isEmailVerified &&
                    user.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to (user.displayName?.take(80)?.ifBlank { null } ?: "PakLoad User"),
                    "email" to (user.email ?: "user@pakload.pk").take(160),
                    "role" to if (isPrimaryAdmin) "ADMIN" else "USER",
                    "status" to "ACTIVE",
                    "walletBalancePkr" to 0.0,
                    "customCommissionBonus" to 0.0,
                    "preferredLanguage" to "EN",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank()) { "User ID required" }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeNetworkConfigs(): Flow<List<NetworkConfig>> =
        db.collection("network_configs")
            .snapshots()
            .map { snapshot ->
                val remote = snapshot.toObjects(NetworkConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                val byCode = remote.associateBy { it.networkCode.uppercase() }
                DefaultNetworkConfigs.defaults.map { def ->
                    byCode[def.networkCode] ?: def
                }
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, "network_configs")
                }
                emit(DefaultNetworkConfigs.defaults)
            }

    fun observeUserRecharges(userId: String): Flow<List<RechargeTransaction>> = flow {
        require(userId.isNotBlank()) { "User ID required" }
        val path = "recharges"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(RechargeTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeUserTickets(userId: String): Flow<List<SupportTicket>> = flow {
        require(userId.isNotBlank()) { "User ID required" }
        val path = "support_tickets"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SupportTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun updatePreferredLanguage(userId: String, languageCode: String): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "User mismatch" }
            db.collection("users").document(uid)
                .update(
                    mapOf(
                        "preferredLanguage" to languageCode,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun executeRecharge(
        profile: UserProfile,
        networkConfig: NetworkConfig,
        rawMobileNumber: String,
        selectedNetwork: SimNetwork,
        amountPkr: Long,
        paymentMethod: PaymentMethod,
        rawPaymentAccount: String
    ): Result<RechargeTransaction> {
        var docPath = "recharges"
        return try {
            val uid = requireUserId()
            val userEmail = auth.currentUser?.email ?: profile.email.ifBlank { "user@pakload.pk" }
            require(profile.status == "ACTIVE") { "Account suspended" }
            require(networkConfig.active) { "Selected network is currently disabled" }

            val normalizedPhone = PakistanSimDetector.normalizePhone(rawMobileNumber)
            require(PakistanSimDetector.isValidPakistaniMobile(normalizedPhone)) {
                "Enter a valid 11-digit mobile number starting with 03"
            }
            require(amountPkr in networkConfig.minAmount..networkConfig.maxAmount) {
                "Amount must be between Rs. ${networkConfig.minAmount} and Rs. ${networkConfig.maxAmount}"
            }

            val accountString = when (paymentMethod) {
                PaymentMethod.WALLET -> {
                    require(profile.walletBalancePkr >= amountPkr) {
                        "Insufficient Agent Wallet balance"
                    }
                    "WALLET-${uid.take(6)}"
                }
                else -> {
                    val normalizedAcct = PakistanSimDetector.normalizePhone(rawPaymentAccount)
                    require(PakistanSimDetector.isValidPakistaniMobile(normalizedAcct)) {
                        "Enter valid 11-digit ${paymentMethod.displayName} account number"
                    }
                    normalizedAcct
                }
            }

            val detected = PakistanSimDetector.detectNetwork(normalizedPhone)
            val ported = detected != null && detected != selectedNetwork
            val totalCommissionPct = (networkConfig.commissionPercent + profile.customCommissionBonus).coerceIn(0.0, 20.0)
            val commissionPkr = ((amountPkr * totalCommissionPct / 100.0) * 100.0).roundToInt() / 100.0
            val netPayablePkr = amountPkr.toDouble()
            val txId = gatewayClient.generateTransactionId()

            val gatewayRes = gatewayClient.executePaymentAndTopUp(
                transactionId = txId,
                mobileNumber = normalizedPhone,
                network = selectedNetwork,
                portedNumber = ported,
                amountPkr = amountPkr,
                paymentMethod = paymentMethod,
                paymentAccount = accountString,
                userEmail = userEmail
            ).getOrThrow()

            val docRef = db.collection("recharges").document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "userEmail" to userEmail.take(160),
                "transactionId" to txId,
                "mobileNumber" to normalizedPhone,
                "detectedNetwork" to (detected?.code ?: "UNKNOWN"),
                "selectedNetwork" to selectedNetwork.code,
                "portedNumber" to ported,
                "amountPkr" to amountPkr,
                "commissionPkr" to commissionPkr,
                "netPayablePkr" to netPayablePkr,
                "paymentMethod" to paymentMethod.code,
                "paymentAccount" to accountString,
                "gatewayRefId" to gatewayRes.gatewayRefId.take(80),
                "status" to gatewayRes.status,
                "paymentStatus" to gatewayRes.paymentStatus,
                "otpVerified" to true,
                "environment" to gatewayRes.environment,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()

            if (paymentMethod == PaymentMethod.WALLET) {
                val newBalance = (profile.walletBalancePkr - amountPkr).coerceAtLeast(0.0)
                db.collection("users").document(uid)
                    .update(
                        mapOf(
                            "walletBalancePkr" to newBalance,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            }

            val saved = docRef.get().await().toObject(
                RechargeTransaction::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: RechargeTransaction(
                id = docRef.id,
                userId = uid,
                userEmail = userEmail,
                transactionId = txId,
                mobileNumber = normalizedPhone,
                detectedNetwork = detected?.code ?: "UNKNOWN",
                selectedNetwork = selectedNetwork.code,
                portedNumber = ported,
                amountPkr = amountPkr,
                commissionPkr = commissionPkr,
                netPayablePkr = netPayablePkr,
                paymentMethod = paymentMethod.code,
                paymentAccount = accountString,
                gatewayRefId = gatewayRes.gatewayRefId,
                status = gatewayRes.status,
                paymentStatus = gatewayRes.paymentStatus,
                otpVerified = true,
                environment = gatewayRes.environment,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )

            Result.success(saved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createSupportTicket(
        subject: String,
        message: String,
        relatedTransactionId: String?
    ): Result<Unit> {
        var docPath = "support_tickets"
        return try {
            val uid = requireUserId()
            val email = auth.currentUser?.email ?: "user@pakload.pk"
            val cleanSubject = subject.trim()
            val cleanMessage = message.trim()
            require(cleanSubject.length in 3..120) { "Subject must be 3-120 characters" }
            require(cleanMessage.length in 5..1000) { "Message must be 5-1000 characters" }
            val cleanTx = relatedTransactionId?.trim()?.take(40)?.ifBlank { null }

            val docRef = db.collection("support_tickets").document()
            docPath = docRef.path
            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("userEmail", email.take(160))
                put("subject", cleanSubject)
                put("message", cleanMessage)
                if (cleanTx != null) put("relatedTransactionId", cleanTx)
                put("status", "OPEN")
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- ADMIN STREAMS & OPERATIONS ---

    fun observeAllUsersAdmin(): Flow<List<UserProfile>> =
        db.collection("users")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, "users")
                }
                throw error
            }

    fun observeAllRechargesAdmin(): Flow<List<RechargeTransaction>> =
        db.collection("recharges")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(RechargeTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, "recharges")
                }
                throw error
            }

    fun observeAllTicketsAdmin(): Flow<List<SupportTicket>> =
        db.collection("support_tickets")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(SupportTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, "support_tickets")
                }
                throw error
            }

    suspend fun saveAdminPin(userId: String, rawPin: String): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(rawPin.matches(Regex("^[0-9]{4}$"))) { "PIN must be 4 digits" }
            val pinHash = CryptoUtil.sha256("$uid:PAKL_ADMIN:$rawPin")
            db.collection("users").document(uid)
                .update(
                    mapOf(
                        "adminPinHash" to pinHash,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun verifyAdminPin(userId: String, rawPin: String, storedHash: String): Boolean {
        val candidate = CryptoUtil.sha256("$userId:PAKL_ADMIN:$rawPin")
        return candidate == storedHash
    }

    suspend fun seedDefaultNetworkConfigs(): Result<Unit> {
        return try {
            requireUserId()
            DefaultNetworkConfigs.defaults.forEach { cfg ->
                db.collection("network_configs").document(cfg.id)
                    .set(
                        mapOf(
                            "networkCode" to cfg.networkCode,
                            "displayName" to cfg.displayName,
                            "commissionPercent" to cfg.commissionPercent,
                            "minAmount" to cfg.minAmount,
                            "maxAmount" to cfg.maxAmount,
                            "active" to cfg.active,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "network_configs")
            Result.failure(e)
        }
    }

    suspend fun updateNetworkConfig(
        networkCode: String,
        commissionPercent: Double,
        minAmount: Long,
        maxAmount: Long,
        active: Boolean
    ): Result<Unit> {
        val docId = networkCode.lowercase()
        val docPath = "network_configs/$docId"
        return try {
            requireUserId()
            val clampedCommission = commissionPercent.coerceIn(0.0, 20.0)
            val clampedMin = minAmount.coerceIn(10L, 1000L)
            val clampedMax = maxAmount.coerceIn(clampedMin, 100000L)
            val displayName = SimNetwork.fromCode(networkCode)?.displayName ?: networkCode
            db.collection("network_configs").document(docId)
                .set(
                    mapOf(
                        "networkCode" to networkCode.uppercase(),
                        "displayName" to displayName,
                        "commissionPercent" to clampedCommission,
                        "minAmount" to clampedMin,
                        "maxAmount" to clampedMax,
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateUserAdminControls(
        targetUserId: String,
        newStatus: String,
        newWalletBalancePkr: Double,
        customCommissionBonus: Double
    ): Result<Unit> {
        val docPath = "users/$targetUserId"
        return try {
            requireUserId()
            require(newStatus in listOf("ACTIVE", "SUSPENDED"))
            db.collection("users").document(targetUserId)
                .update(
                    mapOf(
                        "status" to newStatus,
                        "walletBalancePkr" to newWalletBalancePkr.coerceIn(0.0, 10000000.0),
                        "customCommissionBonus" to customCommissionBonus.coerceIn(0.0, 15.0),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateRechargeStatusAdmin(
        rechargeId: String,
        newStatus: String,
        newPaymentStatus: String
    ): Result<Unit> {
        val docPath = "recharges/$rechargeId"
        return try {
            requireUserId()
            db.collection("recharges").document(rechargeId)
                .update(
                    mapOf(
                        "status" to newStatus,
                        "paymentStatus" to newPaymentStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun resolveSupportTicketAdmin(
        ticketId: String,
        status: String,
        adminReply: String
    ): Result<Unit> {
        val docPath = "support_tickets/$ticketId"
        return try {
            requireUserId()
            val cleanReply = adminReply.trim().take(1000)
            require(cleanReply.isNotBlank()) { "Admin reply cannot be empty" }
            db.collection("support_tickets").document(ticketId)
                .update(
                    mapOf(
                        "status" to status,
                        "adminReply" to cleanReply,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }
}
