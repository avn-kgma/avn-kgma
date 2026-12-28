package com.kgma.avn

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Bundle
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kgma.avn.service.MarkCheckJobService
import com.kgma.avn.ui.AvnViewModel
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
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableHighRefreshRate()
        enableEdgeToEdge()
        setContent {
            val vm: AvnViewModel = viewModel()
            val themeMode by vm.themeMode.collectAsState()
            val isDark = when (themeMode) {
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }
            AvnKgmaTheme(darkTheme = isDark) {
                val openNotifications = intent?.getBooleanExtra("open_notifications", false) == true
                AvnAppRoot(viewModel = vm, openNotificationsOnLaunch = openNotifications)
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
fun AvnAppRoot(viewModel: AvnViewModel = viewModel(), openNotificationsOnLaunch: Boolean = false) {
    val isRestoring by viewModel.isRestoringSession.collectAsState()
    val isLoggedIn by viewModel.isLoggedIn.collectAsState()
    if (isRestoring) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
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
    val unreadCount = remember(markNotifications) { markNotifications.count { !it.isRead } }
    val avatarBitmap = remember(dashboard.profile.photoBase64) {
        val b64 = dashboard.profile.photoBase64
        if (b64.isBlank()) null else runCatching {
            val bytes = Base64.decode(b64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }
    val lang by viewModel.language.collectAsState()
    val str = AppStrings.of(lang)
    val context = LocalContext.current
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 4 })
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showProfileSheet by remember { mutableStateOf(false) }
    var showNotificationsSheet by remember { mutableStateOf(openNotificationsOnLaunch) }
    var showAccountMenu by remember { mutableStateOf(false) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {}

    LaunchedEffect(markAlertsEnabled) {
        if (markAlertsEnabled) {
            MarkCheckJobService.schedule(context)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Box {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { showAccountMenu = true }
                        ) {
                            if (avatarBitmap != null) {
                                Image(
                                    bitmap = avatarBitmap,
                                    contentDescription = "Profile photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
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
                    onClick = { scope.launch { pagerState.animateScrollToPage(0) } },
                    icon = { Icon(Icons.Default.Home, contentDescription = null) },
                    label = { Text(str.home) }
                )
                NavigationBarItem(
                    selected = pagerState.currentPage == 1,
                    onClick = { scope.launch { pagerState.animateScrollToPage(1) } },
                    icon = { Icon(Icons.Default.CalendarMonth, contentDescription = null) },
                    label = { Text(str.schedule) }
                )
                NavigationBarItem(
                    selected = pagerState.currentPage == 2,
                    onClick = { scope.launch { pagerState.animateScrollToPage(2) } },
                    icon = { Icon(Icons.Default.BarChart, contentDescription = null) },
                    label = { Text(str.journal) }
                )
                NavigationBarItem(
                    selected = pagerState.currentPage == 3,
                    onClick = { scope.launch { pagerState.animateScrollToPage(3) } },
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
        ) { page ->
            when (page) {
                0 -> HomeScreen(
                    viewModel = viewModel,
                    onOpenJournal = { subj, sem ->
                        viewModel.openJournalForSubject(subj, sem)
                        scope.launch { pagerState.animateScrollToPage(2) }
                    }
                )
                1 -> ScheduleScreen(viewModel)
                2 -> JournalScreen(viewModel)
                3 -> FinanceScreen(viewModel)
            }
        }
    }

    if (showProfileSheet) {
        ModalBottomSheet(onDismissRequest = { showProfileSheet = false }) {
            ProfileScreen(viewModel)
        }
    }

    if (showNotificationsSheet) {
        ModalBottomSheet(onDismissRequest = { showNotificationsSheet = false }) {
            NotificationsSheet(
                viewModel = viewModel,
                onNotificationClick = { notif ->
                    showNotificationsSheet = false
                    viewModel.openJournalForNotification(notif)
                    scope.launch { pagerState.animateScrollToPage(2) }
                }
            )
        }
    }
}
