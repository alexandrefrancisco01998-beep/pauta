package com.ap.pautaa.seguir


class Seguidor(
    val id: String,
    val name: String,
    val specialty: String,
    val photoUrl: String,
    val email: String,
    val followersCount: Int,
    var isOnline: Boolean = false,

    var isFollowing: Boolean = false
) {
    // Copy function para facilitar atualizações imutáveis
    fun copy(
        id: String = this.id,
        name: String = this.name,
        specialty: String = this.specialty,
        photoUrl: String = this.photoUrl,
        followersCount: Int = this.followersCount,

        isFollowing: Boolean = this.isFollowing
    ): Seguidor {
        return Seguidor(id, name, specialty, photoUrl, email, followersCount, isFollowing)
    }
}

