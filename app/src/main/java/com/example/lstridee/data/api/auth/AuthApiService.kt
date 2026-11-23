package com.example.lstridee.data.api.auth
import com.example.lstridee.data.model.NetworkLoginRequest
import com.example.lstridee.data.model.NetworkLogoutRequest

import com.example.lstridee.data.model.NetworkLoginResponse
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.POST

interface NetworkAuthApiService {
    @POST("api/auth/login")
    fun login(@Body request: NetworkLoginRequest): Call<NetworkLoginResponse>
}
