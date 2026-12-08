package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.bluetooth.BluetoothConnectionState
import com.example.ui.PrinterViewModel
import com.example.ui.screens.BitmapToolScreen
import com.example.ui.screens.ConnectionScreen
import com.example.ui.screens.PrintScreen
import com.example.ui.screens.TsplSettingsScreen
import com.example.ui.theme.GoldenskyTsplTheme

object AppRoutes {
    const val ROUTE_PRINT = "print"
    const val ROUTE_BITMAP = "bitmap"
    const val ROUTE_CONNECTION = "connection"
    const val ROUTE_SETTINGS = "settings"
}

private data class NavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val destinations = listOf(
    NavDestination(
        route = AppRoutes.ROUTE_PRINT,
        label = "Imprimir",
        selectedIcon = Icons.Filled.Print,
        unselectedIcon = Icons.Outlined.Print,
        testTag = "nav_print"
    ),
    NavDestination(
        route = AppRoutes.ROUTE_BITMAP,
        label = "Bitmap",
        selectedIcon = Icons.Filled.Image,
        unselectedIcon = Icons.Outlined.Image,
        testTag = "nav_bitmap"
    ),
    NavDestination(
        route = AppRoutes.ROUTE_CONNECTION,
        label = "Conexão",
        selectedIcon = Icons.Filled.Bluetooth,
        unselectedIcon = Icons.Outlined.Bluetooth,
        testTag = "nav_connection"
    ),
    NavDestination(
        route = AppRoutes.ROUTE_SETTINGS,
        label = "TSPL",
        selectedIcon = Icons.Filled.Tune,
        unselectedIcon = Icons.Outlined.Tune,
        testTag = "nav_settings"
    )
)

class MainActivity : ComponentActivity() {
    private val viewModel: PrinterViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GoldenskyTsplTheme {
                GoldenskyApp(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoldenskyApp(viewModel: PrinterViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppRoutes.ROUTE_PRINT

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val allGranted = results.values.all { it }
        viewModel.onBluetoothPermissionResult(allGranted)
    }

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val isConnected = uiState.connectionState is BluetoothConnectionState.Connected

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Goldensky TSPL",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Spacer(Modifier.width(10.dp))
                            Surface(
                                color = if (isConnected) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                shape = MaterialTheme.shapes.small
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isConnected) {
                                                    MaterialTheme.colorScheme.secondary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = if (isConnected) "Online" else "Offline",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isConnected) {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar {
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = AppRoutes.ROUTE_PRINT,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(AppRoutes.ROUTE_PRINT) {
                        PrintScreen(
                            uiState = uiState,
                            onNavigateToConnection = { navigateTo(AppRoutes.ROUTE_CONNECTION) },
                            onUpdateEmpresa = { v -> viewModel.updateLabelData { it.copy(empresa = v) } },
                            onUpdateModelo = { v -> viewModel.updateLabelData { it.copy(modelo = v) } },
                            onUpdatePeca = { v -> viewModel.updateLabelData { it.copy(peca = v) } },
                            onUpdateData = { v -> viewModel.updateLabelData { it.copy(data = v) } },
                            onUpdateEan = { v -> viewModel.updateLabelData { it.copy(ean = v) } },
                            onToggleLogo = { v -> viewModel.updateLabelData { it.copy(comLogo = v) } },
                            onUpdateQtdFila = { v -> viewModel.updateLabelData { it.copy(qtdFila = v) } },
                            onPrint = { viewModel.startPrintQueue() },
                            onCancelQueue = { viewModel.cancelPrintQueue() },
                            onCalibrate = { viewModel.calibrateGap() },
                            onApplyAdjustments = { viewModel.applyAdjustments() }
                        )
                    }

                    composable(AppRoutes.ROUTE_BITMAP) {
                        BitmapToolScreen(
                            uiState = uiState,
                            onImageSelected = { uri -> viewModel.onImageSelected(uri) },
                            onUpdateOptions = { transform -> viewModel.updateBitmapOptions(transform) },
                            onApplyBitmapToLabel = { viewModel.applyConvertedBitmapToLabel() },
                            onRestoreBackupBitmap = { viewModel.restoreBackupBitmap() },
                            onFeedback = { msg, level -> viewModel.setStatus(msg, level) }
                        )
                    }

                    composable(AppRoutes.ROUTE_CONNECTION) {
                        ConnectionScreen(
                            uiState = uiState,
                            onRequestPermissionsAndScan = {
                                if (uiState.hasBluetoothPermission) {
                                    viewModel.refreshPairedDevices(silent = false)
                                } else {
                                    permissionLauncher.launch(viewModel.requiredBluetoothPermissions())
                                }
                            },
                            onConnectDevice = { dev -> viewModel.connectToDevice(dev) },
                            onDisconnect = { viewModel.disconnect() },
                            onRenameDevice = { addr, alias -> viewModel.renameDevice(addr, alias) },
                            onClearAliases = { viewModel.clearSavedAliases() }
                        )
                    }

                    composable(AppRoutes.ROUTE_SETTINGS) {
                        TsplSettingsScreen(
                            config = uiState.tsplConfig,
                            onUpdateConfig = { transform -> viewModel.updateTsplConfig(transform) },
                            onRestoreDefaults = { viewModel.restoreDefaultConfig() }
                        )
                    }
                }
            }
        }
    }
}
