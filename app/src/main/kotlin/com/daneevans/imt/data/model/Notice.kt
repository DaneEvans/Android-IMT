package com.daneevans.imt.data.model

data class Notice(
    val id: String,
    val title: String,
    val body: String,
    val author: String,
    val timestamp: Long
)
