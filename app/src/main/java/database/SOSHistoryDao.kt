package com.safeguard.trustnet.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update

@Dao
interface SOSHistoryDao {

    @Insert
    suspend fun insertSOSEvent(event: SOSHistory): Long

    @Query("SELECT * FROM sos_history ORDER BY timestamp DESC")
    suspend fun getAllHistory(): List<SOSHistory>

    @Query("SELECT * FROM sos_history WHERE isResolved = 0 ORDER BY timestamp DESC")
    suspend fun getActiveAlerts(): List<SOSHistory>

    @Update
    suspend fun updateSOSEvent(event: SOSHistory)

    @Query("DELETE FROM sos_history WHERE id = :eventId")
    suspend fun deleteEvent(eventId: Int)
}