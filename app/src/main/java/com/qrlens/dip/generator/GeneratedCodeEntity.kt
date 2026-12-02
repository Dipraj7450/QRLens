package com.qrlens.dip.generator

import android.graphics.Color

enum class QrModuleShape(val label: String) {
    SQUARE("Square"),
    ROUNDED("Rounded"),
    DOTS("Dots")
}

enum class QrFinderShape(val label: String) {
    SQUARE("Sharp"),
    ROUNDED("Rounded"),
    CIRCLE("Circle")
}

data class GeneratedCodeEntity(
    val id: Long = 0L,
    val payload: String,
    val title: String,
    val generatorType: String,
    val barcodeFormat: String = "QR_CODE",
    val foregroundArgb: Int = Color.BLACK,
    val backgroundArgb: Int = Color.WHITE,
    val gradientEndArgb: Int? = null,
    val errorCorrection: String = "MEDIUM",
    val moduleShape: String = QrModuleShape.SQUARE.name,
    val finderShape: String = QrFinderShape.SQUARE.name,
    val transparentBg: Boolean = false,
    val frameLabel: String = "",
    val timestampMillis: Long = System.currentTimeMillis()
)

data class DesignPresetEntity(
    val id: Long = 0L,
    val name: String,
    val foregroundArgb: Int = Color.BLACK,
    val backgroundArgb: Int = Color.WHITE,
    val gradientEndArgb: Int? = null,
    val errorCorrection: String = "MEDIUM",
    val moduleShape: String = QrModuleShape.SQUARE.name,
    val finderShape: String = QrFinderShape.SQUARE.name,
    val transparentBg: Boolean = false,
    val frameLabel: String = "",
    val createdMillis: Long = System.currentTimeMillis()
)
