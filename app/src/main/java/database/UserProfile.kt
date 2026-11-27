package com.safeguard.trustnet.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_profile")
data class UserProfile(
    @PrimaryKey(autoGenerate = true)
    var id: Int = 0,
    var name: String,
    var phoneNumber: String,
    var bloodGroup: String,
    var medicalInfo: String,
    var address: String,
    var emergencyMessage: String,

    // Authentication fields
    var email: String = "",
    var password: String = "",
    var createdAt: Long = System.currentTimeMillis(),
    var isLoggedIn: Boolean = false
)
