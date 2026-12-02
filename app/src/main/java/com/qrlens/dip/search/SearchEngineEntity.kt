package com.qrlens.dip.search

data class SearchEngineEntity(
    val id: Long = 0L,
    val name: String,
    val urlTemplate: String,
    val isDefault: Boolean = false,
    val isCustom: Boolean = true
)
