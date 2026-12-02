package com.example.network

import com.example.BuildConfig
import com.example.model.PaymentMethod
import com.example.model.SimNetwork
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

@JsonClass(generateAdapter = true)
data class DistributorTopUpRequest(
    val partnerId: String,
    val transactionId: String,
    val msisdn: String,
    val networkCode: String,
    val amountPkr: Long,
    val portedNumber: Boolean,
    val paymentMethod: String,
    val paymentReference: String
)

@JsonClass(generateAdapter = true)
data class DistributorTopUpResponse(
    val success: Boolean = false,
    val carrierReference: String = "",
    val status: String = "FAILED",
    val message: String = ""
)

@JsonClass(generateAdapter = true)
data class EasyPaisaPaymentRequest(
    val storeId: String,
    val orderId: String,
    val transactionAmount: String,
    val mobileAccountNo: String,
    val emailAddress: String
)

@JsonClass(generateAdapter = true)
data class EasyPaisaPaymentResponse(
    val responseCode: String = "",
    val responseDesc: String = "",
    val transactionId: String = ""
)

@JsonClass(generateAdapter = true)
data class JazzCashPaymentRequest(
    val pp_TxnRefNo: String,
    val pp_Amount: String,
    val pp_MobileNumber: String,
    val pp_SecureHash: String,
    val pp_TxnCurrency: String = "PKR"
)

@JsonClass(generateAdapter = true)
data class JazzCashPaymentResponse(
    val pp_ResponseCode: String = "",
    val pp_ResponseMessage: String = "",
    val pp_RetreivalReferenceNo: String = ""
)

interface DistributorRechargeApi {
    @POST("topup/execute")
    suspend fun executeTopUp(
        @Header("Authorization") bearerToken: String,
        @Body request: DistributorTopUpRequest
    ): Response<DistributorTopUpResponse>
}

interface EasyPaisaGatewayApi {
    @POST("initiate-link-transaction")
    suspend fun initiateWalletPayment(
        @Header("X-Store-Key") storeKey: String,
        @Body request: EasyPaisaPaymentRequest
    ): Response<EasyPaisaPaymentResponse>
}

interface JazzCashGatewayApi {
    @POST("DoTransaction")
    suspend fun executeMobileAccountPayment(
        @Body request: JazzCashPaymentRequest
    ): Response<JazzCashPaymentResponse>
}

data class GatewayExecutionResult(
    val gatewayRefId: String,
    val status: String,
    val paymentStatus: String,
    val environment: String
)

object CryptoUtil {
    fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hmacSha256(secret: String, data: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        val raw = mac.doFinal(data.toByteArray(Charsets.UTF_8))
        return raw.joinToString("") { "%02X".format(it) }
    }
}

