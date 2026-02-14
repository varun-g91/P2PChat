package com.example.peerdirect.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.peerdirect.data.models.ConnectedPeer
import kotlinx.coroutines.flow.Flow

@Dao
interface ConnectedPeerDao {
    @Query("SELECT * FROM connected_peers ORDER BY lastConnected DESC")
    fun getAllConnectedPeers(): Flow<List<ConnectedPeer>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPeer(peer: ConnectedPeer)

    @Query("DELETE FROM connected_peers")
    suspend fun clearAll()
}