package vn.paymentalert.app

import vn.paymentalert.engine.model.PipelineResult

internal data class AcceptedEventSignal(val transactionId: String, val accountUid: String)

internal fun PipelineResult.acceptedEventSignal(accountUid: String): AcceptedEventSignal? =
    (this as? PipelineResult.Accepted)?.let { AcceptedEventSignal(it.transaction.id, accountUid) }
