package com.example.ui.screens.calculators

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.example.data.local.HppHistoryEntity
import com.example.data.model.CalculatorType
import com.example.data.model.CostBreakdownItem
import com.example.data.model.HppReportPayload
import com.example.data.model.MaterialCategory
import com.example.data.model.MaterialItem
import com.example.data.model.TerrariumCategory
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
fun FinishedTerrariumCalculatorScreen(
    initialCategory: TerrariumCategory,
    materials: List<MaterialItem>,
    historyItems: List<HppHistoryEntity>,
    defaultMarginPercent: Double,
    isExportingPdf: Boolean,
    onBack: () -> Unit,
    onNavigateToMaterials: () -> Unit,
    onSaveHistory: (HppReportPayload) -> Unit,
    onExportPdf: (HppReportPayload) -> Unit
) {
    var selectedCategory by remember { mutableStateOf(initialCategory) }
    var productName by remember {
        mutableStateOf(
            if (initialCategory == TerrariumCategory.LIVING) {
                "Living Terrarium Kubah M"
            } else {
                "Artificial Terrarium Minimalis"
            }
        )
    }
    var batchQtyInput by remember { mutableStateOf("5") }
    var marginPercentInput by remember {
        mutableStateOf(InteraFormatters.formatNumber(defaultMarginPercent).replace(",", "."))
    }

    // Core cost inputs (can be entered manually or imported 1-tap from Room History!)
    var tankCostInput by remember { mutableStateOf("45000") }
    var tankCostNote by remember { mutableStateOf("Tank kaca kosong") }

    var mediaCostInput by remember { mutableStateOf("12000") }
    var mediaCostNote by remember { mutableStateOf("Racikan media tanam") }

    var plantCostInput by remember { mutableStateOf("18000") }
    var plantCostNote by remember {
        mutableStateOf(
            if (initialCategory == TerrariumCategory.LIVING) "Tanaman hidup & lumut" else "Tanaman artifisial"
        )
    }

    var packagingCostInput by remember { mutableStateOf("8000") }
    var laborCostInput by remember { mutableStateOf("15000") }

    var nextLineId by remember { mutableLongStateOf(1L) }
    val extraMaterials = remember { mutableStateListOf<MaterialUsageLine>() }

    var showDecorationPicker by remember { mutableStateOf(false) }
    var importHistoryType by remember { mutableStateOf<CalculatorType?>(null) }

    val batchQty = (batchQtyInput.trim().toIntOrNull() ?: 1).coerceAtLeast(1)
    val marginPct = (InteraFormatters.parseDecimal(marginPercentInput) ?: 0.0).coerceAtLeast(0.0)
    val tankCost = (InteraFormatters.parseDecimal(tankCostInput) ?: 0.0).coerceAtLeast(0.0)
    val mediaCost = (InteraFormatters.parseDecimal(mediaCostInput) ?: 0.0).coerceAtLeast(0.0)
    val plantCost = (InteraFormatters.parseDecimal(plantCostInput) ?: 0.0).coerceAtLeast(0.0)
    val packagingCost = (InteraFormatters.parseDecimal(packagingCostInput) ?: 0.0).coerceAtLeast(0.0)
    val laborCost = (InteraFormatters.parseDecimal(laborCostInput) ?: 0.0).coerceAtLeast(0.0)

    val mediaSectionLabel = if (selectedCategory == TerrariumCategory.LIVING) {
        "Media Tanam Hidup"
    } else {
        "Substrat & Media Dekoratif"
    }
    val plantSectionLabel = if (selectedCategory == TerrariumCategory.LIVING) {
        "Tanaman Hidup & Lumut"
    } else {
        "Tanaman Artifisial"
    }

    val breakdown = buildList {
        if (tankCost > 0.0) {
            add(
                CostBreakdownItem(
                    name = "Biaya Tank / Wadah Kaca",
                    usageLabel = "1 unit",
                    costPerUnit = tankCost,
                    note = tankCostNote
                )
            )
        }
        if (mediaCost > 0.0) {
            add(
                CostBreakdownItem(
                    name = mediaSectionLabel,
                    usageLabel = "1 set",
                    costPerUnit = mediaCost,
                    note = mediaCostNote
                )
            )
        }
        if (plantCost > 0.0) {
            add(
                CostBreakdownItem(
                    name = plantSectionLabel,
                    usageLabel = "1 set",
                    costPerUnit = plantCost,
                    note = plantCostNote
                )
            )
        }
        extraMaterials.forEach { line ->
            val res = line.evaluate()
            if (res is ConversionResult.Valid && res.cost > 0.0) {
                add(
                    CostBreakdownItem(
                        name = line.material.name,
                        usageLabel = line.formattedUsage(),
                        costPerUnit = res.cost,
                        note = line.material.materialCategory().label
                    )
                )
            }
        }
        if (packagingCost > 0.0) {
            add(
                CostBreakdownItem(
                    name = "Kemasan, Box & Label",
                    usageLabel = "Per unit",
                    costPerUnit = packagingCost
                )
            )
        }
        if (laborCost > 0.0) {
            add(
                CostBreakdownItem(
                    name = "Tenaga Kerja / Jasa Rangkai",
                    usageLabel = "Per unit",
                    costPerUnit = laborCost
                )
            )
        }
    }

    val unitCost = breakdown.sumOf { it.costPerUnit }
    val totalBatchCost = unitCost * batchQty
    val suggestedSellingPrice = unitCost * (1.0 + marginPct / 100.0)

    val report = HppReportPayload(
        calculatorType = CalculatorType.TERRARIUM_JADI,
        subCategoryLabel = selectedCategory.label,
        title = productName.trim().ifBlank { selectedCategory.label },
        summarySubtitle = "${selectedCategory.label} • $batchQty unit produksi",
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
                title = "Kalkulator Terrarium Jadi",
                subtitle = "Hitung total HPP Living & Artificial Terrarium",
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
                // Terrarium Category Selector (Living vs Artificial)
                item {
                    InteraCard {
                        Text(
                            text = "Kategori Terrarium Jadi",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TerrariumCategoryOptionCard(
                                category = TerrariumCategory.LIVING,
                                selected = selectedCategory == TerrariumCategory.LIVING,
                                onClick = {
                                    selectedCategory = TerrariumCategory.LIVING
                                    if (productName.startsWith("Artificial")) {
                                        productName = "Living Terrarium Kubah M"
                                    }
                                    plantCostNote = "Tanaman hidup & lumut"
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("category_living_button")
                            )
                            TerrariumCategoryOptionCard(
                                category = TerrariumCategory.ARTIFICIAL,
                                selected = selectedCategory == TerrariumCategory.ARTIFICIAL,
                                onClick = {
                                    selectedCategory = TerrariumCategory.ARTIFICIAL
                                    if (productName.startsWith("Living")) {
                                        productName = "Artificial Terrarium Minimalis"
                                    }
                                    plantCostNote = "Tanaman artifisial"
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("category_artificial_button")
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = selectedCategory.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Product Info
                item {
                    InteraCard {
                        Text(
                            text = "Informasi Produk",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        InteraTextField(
                            value = productName,
                            onValueChange = { productName = it },
                            label = "Nama Produk Terrarium",
                            placeholder = "Contoh: Living Terrarium Dome M",
                            modifier = Modifier.testTag("terrarium_name_input")
                        )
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

                // Core Components (Tank, Media, Plant) with 1-tap History Import
                item {
                    InteraCard {
                        Text(
                            text = "Komponen Utama Terrarium",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Isi langsung biaya per unit atau impor otomatis dari Riwayat HPP tersimpan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        ComponentCostWithImport(
                            label = "Biaya Tank / Wadah",
                            value = tankCostInput,
                            note = tankCostNote,
                            onValueChange = { tankCostInput = it },
                            hasHistory = historyItems.any { it.calculatorType == CalculatorType.TANK.code },
                            onImportClick = { importHistoryType = CalculatorType.TANK }
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        ComponentCostWithImport(
                            label = "Biaya $mediaSectionLabel",
                            value = mediaCostInput,
                            note = mediaCostNote,
                            onValueChange = { mediaCostInput = it },
                            hasHistory = historyItems.any { it.calculatorType == CalculatorType.MEDIA_TANAM.code },
                            onImportClick = { importHistoryType = CalculatorType.MEDIA_TANAM }
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        ComponentCostWithImport(
                            label = "Biaya $plantSectionLabel",
                            value = plantCostInput,
                            note = plantCostNote,
                            onValueChange = { plantCostInput = it },
                            hasHistory = historyItems.any { it.calculatorType == CalculatorType.TANAMAN.code },
                            onImportClick = { importHistoryType = CalculatorType.TANAMAN }
                        )
                    }
                }

                // Decorations & Additional Materials from DB
                item {
                    InteraCard {
                        SectionHeading(
                            title = "Dekorasi & Bahan Tambahan",
                            actionText = "+ Bahan",
                            onActionClick = { showDecorationPicker = true }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Tambahkan batu lava, kayu hardscape, miniatur, atau bahan lain dari Database Bahan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (extraMaterials.isNotEmpty()) {
                    item { UnitConversionNoticeBanner() }

                    items(extraMaterials, key = { it.id }) { line ->
                        MaterialUsageRowCard(
                            line = line,
                            onQuantityChange = { updatedQty ->
                                val idx = extraMaterials.indexOfFirst { it.id == line.id }
                                if (idx >= 0) {
                                    extraMaterials[idx] = line.copy(usageQuantityInput = updatedQty)
                                }
                            },
                            onUnitChange = { updatedUnit ->
                                val idx = extraMaterials.indexOfFirst { it.id == line.id }
                                if (idx >= 0) {
                                    extraMaterials[idx] = line.copy(selectedUsageUnit = updatedUnit)
                                }
                            },
                            onRemove = { extraMaterials.removeAll { it.id == line.id } }
                        )
                    }
                }

                // Packaging & Labor
                item {
                    InteraCard {
                        Text(
                            text = "Kemasan & Operasional",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            InteraTextField(
                                value = packagingCostInput,
                                onValueChange = { packagingCostInput = it },
                                label = "Kemasan & Label",
                                prefixText = "Rp ",
                                keyboardType = KeyboardType.Decimal,
                                modifier = Modifier.weight(1f)
                            )
                            InteraTextField(
                                value = laborCostInput,
                                onValueChange = { laborCostInput = it },
                                label = "Tenaga Kerja",
                                prefixText = "Rp ",
                                keyboardType = KeyboardType.Decimal,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Summary & PDF Export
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

    if (showDecorationPicker) {
        MaterialPickerBottomSheet(
            title = "Pilih Dekorasi / Bahan Tambahan",
            materials = materials,
            preferredCategory = MaterialCategory.DEKORASI,
            onSelect = { item ->
                val defaultUnit = MaterialUnit.compatibleUnitsFor(item.materialUnit()).first()
                extraMaterials.add(
                    MaterialUsageLine(
                        id = nextLineId++,
                        material = item,
                        usageQuantityInput = if (defaultUnit == MaterialUnit.GRAM) "100" else "1",
                        selectedUsageUnit = defaultUnit
                    )
                )
            },
            onDismiss = { showDecorationPicker = false },
            onNavigateToMaterials = onNavigateToMaterials
        )
    }

    importHistoryType?.let { targetType ->
        HistoryImportBottomSheet(
            targetType = targetType,
            items = historyItems.filter { it.calculatorType == targetType.code },
            onSelect = { chosen ->
                val costStr = InteraFormatters.formatNumber(chosen.unitCost).replace(",", ".")
                when (targetType) {
                    CalculatorType.TANK -> {
                        tankCostInput = costStr
                        tankCostNote = chosen.title
                    }
                    CalculatorType.MEDIA_TANAM -> {
                        mediaCostInput = costStr
                        mediaCostNote = chosen.title
                    }
                    CalculatorType.TANAMAN -> {
                        plantCostInput = costStr
                        plantCostNote = chosen.title
                    }
                    else -> Unit
                }
                importHistoryType = null
            },
            onDismiss = { importHistoryType = null }
        )
    }
}

@Composable
private fun TerrariumCategoryOptionCard(
    category: TerrariumCategory,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }
    val bgColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surface
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
            .heightIn(min = 76.dp)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (category == TerrariumCategory.LIVING) {
                        Icons.Outlined.Eco
                    } else {
                        Icons.Outlined.Spa
                    },
                    contentDescription = null,
                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                if (selected) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = "Terpilih",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = category.label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ComponentCostWithImport(
    label: String,
    value: String,
    note: String,
    onValueChange: (String) -> Unit,
    hasHistory: Boolean,
    onImportClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InteraTextField(
                value = value,
                onValueChange = onValueChange,
                label = label,
                prefixText = "Rp ",
                suffixText = "/ unit",
                supportingText = note.takeIf { it.isNotBlank() },
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier.weight(1f)
            )
            if (hasHistory) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .height(48.dp)
                        .clickable(onClick = onImportClick)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = "Impor dari riwayat",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Impor",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistoryImportBottomSheet(
    targetType: CalculatorType,
    items: List<HppHistoryEntity>,
    onSelect: (HppHistoryEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Impor dari ${targetType.label}",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Tutup")
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(items, key = { it.id }) { entity ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(entity) }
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
                                    text = entity.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = InteraFormatters.formatDateShort(entity.createdAtMillis),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = InteraFormatters.formatRupiah(entity.unitCost),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}
