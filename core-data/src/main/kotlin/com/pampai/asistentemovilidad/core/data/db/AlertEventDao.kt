package com.pampai.asistentemovilidad.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AlertEventDao {
    @Insert
    suspend fun insertAll(events: List<AlertEventEntity>)

    @Query("SELECT * FROM eventos_alerta ORDER BY timestampMs DESC LIMIT :limit")
    fun recent(limit: Int): Flow<List<AlertEventEntity>>
}
