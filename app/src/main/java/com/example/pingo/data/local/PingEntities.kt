package com.example.pingo.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.example.pingo.domain.model.PacketStatus
import com.example.pingo.domain.model.PingPacketResult
import com.example.pingo.domain.model.PingSession
import com.example.pingo.domain.model.PingSessionWithResults

/**
 * موجودیت جدول جلسات پینگ در پایگاه داده Room
 */
@Entity(
    tableName = "ping_sessions",
    indices = [
        Index(value = ["targetHost"]),
        Index(value = ["timestampMillis"])
    ]
)
data class PingSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val targetHost: String,
    val resolvedIp: String,
    val timestampMillis: Long,
    val packetCount: Int,
    val packetSizeBytes: Int,
    val intervalSeconds: Float,
    val timeoutSeconds: Int,
    val sentCount: Int,
    val receivedCount: Int,
    val lostCount: Int,
    val packetLossPercent: Double,
    val avgTimeMs: Double?,
    val minTimeMs: Double?,
    val maxTimeMs: Double?,
    val jitterMs: Double?
)

/**
 * موجودیت جدول نتایج تک‌تک بسته‌های هر جلسه پینگ با کلید خارجی
 */
@Entity(
    tableName = "ping_results",
    foreignKeys = [
        ForeignKey(
            entity = PingSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["sessionId"])]
)
data class PingResultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val sequenceNumber: Int,
    val responseTimeMs: Double?,
    val ttl: Int?,
    val status: String,
    val resolvedIp: String,
    val timestampMillis: Long
)

/**
 * رابطه یک‌به‌چند بین جلسه پینگ و فهرست نتایج بسته‌های آن
 */
data class PingSessionWithResultsEntity(
    @Embedded val session: PingSessionEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "sessionId"
    )
    val results: List<PingResultEntity>
)

// توابع نگاشت بین لایه داده (Entity) و لایه دامنه (Domain)

fun PingSessionEntity.toDomain(): PingSession = PingSession(
    id = id,
    targetHost = targetHost,
    resolvedIp = resolvedIp,
    timestampMillis = timestampMillis,
    packetCount = packetCount,
    packetSizeBytes = packetSizeBytes,
    intervalSeconds = intervalSeconds,
    timeoutSeconds = timeoutSeconds,
    sentCount = sentCount,
    receivedCount = receivedCount,
    lostCount = lostCount,
    packetLossPercent = packetLossPercent,
    avgTimeMs = avgTimeMs,
    minTimeMs = minTimeMs,
    maxTimeMs = maxTimeMs,
    jitterMs = jitterMs
)

fun PingSession.toEntity(): PingSessionEntity = PingSessionEntity(
    id = id,
    targetHost = targetHost,
    resolvedIp = resolvedIp,
    timestampMillis = timestampMillis,
    packetCount = packetCount,
    packetSizeBytes = packetSizeBytes,
    intervalSeconds = intervalSeconds,
    timeoutSeconds = timeoutSeconds,
    sentCount = sentCount,
    receivedCount = receivedCount,
    lostCount = lostCount,
    packetLossPercent = packetLossPercent,
    avgTimeMs = avgTimeMs,
    minTimeMs = minTimeMs,
    maxTimeMs = maxTimeMs,
    jitterMs = jitterMs
)

fun PingResultEntity.toDomain(): PingPacketResult = PingPacketResult(
    sequenceNumber = sequenceNumber,
    responseTimeMs = responseTimeMs,
    ttl = ttl,
    status = runCatching { PacketStatus.valueOf(status) }.getOrDefault(PacketStatus.FAILED),
    resolvedIp = resolvedIp,
    timestampMillis = timestampMillis
)

fun PingPacketResult.toEntity(sessionId: Long): PingResultEntity = PingResultEntity(
    sessionId = sessionId,
    sequenceNumber = sequenceNumber,
    responseTimeMs = responseTimeMs,
    ttl = ttl,
    status = status.name,
    resolvedIp = resolvedIp,
    timestampMillis = timestampMillis
)

fun PingSessionWithResultsEntity.toDomain(): PingSessionWithResults = PingSessionWithResults(
    session = session.toDomain(),
    results = results.sortedBy { it.sequenceNumber }.map { it.toDomain() }
)
