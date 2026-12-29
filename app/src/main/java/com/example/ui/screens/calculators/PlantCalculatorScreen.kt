package com.example.ui.screens.calculators

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.example.domain.UnitConverter
import com.example.ui.components.HppResultSummaryCard
import com.example.ui.components.InteraCard
import com.example.ui.components.InteraSubScreenTopBar
import com.example.ui.components.InteraTextField
import com.example.ui.components.MaterialPickerBottomSheet
import com.example.ui.components.MaterialUsageLine
import com.example.ui.components.MaterialUsageRowCard
import com.example.ui.components.SectionHeading

private data class QuickPlantItem(
    val id: Long,
    val name: String,
    val purchasePrice: Double,
    val purchaseQty: Double,
    val unitLabel: String,
    val usageQty: Double,
    val costPerUnit: Double
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlantCalculatorScreen(
    materials: List<MaterialItem>,
    defaultMarginPercent: Double,
    isExportingPdf: Boolean,
    onBack: () -> Unit,
    onNavigateToMaterials: () -> Unit,
    onSaveHistory: (HppReportPayload) -> Unit,
    onExportPdf: (HppReportPayload) -> Unit
) {
    var packageName by remember { mutableStateOf("Paket Tanaman Terarium") }
    var batchQtyInput by remember { mutableStateOf("5") }
    var wiltReserveInput by remember { mutableStateOf("5") }
    var marginPercentInput by remember {
        mutableStateOf(InteraFormatters.formatNumber(defaultMarginPercent).replace(",", "."))
    }

    var nextId by remember { mutableLongStateOf(1L) }
    val dbLines = remember { mutableStateListOf<MaterialUsageLine>() }
    val quickPlants = remember { mutableStateListOf<QuickPlantItem>() }
    var showMaterialPicker by remember { mutableStateOf(false) }

    var showQuickForm by remember { mutableStateOf(false) }
    var qName by remember { mutableStateOf("") }
    var qPrice by remember { mutableStateOf("") }
    var qBuyQty by remember { mutableStateOf("10") }
    var qUseQty by remember { mutableStateOf("2") }
    var qUnit by remember { mutableStateOf(MaterialUnit.PIECES) }
    var qCustomUnit by remember { mutableStateOf("") }
    var unitExpanded by remember { mutableStateOf(false) }
    var quickError by remember { mutableStateOf<String?>(null) }

    val batchQty = (batchQtyInput.trim().toIntOrNull() ?: 1).coerceAtLeast(1)
    val wiltPct = (InteraFormatters.parseDecimal(wiltReserveInput) ?: 0.0).coerceAtLeast(0.0)
    val marginPct = (InteraFormatters.parseDecimal(marginPercentInput) ?: 0.0).coerceAtLeast(0.0)

    val rawBreakdown = buildList {
        dbLines.forEach { line ->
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
        quickPlants.forEach { plant ->
            add(
                CostBreakdownItem(
                    name = plant.name,
                    usageLabel = "${InteraFormatters.formatNumber(plant.usageQty)} ${plant.unitLabel}",
                    costPerUnit = plant.costPerUnit,
                    note = "Beli ${InteraFormatters.formatRupiah(plant.purchasePrice)} / ${
                        InteraFormatters.formatNumber(plant.purchaseQty)
                    } ${plant.unitLabel}"
                )
            )
        }
    }

    val subtotalPlantCost = rawBreakdown.sumOf { it.costPerUnit }
    val wiltCost = subtotalPlantCost * (wiltPct / 100.0)
    val fullBreakdown = buildList {
        addAll(rawBreakdown)
        if (wiltCost > 0.0) {
            add(
                CostBreakdownItem(
                    name = "Cadangan Risiko Layu / Rusak",
                    usageLabel = "${InteraFormatters.formatNumber(wiltPct)}%",
                    costPerUnit = wiltCost
                )
            )
        }
    }

    val unitCost = subtotalPlantCost + wiltCost
    val totalBatchCost = unitCost * batchQty
    val suggestedSellingPrice = unitCost * (1.0 + marginPct / 100.0)

    val report = HppReportPayload(
        calculatorType = CalculatorType.TANAMAN,
        subCategoryLabel = "${rawBreakdown.size} jenis tanaman",
        title = packageName.trim().ifBlank { "Perhitungan Biaya Tanaman" },
        summarySubtitle = "$batchQty unit • Cadangan risiko ${InteraFormatters.formatNumber(wiltPct)}%",
        batchQuantity = batchQty,
        unitCost = unitCost,
        totalBatchCost = totalBatchCost,
        profitMarginPercent = marginPct,
        suggestedSellingPrice = suggestedSellingPrice,
        breakdown = fullBreakdown
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        topBar = {
            InteraSubScreenTopBar(
                title = "Kalkulator Tanaman",
                subtitle = "Hitung biaya tanaman berdasarkan harga beli dan pemakaian",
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
                item {
                    InteraCard {
                        Text(
                            text = "Detail Paket Tanaman",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        InteraTextField(
                            value = packageName,
                            onValueChange = { packageName = it },
                            label = "Nama Paket / Proyek Tanaman",
                            placeholder = "Contoh: Tanaman Terarium Kubah M",
                            modifier = Modifier.testTag("plant_name_input")
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            InteraTextField(
                                value = batchQtyInput,
                                onValueChange = { batchQtyInput = it.filter(Char::isDigit) },
                                label = "Jumlah Unit",
                                suffixText = "unit",
                                keyboardType = KeyboardType.Number,
                                modifier = Modifier.weight(1f)
                            )
                            InteraTextField(
                                value = wiltReserveInput,
                                onValueChange = { wiltReserveInput = it },
                                label = "Risiko Layu",
                                suffixText = "%",
                                keyboardType = KeyboardType.Decimal,
                                modifier = Modifier.weight(1f)
                            )
                            InteraTextField(
                                value = marginPercentInput,
                                onValueChange = { marginPercentInput = it },
                                label = "Margin",
                                suffixText = "%",
                                keyboardType = KeyboardType.Decimal,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                item {
                    InteraCard {
                        SectionHeading(title = "Daftar Tanaman Digunakan")
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { showMaterialPicker = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("plant_pick_material_button")
                            ) {
                                Icon(
                                    Icons.Outlined.Inventory2,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Dari Database")
                            }
                            OutlinedButton(
                                onClick = { showQuickForm = !showQuickForm },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("plant_quick_add_toggle")
                            ) {
                                Icon(
                                    Icons.Outlined.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Input Cepat")
                            }
                        }

                        if (showQuickForm) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Input Cepat Tanaman",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    InteraTextField(
                                        value = qName,
                                        onValueChange = {
                                            qName = it
                                            quickError = null
                                        },
                                        label = "Nama Tanaman",
                                        placeholder = "Contoh: Fittonia Merah / Anubias Nana"
                                    )
                                    InteraTextField(
                                        value = qPrice,
                                        onValueChange = {
                                            qPrice = it
                                            quickError = null
                                        },
                                        label = "Harga Pembelian",
                                        prefixText = "Rp ",
                                        keyboardType = KeyboardType.Decimal
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        InteraTextField(
                                            value = qBuyQty,
                                            onValueChange = {
                                                qBuyQty = it
                                                quickError = null
                                            },
                                            label = "Jumlah Beli",
                                            keyboardType = KeyboardType.Decimal,
                                            modifier = Modifier.weight(1f)
                                        )
                                        ExposedDropdownMenuBox(
                                            expanded = unitExpanded,
                                            onExpandedChange = { unitExpanded = !unitExpanded },
                                            modifier = Modifier.weight(1.2f)
                                        ) {
                                            OutlinedTextField(
                                                value = qUnit.shortLabel,
                                                onValueChange = {},
                                                readOnly = true,
                                                label = { Text("Satuan", style = MaterialTheme.typography.bodySmall) },
                                                trailingIcon = {
                                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = unitExpanded)
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                                    .fillMaxWidth()
                                            )
                                            ExposedDropdownMenu(
                                                expanded = unitExpanded,
                                                onDismissRequest = { unitExpanded = false }
                                            ) {
                                                listOf(
                                                    MaterialUnit.PIECES,
                                                    MaterialUnit.PACK,
                                                    MaterialUnit.GRAM,
                                                    MaterialUnit.CUSTOM
                                                ).forEach { unit ->
                                                    DropdownMenuItem(
                                                        text = { Text(unit.displayName) },
                                                        onClick = {
                                                            qUnit = unit
                                                            unitExpanded = false
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (qUnit == MaterialUnit.CUSTOM) {
                                        InteraTextField(
                                            value = qCustomUnit,
                                            onValueChange = { qCustomUnit = it },
                                            label = "Nama Satuan Kustom",
                                            placeholder = "Contoh: pot, rumpun, ikat"
                                        )
                                    }
                                    InteraTextField(
                                        value = qUseQty,
                                        onValueChange = {
                                            qUseQty = it
                                            quickError = null
                                        },
                                        label = "Pemakaian per Unit",
                                        suffixText = UnitConverter.unitDisplayLabel(qUnit.code, qCustomUnit),
                                        keyboardType = KeyboardType.Decimal
                                    )
                                    if (quickError != null) {
                                        Text(
                                            text = quickError ?: "",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            val price = InteraFormatters.parseDecimal(qPrice) ?: 0.0
                                            val buyQty = InteraFormatters.parseDecimal(qBuyQty) ?: 0.0
                                            val useQty = InteraFormatters.parseDecimal(qUseQty) ?: 0.0
                                            val customLabel = qCustomUnit.trim()
                                            if (qName.isBlank()) {
                                                quickError = "Nama tanaman wajib diisi."
                                                return@Button
                                            }
                                            if (qUnit == MaterialUnit.CUSTOM && customLabel.isBlank()) {
                                                quickError = "Isi nama satuan kustom terlebih dahulu."
                                                return@Button
                                            }
                                            when (
                                                val res = UnitConverter.calculateCost(
                                                    purchasePrice = price,
                                                    purchaseQuantity = buyQty,
                                                    purchaseUnit = qUnit,
                                                    purchaseCustomUnit = customLabel,
                                                    usageQuantity = useQty,
                                                    usageUnit = qUnit,
                                                    usageCustomUnit = customLabel
                                                )
                                            ) {
                                                is ConversionResult.Incompatible -> quickError = res.message
                                                is ConversionResult.Valid -> {
                                                    quickPlants.add(
                                                        QuickPlantItem(
                                                            id = nextId++,
                                                            name = qName.trim(),
                                                            purchasePrice = price,
                                                            purchaseQty = buyQty,
                                                            unitLabel = UnitConverter.unitDisplayLabel(qUnit.code, customLabel),
                                                            usageQty = useQty,
                                                            costPerUnit = res.cost
                                                        )
                                                    )
                                                    qName = ""
                                                    qPrice = ""
                                                    quickError = null
                                                    showQuickForm = false
                                                }
                                            }
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                    ) {
                                        Text("Tambahkan Tanaman")
                                    }
                                }
                            }
                        }
                    }
                }

                items(dbLines, key = { "plant_db_${it.id}" }) { line ->
                    MaterialUsageRowCard(
                        line = line,
                        onQuantityChange = { updatedQty ->
                            val idx = dbLines.indexOfFirst { it.id == line.id }
                            if (idx >= 0) dbLines[idx] = line.copy(usageQuantityInput = updatedQty)
                        },
                        onUnitChange = { updatedUnit ->
                            val idx = dbLines.indexOfFirst { it.id == line.id }
                            if (idx >= 0) dbLines[idx] = line.copy(selectedUsageUnit = updatedUnit)
                        },
                        onRemove = { dbLines.removeAll { it.id == line.id } }
                    )
                }

                items(quickPlants, key = { "plant_q_${it.id}" }) { plant ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = plant.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Pakai ${InteraFormatters.formatNumber(plant.usageQty)} ${plant.unitLabel} • Beli ${
                                        InteraFormatters.formatRupiah(plant.purchasePrice)
                                    } / ${InteraFormatters.formatNumber(plant.purchaseQty)} ${plant.unitLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = InteraFormatters.formatRupiah(plant.costPerUnit),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = { quickPlants.removeAll { it.id == plant.id } }) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Hapus ${plant.name}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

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

    if (showMaterialPicker) {
        MaterialPickerBottomSheet(
            title = "Pilih Tanaman dari Database",
            materials = materials,
            preferredCategory = MaterialCategory.TANAMAN,
            onSelect = { item ->
                val defaultUnit = MaterialUnit.compatibleUnitsFor(item.materialUnit()).first()
                dbLines.add(
                    MaterialUsageLine(
                        id = nextId++,
                        material = item,
                        usageQuantityInput = "1",
                        selectedUsageUnit = defaultUnit
                    )
                )
            },
            onDismiss = { showMaterialPicker = false },
            onNavigateToMaterials = onNavigateToMaterials
        )
    }
}
