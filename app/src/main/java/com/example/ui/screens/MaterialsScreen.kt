package com.example.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.MaterialCategory
import com.example.data.model.MaterialItem
import com.example.domain.InteraFormatters
import com.example.domain.MaterialUnit
import com.example.domain.UnitConverter
import com.example.ui.UiState
import com.example.ui.components.InteraCard
import com.example.ui.components.InteraTextField

@Composable
fun MaterialsScreen(
    materialsState: UiState<List<MaterialItem>>,
    isBusy: Boolean,
    onAddMaterial: (String, MaterialCategory, Double, Double, MaterialUnit, String, String, (Boolean) -> Unit) -> Unit,
    onUpdateMaterial: (String, String, MaterialCategory, Double, Double, MaterialUnit, String, String, (Boolean) -> Unit) -> Unit,
    onDeleteMaterial: (MaterialItem) -> Unit,
    onSeedStarterMaterials: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<MaterialCategory?>(null) }
    var showEditorSheet by remember { mutableStateOf(false) }
    var editingMaterial by remember { mutableStateOf<MaterialItem?>(null) }
    var pendingDeleteMaterial by remember { mutableStateOf<MaterialItem?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    editingMaterial = null
                    showEditorSheet = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp),
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text("Tambah Bahan", style = MaterialTheme.typography.labelLarge) },
                modifier = Modifier.testTag("add_material_fab")
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
            ) {
                // Header
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column {
                        Text(
                            text = "Database Bahan",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Kelola harga beli, isi kemasan, dan satuan bahan produksi Anda.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Cari bahan...") },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("material_search_input")
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedCategory == null,
                                onClick = { selectedCategory = null },
                                label = { Text("Semua") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                        items(MaterialCategory.entries) { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                when (materialsState) {
                    is UiState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }

                    is UiState.Error -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            InteraCard {
                                Text(
                                    text = "Gagal Memuat Database Bahan",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = materialsState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    is UiState.Success -> {
                        val allMaterials = materialsState.data
                        val filtered = remember(allMaterials, searchQuery, selectedCategory) {
                            allMaterials.filter { item ->
                                val matchesQuery = searchQuery.isBlank() ||
                                    item.name.contains(searchQuery, ignoreCase = true) ||
                                    item.notes.contains(searchQuery, ignoreCase = true)
                                val matchesCat =
                                    selectedCategory == null || item.materialCategory() == selectedCategory
                                matchesQuery && matchesCat
                            }
                        }

                        if (allMaterials.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                InteraCard {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            modifier = Modifier.size(52.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Inventory2,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                        Text(
                                            text = "Belum Ada Bahan Tersimpan",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Tambahkan bahan produksi Anda sendiri atau muat contoh katalog bahan terarium & akuarium untuk memulai cepat.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        OutlinedButton(
                                            onClick = onSeedStarterMaterials,
                                            enabled = !isBusy,
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("seed_starter_materials_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.AutoAwesome,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Muat Contoh Bahan Terarium")
                                        }
                                    }
                                }
                            }
                        } else if (filtered.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Tidak ada bahan yang sesuai dengan filter.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    start = 20.dp,
                                    end = 20.dp,
                                    top = 16.dp,
                                    bottom = 96.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(filtered, key = { it.id }) { item ->
                                    MaterialItemCard(
                                        item = item,
                                        onEdit = {
                                            editingMaterial = item
                                            showEditorSheet = true
                                        },
                                        onDelete = { pendingDeleteMaterial = item }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditorSheet) {
        MaterialEditorBottomSheet(
            initial = editingMaterial,
            isSaving = isBusy,
            onDismiss = { showEditorSheet = false },
            onSave = { name, cat, price, qty, unit, customUnit, notes ->
                val target = editingMaterial
                if (target == null) {
                    onAddMaterial(name, cat, price, qty, unit, customUnit, notes) { success ->
                        if (success) showEditorSheet = false
                    }
                } else {
                    onUpdateMaterial(target.id, name, cat, price, qty, unit, customUnit, notes) { success ->
                        if (success) showEditorSheet = false
                    }
                }
            }
        )
    }

    pendingDeleteMaterial?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDeleteMaterial = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Hapus Bahan?") },
            text = {
                Text("Bahan \"${item.name}\" akan dihapus permanen dari database bahan Anda.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteMaterial(item)
                        pendingDeleteMaterial = null
                    }
                ) {
                    Text("Hapus", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteMaterial = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun MaterialItemCard(
    item: MaterialItem,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    InteraCard(contentPadding = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = item.materialCategory().label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Harga beli: ${InteraFormatters.formatRupiah(item.purchasePrice)} / ${
                        InteraFormatters.formatNumber(item.purchaseQuantity)
                    } ${item.displayUnit()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Harga satuan: ${InteraFormatters.formatRupiah(item.pricePerUnit())} / ${item.displayUnit()}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
                if (item.notes.isNotBlank()) {
                    Text(
                        text = item.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("edit_material_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Ubah ${item.name}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_material_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Hapus ${item.name}",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MaterialEditorBottomSheet(
    initial: MaterialItem?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, MaterialCategory, Double, Double, MaterialUnit, String, String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var category by remember { mutableStateOf(initial?.materialCategory() ?: MaterialCategory.MEDIA) }
    var priceText by remember {
        mutableStateOf(
            initial?.purchasePrice?.let { InteraFormatters.formatNumber(it).replace(",", ".") } ?: ""
        )
    }
    var qtyText by remember {
        mutableStateOf(
            initial?.purchaseQuantity?.let { InteraFormatters.formatNumber(it).replace(",", ".") } ?: "1"
        )
    }
    var selectedUnit by remember { mutableStateOf(initial?.materialUnit() ?: MaterialUnit.GRAM) }
    var customUnitName by remember { mutableStateOf(initial?.customUnitName ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var unitMenuExpanded by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val parsedPrice = InteraFormatters.parseDecimal(priceText) ?: 0.0
    val parsedQty = InteraFormatters.parseDecimal(qtyText) ?: 0.0
    val previewUnitPrice = UnitConverter.pricePerSingleUnit(parsedPrice, parsedQty)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (initial == null) "Tambah Bahan Baru" else "Ubah Bahan",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Tutup")
                }
            }

            InteraTextField(
                value = name,
                onValueChange = {
                    name = it
                    validationError = null
                },
                label = "Nama Bahan",
                placeholder = "Contoh: Soil Mix Premium / Kaca 5 mm",
                modifier = Modifier.testTag("material_name_input")
            )

            Text(
                text = "Kategori Bahan",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(MaterialCategory.entries) { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            InteraTextField(
                value = priceText,
                onValueChange = {
                    priceText = it
                    validationError = null
                },
                label = "Harga Pembelian",
                prefixText = "Rp ",
                placeholder = "50000",
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier.testTag("material_price_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                InteraTextField(
                    value = qtyText,
                    onValueChange = {
                        qtyText = it
                        validationError = null
                    },
                    label = "Jumlah / Isi Beli",
                    placeholder = "1000",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("material_qty_input")
                )

                ExposedDropdownMenuBox(
                    expanded = unitMenuExpanded,
                    onExpandedChange = { unitMenuExpanded = !unitMenuExpanded },
                    modifier = Modifier.weight(1.25f)
                ) {
                    OutlinedTextField(
                        value = selectedUnit.displayName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Satuan", style = MaterialTheme.typography.bodySmall) },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = unitMenuExpanded)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("material_unit_dropdown")
                    )
                    ExposedDropdownMenu(
                        expanded = unitMenuExpanded,
                        onDismissRequest = { unitMenuExpanded = false }
                    ) {
                        MaterialUnit.entries.forEach { unit ->
                            DropdownMenuItem(
                                text = { Text(unit.displayName) },
                                onClick = {
                                    selectedUnit = unit
                                    unitMenuExpanded = false
                                    validationError = null
                                }
                            )
                        }
                    }
                }
            }

            if (selectedUnit == MaterialUnit.CUSTOM) {
                InteraTextField(
                    value = customUnitName,
                    onValueChange = {
                        customUnitName = it
                        validationError = null
                    },
                    label = "Nama Satuan Kustom",
                    placeholder = "Contoh: lembar, pot, ikat, karung",
                    modifier = Modifier.testTag("material_custom_unit_input")
                )
            }

            InteraTextField(
                value = notes,
                onValueChange = { notes = it },
                label = "Catatan (Opsional)",
                placeholder = "Supplier, ketebalan, atau keterangan kemasan",
                singleLine = false
            )

            // Live unit price preview
            if (parsedPrice > 0.0 && parsedQty > 0.0) {
                val unitLabel = UnitConverter.unitDisplayLabel(selectedUnit.code, customUnitName)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Estimasi harga per 1 $unitLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = InteraFormatters.formatRupiah(previewUnitPrice),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (validationError != null) {
                Text(
                    text = validationError ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Batal")
                }
                Button(
                    onClick = {
                        val cleanName = name.trim()
                        val price = InteraFormatters.parseDecimal(priceText)
                        val qty = InteraFormatters.parseDecimal(qtyText)
                        when {
                            cleanName.isBlank() -> validationError = "Nama bahan wajib diisi."
                            cleanName.length > 100 -> validationError = "Nama bahan maksimal 100 karakter."
                            price == null || price <= 0.0 -> validationError = "Masukkan harga pembelian lebih dari 0."
                            qty == null || qty <= 0.0 -> validationError = "Masukkan jumlah pembelian lebih dari 0."
                            selectedUnit == MaterialUnit.CUSTOM && customUnitName.trim().isBlank() ->
                                validationError = "Isi nama satuan kustom terlebih dahulu."
                            notes.trim().length > 200 -> validationError = "Catatan maksimal 200 karakter."
                            else -> onSave(
                                cleanName,
                                category,
                                price,
                                qty,
                                selectedUnit,
                                customUnitName.trim(),
                                notes.trim()
                            )
                        }
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("save_material_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text("Simpan Bahan")
                    }
                }
            }
        }
    }
}
