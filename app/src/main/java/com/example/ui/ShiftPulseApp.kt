package com.example.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.outlined.TwoWheeler
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.AuthScreen
import com.example.auth.signOut
import com.example.data.ShiftPulseRepository
import com.example.data.ThemeMode
import com.example.export.PdfReportData
import com.example.export.PdfReportExporter
import com.example.model.DeliveryOrder
import com.example.model.FoodiDailyQuestSpec
import com.example.model.Formatters
import com.example.model.LentRecord
import com.example.model.MetricsCalculator
import com.example.model.QuestBonus
import com.example.model.ShiftRecord
import com.example.model.ShiftSummary
import com.example.model.UiState
import com.example.model.VaultTransaction
import com.example.ui.components.AccountSyncDialog
import com.example.ui.components.AddEditOrderDialog
import com.example.ui.components.AddEditQuestDialog
import com.example.ui.components.AddOrEditLentDialog
import com.example.ui.components.CashDepositBottomSheet
import com.example.ui.components.CustomTimeFilterDialog
import com.example.ui.components.DisburseVaultDialog
import com.example.ui.components.EditDailyQuestGoalsDialog
import com.example.ui.components.EndShiftDialog
import com.example.ui.components.ExportPdfDialog
import com.example.ui.components.LogOrEditShiftDialog
import com.example.ui.components.QuickExpenseBottomSheet
import com.example.ui.components.RecordRepaymentDialog
import com.example.ui.components.StartShiftDialog
import com.example.ui.components.StoreOrEditVaultDialog
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.QuestsScreen
import com.example.ui.screens.ReserveScreen
import com.example.ui.screens.ShiftScreen
import com.example.ui.screens.TopPerformersScreen
import com.example.ui.theme.LocalShiftPulseColors
import com.example.update.InAppUpdateCoordinator
import com.example.viewmodel.ShiftPulseDashboardData
import com.example.viewmodel.ShiftPulseViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

const val ROUTE_SHIFT = "shift"
const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_TOP_PERFORMERS = "top_performers"
const val ROUTE_RESERVE = "reserve"
const val ROUTE_QUESTS = "quests"
const val ROUTE_HISTORY = "history"

