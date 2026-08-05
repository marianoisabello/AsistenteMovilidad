package com.pampai.asistentemovilidad.core.data

import android.content.Context
import com.pampai.asistentemovilidad.core.data.db.AlertEventEntity
import com.pampai.asistentemovilidad.core.data.db.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * "Persistir es copiar, no esperar": [record] nunca suspende ni toca el disco —
 * encola en un [Channel] y una única coroutine drena en lotes de hasta
 * [BATCH_MAX_SIZE] eventos o cada [BATCH_WINDOW_MS] ms, lo primero que ocurra
 * (arquitectura.md §8, "Escritura por lotes"). Si el buffer se llena, el evento
 * más nuevo se descarta antes que bloquear al llamador.
 */
class AlertHistoryRepository(context: Context) {

    private val dao = AppDatabase.getInstance(context).alertEventDao()
    private val channel = Channel<AlertEventEntity>(capacity = 256)
    private val writerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        writerScope.launch { drainLoop() }
    }

    /** Fire-and-forget: seguro de llamar desde el hilo de análisis de cámara. */
    fun record(label: String, confidence: Float, side: String) {
        channel.trySend(
            AlertEventEntity(
                timestampMs = System.currentTimeMillis(),
                label = label,
                confidence = confidence,
                side = side,
            ),
        )
    }

    fun recentEvents(limit: Int = 20): Flow<List<AlertEventEntity>> = dao.recent(limit)

    private suspend fun drainLoop() {
        val batch = ArrayList<AlertEventEntity>(BATCH_MAX_SIZE)
        while (true) {
            batch.add(channel.receive())
            withTimeoutOrNull(BATCH_WINDOW_MS) {
                while (batch.size < BATCH_MAX_SIZE) {
                    batch.add(channel.receive())
                }
            }
            dao.insertAll(batch)
            batch.clear()
        }
    }

    private companion object {
        const val BATCH_WINDOW_MS = 500L
        const val BATCH_MAX_SIZE = 50
    }
}
