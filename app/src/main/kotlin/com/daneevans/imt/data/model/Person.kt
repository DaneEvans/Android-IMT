package com.daneevans.imt.data.model

data class Person(
    val id: String,
    val name: String,
    val statusId: String? = null,
    val lastUpdated: Long
)
