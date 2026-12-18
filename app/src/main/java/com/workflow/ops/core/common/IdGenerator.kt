package com.workflow.ops.core.common

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

object IdGenerator {
    fun uuid(): String = UUID.randomUUID().toString()

    fun reportNumber(sequence: Int = (100..999).random()): String {
        val datePart = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
        return "RPT-$datePart-${sequence.toString().padStart(4, '0')}"
    }

    fun idempotencyKey(entityType: String, entityId: String, version: Int): String {
        return "$entityType:$entityId:v$version"
    }
}
