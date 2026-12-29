package com.example.domain

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class UnitDimension(val labelId: String) {
    WEIGHT("Berat"),
    VOLUME("Volume"),
    COUNT("Satuan"),
    PACK("Kemasan"),
    LENGTH("Panjang"),
    AREA("Luas"),
    CUSTOM("Kustom")
}

enum class MaterialUnit(
    val code: String,
    val shortLabel: String,
    val displayName: String,
    val dimension: UnitDimension,
    val toBaseFactor: Double
) {
    GRAM("g", "g", "Gram (g)", UnitDimension.WEIGHT, 1.0),
    KILOGRAM("kg", "kg", "Kilogram (kg)", UnitDimension.WEIGHT, 1000.0),
    MILLILITER("ml", "ml", "Mililiter (ml)", UnitDimension.VOLUME, 1.0),
    LITER("l", "L", "Liter (L)", UnitDimension.VOLUME, 1000.0),
    PIECES("pcs", "pcs", "Pieces (pcs)", UnitDimension.COUNT, 1.0),
    PACK("pack", "pack", "Pack (pack)", UnitDimension.PACK, 1.0),
    CENTIMETER("cm", "cm", "Sentimeter (cm)", UnitDimension.LENGTH, 1.0),
    METER("m", "m", "Meter (m)", UnitDimension.LENGTH, 100.0),
    SQ_CENTIMETER("cm2", "cm²", "Sentimeter Persegi (cm²)", UnitDimension.AREA, 1.0),
    SQ_METER("m2", "m²", "Meter Persegi (m²)", UnitDimension.AREA, 10000.0),
    CUSTOM("custom", "kustom", "Satuan Kustom", UnitDimension.CUSTOM, 1.0);

    companion object {
        fun fromCode(code: String): MaterialUnit =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: PIECES

        fun compatibleUnitsFor(purchaseUnit: MaterialUnit): List<MaterialUnit> =
            when (purchaseUnit.dimension) {
                UnitDimension.WEIGHT -> listOf(GRAM, KILOGRAM)
                UnitDimension.VOLUME -> listOf(MILLILITER, LITER)
                UnitDimension.COUNT -> listOf(PIECES)
                UnitDimension.PACK -> listOf(PACK)
                UnitDimension.LENGTH -> listOf(CENTIMETER, METER)
                UnitDimension.AREA -> listOf(SQ_CENTIMETER, SQ_METER)
                UnitDimension.CUSTOM -> listOf(CUSTOM)
            }
    }
}

sealed interface ConversionResult {
    data class Valid(
        val cost: Double,
        val normalizedRatio: Double
    ) : ConversionResult

    data class Incompatible(
        val message: String
    ) : ConversionResult
}

object UnitConverter {
    /**
     * Calculates material cost strictly for compatible dimensions.
     * Never converts weight (g/kg) into volume (ml/L) without density information.
     */
    fun calculateCost(
        purchasePrice: Double,
        purchaseQuantity: Double,
        purchaseUnit: MaterialUnit,
        purchaseCustomUnit: String,
        usageQuantity: Double,
        usageUnit: MaterialUnit,
        usageCustomUnit: String = purchaseCustomUnit
    ): ConversionResult {
        if (purchasePrice <= 0.0 || purchaseQuantity <= 0.0) {
            return ConversionResult.Incompatible("Harga beli dan jumlah pembelian bahan harus lebih dari 0.")
        }
        if (usageQuantity < 0.0) {
            return ConversionResult.Incompatible("Jumlah pemakaian tidak boleh negatif.")
        }
        if (usageQuantity == 0.0) {
            return ConversionResult.Valid(cost = 0.0, normalizedRatio = 0.0)
        }

        val isWeightVolumeMismatch =
            (purchaseUnit.dimension == UnitDimension.WEIGHT && usageUnit.dimension == UnitDimension.VOLUME) ||
                (purchaseUnit.dimension == UnitDimension.VOLUME && usageUnit.dimension == UnitDimension.WEIGHT)

        if (isWeightVolumeMismatch) {
            return ConversionResult.Incompatible(
                "Konversi berat (${purchaseUnit.shortLabel}) ke volume (${usageUnit.shortLabel}) tidak diizinkan tanpa data massa jenis (densitas)."
            )
        }

        if (purchaseUnit.dimension != usageUnit.dimension) {
            return ConversionResult.Incompatible(
                "Satuan ${usageUnit.displayName} tidak kompatibel dengan satuan pembelian ${purchaseUnit.displayName}."
            )
        }

        if (purchaseUnit == MaterialUnit.CUSTOM) {
            val cleanPurchase = purchaseCustomUnit.trim()
            val cleanUsage = usageCustomUnit.trim()
            if (cleanPurchase.isBlank() || !cleanPurchase.equals(cleanUsage, ignoreCase = true)) {
                return ConversionResult.Incompatible(
                    "Satuan kustom harus sama persis (${cleanPurchase.ifBlank { "kustom" }})."
                )
            }
            val ratio = usageQuantity / purchaseQuantity
            return ConversionResult.Valid(cost = purchasePrice * ratio, normalizedRatio = ratio)
        }

        val purchaseInBase = purchaseQuantity * purchaseUnit.toBaseFactor
        val usageInBase = usageQuantity * usageUnit.toBaseFactor
        val ratio = usageInBase / purchaseInBase
        return ConversionResult.Valid(cost = purchasePrice * ratio, normalizedRatio = ratio)
    }

    fun unitDisplayLabel(unitCode: String, customUnitName: String): String {
        val unit = MaterialUnit.fromCode(unitCode)
        return if (unit == MaterialUnit.CUSTOM) {
            customUnitName.trim().ifBlank { "unit" }
        } else {
            unit.shortLabel
        }
    }

    fun pricePerSingleUnit(purchasePrice: Double, purchaseQuantity: Double): Double {
        if (purchaseQuantity <= 0.0) return 0.0
        return purchasePrice / purchaseQuantity
    }
}

object InteraFormatters {
    private val idLocale = Locale.Builder().setLanguage("id").setRegion("ID").build()

    fun formatRupiah(amount: Double): String {
        val rounded = kotlin.math.round(amount).toLong()
        val formatter = NumberFormat.getNumberInstance(idLocale)
        return "Rp ${formatter.format(rounded)}"
    }

    fun formatNumber(value: Double): String {
        return if (value % 1.0 == 0.0) {
            value.toLong().toString()
        } else {
            String.format(idLocale, "%.2f", value).trimEnd('0').trimEnd(',')
        }
    }

    fun formatDateTime(millis: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm", idLocale)
        return sdf.format(Date(millis))
    }

    fun formatDateShort(millis: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy", idLocale)
        return sdf.format(Date(millis))
    }

    fun parseDecimal(input: String): Double? {
        val normalized = input.trim().replace(",", ".")
        if (normalized.isEmpty()) return null
        return normalized.toDoubleOrNull()
    }
}
