package com.safeguard.trustnet.utils

import android.content.Context
import android.content.SharedPreferences

class AuthManager(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("TrustNetAuth", Context.MODE_PRIVATE)

    // Save user details
    fun registerUser(name: String, email: String, phone: String, password: String): Boolean {
        return try {
            prefs.edit().apply {
                putString("user_name", name)
                putString("user_email", email)
                putString("user_phone", phone)
                putString("user_password", password)
                putBoolean("is_logged_in", true)
                apply()
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    // Check login
    fun loginUser(email: String, password: String): Boolean {
        val savedEmail = prefs.getString("user_email", "")
        val savedPassword = prefs.getString("user_password", "")

        return if (email == savedEmail && password == savedPassword) {
            prefs.edit().putBoolean("is_logged_in", true).apply()
            true
        } else {
            false
        }
    }

    // Check if logged in
    fun isLoggedIn(): Boolean {
        return prefs.getBoolean("is_logged_in", false)
    }

    // Get user name
    fun getUserName(): String {
        return prefs.getString("user_name", "User") ?: "User"
    }

    // NEW: extra getters used by Profile / Settings
    fun getUserEmail(): String {
        return prefs.getString("user_email", "") ?: ""
    }

    fun getUserPhone(): String {
        return prefs.getString("user_phone", "") ?: ""
    }

    // Logout
    fun logout() {
        prefs.edit().putBoolean("is_logged_in", false).apply()
    }

    // Check if email exists
    fun emailExists(email: String): Boolean {
        val savedEmail = prefs.getString("user_email", "")
        return email == savedEmail
    }
}