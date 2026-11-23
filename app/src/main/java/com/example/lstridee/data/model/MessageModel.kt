package com.example.lstridee.data.model

import kotlinx.serialization.Serializable

@Serializable
data class NetworkMessageRequest(
    val text: String,
)