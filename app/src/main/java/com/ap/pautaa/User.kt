package com.ap.pautaa

data class User(
    val id: String = "",
    val name: String = "",
    val email: String = "",
    val profileImageUrl: String = "",
    val bio: String = "",
    val subject: String = "",  // Matéria que o professor leciona
    val school: String = "",   // Escola onde trabalha
    val educationLevel: String = "", // Nível de ensino (fundamental, médio, etc.)
    val interests: List<String> = listOf(),
    val followers: List<String> = listOf(),
    val following: List<String> = listOf()
)