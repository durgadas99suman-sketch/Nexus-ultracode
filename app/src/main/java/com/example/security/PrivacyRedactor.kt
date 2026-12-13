package com.example.security

/**
 * Redacts passwords, OTP codes, payment details, and protected system screens
 * before UI data is stored or transmitted to an AI provider.
 */
object PrivacyRedactor {

    private val protectedPackages = setOf(
        "com.android.systemui",
        "com.google.android.permissioncontroller",
        "com.android.permissioncontroller",
        "com.android.packageinstaller",
        "com.android.settings.password",
        "com.onepassword.android",
        "com.lastpass.lpandroid",
        "com.x8bit.bitwarden",
        "com.dashlane"
    )

    private val passwordFieldHints = listOf(
        "password", "passcode", "pin", "secret", "passphrase"
    )

    private val otpFieldHints = listOf(
        "otp", "one-time", "one time", "verification code", "2fa", "auth code", "security code"
    )

    private val paymentFieldHints = listOf(
        "card number", "credit card", "debit card", "cvv", "cvc", "expiration",
        "expiry", "routing number", "account number", "iban", "ssn"
    )

    private val cardPattern = Regex("\\b(?:\\d[ -]*?){13,19}\\b")
    private val otpInlinePattern = Regex(
        "(?i)(otp|code|pin|verification|passcode)\\s*(?:is|:|#)?\\s*(\\d{4,8})\\b"
    )

    fun isProtectedSystemPackage(packageName: String?): Boolean {
        if (packageName.isNullOrBlank()) return false
        return protectedPackages.any { packageName.equals(it, ignoreCase = true) }
    }

    fun isSensitiveNode(
        isPassword: Boolean,
        hintText: String?,
        contentDescription: String?,
        viewId: String?
    ): Boolean {
        if (isPassword) return true
        val combined = listOfNotNull(hintText, contentDescription, viewId)
            .joinToString(" ")
            .lowercase()
        return passwordFieldHints.any { combined.contains(it) } ||
            otpFieldHints.any { combined.contains(it) } ||
            paymentFieldHints.any { combined.contains(it) }
    }

    fun redactNodeText(
        rawText: String?,
        isPassword: Boolean,
        hintText: String? = null,
        contentDescription: String? = null,
        viewId: String? = null,
        redactOtpAndPayments: Boolean = true
    ): String {
        if (rawText.isNullOrEmpty()) return ""
        if (isSensitiveNode(isPassword, hintText, contentDescription, viewId)) {
            return "[REDACTED_CREDENTIAL]"
        }
        return if (redactOtpAndPayments) redactText(rawText) else rawText
    }

    fun redactText(input: String): String {
        if (input.isBlank()) return input
        var sanitized = otpInlinePattern.replace(input) { match ->
            "${match.groupValues[1]}: [REDACTED_OTP]"
        }
        sanitized = cardPattern.replace(sanitized, "[REDACTED_PAYMENT]")
        return sanitized
    }
}
