package com.example.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.firestore.MaterialRepository
import com.example.data.local.HppHistoryRepository
import com.example.data.local.InteraRoomDatabase
import com.example.data.model.CalculatorType
import com.example.data.model.HppReportPayload
import com.example.data.model.TerrariumCategory
import com.example.pdf.HppPdfExporter
import com.example.ui.auth.signOutFromIntera
import com.example.ui.screens.AccountScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.MaterialsScreen
import com.example.ui.screens.calculators.FinishedTerrariumCalculatorScreen
import com.example.ui.screens.calculators.MediaCalculatorScreen
import com.example.ui.screens.calculators.PlantCalculatorScreen
import com.example.ui.screens.calculators.TankCalculatorScreen
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

object InteraRoutes {
    const val DASHBOARD = "dashboard"
    const val MATERIALS = "materials"
    const val HISTORY = "history"
    const val ACCOUNT = "account"
    const val CALC_TANK = "calc_tank"
    const val CALC_MEDIA = "calc_media"
    const val CALC_PLANT = "calc_plant"
    const val CALC_TERRARIUM = "calc_terrarium/{category}"

    fun terrariumRoute(category: TerrariumCategory): String = "calc_terrarium/${category.code}"
}

private data class TopLevelTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val topLevelTabs = listOf(
    TopLevelTab(
        route = InteraRoutes.DASHBOARD,
        label = "Beranda",
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_beranda"
    ),
    TopLevelTab(
        route = InteraRoutes.MATERIALS,
        label = "Bahan",
        selectedIcon = Icons.Filled.Inventory2,
        unselectedIcon = Icons.Outlined.Inventory2,
        testTag = "nav_bahan"
    ),
    TopLevelTab(
        route = InteraRoutes.HISTORY,
        label = "Riwayat",
        selectedIcon = Icons.Filled.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_riwayat"
    ),
    TopLevelTab(
        route = InteraRoutes.ACCOUNT,
        label = "Akun",
        selectedIcon = Icons.Filled.Person,
        unselectedIcon = Icons.Outlined.Person,
        testTag = "nav_akun"
    )
)

