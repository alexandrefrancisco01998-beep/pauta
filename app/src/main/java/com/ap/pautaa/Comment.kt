package com.ap.pautaa

data class Comment(
    val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val userProfileImageUrl: String = "",
    val content: String = "",
    val timestamp: Long = 0
)