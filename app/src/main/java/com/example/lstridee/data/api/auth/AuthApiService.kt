package com.example.lstridee.data.api.auth

import com.example.lstridee.data.model.NetworkLoginRequest
import com.example.lstridee.data.model.NetworkLoginResponse
import com.example.lstridee.data.model.NetworkRegisterRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

interface NetworkAuthApiService {

    @POST("api/auth/register")
    suspend fun register(@Body request: NetworkRegisterRequest): Response<Unit>

    @POST("api/auth/login")
    suspend fun login(@Body request: NetworkLoginRequest): Response<NetworkLoginResponse>
}
