package com.aura.music.model

data class AuraPlaylist(
    val id: String,
    val name: String,
    val trackIds: List<Long>,
    val createdAt: Long = System.currentTimeMillis()
)
