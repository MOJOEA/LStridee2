package com.example.lstridee.data.local

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import com.example.lstridee.data.model.NetworkUserData

class SecureTokenManager(context: Context) {
    private val masterKeyAlias = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)

    private val prefs = EncryptedSharedPreferences.create(
        "secure_auth_prefs",
        masterKeyAlias,
        context.applicationContext,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    companion object {
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_USER_EMAIL = "user_email"
        private const val KEY_USER_IMAGE = "user_image"
        private const val KEY_USER_ROLE = "user_role"
    }

    // ฟังก์ชัน: ตรวจสอบว่ามี Access Token หรือไม่
    fun hasAccessToken() = !getAccessToken().isNullOrEmpty()


    // ฟังก์ชัน: บันทึก Access Token
    fun saveAccessToken(token: String) {
        prefs.edit().putString(KEY_ACCESS_TOKEN, token).apply()
    }

    // ฟังก์ชัน: ดึง Access Token
    fun getAccessToken(): String? = prefs.getString(KEY_ACCESS_TOKEN, null)

    // ฟังก์ชัน: บันทึกข้อมูลโปรไฟล์ผู้ใช้
    fun saveUser(user: NetworkUserData) {
        prefs.edit()
            .putString(KEY_USER_ID, user.id)
            .putString(KEY_USER_NAME, user.name)
            .putString(KEY_USER_EMAIL, user.email)
            .putString(KEY_USER_IMAGE, user.profileImage)
            .putString(KEY_USER_ROLE, user.role)
            .apply()
    }

    // ฟังก์ชัน: ดึงข้อมูลโปรไฟล์ผู้ใช้
    fun getUser(): NetworkUserData? {
        val id = prefs.getString(KEY_USER_ID, null) ?: return null
        return NetworkUserData(
            id = id,
            name = prefs.getString(KEY_USER_NAME, "") ?: "",
            email = prefs.getString(KEY_USER_EMAIL, "") ?: "",
            profileImage = prefs.getString(KEY_USER_IMAGE, null),
            role = prefs.getString(KEY_USER_ROLE, "") ?: ""
        )
    }

    // ฟังก์ชัน: ล้างข้อมูล Token และข้อมูลผู้ใช้
    fun clearToken() {
        prefs.edit().clear().apply()
    }
}
