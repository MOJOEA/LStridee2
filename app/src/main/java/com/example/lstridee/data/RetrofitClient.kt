package com.example.lstridee.data.api

import android.content.Context
import com.example.lstridee.data.api.auth.NetworkAuthApiService
import com.example.lstridee.data.api.auth.NetworkLogoutApiService
import com.example.lstridee.data.api.NetworkMessageApiService

import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import com.example.lstridee.data.local.SecureTokenManager

object SecureRetrofitClient {
    private const val BASE_URL = "http://10.0.2.2:3000"
    private var tokenManager: SecureTokenManager? = null

    fun init(context: Context) {
        if (tokenManager == null) {
            tokenManager = SecureTokenManager(context.applicationContext)
        }
    }

    private val publicRetrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    // ฟังก์ชัน: สร้าง Retrofit สำหรับ API ที่ต้องใช้ Token (ดึง token จาก tokenManager เอง)
    private fun PrivateRetrofit(): Retrofit {
        val interceptor = Interceptor { chain ->
            val token = tokenManager?.getAccessToken() ?: ""
            chain.proceed(
                chain.request().newBuilder()
                    .header("Authorization", "Bearer $token")
                    .build()
            )
        }

        val client = OkHttpClient.Builder()
            .addInterceptor(interceptor)
            .build()

        return Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    val authPublicApi: NetworkAuthApiService by lazy {
        publicRetrofit.create(NetworkAuthApiService::class.java)
    }

    val logoutPrivateApi: NetworkLogoutApiService by lazy {
        PrivateRetrofit().create(NetworkLogoutApiService::class.java)
    }

    val messagePrivateApi: NetworkMessageApiService by lazy {
        PrivateRetrofit().create(NetworkMessageApiService::class.java)
    }

}