class TelecomGatewayClient {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    // Log headers/URLs at BASIC level only so API keys and customer PII are never logged
    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .addInterceptor(HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        })
        .build()

    private val distributorApi: DistributorRechargeApi by lazy {
        Retrofit.Builder()
            .baseUrl(BuildConfig.RECHARGE_API_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(DistributorRechargeApi::class.java)
    }

    private val easyPaisaApi: EasyPaisaGatewayApi by lazy {
        Retrofit.Builder()
            .baseUrl(BuildConfig.EASYPAISA_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(EasyPaisaGatewayApi::class.java)
    }

    private val jazzCashApi: JazzCashGatewayApi by lazy {
        Retrofit.Builder()
            .baseUrl(BuildConfig.JAZZCASH_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(JazzCashGatewayApi::class.java)
    }

    private fun optionalSecret(fieldName: String): String {
        return runCatching {
            BuildConfig::class.java.getField(fieldName).get(null) as? String
        }.getOrNull().orEmpty().trim()
    }

    fun isLiveConfigured(): Boolean {
        val distributorKey = optionalSecret("RECHARGE_DISTRIBUTOR_API_KEY")
        val partnerId = optionalSecret("DISTRIBUTOR_PARTNER_ID")
        return distributorKey.isNotBlank() &&
            !distributorKey.startsWith("REPLACE_WITH_") &&
            partnerId.isNotBlank() &&
            !partnerId.startsWith("REPLACE_WITH_")
    }

    private fun isEasyPaisaLive(): Boolean {
        val key = optionalSecret("EASYPAISA_API_KEY")
        return key.isNotBlank() && !key.startsWith("REPLACE_WITH_")
    }

    private fun isJazzCashLive(): Boolean {
        val salt = optionalSecret("JAZZCASH_INTEGRITY_SALT")
        return salt.isNotBlank() && !salt.startsWith("REPLACE_WITH_")
    }

    suspend fun executePaymentAndTopUp(
        transactionId: String,
        mobileNumber: String,
        network: SimNetwork,
        portedNumber: Boolean,
        amountPkr: Long,
        paymentMethod: PaymentMethod,
        paymentAccount: String,
        userEmail: String
    ): Result<GatewayExecutionResult> = withContext(Dispatchers.IO) {
        if (!isLiveConfigured()) {
            // DEMO MODE: Never processes real payments or telecom recharges
            val prefix = when (paymentMethod) {
                PaymentMethod.EASYPAISA -> "EP-DEMO"
                PaymentMethod.JAZZCASH -> "JC-DEMO"
                PaymentMethod.WALLET -> "WL-DEMO"
            }
            val refHash = CryptoUtil.sha256("$transactionId|$mobileNumber|$amountPkr").take(8).uppercase(Locale.US)
            return@withContext Result.success(
                GatewayExecutionResult(
                    gatewayRefId = "$prefix-${network.code}-$refHash",
                    status = "SUCCESS",
                    paymentStatus = "VERIFIED",
                    environment = "SANDBOX_TEST"
                )
            )
        }

        val distributorKey = optionalSecret("RECHARGE_DISTRIBUTOR_API_KEY")
        val partnerId = optionalSecret("DISTRIBUTOR_PARTNER_ID")
        val easyPaisaKey = optionalSecret("EASYPAISA_API_KEY")
        val jazzCashSalt = optionalSecret("JAZZCASH_INTEGRITY_SALT")

        try {
            // Step 1: Payment Gateway Settlement (EasyPaisa / JazzCash / Wallet)
            val paymentReference = when (paymentMethod) {
                PaymentMethod.EASYPAISA -> {
                    if (!isEasyPaisaLive()) {
                        return@withContext Result.failure(IllegalStateException("EASYPAISA_API_KEY is missing in Secrets"))
                    }
                    val resp = easyPaisaApi.initiateWalletPayment(
                        storeKey = easyPaisaKey,
                        request = EasyPaisaPaymentRequest(
                            storeId = partnerId,
                            orderId = transactionId,
                            transactionAmount = amountPkr.toString(),
                            mobileAccountNo = paymentAccount,
                            emailAddress = userEmail
                        )
                    )
                    if (!resp.isSuccessful || resp.body()?.responseCode != "0000") {
                        return@withContext Result.failure(
                            IllegalStateException(resp.body()?.responseDesc ?: "EasyPaisa payment authorization failed (${resp.code()})")
                        )
                    }
                    resp.body()?.transactionId?.ifBlank { transactionId } ?: transactionId
                }

                PaymentMethod.JAZZCASH -> {
                    if (!isJazzCashLive()) {
                        return@withContext Result.failure(IllegalStateException("JAZZCASH_INTEGRITY_SALT is missing in Secrets"))
                    }
                    val amountPaisa = (amountPkr * 100).toString()
                    val canonical = "$jazzCashSalt&$amountPaisa&$paymentAccount&$transactionId"
                    val secureHash = CryptoUtil.hmacSha256(jazzCashSalt, canonical)
                    val resp = jazzCashApi.executeMobileAccountPayment(
                        JazzCashPaymentRequest(
                            pp_TxnRefNo = transactionId,
                            pp_Amount = amountPaisa,
                            pp_MobileNumber = paymentAccount,
                            pp_SecureHash = secureHash
                        )
                    )
                    if (!resp.isSuccessful || resp.body()?.pp_ResponseCode != "000") {
                        return@withContext Result.failure(
                            IllegalStateException(resp.body()?.pp_ResponseMessage ?: "JazzCash payment authorization failed (${resp.code()})")
                        )
                    }
                    resp.body()?.pp_RetreivalReferenceNo?.ifBlank { transactionId } ?: transactionId
                }

                PaymentMethod.WALLET -> "WALLET-$transactionId"
            }

            // Step 2: Authorized Telecom Distributor Top-Up Execution
            val topUpResp = distributorApi.executeTopUp(
                bearerToken = "Bearer $distributorKey",
                request = DistributorTopUpRequest(
                    partnerId = partnerId,
                    transactionId = transactionId,
                    msisdn = mobileNumber,
                    networkCode = network.code,
                    amountPkr = amountPkr,
                    portedNumber = portedNumber,
                    paymentMethod = paymentMethod.code,
                    paymentReference = paymentReference
                )
            )

            val body = topUpResp.body()
            if (!topUpResp.isSuccessful || body == null || !body.success) {
                return@withContext Result.failure(
                    IllegalStateException(body?.message ?: "Telecom distributor API error (${topUpResp.code()})")
                )
            }

            Result.success(
                GatewayExecutionResult(
                    gatewayRefId = body.carrierReference.ifBlank { paymentReference },
                    status = body.status.ifBlank { "SUCCESS" },
                    paymentStatus = "SETTLED",
                    environment = "LIVE_API"
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun generateTransactionId(): String {
        val datePart = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
        val suffix = (100000..999999).random()
        return "PKL-$datePart-$suffix"
    }
}
