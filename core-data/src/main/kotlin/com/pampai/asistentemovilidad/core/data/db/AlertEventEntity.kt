package com.pampai.asistentemovilidad.core.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Versión mínima de la tabla `eventos_alerta` de arquitectura.md §8.2: registra
 * cada alerta efectivamente anunciada (no cada frame analizado). Los campos de
 * sesión/feedback de la tabla completa quedan para cuando exista el lazo de
 * retroalimentación (Sprint 3 del doc de selección de ML).
 */
@Entity(tableName = "eventos_alerta")
data class AlertEventEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val timestampMs: Long,
    val label: String,
    val confidence: Float,
    val side: String,
)