private data class NavDestinationItem(
    val route: String,
    val labelRes: Int,
    val drawerTitle: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val TopDestinations = listOf(
    NavDestinationItem(
        route = ROUTE_SHIFT,
        labelRes = R.string.nav_shift,
        drawerTitle = "Rider Status",
        selectedIcon = Icons.Rounded.DonutLarge,
        unselectedIcon = Icons.Outlined.DonutLarge
    ),
    NavDestinationItem(
        route = ROUTE_DASHBOARD,
        labelRes = R.string.nav_dashboard,
        drawerTitle = "Lifetime Earnings",
        selectedIcon = Icons.Rounded.BarChart,
        unselectedIcon = Icons.Outlined.BarChart
    ),
    NavDestinationItem(
        route = ROUTE_TOP_PERFORMERS,
        labelRes = R.string.nav_top_performers,
        drawerTitle = "Top Days & Restaurants",
        selectedIcon = Icons.Rounded.Leaderboard,
        unselectedIcon = Icons.Outlined.Leaderboard
    ),
    NavDestinationItem(
        route = ROUTE_RESERVE,
        labelRes = R.string.nav_reserve,
        drawerTitle = "Wallet & Reserve",
        selectedIcon = Icons.Rounded.AccountBalanceWallet,
        unselectedIcon = Icons.Outlined.AccountBalanceWallet
    ),
    NavDestinationItem(
        route = ROUTE_QUESTS,
        labelRes = R.string.nav_quests,
        drawerTitle = "Quest Details",
        selectedIcon = Icons.Rounded.EmojiEvents,
        unselectedIcon = Icons.Outlined.EmojiEvents
    ),
    NavDestinationItem(
        route = ROUTE_HISTORY,
        labelRes = R.string.nav_history,
        drawerTitle = "Shift & Order History",
        selectedIcon = Icons.Rounded.TwoWheeler,
        unselectedIcon = Icons.Outlined.TwoWheeler
    )
)

@Composable
fun AppNavigation(
    themeMode: ThemeMode,
    isDarkThemeActive: Boolean,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleTheme: () -> Unit
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedShiftPulseShell(
                currentUser = user,
                themeMode = themeMode,
                isDarkThemeActive = isDarkThemeActive,
                onSelectThemeMode = onSelectThemeMode,
                onToggleTheme = onToggleTheme
            )
        }
    }

    InAppUpdateCoordinator()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedShiftPulseShell(
    currentUser: FirebaseUser,
    themeMode: ThemeMode,
    isDarkThemeActive: Boolean,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleTheme: () -> Unit
) {
    val currentUserId = currentUser.uid
    val viewModel: ShiftPulseViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ShiftPulseViewModel(ShiftPulseRepository(db), currentUserId)
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { TopDestinations.size })
    val currentPage by remember { derivedStateOf { pagerState.currentPage } }
    val currentRoute by remember {
        derivedStateOf { TopDestinations.getOrElse(pagerState.currentPage) { TopDestinations[0] }.route }
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val semanticColors = LocalShiftPulseColors.current
    val context = LocalContext.current
    val view = androidx.compose.ui.platform.LocalView.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val isOrangeHeader = currentRoute == ROUTE_SHIFT || currentRoute == ROUTE_RESERVE || currentRoute == ROUTE_HISTORY
    if (!view.isInEditMode) {
        androidx.compose.runtime.SideEffect {
            val window = (view.context as? android.app.Activity)?.window
            if (window != null) {
                val controller = androidx.core.view.WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !isDarkThemeActive && !isOrangeHeader
                controller.isAppearanceLightNavigationBars = !isDarkThemeActive
            }
        }
    }

    var containerWidthPx by remember { mutableIntStateOf(0) }
    val useRail = remember(containerWidthPx, density) {
        with(density) { containerWidthPx.toDp() >= 600.dp }
    }

    var selectedPlatformFilter by remember { mutableStateOf("All") }
    var showStartShiftDialog by remember { mutableStateOf(false) }
    var showLogOrEditShiftDialog by remember { mutableStateOf(false) }
    var editingShift by remember { mutableStateOf<ShiftRecord?>(null) }
    var endShiftTarget by remember { mutableStateOf<Pair<ShiftSummary, Long>?>(null) }
    var addOrderShiftId by remember { mutableStateOf<String?>(null) }
    var showAddOrderDialog by remember { mutableStateOf(false) }
    var editingOrder by remember { mutableStateOf<DeliveryOrder?>(null) }
    var showAddOrEditQuestDialog by remember { mutableStateOf(false) }
    var editingQuest by remember { mutableStateOf<QuestBonus?>(null) }
    var showEditDailyGoalsDialog by remember { mutableStateOf(false) }
    var showCustomTimeFilterDialog by remember { mutableStateOf(false) }
    var showExportPdfDialog by remember { mutableStateOf(false) }
    var pendingPdfReport by remember { mutableStateOf<PdfReportData?>(null) }
    var showAccountDialog by remember { mutableStateOf(false) }
    var showStoreOrEditVaultDialog by remember { mutableStateOf(false) }
    var editingVaultTransaction by remember { mutableStateOf<VaultTransaction?>(null) }
    var showDisburseVaultDialog by remember { mutableStateOf(false) }
    var showQuickExpenseSheet by remember { mutableStateOf(false) }
    var showCashDepositSheet by remember { mutableStateOf(false) }
    var showAddOrEditLentDialog by remember { mutableStateOf(false) }
    var editingLentRecord by remember { mutableStateOf<LentRecord?>(null) }
    var repayingLentRecord by remember { mutableStateOf<LentRecord?>(null) }
    var pendingRecallTarget by remember { mutableStateOf<ShiftSummary?>(null) }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val report = pendingPdfReport
        pendingPdfReport = null
        if (uri != null && report != null) {
            scope.launch {
                val res = PdfReportExporter.writePdfToUri(context, uri, report)
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(
                    message = if (res.isSuccess) "PDF report saved!"
                    else (res.exceptionOrNull()?.localizedMessage ?: "Failed to save PDF"),
                    duration = SnackbarDuration.Short
                )
            }
        }
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.currentSnackbarData?.dismiss()
            viewModel.clearStatusMessage()
            snackbarHostState.showSnackbar(message = msg, duration = SnackbarDuration.Short)
        }
    }

    val navigateToPage: (Int) -> Unit = remember(pagerState, scope, haptic) {
        { pageIndex ->
            if (pagerState.currentPage != pageIndex) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                scope.launch {
                    if (kotlin.math.abs(pagerState.currentPage - pageIndex) <= 1) {
                        pagerState.animateScrollToPage(
                            page = pageIndex,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMedium
                            )
                        )
                    } else {
                        pagerState.scrollToPage(pageIndex)
                    }
                }
            }
        }
    }

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    BackHandler(enabled = !drawerState.isOpen && currentPage != 0) {
        navigateToPage(0)
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.width(304.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(semanticColors.headerOrangeDeep)
                            .padding(horizontal = 20.dp, vertical = 22.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Surface(
                                color = Color.White.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "Foodi Bangladesh",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = currentUser.displayName?.takeIf { it.isNotBlank() } ?: stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = currentUser.email ?: "Cloud Synced Rider",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val drawerItemColors = NavigationDrawerItemDefaults.colors(
                        selectedContainerColor = semanticColors.peachSoft,
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        unselectedContainerColor = Color.Transparent,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurface
                    )

                    TopDestinations.forEachIndexed { index, item ->
                        val selected = currentPage == index
                        NavigationDrawerItem(
                            selected = selected,
                            onClick = {
                                scope.launch { drawerState.close() }
                                navigateToPage(index)
                            },
                            colors = drawerItemColors,
                            icon = {
                                Icon(
                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = null
                                )
                            },
                            label = {
                                Text(
                                    text = item.drawerTitle,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 2.dp)
                                .testTag("drawer_${item.route}")
                        )
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        color = semanticColors.subtleBorder
                    )

                    if (uiState is UiState.Success) {
                        NavigationDrawerItem(
                            selected = false,
                            onClick = {
                                scope.launch { drawerState.close() }
                                showExportPdfDialog = true
                            },
                            colors = drawerItemColors,
                            icon = {
                                Icon(imageVector = Icons.Rounded.PictureAsPdf, contentDescription = null)
                            },
                            label = { Text("Export Filtered PDF", fontWeight = FontWeight.Medium) },
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 2.dp)
                                .testTag("drawer_export_pdf")
                        )
                    }

                    NavigationDrawerItem(
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            onToggleTheme()
                        },
                        colors = drawerItemColors,
                        icon = {
                            Icon(
                                imageVector = if (isDarkThemeActive) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = null
                            )
                        },
                        label = {
                            Text(
                                text = if (isDarkThemeActive) "Switch to Light Mode" else "Switch to Dark Mode",
                                fontWeight = FontWeight.Medium
                            )
                        },
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 2.dp)
                            .testTag("drawer_toggle_theme")
                    )

                    NavigationDrawerItem(
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            showAccountDialog = true
                        },
                        colors = drawerItemColors,
                        icon = {
                            Icon(imageVector = Icons.Rounded.AccountCircle, contentDescription = null)
                        },
                        label = { Text("Rider Account & Sync", fontWeight = FontWeight.Medium) },
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 2.dp)
                            .testTag("drawer_account")
                    )
                }
            }
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { size ->
                    if (containerWidthPx != size.width) {
                        containerWidthPx = size.width
                    }
                }
        ) {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    val isOrangeHeader = currentRoute == ROUTE_SHIFT || currentRoute == ROUTE_RESERVE || currentRoute == ROUTE_HISTORY
                    val barBgColor = when (currentRoute) {
                        ROUTE_SHIFT, ROUTE_RESERVE -> semanticColors.headerOrangeDeep
                        ROUTE_HISTORY -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.background
                    }
                    val barContentColor = if (isOrangeHeader) Color.White else MaterialTheme.colorScheme.onBackground
                    val circleBtnBg = if (isOrangeHeader) {
                        Color.White.copy(alpha = 0.2f)
                    } else {
                        semanticColors.cardElevated
                    }
                    val screenTitle = when (currentRoute) {
                        ROUTE_SHIFT -> "Rider Status"
                        ROUTE_DASHBOARD -> "Lifetime earnings"
                        ROUTE_TOP_PERFORMERS -> "Top Days & Spots"
                        ROUTE_RESERVE -> "Wallet"
                        ROUTE_QUESTS -> "Quest Details"
                        ROUTE_HISTORY -> "History"
                        else -> stringResource(R.string.app_name)
                    }

                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = barBgColor,
                            titleContentColor = barContentColor
                        ),
                        navigationIcon = {
                            Box(
                                modifier = Modifier.padding(start = 12.dp, end = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    color = circleBtnBg,
                                    shape = CircleShape,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    IconButton(
                                        onClick = { scope.launch { drawerState.open() } },
                                        modifier = Modifier.testTag("header_drawer_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Menu,
                                            contentDescription = "Open navigation menu",
                                            tint = barContentColor,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        },
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = screenTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = barContentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                color = if (isOrangeHeader) Color.White.copy(alpha = 0.2f) else semanticColors.emeraldSoft,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CloudDone,
                                        contentDescription = null,
                                        tint = if (isOrangeHeader) Color.White else semanticColors.basePay,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Foodi BD",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isOrangeHeader) Color.White else semanticColors.basePay
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        Surface(
                            color = circleBtnBg,
                            shape = CircleShape,
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .size(38.dp)
                        ) {
                            IconButton(
                                onClick = onToggleTheme,
                                modifier = Modifier.testTag("theme_toggle_button")
                            ) {
                                Icon(
                                    imageVector = if (isDarkThemeActive) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                    contentDescription = if (isDarkThemeActive) "Switch to Light Theme" else "Switch to Dark Theme",
                                    tint = barContentColor,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        Surface(
                            color = circleBtnBg,
                            shape = CircleShape,
                            modifier = Modifier
                                .padding(end = 12.dp)
                                .size(38.dp)
                        ) {
                            IconButton(
                                onClick = { showAccountDialog = true },
                                modifier = Modifier.testTag("account_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountCircle,
                                    contentDescription = stringResource(R.string.cd_account_menu),
                                    tint = barContentColor,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    Column {
                        HorizontalDivider(color = semanticColors.subtleBorder)
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp
                        ) {
                            val navColors = NavigationBarItemDefaults.colors(
                                indicatorColor = Color.Transparent,
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TopDestinations.forEachIndexed { index, item ->
                                val selected = currentPage == index
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToPage(index) },
                                    colors = navColors,
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = stringResource(item.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(item.labelRes),
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag("nav_${item.route}")
                                )
                            }
                        }
                    }
                }
            },
            floatingActionButton = {
                val successData = (uiState as? UiState.Success<ShiftPulseDashboardData>)?.data
                if (successData != null) {
                    FloatingActionButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            when (currentRoute) {
                                ROUTE_RESERVE -> {
                                    editingVaultTransaction = null
                                    showStoreOrEditVaultDialog = true
                                }
                                ROUTE_QUESTS -> {
                                    editingQuest = null
                                    showAddOrEditQuestDialog = true
                                }
                                ROUTE_HISTORY -> {
                                    editingShift = null
                                    showLogOrEditShiftDialog = true
                                }
                                else -> {
                                    if (successData.shifts.isNotEmpty()) {
                                        addOrderShiftId = successData.activeShift?.id ?: successData.shifts.first().id
                                        editingOrder = null
                                        showAddOrderDialog = true
                                    } else {
                                        showStartShiftDialog = true
                                    }
                                }
                            }
                        },
                        shape = CircleShape,
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("primary_fab")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = when (currentRoute) {
                                ROUTE_RESERVE -> "Store reserve entry"
                                ROUTE_QUESTS -> stringResource(R.string.add_quest)
                                ROUTE_HISTORY -> stringResource(R.string.log_past_shift)
                                else -> stringResource(R.string.log_order)
                            }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        val railColors = NavigationRailItemDefaults.colors(
                            indicatorColor = semanticColors.peachSoft,
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TopDestinations.forEachIndexed { index, item ->
                            val selected = currentPage == index
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToPage(index) },
                                colors = railColors,
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(item.labelRes),
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("rail_${item.route}")
                            )
                        }
                    }
                }

                when (val state = uiState) {
                    is UiState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator()
                                Text(
                                    text = "Syncing shifts & earnings...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    is UiState.Error -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Cloud Sync Issue",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(onClick = { showAccountDialog = true }) {
                                    Text("Account & Sync Options")
                                }
                            }
                        }
                    }

                    is UiState.Success -> {
                        val data = state.data
                        HorizontalPager(
                            state = pagerState,
                            beyondViewportPageCount = 1,
                            modifier = Modifier.fillMaxSize()
                        ) { page ->
                            when (TopDestinations[page].route) {
                                ROUTE_SHIFT -> {
                                    ShiftScreen(
                                        data = data,
                                        onStartShiftClick = { showStartShiftDialog = true },
                                        onLogPastShiftClick = {
                                            editingShift = null
                                            showLogOrEditShiftDialog = true
                                        },
                                        onEditShiftClick = { shift ->
                                            editingShift = shift
                                            showLogOrEditShiftDialog = true
                                        },
                                        onEndShiftClick = { summary, now ->
                                            endShiftTarget = summary to now
                                        },
                                        onRecallLastEndedShift = { summary ->
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            viewModel.recallShiftLive(summary.shift, activeShiftToEnd = null)
                                        },
                                        onAddOrderClick = { defaultId ->
                                            if (data.shifts.isEmpty()) {
                                                showStartShiftDialog = true
                                            } else {
                                                addOrderShiftId = defaultId ?: data.shifts.first().id
                                                editingOrder = null
                                                showAddOrderDialog = true
                                            }
                                        },
                                        onEditOrderClick = { order ->
                                            editingOrder = order
                                            addOrderShiftId = order.shiftId
                                            showAddOrderDialog = true
                                        },
                                        onDeleteOrderClick = { order ->
                                            viewModel.deleteOrder(order.id)
                                        },
                                        onOpenExpenseSheet = { showQuickExpenseSheet = true },
                                        onOpenDepositSheet = { showCashDepositSheet = true },
                                        onActualCashDraftChange = { shiftId, amountCents ->
                                            viewModel.updateActualCashDraft(shiftId, amountCents)
                                        },
                                        onSavePocketCheck = { shiftId, actualCents, expectedCents, netProfitCents ->
                                            viewModel.savePocketCheck(shiftId, actualCents, expectedCents, netProfitCents)
                                        },
                                        onDeleteExpense = { shiftId, exp ->
                                            viewModel.deleteShiftExpense(shiftId, exp)
                                        },
                                        onDeleteCashLog = { shiftId, log ->
                                            viewModel.deleteShiftCashLog(shiftId, log)
                                        }
                                    )
                                }

                                ROUTE_DASHBOARD -> {
                                    DashboardScreen(
                                        data = data,
                                        onSelectFilterPreset = { viewModel.setFilterPreset(it) },
                                        onOpenCustomFilter = { showCustomTimeFilterDialog = true },
                                        onOpenExportPdf = { showExportPdfDialog = true },
                                        onStartShiftClick = { showStartShiftDialog = true }
                                    )
                                }

                                ROUTE_TOP_PERFORMERS -> {
                                    TopPerformersScreen(
                                        data = data,
                                        onSelectFilterPreset = { viewModel.setFilterPreset(it) },
                                        onOpenCustomFilter = { showCustomTimeFilterDialog = true },
                                        onOpenExportPdf = { showExportPdfDialog = true },
                                        onInspectDay = { dayStartMs ->
                                            viewModel.setCustomFilterRange(
                                                startMillis = dayStartMs,
                                                endMillis = FoodiDailyQuestSpec.dayEndMillis(dayStartMs)
                                            )
                                            val historyPage = TopDestinations.indexOfFirst { it.route == ROUTE_HISTORY }
                                            if (historyPage >= 0) {
                                                navigateToPage(historyPage)
                                            }
                                        },
                                        onStartShiftClick = { showStartShiftDialog = true }
                                    )
                                }

                                ROUTE_RESERVE -> {
                                    ReserveScreen(
                                        data = data,
                                        onQuickStoreVault = { amountCents, grossAmountCents, expenseAmountCents, expenseSummary, settledForDayKey, note ->
                                            viewModel.storeVaultAmount(
                                                amountCents = amountCents,
                                                occurredAtMillis = System.currentTimeMillis(),
                                                note = note,
                                                grossAmountCents = grossAmountCents,
                                                expenseAmountCents = expenseAmountCents,
                                                expenseSummary = expenseSummary,
                                                settledForDayKey = settledForDayKey
                                            )
                                        },
                                        onOpenStoreVaultDialog = {
                                            editingVaultTransaction = null
                                            showStoreOrEditVaultDialog = true
                                        },
                                        onOpenDisburseVaultDialog = {
                                            showDisburseVaultDialog = true
                                        },
                                        onEditVaultTransaction = { tx ->
                                            editingVaultTransaction = tx
                                            showStoreOrEditVaultDialog = true
                                        },
                                        onDeleteVaultTransaction = { tx ->
                                            viewModel.deleteVaultTransaction(tx.id)
                                        },
                                        onOpenAddLentDialog = {
                                            editingLentRecord = null
                                            showAddOrEditLentDialog = true
                                        },
                                        onEditLentRecord = { rec ->
                                            editingLentRecord = rec
                                            showAddOrEditLentDialog = true
                                        },
                                        onRepayLentRecord = { rec ->
                                            repayingLentRecord = rec
                                        },
                                        onDeleteLentRecord = { rec ->
                                            viewModel.deleteLentRecord(rec.id)
                                        }
                                    )
                                }

                                ROUTE_QUESTS -> {
                                    QuestsScreen(
                                        data = data,
                                        onEditDailyGoalsClick = { showEditDailyGoalsDialog = true },
                                        onAdjustDailyDrops = { dayMs, current, delta ->
                                            viewModel.adjustDailyQuestDrops(dayMs, current, delta, data.dailyQuestTiers)
                                        },
                                        onSyncDailyFromOrders = { dayMs ->
                                            viewModel.syncDailyQuestFromDayOrders(dayMs, data.orders, data.dailyQuestTiers)
                                        },
                                        onAddQuestClick = {
                                            editingQuest = null
                                            showAddOrEditQuestDialog = true
                                        },
                                        onEditQuestClick = { quest ->
                                            editingQuest = quest
                                            showAddOrEditQuestDialog = true
                                        },
                                        onIncrementQuest = { viewModel.incrementQuest(it) },
                                        onClaimQuest = { viewModel.claimQuest(it) },
                                        onDeleteQuest = { viewModel.deleteQuest(it.id) }
                                    )
                                }

                                ROUTE_HISTORY -> {
                                    HistoryScreen(
                                        data = data,
                                        selectedPlatformFilter = selectedPlatformFilter,
                                        onSelectPlatformFilter = { selectedPlatformFilter = it },
                                        onSelectFilterPreset = { viewModel.setFilterPreset(it) },
                                        onSelectCustomDayRange = { startMs, endMs ->
                                            viewModel.setCustomFilterRange(startMs, endMs)
                                        },
                                        onOpenCustomFilter = { showCustomTimeFilterDialog = true },
                                        onOpenExportPdf = { showExportPdfDialog = true },
                                        onLogPastShiftClick = {
                                            editingShift = null
                                            showLogOrEditShiftDialog = true
                                        },
                                        onEditShiftClick = { shift ->
                                            editingShift = shift
                                            showLogOrEditShiftDialog = true
                                        },
                                        onRecallShiftClick = { summary ->
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            val currentActive = data.activeShift
                                            if (currentActive != null && currentActive.id != summary.shift.id) {
                                                pendingRecallTarget = summary
                                            } else {
                                                viewModel.recallShiftLive(summary.shift, activeShiftToEnd = null)
                                                navigateToPage(0)
                                            }
                                        },
                                        onAddOrderToShiftClick = { shiftId ->
                                            addOrderShiftId = shiftId
                                            editingOrder = null
                                            showAddOrderDialog = true
                                        },
                                        onEditOrderClick = { order ->
                                            editingOrder = order
                                            addOrderShiftId = order.shiftId
                                            showAddOrderDialog = true
                                        },
                                        onDeleteOrderClick = { order ->
                                            viewModel.deleteOrder(order.id)
                                        },
                                        onDeleteShiftClick = { summary ->
                                            viewModel.deleteShift(summary)
                                        }
                                    )
                                }
                            }
                        }

                        if (showStartShiftDialog) {
                            StartShiftDialog(
                                onDismiss = { showStartShiftDialog = false },
                                onConfirm = { platform, startMs, notes, openingCashCents ->
                                    showStartShiftDialog = false
                                    viewModel.startShift(platform, startMs, notes, openingCashCents)
                                }
                            )
                        }

                        if (showLogOrEditShiftDialog) {
                            LogOrEditShiftDialog(
                                editingShift = editingShift,
                                onDismiss = {
                                    showLogOrEditShiftDialog = false
                                    editingShift = null
                                },
                                onConfirmCreate = { platform, startMs, endMs, notes, openingCashCents ->
                                    showLogOrEditShiftDialog = false
                                    editingShift = null
                                    viewModel.logPastShift(platform, startMs, endMs, notes, openingCashCents)
                                },
                                onConfirmEdit = { shiftId, platform, startMs, endMs, status, notes, openingCashCents ->
                                    showLogOrEditShiftDialog = false
                                    editingShift = null
                                    viewModel.updateShift(shiftId, platform, startMs, endMs, status, notes, openingCashCents)
                                }
                            )
                        }

                        endShiftTarget?.let { (summary, nowMs) ->
                            val isActiveTarget = data.activeShift?.id == summary.shift.id
                            EndShiftDialog(
                                summary = summary,
                                nowMillis = nowMs,
                                reconciliation = if (isActiveTarget) data.activeShiftReconciliation else null,
                                initialActualCashCents = if (isActiveTarget) data.actualCashDraftCents else summary.shift.actualCashInHandCents,
                                onDismiss = { endShiftTarget = null },
                                onConfirm = { updatedEndMs, updatedNotes, totalExpCents, codDepCents, netProfitCents, actualCashCents, varianceCents, varianceStatus ->
                                    endShiftTarget = null
                                    viewModel.endShift(
                                        shift = summary.shift,
                                        endedAtMillis = updatedEndMs,
                                        notes = updatedNotes,
                                        totalExpensesCents = totalExpCents,
                                        codDepositedCents = codDepCents,
                                        netTakeHomeProfitCents = netProfitCents,
                                        actualCashInHandCents = actualCashCents,
                                        cashVarianceCents = varianceCents,
                                        cashVarianceStatus = varianceStatus
                                    )
                                }
                            )
                        }

                        if (showQuickExpenseSheet) {
                            val activeShiftId = data.activeShift?.id
                            if (activeShiftId != null) {
                                QuickExpenseBottomSheet(
                                    onDismiss = { showQuickExpenseSheet = false },
                                    onSaveExpense = { category, amountCents, note ->
                                        showQuickExpenseSheet = false
                                        viewModel.addShiftExpense(activeShiftId, category, amountCents, note)
                                    }
                                )
                            } else {
                                showQuickExpenseSheet = false
                            }
                        }

                        if (showCashDepositSheet) {
                            val activeShiftId = data.activeShift?.id
                            if (activeShiftId != null) {
                                CashDepositBottomSheet(
                                    codLiabilityCents = data.activeShiftReconciliation?.codLiabilityCents ?: 0L,
                                    onDismiss = { showCashDepositSheet = false },
                                    onSaveCashLog = { type, channel, amountCents, note ->
                                        showCashDepositSheet = false
                                        viewModel.addShiftCashLog(activeShiftId, type, channel, amountCents, note)
                                    }
                                )
                            } else {
                                showCashDepositSheet = false
                            }
                        }

                        if (showAddOrderDialog) {
                            val activeCustomQuests = remember(data.quests) {
                                data.quests.filter {
                                    !it.isDailyLadder && it.status == QuestBonus.STATUS_IN_PROGRESS
                                }
                            }
                            AddEditOrderDialog(
                                shifts = data.shifts,
                                defaultShiftId = addOrderShiftId,
                                activeCustomQuests = activeCustomQuests,
                                merchantSuggestions = data.merchantSuggestions,
                                dailyQuestTiers = data.dailyQuestTiers,
                                dailyQuestsByDayKey = data.dailyQuestsByDayKey,
                                editingOrder = editingOrder,
                                onDismiss = {
                                    showAddOrderDialog = false
                                    editingOrder = null
                                },
                                onConfirm = { shiftId, platform, merchant, baseCents, tipCents, completedMs, countDaily, customQuest ->
                                    val existing = editingOrder
                                    showAddOrderDialog = false
                                    editingOrder = null
                                    if (existing != null) {
                                        viewModel.updateOrder(
                                            orderId = existing.id,
                                            shiftId = shiftId,
                                            platform = platform,
                                            merchantName = merchant,
                                            basePayCents = baseCents,
                                            tipCents = tipCents,
                                            completedAtMillis = completedMs
                                        )
                                    } else {
                                        viewModel.addOrder(
                                            shiftId = shiftId,
                                            platform = platform,
                                            merchantName = merchant,
                                            basePayCents = baseCents,
                                            tipCents = tipCents,
                                            completedAtMillis = completedMs,
                                            countTowardDailyQuest = countDaily,
                                            dailyQuestTiers = data.dailyQuestTiers,
                                            customQuestToIncrement = customQuest
                                        )
                                    }
                                }
                            )
                        }

                        if (showAddOrEditQuestDialog) {
                            AddEditQuestDialog(
                                editingQuest = editingQuest,
                                onDismiss = {
                                    showAddOrEditQuestDialog = false
                                    editingQuest = null
                                },
                                onConfirm = { title, platform, target, completed, bonusCents, earnedMs ->
                                    val existing = editingQuest
                                    showAddOrEditQuestDialog = false
                                    editingQuest = null
                                    if (existing != null) {
                                        viewModel.updateQuest(
                                            questId = existing.id,
                                            title = title,
                                            platform = platform,
                                            targetDeliveries = target,
                                            completedDeliveries = completed,
                                            bonusAmountCents = bonusCents,
                                            earnedAtMillis = earnedMs
                                        )
                                    } else {
                                        viewModel.addQuest(
                                            title = title,
                                            platform = platform,
                                            targetDeliveries = target,
                                            completedDeliveries = completed,
                                            bonusAmountCents = bonusCents,
                                            earnedAtMillisIfClaimed = earnedMs
                                        )
                                    }
                                }
                            )
                        }

                        if (showEditDailyGoalsDialog) {
                            EditDailyQuestGoalsDialog(
                                initialTiers = data.dailyQuestTiers,
                                onDismiss = { showEditDailyGoalsDialog = false },
                                onSave = { updatedTiers ->
                                    showEditDailyGoalsDialog = false
                                    viewModel.saveDailyQuestTiers(updatedTiers)
                                }
                            )
                        }

                        if (showCustomTimeFilterDialog) {
                            CustomTimeFilterDialog(
                                initialFilter = data.dateTimeFilter,
                                onDismiss = { showCustomTimeFilterDialog = false },
                                onApply = { startMs, endMs ->
                                    showCustomTimeFilterDialog = false
                                    viewModel.setCustomFilterRange(startMs, endMs)
                                }
                            )
                        }

                        if (showExportPdfDialog) {
                            val activePlatformForReport = if (currentRoute == ROUTE_HISTORY) {
                                selectedPlatformFilter
                            } else {
                                "All"
                            }
                            val reportData = remember(data, activePlatformForReport, currentUser) {
                                buildPdfReportData(
                                    data = data,
                                    currentUser = currentUser,
                                    platformFilter = activePlatformForReport
                                )
                            }
                            ExportPdfDialog(
                                filterSummary = reportData.filterSummary,
                                platformFilter = reportData.platformFilter,
                                shiftCount = reportData.shiftSummaries.size,
                                orderCount = reportData.orders.size,
                                questCount = reportData.quests.size,
                                totalEarningsCents = reportData.metrics.totalEarningsCents,
                                onDismiss = { showExportPdfDialog = false },
                                onSavePdf = {
                                    showExportPdfDialog = false
                                    pendingPdfReport = reportData
                                    val dayTag = FoodiDailyQuestSpec.dayKeyForMillis(System.currentTimeMillis())
                                    savePdfLauncher.launch("ShiftPulse_Foodi_$dayTag.pdf")
                                },
                                onSharePdf = {
                                    showExportPdfDialog = false
                                    scope.launch {
                                        val dayTag = FoodiDailyQuestSpec.dayKeyForMillis(System.currentTimeMillis())
                                        val res = PdfReportExporter.writePdfToShareUri(
                                            context = context,
                                            fileName = "ShiftPulse_Foodi_$dayTag.pdf",
                                            report = reportData
                                        )
                                        res.fold(
                                            onSuccess = { shareUri ->
                                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "application/pdf"
                                                    putExtra(Intent.EXTRA_STREAM, shareUri)
                                                    putExtra(Intent.EXTRA_SUBJECT, "ShiftPulse Foodi Report ($dayTag)")
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                context.startActivity(
                                                    Intent.createChooser(shareIntent, "Share or View PDF Report")
                                                )
                                            },
                                            onFailure = { err ->
                                                snackbarHostState.currentSnackbarData?.dismiss()
                                                snackbarHostState.showSnackbar(
                                                    err.localizedMessage ?: "Failed to generate PDF"
                                                )
                                            }
                                        )
                                    }
                                }
                            )
                        }

                        if (showStoreOrEditVaultDialog) {
                            StoreOrEditVaultDialog(
                                editingTransaction = editingVaultTransaction,
                                allTransactions = data.vaultSummary.transactions,
                                lentRecords = data.lentSummary.records,
                                settlementCandidates = data.settlementCandidates,
                                todayEarnedCents = data.todayEarnedCents,
                                onDismiss = {
                                    showStoreOrEditVaultDialog = false
                                    editingVaultTransaction = null
                                },
                                onConfirm = { type, amountCents, occurredAtMillis, note, grossAmountCents, expenseAmountCents, expenseSummary, settledForDayKey ->
                                    val existing = editingVaultTransaction
                                    showStoreOrEditVaultDialog = false
                                    editingVaultTransaction = null
                                    if (existing != null) {
                                        viewModel.updateVaultTransaction(
                                            transactionId = existing.id,
                                            type = type,
                                            amountCents = amountCents,
                                            occurredAtMillis = occurredAtMillis,
                                            note = note,
                                            grossAmountCents = grossAmountCents,
                                            expenseAmountCents = expenseAmountCents,
                                            expenseSummary = expenseSummary,
                                            settledForDayKey = settledForDayKey
                                        )
                                    } else if (type == VaultTransaction.TYPE_DEPOSIT) {
                                        viewModel.storeVaultAmount(
                                            amountCents = amountCents,
                                            occurredAtMillis = occurredAtMillis,
                                            note = note,
                                            grossAmountCents = grossAmountCents,
                                            expenseAmountCents = expenseAmountCents,
                                            expenseSummary = expenseSummary,
                                            settledForDayKey = settledForDayKey
                                        )
                                    } else {
                                        viewModel.disburseVaultAmount(
                                            amountCents = amountCents,
                                            occurredAtMillis = occurredAtMillis,
                                            note = note
                                        )
                                    }
                                }
                            )
                        }

                        if (showDisburseVaultDialog) {
                            DisburseVaultDialog(
                                allTransactions = data.vaultSummary.transactions,
                                lentRecords = data.lentSummary.records,
                                onDismiss = { showDisburseVaultDialog = false },
                                onConfirm = { amountCents, occurredAtMillis, note ->
                                    showDisburseVaultDialog = false
                                    viewModel.disburseVaultAmount(
                                        amountCents = amountCents,
                                        occurredAtMillis = occurredAtMillis,
                                        note = note
                                    )
                                }
                            )
                        }

                        if (showAddOrEditLentDialog) {
                            AddOrEditLentDialog(
                                editingRecord = editingLentRecord,
                                borrowerSuggestions = data.lentSummary.borrowerSuggestions,
                                onDismiss = {
                                    showAddOrEditLentDialog = false
                                    editingLentRecord = null
                                },
                                onConfirm = { name, phone, amountCents, returnedCents, lentAtMs, dueBackAtMs, returnedAtMs, note ->
                                    val existing = editingLentRecord
                                    showAddOrEditLentDialog = false
                                    editingLentRecord = null
                                    if (existing != null) {
                                        viewModel.updateLentRecord(
                                            lentId = existing.id,
                                            borrowerName = name,
                                            borrowerPhone = phone,
                                            amountCents = amountCents,
                                            returnedAmountCents = returnedCents,
                                            lentAtMillis = lentAtMs,
                                            dueBackAtMillis = dueBackAtMs,
                                            returnedAtMillisIfReturned = returnedAtMs,
                                            note = note
                                        )
                                    } else {
                                        viewModel.addLentRecord(
                                            borrowerName = name,
                                            borrowerPhone = phone,
                                            amountCents = amountCents,
                                            returnedAmountCents = returnedCents,
                                            lentAtMillis = lentAtMs,
                                            dueBackAtMillis = dueBackAtMs,
                                            note = note
                                        )
                                    }
                                }
                            )
                        }

                        repayingLentRecord?.let { target ->
                            RecordRepaymentDialog(
                                record = target,
                                onDismiss = { repayingLentRecord = null },
                                onConfirm = { additionalCents, occurredAtMs ->
                                    repayingLentRecord = null
                                    viewModel.recordLentRepayment(target, additionalCents, occurredAtMs)
                                }
                            )
                        }

                        pendingRecallTarget?.let { target ->
                            val currentActive = data.activeShift
                            AlertDialog(
                                onDismissRequest = { pendingRecallTarget = null },
                                title = { Text("Recall Shift Live?") },
                                text = {
                                    Text(
                                        if (currentActive != null) {
                                            "You currently have a live ${currentActive.platform} shift running (started ${Formatters.formatDateTime(currentActive.startedAtMillis)}). End it now and resume the ${target.shift.platform} shift (${Formatters.formatDateShort(target.shift.startedAtMillis)} • ${Formatters.formatShiftWindow(target.shift)}) live?"
                                        } else {
                                            "Reopen ${target.shift.platform} shift (${Formatters.formatDateShort(target.shift.startedAtMillis)}) back into a live shift?"
                                        }
                                    )
                                },
                                confirmButton = {
                                    Button(
                                        onClick = {
                                            pendingRecallTarget = null
                                            viewModel.recallShiftLive(
                                                shift = target.shift,
                                                activeShiftToEnd = currentActive
                                            )
                                            navigateToPage(0)
                                        },
                                        modifier = Modifier.testTag("confirm_switch_recall_shift_button")
                                    ) {
                                        Text(if (currentActive != null) "End Current & Recall" else "Recall Live")
                                    }
                                },
                                dismissButton = {
                                    TextButton(onClick = { pendingRecallTarget = null }) {
                                        Text("Cancel")
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
    }

    if (showAccountDialog) {
        AccountSyncDialog(
            userEmail = currentUser.email,
            displayName = currentUser.displayName,
            themeMode = themeMode,
            onSelectThemeMode = onSelectThemeMode,
            onDismiss = { showAccountDialog = false },
            onSignOut = {
                showAccountDialog = false
                signOut(credentialManager = credentialManager, scope = scope)
            }
        )
    }
}

private fun buildPdfReportData(
    data: ShiftPulseDashboardData,
    currentUser: FirebaseUser,
    platformFilter: String
): PdfReportData {
    val now = System.currentTimeMillis()
    val summaryLabel = MetricsCalculator.formatFilterSummary(data.dateTimeFilter)
    val riderLabel = currentUser.displayName?.takeIf { it.isNotBlank() }
        ?: currentUser.email
        ?: "Foodi Rider"

    return if (platformFilter == "All") {
        PdfReportData(
            riderLabel = riderLabel,
            filterSummary = summaryLabel,
            platformFilter = "All Platforms",
            generatedAtMillis = now,
            metrics = data.filteredMetrics,
            shiftSummaries = data.filteredShiftSummaries,
            orders = data.filteredOrders,
            quests = data.filteredClaimedQuests,
            vaultSummary = data.vaultSummary
        )
    } else {
        val platShifts = data.shifts.filter { it.platform == platformFilter }
        val platOrders = data.orders.filter { it.platform == platformFilter }
        val platQuests = data.quests.filter { it.platform == platformFilter }
        val platMetrics = MetricsCalculator.computeFilteredMetrics(
            shifts = platShifts,
            orders = platOrders,
            quests = platQuests,
            filter = data.dateTimeFilter,
            nowMillis = now
        )
        val platShiftSummaries = data.filteredShiftSummaries.filter { it.shift.platform == platformFilter }
        val platFilteredOrders = data.filteredOrders.filter { it.platform == platformFilter }
        val platFilteredQuests = data.filteredClaimedQuests.filter { it.platform == platformFilter }
        PdfReportData(
            riderLabel = riderLabel,
            filterSummary = summaryLabel,
            platformFilter = platformFilter,
            generatedAtMillis = now,
            metrics = platMetrics,
            shiftSummaries = platShiftSummaries,
            orders = platFilteredOrders,
            quests = platFilteredQuests,
            vaultSummary = data.vaultSummary
        )
    }
}
