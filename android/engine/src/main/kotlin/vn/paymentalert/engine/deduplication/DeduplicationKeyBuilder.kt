package vn.paymentalert.engine.deduplication

import vn.paymentalert.engine.model.ParsedTransaction
import java.security.MessageDigest

/**
 * Generates deterministic SHA-256 deduplication keys.
 *
 * Priority:
 * 1. Bank ID + trusted canonical transaction reference (handles duplicate/updated notifications).
 * 2. Bank ID + notification key + event timestamp (independent of changes to the amount).
 */
object DeduplicationKeyBuilder {
    fun build(
        transaction: ParsedTransaction,
        notificationKey: String,
    ): String = keys(transaction, notificationKey).first()

    fun keys(
        transaction: ParsedTransaction,
        notificationKey: String,
        stableNotificationKey: Boolean = false,
    ): List<String> = buildList {
        if (!transaction.transactionReference.isNullOrBlank()) {
            add(sha256Hex(listOf(
                "REF",
                transaction.bankId.lowercase().trim(),
                transaction.transactionReference.uppercase().trim(),
            ).joinToString("|")))
        }
        val event = listOf(
                "EVT",
                transaction.bankId.lowercase().trim(),
                notificationKey.trim(),
        )
        val identity = if (stableNotificationKey) event else event + transaction.eventAtUtcMs.toString()
        add(sha256Hex(identity.joinToString("|")))
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return buildString(digest.size * 2) {
            for (b in digest) {
                append("%02x".format(b))
            }
        }
    }
}