@Composable
fun InteraAuthenticatedApp(
    currentUser: FirebaseUser
) {
    val uid = currentUser.uid
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    var isExportingPdf by remember { mutableStateOf(false) }

    // Scoped ViewModel keyed by authenticated UID with named Firestore database ID & local Room DB
    val viewModel: InteraViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val firestore = FirebaseFirestore.getInstance(databaseId)
                val roomDb = InteraRoomDatabase.getInstance(app)
                InteraViewModel(
                    materialRepository = MaterialRepository(firestore),
                    historyRepository = HppHistoryRepository(roomDb.hppHistoryDao()),
                    currentUserId = uid
                )
            }
        }
    )

    val materialsState by viewModel.materialsState.collectAsStateWithLifecycle()
    val historyItems by viewModel.historyState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val defaultMargin by viewModel.defaultMarginPercent.collectAsStateWithLifecycle()

    val loadedMaterials = (materialsState as? UiState.Success)?.data.orEmpty()

    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    fun exportAndSharePdf(report: HppReportPayload) {
        if (isExportingPdf) return
        scope.launch {
            isExportingPdf = true
            val fileResult = HppPdfExporter.generatePdfFile(
                context = context,
                report = report,
                businessOwnerName = currentUser.displayName ?: currentUser.email ?: ""
            )
            isExportingPdf = false
            fileResult.onSuccess { file ->
                HppPdfExporter.sharePdf(context, file, report.title)
                    .onFailure { err ->
                        viewModel.emitMessage(
                            err.message ?: "PDF dibuat, tetapi tidak ditemukan aplikasi untuk berbagi."
                        )
                    }
            }.onFailure { err ->
                viewModel.emitMessage(err.message ?: "Gagal membuat file laporan PDF.")
            }
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val isTopLevelRoute = currentRoute in topLevelTabs.map { it.route }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openCalculator(type: CalculatorType, terrariumCategory: TerrariumCategory?) {
        val route = when (type) {
            CalculatorType.TANK -> InteraRoutes.CALC_TANK
            CalculatorType.MEDIA_TANAM -> InteraRoutes.CALC_MEDIA
            CalculatorType.TANAMAN -> InteraRoutes.CALC_PLANT
            CalculatorType.TERRARIUM_JADI -> InteraRoutes.terrariumRoute(
                terrariumCategory ?: TerrariumCategory.LIVING
            )
        }
        navController.navigate(route)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 840.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavigationRail && isTopLevelRoute) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    topLevelTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTopLevel(tab.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            ),
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }
            }

            Scaffold(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useNavigationRail && isTopLevelRoute) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 0.dp
                        ) {
                            androidx.compose.foundation.layout.Column {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 0.dp,
                                    windowInsets = WindowInsets.navigationBars
                                ) {
                                    topLevelTabs.forEach { tab ->
                                        val selected = currentRoute == tab.route
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { navigateTopLevel(tab.route) },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = tab.label,
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                            ),
                                            modifier = Modifier.testTag(tab.testTag)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = InteraRoutes.DASHBOARD,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    composable(InteraRoutes.DASHBOARD) {
                        DashboardScreen(
                            materialCount = loadedMaterials.size,
                            historyItems = historyItems,
                            onOpenCalculator = ::openCalculator,
                            onOpenMaterials = { navigateTopLevel(InteraRoutes.MATERIALS) },
                            onOpenHistory = { navigateTopLevel(InteraRoutes.HISTORY) },
                            onExportHistoryPdf = { entity ->
                                exportAndSharePdf(entity.toReportPayload())
                            }
                        )
                    }

                    composable(InteraRoutes.MATERIALS) {
                        MaterialsScreen(
                            materialsState = materialsState,
                            isBusy = isBusy,
                            onAddMaterial = viewModel::addMaterial,
                            onUpdateMaterial = viewModel::updateMaterial,
                            onDeleteMaterial = viewModel::deleteMaterial,
                            onSeedStarterMaterials = viewModel::seedStarterMaterials
                        )
                    }

                    composable(InteraRoutes.HISTORY) {
                        HistoryScreen(
                            historyItems = historyItems,
                            onDeleteHistory = viewModel::deleteHistoryItem,
                            onExportPdf = { entity ->
                                exportAndSharePdf(entity.toReportPayload())
                            }
                        )
                    }

                    composable(InteraRoutes.ACCOUNT) {
                        AccountScreen(
                            userName = currentUser.displayName ?: "",
                            userEmail = currentUser.email ?: "",
                            materialCount = loadedMaterials.size,
                            historyCount = historyItems.size,
                            defaultMarginPercent = defaultMargin,
                            onUpdateDefaultMargin = viewModel::updateDefaultMargin,
                            onSignOut = {
                                signOutFromIntera(
                                    credentialManager = credentialManager,
                                    scope = scope
                                )
                            }
                        )
                    }

                    composable(InteraRoutes.CALC_TANK) {
                        TankCalculatorScreen(
                            materials = loadedMaterials,
                            defaultMarginPercent = defaultMargin,
                            isExportingPdf = isExportingPdf,
                            onBack = { navController.popBackStack() },
                            onNavigateToMaterials = { navigateTopLevel(InteraRoutes.MATERIALS) },
                            onSaveHistory = { report -> viewModel.saveHppToRoom(report) },
                            onExportPdf = ::exportAndSharePdf
                        )
                    }

                    composable(InteraRoutes.CALC_MEDIA) {
                        MediaCalculatorScreen(
                            materials = loadedMaterials,
                            defaultMarginPercent = defaultMargin,
                            isExportingPdf = isExportingPdf,
                            onBack = { navController.popBackStack() },
                            onNavigateToMaterials = { navigateTopLevel(InteraRoutes.MATERIALS) },
                            onSaveHistory = { report -> viewModel.saveHppToRoom(report) },
                            onExportPdf = ::exportAndSharePdf
                        )
                    }

                    composable(InteraRoutes.CALC_PLANT) {
                        PlantCalculatorScreen(
                            materials = loadedMaterials,
                            defaultMarginPercent = defaultMargin,
                            isExportingPdf = isExportingPdf,
                            onBack = { navController.popBackStack() },
                            onNavigateToMaterials = { navigateTopLevel(InteraRoutes.MATERIALS) },
                            onSaveHistory = { report -> viewModel.saveHppToRoom(report) },
                            onExportPdf = ::exportAndSharePdf
                        )
                    }

                    composable(
                        route = InteraRoutes.CALC_TERRARIUM,
                        arguments = listOf(
                            navArgument("category") {
                                type = NavType.StringType
                                defaultValue = TerrariumCategory.LIVING.code
                            }
                        )
                    ) { entry ->
                        val catCode = entry.arguments?.getString("category") ?: TerrariumCategory.LIVING.code
                        FinishedTerrariumCalculatorScreen(
                            initialCategory = TerrariumCategory.fromCode(catCode),
                            materials = loadedMaterials,
                            historyItems = historyItems,
                            defaultMarginPercent = defaultMargin,
                            isExportingPdf = isExportingPdf,
                            onBack = { navController.popBackStack() },
                            onNavigateToMaterials = { navigateTopLevel(InteraRoutes.MATERIALS) },
                            onSaveHistory = { report -> viewModel.saveHppToRoom(report) },
                            onExportPdf = ::exportAndSharePdf
                        )
                    }
                }
            }
        }
    }
}
