package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ComputerHostDao {
    @Query("SELECT * FROM computer_hosts ORDER BY name ASC")
    fun observeAllHosts(): Flow<List<ComputerHostEntity>>

    @Query("SELECT * FROM computer_hosts WHERE id = :id LIMIT 1")
    suspend fun getHostById(id: String): ComputerHostEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHost(host: ComputerHostEntity)

    @Query("UPDATE computer_hosts SET lastSeenEpochMs = :lastSeen, lastKnownOs = :osName, lastKnownCpu = :cpuModel WHERE id = :id")
    suspend fun updateHostMetadata(id: String, lastSeen: Long, osName: String, cpuModel: String)

    @Query(
        "UPDATE computer_hosts SET lastSeenEpochMs = :lastSeen, lastKnownOs = :osName, lastKnownCpu = :cpuModel, " +
            "protocol = CASE WHEN protocol = 'AUTO' THEN :protocol ELSE protocol END WHERE id = :id",
    )
    suspend fun updateHostMetadataAndPinProtocol(
        id: String,
        lastSeen: Long,
        osName: String,
        cpuModel: String,
        protocol: String,
    )

    @Query("UPDATE computer_hosts SET routeMode = :routeMode WHERE id = :id")
    suspend fun updateRouteMode(id: String, routeMode: String)

    @Query("DELETE FROM computer_hosts WHERE id = :id")
    suspend fun deleteHostById(id: String)
}

@Dao
interface TelemetrySampleDao {
    @Query("SELECT * FROM telemetry_samples WHERE hostId = :hostId ORDER BY timestampMs DESC LIMIT :limit")
    fun observeRecentSamples(hostId: String, limit: Int = 60): Flow<List<TelemetrySampleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSample(sample: TelemetrySampleEntity)

    @Query("DELETE FROM telemetry_samples WHERE hostId = :hostId AND id NOT IN (SELECT id FROM telemetry_samples WHERE hostId = :hostId ORDER BY timestampMs DESC LIMIT :keepCount)")
    suspend fun trimHistoryForHost(hostId: String, keepCount: Int = 120)

    @Query("DELETE FROM telemetry_samples WHERE hostId = :hostId")
    suspend fun clearForHost(hostId: String)

    @Query("DELETE FROM telemetry_samples")
    suspend fun clearAll()
}
