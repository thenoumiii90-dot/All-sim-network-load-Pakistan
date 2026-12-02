package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val phoneNumber: String? = null,
    val role: String = "USER",
    val status: String = "ACTIVE",
    val walletBalancePkr: Double = 0.0,
    val customCommissionBonus: Double = 0.0,
    val preferredLanguage: String = "EN",
    val adminPinHash: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NetworkConfig(
    @DocumentId val id: String = "",
    val networkCode: String = "JAZZ",
    val displayName: String = "Jazz",
    val commissionPercent: Double = 2.5,
    val minAmount: Long = 50L,
    val maxAmount: Long = 50000L,
    val active: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RechargeTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val transactionId: String = "",
    val mobileNumber: String = "",
    val detectedNetwork: String = "UNKNOWN",
    val selectedNetwork: String = "JAZZ",
    val portedNumber: Boolean = false,
    val amountPkr: Long = 0L,
    val commissionPkr: Double = 0.0,
    val netPayablePkr: Double = 0.0,
    val paymentMethod: String = "EASYPAISA",
    val paymentAccount: String = "",
    val gatewayRefId: String = "",
    val status: String = "SUCCESS",
    val paymentStatus: String = "VERIFIED",
    val otpVerified: Boolean = false,
    val environment: String = "SANDBOX_TEST",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SupportTicket(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val subject: String = "",
    val message: String = "",
    val relatedTransactionId: String? = null,
    val status: String = "OPEN",
    val adminReply: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

object DefaultNetworkConfigs {
    val defaults: List<NetworkConfig> = listOf(
        NetworkConfig(id = "jazz", networkCode = "JAZZ", displayName = "Jazz", commissionPercent = 2.5, minAmount = 50L, maxAmount = 50000L, active = true),
        NetworkConfig(id = "zong", networkCode = "ZONG", displayName = "Zong 4G", commissionPercent = 2.5, minAmount = 50L, maxAmount = 50000L, active = true),
        NetworkConfig(id = "ufone", networkCode = "UFONE", displayName = "Ufone", commissionPercent = 2.5, minAmount = 50L, maxAmount = 50000L, active = true),
        NetworkConfig(id = "telenor", networkCode = "TELENOR", displayName = "Telenor", commissionPercent = 2.5, minAmount = 50L, maxAmount = 50000L, active = true),
        NetworkConfig(id = "scom", networkCode = "SCOM", displayName = "SCOM", commissionPercent = 3.0, minAmount = 50L, maxAmount = 25000L, active = true)
    )
}
