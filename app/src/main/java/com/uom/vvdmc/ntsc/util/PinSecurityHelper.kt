package com.uom.vvdmc.ntsc.util

import java.security.MessageDigest

object PinSecurityHelper {

    private const val HASH_PREFIX = "sha256:"
    private val IFSC_REGEX = Regex("^[A-Z]{4}0[A-Z0-9]{6}$")

    fun isHashed(stored: String): Boolean {
        return stored.startsWith(HASH_PREFIX)
    }

    fun sha256Pin(rawPin: String): String {
        val trimmed = rawPin.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.startsWith(HASH_PREFIX)) return trimmed
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(trimmed.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { byte -> "%02x".format(byte) }
        return "$HASH_PREFIX$hex"
    }

    /**
     * If stored is blank, defaults to checking [defaultPin] ("1234").
     * Supports both salted/prefixed SHA-256 hashes and legacy plaintext PINs seamlessly.
     */
    fun verifyPin(rawInput: String, stored: String, defaultPin: String = "1234"): Boolean {
        val cleanInput = rawInput.trim()
        if (cleanInput.isEmpty()) return false
        if (stored.isBlank()) {
            return cleanInput == defaultPin
        }
        return if (stored.startsWith(HASH_PREFIX)) {
            sha256Pin(cleanInput) == stored
        } else {
            cleanInput == stored
        }
    }

    fun ensureHashedOrEmpty(stored: String): String {
        val trimmed = stored.trim()
        if (trimmed.isEmpty()) return ""
        return if (trimmed.startsWith(HASH_PREFIX)) trimmed else sha256Pin(trimmed)
    }

    fun isValidIfsc(ifsc: String): Boolean {
        val clean = ifsc.trim().uppercase()
        return clean.isEmpty() || IFSC_REGEX.matches(clean)
    }

    fun getIfscWarning(ifsc: String): String? {
        val clean = ifsc.trim().uppercase()
        if (clean.isEmpty()) return null
        return if (IFSC_REGEX.matches(clean)) null
        else "Expected 11-char IFSC (e.g. SBIN0000300)"
    }

    const val MAX_FAILED_PIN_ATTEMPTS = 5
    const val PIN_LOCKOUT_DURATION_MS = 30_000L

    fun getLockoutRemainingMs(lockoutUntilMs: Long, nowMs: Long = System.currentTimeMillis()): Long {
        return (lockoutUntilMs - nowMs).coerceAtLeast(0L)
    }

    fun isValidBankAccount(accountNo: String): Boolean {
        val clean = accountNo.trim()
        return clean.isEmpty() || (clean.all { it.isDigit() } && clean.length in 9..18)
    }

    fun getBankAccountWarning(accountNo: String): String? {
        val clean = accountNo.trim()
        if (clean.isEmpty()) return null
        return when {
            !clean.all { it.isDigit() } -> "Account number should contain digits only"
            clean.length !in 9..18 -> "Account number should be 9–18 digits"
            else -> null
        }
    }
}
