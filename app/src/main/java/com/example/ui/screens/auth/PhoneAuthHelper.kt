package com.example.ui.screens.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class CountryDialCode(
    val name: String,
    val isoCode: String,
    val dialCode: String,
    val flag: String
)

object CountryDialCodes {
    val all: List<CountryDialCode> = listOf(
        CountryDialCode("Nepal", "NP", "+977", "🇳🇵"),
        CountryDialCode("India", "IN", "+91", "🇮🇳"),
        CountryDialCode("United States", "US", "+1", "🇺🇸"),
        CountryDialCode("United Kingdom", "GB", "+44", "🇬🇧"),
        CountryDialCode("Australia", "AU", "+61", "🇦🇺"),
        CountryDialCode("United Arab Emirates", "AE", "+971", "🇦🇪"),
        CountryDialCode("Qatar", "QA", "+974", "🇶🇦"),
        CountryDialCode("Saudi Arabia", "SA", "+966", "🇸🇦"),
        CountryDialCode("Japan", "JP", "+81", "🇯🇵"),
        CountryDialCode("South Korea", "KR", "+82", "🇰🇷"),
        CountryDialCode("Malaysia", "MY", "+60", "🇲🇾"),
        CountryDialCode("Singapore", "SG", "+65", "🇸🇬"),
        CountryDialCode("Canada", "CA", "+1", "🇨🇦"),
        CountryDialCode("Germany", "DE", "+49", "🇩🇪"),
        CountryDialCode("France", "FR", "+33", "🇫🇷"),
        CountryDialCode("Bangladesh", "BD", "+880", "🇧🇩"),
        CountryDialCode("Pakistan", "PK", "+92", "🇵🇰"),
        CountryDialCode("Sri Lanka", "LK", "+94", "🇱🇰"),
        CountryDialCode("Thailand", "TH", "+66", "🇹🇭"),
        CountryDialCode("Philippines", "PH", "+63", "🇵🇭"),
        CountryDialCode("Indonesia", "ID", "+62", "🇮🇩"),
        CountryDialCode("Portugal", "PT", "+351", "🇵🇹"),
        CountryDialCode("Spain", "ES", "+34", "🇪🇸"),
        CountryDialCode("Italy", "IT", "+39", "🇮🇹"),
        CountryDialCode("Brazil", "BR", "+55", "🇧🇷"),
        CountryDialCode("New Zealand", "NZ", "+64", "🇳🇿")
    )
}

fun Context?.findActivity(): Activity? {
    var current = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

object PhoneAuthHelper {

    private const val PREF_AUTH_VAULT = "nexora_auth_vault"

    fun formatE164(dialCode: String, localNumber: String): String {
        val cleanedDigits = localNumber.filter { it.isDigit() }.trimStart('0')
        val cleanDial = if (dialCode.startsWith("+")) dialCode else "+$dialCode"
        return "$cleanDial$cleanedDigits"
    }

    fun isValidPhoneDigits(localNumber: String): Boolean {
        val digits = localNumber.filter { it.isDigit() }
        return digits.length in 7..14
    }

    fun hashPasscode(rawPassword: String, uidSalt: String): String {
        if (rawPassword.isBlank()) return ""
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$uidSalt:$rawPassword".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun saveAccountCredentialsLocally(
        context: Context,
        uid: String,
        email: String,
        phoneE164: String,
        rawPassword: String
    ) {
        if (uid.isBlank() || rawPassword.isBlank()) return
        val prefs = context.applicationContext.getSharedPreferences(PREF_AUTH_VAULT, Context.MODE_PRIVATE)
        val saltedHash = hashPasscode(rawPassword, uid)
        val editor = prefs.edit().putString("hash_$uid", saltedHash)
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isNotBlank()) {
            editor.putString("email_$cleanEmail", "$uid|$saltedHash")
        }
        val cleanPhone = phoneE164.trim()
        if (cleanPhone.isNotBlank()) {
            editor.putString("phone_$cleanPhone", "$uid|$saltedHash")
        }
        editor.apply()
    }

    /**
     * Returns:
     * - true if stored account password matches
     * - false if stored account exists on device and password is WRONG
     * - null if no local password record exists (e.g. brand-new install / first login on device)
     */
    fun verifyStoredPassword(context: Context, identifier: String, rawPassword: String): Boolean? {
        val prefs = context.applicationContext.getSharedPreferences(PREF_AUTH_VAULT, Context.MODE_PRIVATE)
        val trimmed = identifier.trim()
        val key = if (trimmed.contains("@")) "email_${trimmed.lowercase()}" else "phone_$trimmed"
        val entry = prefs.getString(key, null) ?: return null
        val parts = entry.split("|", limit = 2)
        if (parts.size != 2) return null
        val (uid, savedHash) = parts
        return hashPasscode(rawPassword, uid) == savedHash
    }

    fun sendOtpCode(
        activity: Activity,
        e164PhoneNumber: String,
        resendToken: PhoneAuthProvider.ForceResendingToken? = null,
        onAutoVerified: (FirebaseUser?) -> Unit,
        onCodeSent: (verificationId: String, token: PhoneAuthProvider.ForceResendingToken) -> Unit,
        onError: (String) -> Unit
    ) {
        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                Firebase.auth.signInWithCredential(credential)
                    .addOnSuccessListener { result ->
                        onAutoVerified(result.user)
                    }
                    .addOnFailureListener { err ->
                        onError(err.localizedMessage ?: "Automatic SMS sign-in failed.")
                    }
            }

            override fun onVerificationFailed(e: FirebaseException) {
                onError(e.localizedMessage ?: "Failed to send SMS OTP. Check Firebase Phone Auth settings.")
            }

            override fun onCodeSent(
                verificationId: String,
                token: PhoneAuthProvider.ForceResendingToken
            ) {
                onCodeSent(verificationId, token)
            }
        }

        val builder = PhoneAuthOptions.newBuilder(Firebase.auth)
            .setPhoneNumber(e164PhoneNumber)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)

        if (resendToken != null) {
            builder.setForceResendingToken(resendToken)
        }

        PhoneAuthProvider.verifyPhoneNumber(builder.build())
    }

    suspend fun verifyOtpCode(verificationId: String, smsCode: String): Result<FirebaseUser?> {
        return try {
            val credential = PhoneAuthProvider.getCredential(verificationId, smsCode.trim())
            val authResult = Firebase.auth.signInWithCredential(credential).await()
            Result.success(authResult.user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
