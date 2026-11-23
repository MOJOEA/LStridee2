package com.example.lstridee.data.api.auth

import com.example.lstridee.data.model.NetworkLogoutRequest
import com.example.lstridee.data.model.NetworkLoginResponse
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.Response

interface NetworkLogoutApiService {
    @POST("api/auth/logout")
    suspend fun logout(@Body request: NetworkLogoutRequest): Response<Unit>
}