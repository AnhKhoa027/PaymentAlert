package vn.paymentalert.engine.deduplication

import vn.paymentalert.engine.model.ParsedTransaction
import java.security.MessageDigest

/**
 * Generates deterministic SHA-256 deduplication keys.
 *
 * Priority:
 * 1. Bank ID + masked account + trusted transaction reference (handles duplicate/updated notifications).
 * 2. Bank ID + notificationKey + eventAtUtcMs + amountVnd (never collapses two separate
 *    notifications merely because they carry the same amount).
 */
object DeduplicationKeyBuilder {
    fun build(
        transaction: ParsedTransaction,
        notificationKey: String,
    ): String {
        val material = if (!transaction.transactionReference.isNullOrBlank()) {
            listOf(
                "REF",
                transaction.bankId.lowercase().trim(),
                transaction.maskedAccountIdentifier.orEmpty().trim(),
                transaction.transactionReference.uppercase().trim(),
            ).joinToString("|")
        } else {
            listOf(
                "EVT",
                transaction.bankId.lowercase().trim(),
                notificationKey.trim(),
                transaction.eventAtUtcMs.toString(),
                transaction.amountVnd.toString(),
            ).joinToString("|")
        }
        return sha256Hex(material)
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
