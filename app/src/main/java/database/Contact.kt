package com.safeguard.trustnet.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "contacts")
data class Contact(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val name: String,
    val phoneNumber: String,
    val email: String = "",
    val relation: String = "",
    val isTrusted: Boolean = false,
    val addedAt: Long = System.currentTimeMillis()
)