package vn.paymentalert.app

import vn.paymentalert.engine.model.PipelineResult

internal data class AcceptedEventSignal(val transactionId: String, val accountUid: String, val sessionGeneration: Long = 0)

internal fun PipelineResult.acceptedEventSignal(accountUid: String, sessionGeneration: Long = 0): AcceptedEventSignal? =
    (this as? PipelineResult.Accepted)?.let { AcceptedEventSignal(it.transaction.id, accountUid, sessionGeneration) }
