package com.example.lstridee.data.model
import kotlinx.serialization.Serializable

@Serializable
data class NetworkRegisterRequest(
    val name: String,
    val gender: String,
    val email: String,
    val password: String,
)
@Serializable
data class NetworkLoginRequest(
    val email: String,
    val password: String,
    val fcmtoken: String
)
@Serializable
data class NetworkLogoutRequest(
    val fcmtoken: String
)
@Serializable
data class NetworkLoginResponse(
    val success: Boolean,
    val data: NetworkLoginData?
)

@Serializable
data class NetworkLoginData(
    val id: String?,
    val user: NetworkUserData?,
    val accessToken: String?,
    val customtoken: String?
)

@Serializable
data class NetworkUserData(
    val id: String,
    val name: String,
    val email: String,
    val profileImage: String?,
    val role: String
)
