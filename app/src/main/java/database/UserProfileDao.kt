package com.safeguard.trustnet.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update

@Dao
interface UserProfileDao {

    @Insert
    suspend fun insertProfile(profile: UserProfile): Long

    @Update
    suspend fun updateProfile(profile: UserProfile)

    @Query("SELECT * FROM user_profile WHERE id = :profileId LIMIT 1")
    suspend fun getProfileById(profileId: Int): UserProfile?

    @Query("SELECT * FROM user_profile WHERE isLoggedIn = 1 LIMIT 1")
    suspend fun getLoggedInProfile(): UserProfile?

    @Query("SELECT * FROM user_profile WHERE email = :email AND password = :password LIMIT 1")
    suspend fun login(email: String, password: String): UserProfile?

    @Query("SELECT * FROM user_profile WHERE email = :email LIMIT 1")
    suspend fun getProfileByEmail(email: String): UserProfile?

    @Query("UPDATE user_profile SET isLoggedIn = 1 WHERE id = :profileId")
    suspend fun setLoggedIn(profileId: Int)

    @Query("UPDATE user_profile SET isLoggedIn = 0")
    suspend fun logoutAll()

    @Query("SELECT * FROM user_profile")
    suspend fun getAllProfiles(): List<UserProfile>

    @Query("DELETE FROM user_profile WHERE id = :userId")
    suspend fun deleteProfile(userId: Int)
}
