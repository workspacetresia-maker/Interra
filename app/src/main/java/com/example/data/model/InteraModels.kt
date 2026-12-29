package com.example.data.model

import androidx.annotation.Keep
import com.example.domain.MaterialUnit
import com.example.domain.UnitConverter
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class MaterialCategory(val code: String, val label: String) {
    TANK("TANK", "Tank & Kaca"),
    MEDIA("MEDIA", "Media Tanam"),
    TANAMAN("TANAMAN", "Tanaman"),
    DEKORASI("DEKORASI", "Dekorasi"),
    PENDUKUNG("PENDUKUNG", "Pendukung");

    companion object {
        fun fromCode(code: String): MaterialCategory =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: PENDUKUNG
    }
}

enum class CalculatorType(val code: String, val label: String) {
    TANK("TANK", "Kalkulator Tank"),
    MEDIA_TANAM("MEDIA_TANAM", "Kalkulator Media Tanam"),
    TANAMAN("TANAMAN", "Kalkulator Tanaman"),
    TERRARIUM_JADI("TERRARIUM_JADI", "Kalkulator Terrarium Jadi");

    companion object {
        fun fromCode(code: String): CalculatorType =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: TANK
    }
}

enum class TerrariumCategory(val code: String, val label: String, val subtitle: String) {
    LIVING(
        code = "LIVING",
        label = "Living Terrarium",
        subtitle = "Terarium hidup dengan media tanam aktif, lumut, dan tanaman hidup."
    ),
    ARTIFICIAL(
        code = "ARTIFICIAL",
        label = "Artificial Terrarium",
        subtitle = "Terarium artifisial dengan substrat dekoratif dan tanaman sintetis."
    );

    companion object {
        fun fromCode(code: String): TerrariumCategory =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: LIVING
    }
}

@Keep
@IgnoreExtraProperties
data class MaterialItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val category: String = MaterialCategory.PENDUKUNG.code,
    val purchasePrice: Double = 0.0,
    val purchaseQuantity: Double = 1.0,
    val unitCode: String = MaterialUnit.PIECES.code,
    val customUnitName: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun materialUnit(): MaterialUnit = MaterialUnit.fromCode(unitCode)

    fun materialCategory(): MaterialCategory = MaterialCategory.fromCode(category)

    fun displayUnit(): String = UnitConverter.unitDisplayLabel(unitCode, customUnitName)

    fun pricePerUnit(): Double = UnitConverter.pricePerSingleUnit(purchasePrice, purchaseQuantity)
}

data class CostBreakdownItem(
    val name: String,
    val usageLabel: String,
    val costPerUnit: Double,
    val note: String = ""
)

data class HppReportPayload(
    val calculatorType: CalculatorType,
    val subCategoryLabel: String = "",
    val title: String,
    val summarySubtitle: String,
    val batchQuantity: Int,
    val unitCost: Double,
    val totalBatchCost: Double,
    val profitMarginPercent: Double,
    val suggestedSellingPrice: Double,
    val breakdown: List<CostBreakdownItem>,
    val createdAtMillis: Long = System.currentTimeMillis()
)
