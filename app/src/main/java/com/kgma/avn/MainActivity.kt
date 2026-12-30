package com.kgma.avn

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kgma.avn.service.MarkCheckJobService
import com.kgma.avn.ui.AvnViewModel
import com.kgma.avn.ui.components.SmoothBottomSheet
import com.kgma.avn.ui.screens.FinanceScreen
import com.kgma.avn.ui.screens.HomeScreen
import com.kgma.avn.ui.screens.JournalScreen
import com.kgma.avn.ui.screens.LoginScreen
import com.kgma.avn.ui.screens.NotificationsSheet
import com.kgma.avn.ui.screens.ProfileScreen
import com.kgma.avn.ui.screens.ScheduleScreen
import com.kgma.avn.ui.theme.AvnKgmaTheme
import com.kgma.avn.util.AppStrings
import com.kgma.avn.util.AppThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableHighRefreshRate()
        enableEdgeToEdge()
        setContent {
            val vm: AvnViewModel = viewModel()
            val themeMode by vm.themeMode.collectAsState()
            val materialYouEnabled by vm.materialYouEnabled.collectAsState()
            val isDark = when (themeMode) {
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }
            AvnKgmaTheme(darkTheme = isDark, dynamicColor = materialYouEnabled) {
                val openNotifications = intent?.getBooleanExtra("open_notifications", false) == true
                val openTab = intent?.getIntExtra("open_tab", 0)?.coerceIn(0, 3) ?: 0
                AvnAppRoot(
                    viewModel = vm,
                    openNotificationsOnLaunch = openNotifications,
                    initialTab = openTab
                )
            }
        }
    }

    private fun enableHighRefreshRate() {
        val currentDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay
        } ?: return

        val currentMode = currentDisplay.mode
        val bestMode = currentDisplay.supportedModes
            .filter {
                it.physicalWidth == currentMode.physicalWidth &&
                    it.physicalHeight == currentMode.physicalHeight
            }
            .maxByOrNull { it.refreshRate }
            ?: return

        if (bestMode.modeId != currentMode.modeId) {
            window.attributes = window.attributes.apply {
                preferredDisplayModeId = bestMode.modeId
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AvnAppRoot(
    viewModel: AvnViewModel = viewModel(),
    openNotificationsOnLaunch: Boolean = false,
    initialTab: Int = 0
) {
    val isRestoring by viewModel.isRestoringSession.collectAsState()
    val isLoggedIn by viewModel.isLoggedIn.collectAsState()
    var showLaunchQuote by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(1100)
        showLaunchQuote = false
    }
    if (isRestoring || showLaunchQuote) {
        val infiniteTransition = rememberInfiniteTransition(label = "kgma_breath")
        val breathScale by infiniteTransition.animateFloat(
            initialValue = 0.93f,
            targetValue = 1.07f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "breath_scale"
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFD8B4FE))
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 32.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.ic_kgma_wordmark),
                contentDescription = "KGMA",
                colorFilter = ColorFilter.tint(Color(0xFF4C1D95)),
                modifier = Modifier
                    .align(Alignment.Center)
                    .width(240.dp)
                    .height(46.dp)
                    .graphicsLayer {
                        scaleX = breathScale
                        scaleY = breathScale
                    }
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 44.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "“From darkness into light”",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontStyle = FontStyle.Italic,
                    color = Color(0xFF4C1D95),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Qur'an — Surah Al-Baqarah 2:257 & Surah Ibrahim 14:1",
                    fontSize = 13.sp,
                    color = Color(0xFF4C1D95).copy(alpha = 0.8f),
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }
    if (!isLoggedIn) {
        LoginScreen(viewModel = viewModel)
        return
    }

    val statusMessage by viewModel.statusMessage.collectAsState()
    val dashboard by viewModel.dashboard.collectAsState()
    val savedAccounts by viewModel.savedAccounts.collectAsState()
    val activeAccountId by viewModel.activeAccountId.collectAsState()
    val markNotifications by viewModel.markNotifications.collectAsState()
    val markAlertsEnabled by viewModel.markAlertsEnabled.collectAsState()
    val nextClassAlertsEnabled by viewModel.nextClassAlertsEnabled.collectAsState()
    val blurEnabled by viewModel.blurEnabled.collectAsState()
    val unreadCount = remember(markNotifications) { markNotifications.count { !it.isRead } }
    val translationVersion by viewModel.translationVersion.collectAsState()
    val lang by viewModel.language.collectAsState()
    val str = AppStrings.of(lang)
    val context = LocalContext.current
    val pagerState = rememberPagerState(initialPage = initialTab, pageCount = { 4 })
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showProfileSheet by remember { mutableStateOf(false) }
    var showNotificationsSheet by remember { mutableStateOf(openNotificationsOnLaunch) }
    var showAccountMenu by remember { mutableStateOf(false) }

    val sheetBlur by animateDpAsState(
        targetValue = if (blurEnabled && (showProfileSheet || showNotificationsSheet)) 5.dp else 0.dp,
        animationSpec = tween(durationMillis = 200),
        label = "sheet_blur"
    )
    val tabAnimSpec = remember {
        spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        )
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {}

    LaunchedEffect(markAlertsEnabled, nextClassAlertsEnabled) {
        if (markAlertsEnabled) {
            MarkCheckJobService.schedule(context)
        }
        if ((markAlertsEnabled || nextClassAlertsEnabled) &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val tabBackProgress = remember { Animatable(0f) }
    PredictiveBackHandler(
        enabled = pagerState.currentPage != 0 && !showProfileSheet && !showNotificationsSheet && !showAccountMenu
    ) { progress ->
        try {
            progress.collect { event ->
                tabBackProgress.snapTo(event.progress.coerceIn(0f, 1f))
            }
            tabBackProgress.snapTo(0f)
            scope.launch { pagerState.animateScrollToPage(0, animationSpec = tabAnimSpec) }
        } catch (_: CancellationException) {
            tabBackProgress.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
        }
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = if (sheetBlur > 0.dp) Modifier.blur(sheetBlur) else Modifier,
        topBar = {
            TopAppBar(
                title = {
                    Box {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { showAccountMenu = true }
                        ) {
                            Text(
                                text = dashboard.profile.fio.trim().ifBlank { "avn-kgma" },
                                maxLines = 1,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Icon(Icons.Default.ArrowDropDown, contentDescription = "Switch account")
                        }
                        DropdownMenu(
                            expanded = showAccountMenu,
                            onDismissRequest = { showAccountMenu = false }
                        ) {
                            savedAccounts.forEach { acc ->
                                val isActive = acc.studentId == activeAccountId
                                DropdownMenuItem(
                                    text = {
                                        Text("${acc.displayName.ifBlank { acc.studentId }} (${acc.studentId})")
                                    },
                                    trailingIcon = {
                                        if (isActive) {
                                            Icon(Icons.Default.Check, contentDescription = "Active")
                                        }
                                    },
                                    onClick = {
                                        showAccountMenu = false
                                        if (!isActive) viewModel.switchAccount(acc)
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Add Another Account") },
                                leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                                onClick = {
                                    showAccountMenu = false
                                    viewModel.startAddAccount()
                                }
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { showNotificationsSheet = true }) {
                        BadgedBox(
                            badge = {
                                if (unreadCount > 0) {
                                    Badge {
                                        Text(if (unreadCount > 99) "99+" else unreadCount.toString())
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Default.Notifications, contentDescription = str.notifications)
                        }
                    }
                    IconButton(onClick = { viewModel.refresh(); viewModel.fetchKgmaSchedule() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                    IconButton(onClick = { showProfileSheet = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = pagerState.currentPage == 0,
                    onClick = { scope.launch { pagerState.animateScrollToPage(0, animationSpec = tabAnimSpec) } },
                    icon = { Icon(Icons.Default.Home, contentDescription = null) },
                    label = { Text(str.home) }
                )
                NavigationBarItem(
                    selected = pagerState.currentPage == 1,
                    onClick = { scope.launch { pagerState.animateScrollToPage(1, animationSpec = tabAnimSpec) } },
                    icon = { Icon(Icons.Default.CalendarMonth, contentDescription = null) },
                    label = { Text(str.schedule) }
                )
                NavigationBarItem(
                    selected = pagerState.currentPage == 2,
                    onClick = { scope.launch { pagerState.animateScrollToPage(2, animationSpec = tabAnimSpec) } },
                    icon = { Icon(Icons.Default.BarChart, contentDescription = null) },
                    label = { Text(str.journal) }
                )
                NavigationBarItem(
                    selected = pagerState.currentPage == 3,
                    onClick = { scope.launch { pagerState.animateScrollToPage(3, animationSpec = tabAnimSpec) } },
                    icon = { Icon(Icons.Default.AccountBalanceWallet, contentDescription = null) },
                    label = { Text(str.finance) }
                )
            }
        }
    ) { innerPadding ->
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 3,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .graphicsLayer {
                    val p = tabBackProgress.value
                    if (p > 0f) {
                        val s = 1f - (p * 0.05f)
                        scaleX = s
                        scaleY = s
                        translationX = p * 70f
                    }
                }
        ) { page ->
            key(translationVersion) {
                when (page) {
                    0 -> HomeScreen(
                        viewModel = viewModel,
                        onOpenJournal = { subj, sem ->
                            viewModel.openJournalForSubject(subj, sem)
                            scope.launch { pagerState.animateScrollToPage(2, animationSpec = tabAnimSpec) }
                        }
                    )
                    1 -> ScheduleScreen(viewModel)
                    2 -> JournalScreen(viewModel)
                    3 -> FinanceScreen(viewModel)
                }
            }
        }
    }

        SmoothBottomSheet(
            visible = showProfileSheet,
            onDismiss = { showProfileSheet = false }
        ) {
            ProfileScreen(viewModel)
        }

        SmoothBottomSheet(
            visible = showNotificationsSheet,
            wrapContent = markNotifications.isEmpty(),
            onDismiss = { showNotificationsSheet = false }
        ) {
            NotificationsSheet(
                viewModel = viewModel,
                onNotificationClick = { notif ->
                    showNotificationsSheet = false
                    viewModel.openJournalForNotification(notif)
                    scope.launch { pagerState.animateScrollToPage(2, animationSpec = tabAnimSpec) }
                }
            )
        }
    }
}
