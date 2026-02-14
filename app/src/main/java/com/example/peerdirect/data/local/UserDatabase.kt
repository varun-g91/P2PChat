package com.example.peerdirect.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.peerdirect.data.models.ConnectedPeer
import com.example.peerdirect.data.models.UserProfile

@Database(entities = [UserProfile::class, ConnectedPeer::class], version = 3, exportSchema = false)
abstract class UserDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun connectedPeerDao(): ConnectedPeerDao
}