package com.example.lstridee.data.api

import com.example.lstridee.data.model.NetworkMessageRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Path

interface NetworkMessageApiService {
    @POST("api/message/{chatId}")
    suspend fun message(
        @Path("chatId") chatId: String,
        @Body request: NetworkMessageRequest
    ): Response<Unit>
}
