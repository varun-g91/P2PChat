package com.example.peerdirect.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.example.peerdirect.data.models.UserProfile
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM user_profile WHERE id = 1")
    fun getProfile(): Flow<UserProfile?>

    @Upsert
    suspend fun saveProfile(profile: UserProfile)

}