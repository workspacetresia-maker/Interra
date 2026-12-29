package com.example.ui.screens.calculators

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.CalculatorType
import com.example.data.model.CostBreakdownItem
import com.example.data.model.HppReportPayload
import com.example.data.model.MaterialCategory
import com.example.data.model.MaterialItem
import com.example.domain.ConversionResult
import com.example.domain.InteraFormatters
import com.example.domain.MaterialUnit
import com.example.ui.components.HppResultSummaryCard
import com.example.ui.components.InteraCard
import com.example.ui.components.InteraSubScreenTopBar
import com.example.ui.components.InteraTextField
import com.example.ui.components.MaterialPickerBottomSheet
import com.example.ui.components.MaterialUsageLine
import com.example.ui.components.MaterialUsageRowCard
import com.example.ui.components.SectionHeading
import com.example.ui.components.UnitConversionNoticeBanner

@Composable
fun TankCalculatorScreen(
    materials: List<MaterialItem>,
    defaultMarginPercent: Double,
    isExportingPdf: Boolean,
    onBack: () -> Unit,
    onNavigateToMaterials: () -> Unit,
    onSaveHistory: (HppReportPayload) -> Unit,
    onExportPdf: (HppReportPayload) -> Unit
) {
    var tankName by remember { mutableStateOf("") }
    var lengthCm by remember { mutableStateOf("20") }
    var widthCm by remember { mutableStateOf("15") }
    var heightCm by remember { mutableStateOf("20") }
    var batchQtyInput by remember { mutableStateOf("5") }
    var includeTopLid by remember { mutableStateOf(false) }

    var toleranceMmInput by remember { mutableStateOf("2") }
    var defectPercentInput by remember { mutableStateOf("5") }
    var glassPricePerM2Input by remember { mutableStateOf("250000") }
    var selectedGlassLabel by remember { mutableStateOf("Kaca Bening 5 mm") }
    var laborOtherCostInput by remember { mutableStateOf("5000") }
    var marginPercentInput by remember {
        mutableStateOf(InteraFormatters.formatNumber(defaultMarginPercent).replace(",", "."))
    }

    var nextLineId by remember { mutableLongStateOf(1L) }
    val supportLines = remember { mutableStateListOf<MaterialUsageLine>() }
    var showSupportPicker by remember { mutableStateOf(false) }
    var showGlassPicker by remember { mutableStateOf(false) }

    val p = (InteraFormatters.parseDecimal(lengthCm) ?: 0.0).coerceAtLeast(0.0)
    val l = (InteraFormatters.parseDecimal(widthCm) ?: 0.0).coerceAtLeast(0.0)
    val t = (InteraFormatters.parseDecimal(heightCm) ?: 0.0).coerceAtLeast(0.0)
    val batchQty = (batchQtyInput.trim().toIntOrNull() ?: 1).coerceAtLeast(1)
    val tolCm = ((InteraFormatters.parseDecimal(toleranceMmInput) ?: 0.0).coerceAtLeast(0.0)) / 10.0
    val defectPct = (InteraFormatters.parseDecimal(defectPercentInput) ?: 0.0).coerceAtLeast(0.0)
    val glassPricePerM2 = (InteraFormatters.parseDecimal(glassPricePerM2Input) ?: 0.0).coerceAtLeast(0.0)
    val laborOtherCost = (InteraFormatters.parseDecimal(laborOtherCostInput) ?: 0.0).coerceAtLeast(0.0)
    val marginPct = (InteraFormatters.parseDecimal(marginPercentInput) ?: 0.0).coerceAtLeast(0.0)

    // Calculate glass surface area (5 sides open or 6 sides closed) with cutting tolerance
    val baseAreaCm2 = (p + tolCm) * (l + tolCm)
    val frontBackAreaCm2 = 2.0 * (p + tolCm) * (t + tolCm)
    val leftRightAreaCm2 = 2.0 * (l + tolCm) * (t + tolCm)
    val totalAreaCm2 = baseAreaCm2 * (if (includeTopLid) 2.0 else 1.0) + frontBackAreaCm2 + leftRightAreaCm2
    val totalAreaM2 = totalAreaCm2 / 10_000.0
    val glassCostPerTank = totalAreaM2 * glassPricePerM2 * (1.0 + defectPct / 100.0)

    val breakdown = buildList {
        add(
            CostBreakdownItem(
                name = selectedGlassLabel.ifBlank { "Kaca Tank" },
                usageLabel = "${InteraFormatters.formatNumber(totalAreaCm2)} cm² (${
                    String.format(java.util.Locale.US, "%.3f", totalAreaM2)
                } m²)",
                costPerUnit = glassCostPerTank,
                note = "Toleransi ${InteraFormatters.formatNumber(tolCm * 10)} mm, cacat ${InteraFormatters.formatNumber(defectPct)}%"
            )
        )
        supportLines.forEach { line ->
            val result = line.evaluate()
            if (result is ConversionResult.Valid && result.cost > 0.0) {
                add(
                    CostBreakdownItem(
                        name = line.material.name,
                        usageLabel = line.formattedUsage(),
                        costPerUnit = result.cost
                    )
                )
            }
        }
        if (laborOtherCost > 0.0) {
            add(
                CostBreakdownItem(
                    name = "Tenaga Kerja & Pendukung Lain",
                    usageLabel = "Per 1 tank",
                    costPerUnit = laborOtherCost
                )
            )
        }
    }

    val unitCost = breakdown.sumOf { it.costPerUnit }
    val totalBatchCost = unitCost * batchQty
    val suggestedSellingPrice = unitCost * (1.0 + marginPct / 100.0)

    val computedTitle = tankName.trim().ifBlank {
        "Tank Kaca ${InteraFormatters.formatNumber(p)} × ${InteraFormatters.formatNumber(l)} × ${InteraFormatters.formatNumber(t)} cm"
    }
    val lidLabel = if (includeTopLid) "6 sisi (tertutup)" else "5 sisi (terbuka)"
    val report = HppReportPayload(
        calculatorType = CalculatorType.TANK,
        subCategoryLabel = lidLabel,
        title = computedTitle,
        summarySubtitle = "$batchQty unit • Toleransi ${InteraFormatters.formatNumber(tolCm * 10)} mm • Cacat ${InteraFormatters.formatNumber(defectPct)}%",
        batchQuantity = batchQty,
        unitCost = unitCost,
        totalBatchCost = totalBatchCost,
        profitMarginPercent = marginPct,
        suggestedSellingPrice = suggestedSellingPrice,
        breakdown = breakdown
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        topBar = {
            InteraSubScreenTopBar(
                title = "Kalkulator Tank",
                subtitle = "Hitung HPP tank akuarium atau terarium kaca kosong",
                onBack = onBack
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Dimensions Card
                item {
                    InteraCard {
                        Text(
                            text = "Ukuran & Spesifikasi Tank",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        InteraTextField(
                            value = tankName,
                            onValueChange = { tankName = it },
                            label = "Nama Produk Tank (Opsional)",
                            placeholder = computedTitle,
                            modifier = Modifier.testTag("tank_name_input")
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            InteraTextField(
                                value = lengthCm,
                                onValueChange = { lengthCm = it },
                                label = "Panjang",
                                suffixText = "cm",
                                keyboardType = KeyboardType.Decimal,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tank_length_input")
                            )
                            InteraTextField(
                                value = widthCm,
                                onValueChange = { widthCm = it },
                                label = "Lebar",
                                suffixText = "cm",
                                keyboardType = KeyboardType.Decimal,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tank_width_input")
                            )
                            InteraTextField(
                                value = heightCm,
                                onValueChange = { heightCm = it },
                                label = "Tinggi",
                                suffixText = "cm",
                                keyboardType = KeyboardType.Decimal,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tank_height_input")
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilterChip(
                                selected = !includeTopLid,
                                onClick = { includeTopLid = false },
                                label = { Text("Terbuka (5 sisi)") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            )
                            FilterChip(
                                selected = includeTopLid,
                                onClick = { includeTopLid = true },
                                label = { Text("Tertutup (6 sisi)") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            InteraTextField(
                                value = batchQtyInput,
                                onValueChange = { batchQtyInput = it.filter(Char::isDigit) },
                                label = "Jumlah Produksi",
                                suffixText = "unit",
                                keyboardType = KeyboardType.Number,
                                modifier = Modifier.weight(1f)
                            )
                            InteraTextField(
                                value = marginPercentInput,
                                onValueChange = { marginPercentInput = it },
                                label = "Margin Jual",
                                suffixText = "%",
                                keyboardType = KeyboardType.Decimal,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Glass & Production Assumptions Card
                item {
                    InteraCard {
                        SectionHeading(
                            title = "Kaca & Asumsi Produksi",
                            actionText = "Pilih Kaca",
                            onActionClick = { showGlassPicker = true }
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        InteraTextField(
                            value = glassPricePerM2Input,
                            onValueChange = { glassPricePerM2Input = it },
                            label = "Harga Kaca ($selectedGlassLabel)",
                            prefixText = "Rp ",
                            suffixText = "/ m²",
                            keyboardType = KeyboardType.Decimal
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            InteraTextField(
                                value = toleranceMmInput,
                                onValueChange = { toleranceMmInput = it },
                                label = "Toleransi Potong",
                                suffixText = "mm",
                                keyboardType = KeyboardType.Decimal,
                                modifier = Modifier.weight(1f)
                            )
                            InteraTextField(
                                value = defectPercentInput,
                                onValueChange = { defectPercentInput = it },
                                label = "Tingkat Cacat",
                                suffixText = "%",
                                keyboardType = KeyboardType.Decimal,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Luas kaca terhitung / tank",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${InteraFormatters.formatNumber(totalAreaCm2)} cm²",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // Supporting Materials (Lem Silikon, Tape, etc.)
                item {
                    InteraCard {
                        SectionHeading(
                            title = "Bahan Pendukung Tank",
                            actionText = "+ Bahan",
                            onActionClick = { showSupportPicker = true }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Tambahkan lem silikon, isolasi/masking tape, atau bahan perakitan lain dari Database Bahan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        InteraTextField(
                            value = laborOtherCostInput,
                            onValueChange = { laborOtherCostInput = it },
                            label = "Tenaga Kerja & Pendukung Lain (Opsional)",
                            prefixText = "Rp ",
                            suffixText = "/ tank",
                            keyboardType = KeyboardType.Decimal
                        )
                    }
                }

                if (supportLines.isNotEmpty()) {
                    item { UnitConversionNoticeBanner() }

                    items(supportLines, key = { it.id }) { line ->
                        MaterialUsageRowCard(
                            line = line,
                            onQuantityChange = { updatedQty ->
                                val idx = supportLines.indexOfFirst { it.id == line.id }
                                if (idx >= 0) {
                                    supportLines[idx] = line.copy(usageQuantityInput = updatedQty)
                                }
                            },
                            onUnitChange = { updatedUnit ->
                                val idx = supportLines.indexOfFirst { it.id == line.id }
                                if (idx >= 0) {
                                    supportLines[idx] = line.copy(selectedUsageUnit = updatedUnit)
                                }
                            },
                            onRemove = { supportLines.removeAll { it.id == line.id } }
                        )
                    }
                }

                // Results Summary Card
                item {
                    HppResultSummaryCard(
                        report = report,
                        onSaveHistory = { onSaveHistory(report) },
                        onExportPdf = { onExportPdf(report) },
                        isExportingPdf = isExportingPdf,
                        saveButtonEnabled = unitCost > 0.0
                    )
                }

                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }

    if (showGlassPicker) {
        MaterialPickerBottomSheet(
            title = "Pilih Bahan Kaca",
            materials = materials,
            preferredCategory = MaterialCategory.TANK,
            onSelect = { item ->
                selectedGlassLabel = item.name
                val pricePerM2 = when (item.materialUnit()) {
                    MaterialUnit.SQ_METER -> item.pricePerUnit()
                    MaterialUnit.SQ_CENTIMETER -> item.pricePerUnit() * 10_000.0
                    else -> item.purchasePrice
                }
                glassPricePerM2Input = InteraFormatters.formatNumber(pricePerM2).replace(",", ".")
            },
            onDismiss = { showGlassPicker = false },
            onNavigateToMaterials = onNavigateToMaterials
        )
    }

    if (showSupportPicker) {
        MaterialPickerBottomSheet(
            title = "Pilih Bahan Pendukung Tank",
            materials = materials,
            preferredCategory = MaterialCategory.PENDUKUNG,
            onSelect = { item ->
                val defaultUnit = MaterialUnit.compatibleUnitsFor(item.materialUnit()).first()
                supportLines.add(
                    MaterialUsageLine(
                        id = nextLineId++,
                        material = item,
                        usageQuantityInput = "1",
                        selectedUsageUnit = defaultUnit
                    )
                )
            },
            onDismiss = { showSupportPicker = false },
            onNavigateToMaterials = onNavigateToMaterials
        )
    }
}
