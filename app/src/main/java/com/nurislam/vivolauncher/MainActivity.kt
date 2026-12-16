package com.nurislam.vivolauncher

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            LauncherRoot()
        }
    }
}

private val SquircleShape = GenericShape { size, _ ->
    val r = size.minDimension * 0.28f
    val w = size.width
    val h = size.height
    moveTo(r, 0f)
    lineTo(w - r, 0f)
    quadraticBezierTo(w, 0f, w, r)
    lineTo(w, h - r)
    quadraticBezierTo(w, h, w - r, h)
    lineTo(r, h)
    quadraticBezierTo(0f, h, 0f, h - r)
    lineTo(0f, r)
    quadraticBezierTo(0f, 0f, r, 0f)
    close()
}

enum class ThemeMode { SYSTEM, LIGHT, DARK }

class PrefsHelper(context: Context) {
    private val sp: SharedPreferences = context.getSharedPreferences("vivo_launcher_prefs", Context.MODE_PRIVATE)

    var themeMode: ThemeMode
        get() = try { ThemeMode.valueOf(sp.getString("theme_mode", "SYSTEM") ?: "SYSTEM") } catch (_: Exception) { ThemeMode.SYSTEM }
        set(value) { sp.edit().putString("theme_mode", value.name).apply() }

    var locked: Boolean
        get() = sp.getBoolean("locked", false)
        set(value) { sp.edit().putBoolean("locked", value).apply() }

    var hiddenApps: Set<String>
        get() = sp.getStringSet("hidden_apps", emptySet())?.toSet() ?: emptySet()
        set(value) { sp.edit().putStringSet("hidden_apps", value).apply() }

    var torchOn: Boolean
        get() = sp.getBoolean("torch_on", false)
        set(value) { sp.edit().putBoolean("torch_on", value).apply() }

    fun hideApp(pkg: String) { hiddenApps = hiddenApps + pkg }
    fun unhideApp(pkg: String) { hiddenApps = hiddenApps - pkg }
}

@Composable
fun LauncherRoot() {
    val context = LocalContext.current
    val prefs = remember { PrefsHelper(context) }
    val systemDark = isSystemInDarkTheme()

    var themeMode by remember { mutableStateOf(prefs.themeMode) }
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    var locked by remember { mutableStateOf(prefs.locked) }

    LauncherTheme(darkTheme) {
        if (locked) {
            LockScreen(
                onUnlock = {
                    locked = false
                    prefs.locked = false
                }
            )
        } else {
            HomeLauncher(
                prefs = prefs,
                darkTheme = darkTheme,
                themeMode = themeMode,
                onThemeModeChange = {
                    themeMode = it
                    prefs.themeMode = it
                },
                onLock = {
                    locked = true
                    prefs.locked = true
                }
            )
        }
    }
}

@Composable
fun LauncherTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    val colorScheme = if (darkTheme) darkColorScheme(
        primary = Color(0xFF00E5FF),
        secondary = Color(0xFF7C4DFF),
        background = Color(0xFF050816),
        surface = Color(0xFF101828),
        onBackground = Color(0xFFF8FAFC),
        onSurface = Color(0xFFE2E8F0)
    ) else lightColorScheme(
        primary = Color(0xFF0066FF),
        secondary = Color(0xFF7C4DFF),
        background = Color(0xFFF1F5F9),
        surface = Color(0xFFFFFFFF),
        onBackground = Color(0xFF0F172A),
        onSurface = Color(0xFF1E293B)
    )
    MaterialTheme(colorScheme = colorScheme, content = content)
}

@Composable
fun LockScreen(onUnlock: () -> Unit) {
    BackHandler(enabled = true) { /* locked: back ignored */ }
    val time = remember { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()) }
    val date = remember { SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date()) }
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF020617), Color(0xFF1E1B4B))))
            .clickable { onUnlock() },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(time, color = Color.White, fontSize = 64.sp, fontWeight = FontWeight.Bold)
            Text(date, color = Color.White.copy(alpha = 0.85f), fontSize = 16.sp)
            Spacer(Modifier.height(36.dp))
            Box(
                Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF00E5FF).copy(alpha = 0.2f))
                    .border(1.dp, Color(0xFF00E5FF), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.LockOpen, contentDescription = "Unlock", tint = Color(0xFF00E5FF))
            }
            Spacer(Modifier.height(12.dp))
            Text("Tap to unlock", color = Color(0xFF00E5FF), fontSize = 14.sp)
        }
    }
}

@Composable
fun HomeLauncher(
    prefs: PrefsHelper,
    darkTheme: Boolean,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    onLock: () -> Unit
) {
    val context = LocalContext.current
    val activity = LocalView.current.context as? Activity
    val scope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var appList by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var hiddenApps by remember { mutableStateOf(prefs.hiddenApps) }
    var dockApps by remember { mutableStateOf<List<SystemControllers.DockApp>>(emptyList()) }
    var customWallpaper by remember { mutableStateOf<ImageBitmap?>(null) }

    var showNotificationPanel by remember { mutableStateOf(false) }
    var showControlCenter by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showAppDrawer by remember { mutableStateOf(false) }
    var selectedApp by remember { mutableStateOf<AppInfo?>(null) }

    var torchOn by remember { mutableStateOf(prefs.torchOn) }
    var musicVol by remember { mutableStateOf(0) }
    var maxMusicVol by remember { mutableStateOf(1) }
    var brightness by remember { mutableStateOf(128) }
    var silent by remember { mutableStateOf(false) }
    var toastMessage by remember { mutableStateOf<String?>(null) }

    var updateInfo by remember { mutableStateOf<SystemControllers.UpdateInfo?>(null) }
    var checkingUpdate by remember { mutableStateOf(false) }

    val notifications by LauncherNotificationListener.notifications.collectAsState()

    // Wallpaper picker
    val wallpaperPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val saved = SystemControllers.saveCustomWallpaper(context, uri)
            if (saved) {
                customWallpaper = SystemControllers.loadCustomWallpaper(context)?.asImageBitmap()
                toastMessage = "লঞ্চার ওয়ালপেপার সেট হয়েছে"
            } else {
                toastMessage = "ছবি সেভ করা যায়নি"
            }
        }
    }

    // Load apps & state
    LaunchedEffect(Unit) {
        val apps = withContext(Dispatchers.IO) { SystemControllers.loadInstalledApps(context) }
        appList = apps
        dockApps = SystemControllers.resolveDockApps(context, apps)
        customWallpaper = SystemControllers.loadCustomWallpaper(context)?.asImageBitmap()

        maxMusicVol = SystemControllers.getMaxMusicVolume(context).coerceAtLeast(1)
        musicVol = SystemControllers.getMusicVolume(context)
        brightness = SystemControllers.getSystemBrightness(context)
        silent = SystemControllers.isSilentMode(context)
    }

    // Refresh periodically on notification/drawer close
    val visibleApps = remember(appList, hiddenApps) {
        appList.filter { it.packageName !in hiddenApps }
    }
    val filteredApps = remember(visibleApps, searchQuery) {
        if (searchQuery.isBlank()) visibleApps
        else visibleApps.filter { it.name.contains(searchQuery, true) || it.packageName.contains(searchQuery, true) }
    }

    // Back handling
    BackHandler(enabled = true) {
        when {
            showNotificationPanel -> showNotificationPanel = false
            showControlCenter -> showControlCenter = false
            showSettings -> showSettings = false
            selectedApp != null -> selectedApp = null
            showAppDrawer -> showAppDrawer = false
            searchQuery.isNotEmpty() -> searchQuery = ""
            else -> { /* stay home */ }
        }
    }

    Box(Modifier.fillMaxSize()) {
        // Background
        if (customWallpaper != null) {
            Image(
                bitmap = customWallpaper!!,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        if (darkTheme) Color.Black.copy(alpha = 0.45f)
                        else Color.White.copy(alpha = 0.25f)
                    )
            )
        } else {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        if (darkTheme) Brush.verticalGradient(listOf(Color(0xFF050816), Color(0xFF0F172A), Color(0xFF020617)))
                        else Brush.verticalGradient(listOf(Color(0xFFE2E8F0), Color(0xFFF8FAFC), Color(0xFFFFFFFF)))
                    )
            )
        }

        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
            DynamicIslandHeader(
                notificationCount = notifications.size,
                onNotificationClick = { showNotificationPanel = true },
                onControlClick = { showControlCenter = true },
                onSettingsClick = { showSettings = true },
                onLock = onLock
            )

            Spacer(Modifier.height(10.dp))

            // Search bar
            GlassSearchBar(searchQuery, onChange = { searchQuery = it })

            Spacer(Modifier.height(10.dp))

            // Pager home vs drawer
            if (showAppDrawer || searchQuery.isNotBlank()) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredApps, key = { it.packageName }) { app ->
                        IOSAppIcon(
                            app = app,
                            onClick = { SystemControllers.launchApp(context, app.packageName) },
                            onLongClick = { selectedApp = app }
                        )
                    }
                }
            } else {
                val pagerState = rememberPagerState(pageCount = { 2 })
                Column(Modifier.weight(1f)) {
                    HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { page ->
                        if (page == 0) {
                            Column {
                                SpatialWidget(darkTheme)
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    "Quick Apps",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Spacer(Modifier.height(8.dp))
                                val quick = visibleApps.take(8)
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(4),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(quick, key = { it.packageName }) { app ->
                                        IOSAppIcon(
                                            app = app,
                                            onClick = { SystemControllers.launchApp(context, app.packageName) },
                                            onLongClick = { selectedApp = app }
                                        )
                                    }
                                }
                            }
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(4),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(visibleApps.take(20), key = { it.packageName }) { app ->
                                    IOSAppIcon(
                                        app = app,
                                        onClick = { SystemControllers.launchApp(context, app.packageName) },
                                        onLongClick = { selectedApp = app }
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        repeat(2) { idx ->
                            Box(
                                Modifier
                                    .padding(horizontal = 4.dp)
                                    .size(if (pagerState.currentPage == idx) 8.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (pagerState.currentPage == idx) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.3f)
                                    )
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Real dynamic Dock
            GlassDock(
                dockApps = dockApps,
                onAppClick = { pkg -> SystemControllers.launchApp(context, pkg) },
                onDrawerClick = { showAppDrawer = !showAppDrawer },
                onControlClick = { showControlCenter = true }
            )
        }

        // Overlays
        if (showNotificationPanel) {
            NotificationCenterPanel(
                notifications = notifications,
                onDismiss = { showNotificationPanel = false },
                onOpen = { sbn ->
                    try {
                        sbn.notification.contentIntent?.send()
                    } catch (_: Exception) {
                    }
                    showNotificationPanel = false
                },
                onRemove = { key ->
                    LauncherNotificationListener.instance?.dismissKey(key)
                },
                onClearAll = {
                    LauncherNotificationListener.clearAllNotifications()
                }
            )
        }

        if (showControlCenter) {
            ControlCenterPanel(
                darkTheme = darkTheme,
                torchOn = torchOn,
                onToggleTorch = {
                    val next = !torchOn
                    val ok = SystemControllers.toggleTorch(context, next)
                    if (ok) {
                        torchOn = next
                        prefs.torchOn = next
                    } else {
                        toastMessage = "ফ্ল্যাশলাইট চালু করা যায়নি"
                    }
                },
                volume = musicVol,
                maxVolume = maxMusicVol,
                onVolumeChange = { v ->
                    musicVol = v
                    SystemControllers.setMusicVolume(context, v)
                },
                brightness = brightness,
                onBrightnessChange = { b ->
                    brightness = b
                    activity?.let { SystemControllers.applyBrightness(it, b) }
                },
                silent = silent,
                onToggleSilent = {
                    SystemControllers.toggleSilentMode(context)
                    silent = SystemControllers.isSilentMode(context)
                },
                onWifiPanel = {
                    val intent = if (android.os.Build.VERSION.SDK_INT >= 29) {
                        Intent(Settings.Panel.ACTION_WIFI)
                    } else {
                        Intent(Settings.ACTION_WIFI_SETTINGS)
                    }
                    SystemControllers.openSystemIntent(context, intent)
                },
                onBluetooth = {
                    SystemControllers.openSystemIntent(context, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                },
                onLock = onLock,
                onDismiss = { showControlCenter = false }
            )
        }

        if (showSettings) {
            SettingsPanel(
                darkTheme = darkTheme,
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange,
                notifGranted = SystemControllers.isNotificationAccessGranted(context),
                writeSettingsGranted = SystemControllers.canWriteSettings(context),
                hiddenApps = hiddenApps,
                allApps = appList,
                onOpenNotificationAccess = {
                    SystemControllers.openSystemIntent(context, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                },
                onOpenWriteSettings = {
                    SystemControllers.openSystemIntent(
                        context,
                        Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}"))
                    )
                },
                onPickWallpaper = { wallpaperPicker.launch("image/*") },
                onResetWallpaper = {
                    SystemControllers.clearCustomWallpaper(context)
                    customWallpaper = null
                    toastMessage = "ওয়ালপেপার রিসেট হয়েছে"
                },
                onUnhide = { pkg ->
                    prefs.unhideApp(pkg)
                    hiddenApps = prefs.hiddenApps
                },
                checkingUpdate = checkingUpdate,
                updateInfo = updateInfo,
                onCheckUpdate = {
                    checkingUpdate = true
                    updateInfo = null
                    scope.launch {
                        val res = withContext(Dispatchers.IO) { SystemControllers.checkForUpdate() }
                        updateInfo = res
                        checkingUpdate = false
                    }
                },
                onOpenUpdatePage = { url ->
                    SystemControllers.openSystemIntent(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                },
                onDismiss = { showSettings = false }
            )
        }

        // App action dialog
        selectedApp?.let { app ->
            AppActionDialog(
                app = app,
                isHidden = app.packageName in hiddenApps,
                onOpen = {
                    SystemControllers.launchApp(context, app.packageName)
                    selectedApp = null
                },
                onInfo = {
                    SystemControllers.openAppInfo(context, app.packageName)
                    selectedApp = null
                },
                onUninstall = {
                    SystemControllers.uninstallApp(context, app.packageName)
                    selectedApp = null
                },
                onToggleHide = {
                    if (app.packageName in hiddenApps) {
                        prefs.unhideApp(app.packageName)
                    } else {
                        prefs.hideApp(app.packageName)
                    }
                    hiddenApps = prefs.hiddenApps
                    selectedApp = null
                },
                onDismiss = { selectedApp = null }
            )
        }

        // Toast-like banner
        toastMessage?.let { msg ->
            LaunchedEffect(msg) {
                kotlinx.coroutines.delay(2500)
                toastMessage = null
            }
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 90.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black.copy(alpha = 0.85f))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Text(msg, color = Color.White, fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun DynamicIslandHeader(
    notificationCount: Int,
    onNotificationClick: () -> Unit,
    onControlClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onLock: () -> Unit
) {
    val time = remember { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()) }
    val date = remember { SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date()) }

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            Modifier
                .width(150.dp)
                .height(34.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.Black)
                .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(20.dp))
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(time, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Box(Modifier.size(12.dp).clip(CircleShape).background(Color(0xFF22C55E)))
        }
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(date, fontSize = 13.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassCircleButton(Icons.Default.Notifications, notificationCount, onNotificationClick)
                GlassCircleButton(Icons.Default.Tune, 0, onControlClick)
                GlassCircleButton(Icons.Default.Settings, 0, onSettingsClick)
                GlassCircleButton(Icons.Default.Lock, 0, onLock)
            }
        }
    }
}

@Composable
fun GlassCircleButton(icon: androidx.compose.ui.graphics.vector.ImageVector, badge: Int, onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.78f))
            .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
        if (badge > 0) {
            Box(
                Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Color.Red)
                    .align(Alignment.TopEnd),
                contentAlignment = Alignment.Center
            ) {
                Text(badge.toString(), color = Color.White, fontSize = 9.sp)
            }
        }
    }
}

@Composable
fun SpatialWidget(darkTheme: Boolean) {
    Card(
        Modifier
            .fillMaxWidth()
            .height(118.dp)
            .shadow(10.dp, RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        if (darkTheme) listOf(Color(0xFF00E5FF).copy(alpha = 0.35f), Color(0xFF7C4DFF).copy(alpha = 0.4f))
                        else listOf(Color(0xFF0066FF).copy(alpha = 0.88f), Color(0xFF7C4DFF).copy(alpha = 0.88f))
                    )
                )
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.Center) {
                Text("iPhone 27 Concept", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("Vivo Y20 • Spatial Glass Launcher", color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun GlassSearchBar(query: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onChange,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp)),
        placeholder = { Text("Search apps...", fontSize = 15.sp) },
        leadingIcon = { Icon(Icons.Default.Search, null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Clear",
                    modifier = Modifier.clickable { onChange("") }
                )
            }
        },
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
            unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
            focusedBorderColor = Color.Transparent,
            unfocusedBorderColor = Color.White.copy(alpha = 0.15f)
        )
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun IOSAppIcon(app: AppInfo, onClick: () -> Unit, onLongClick: () -> Unit) {
    Column(
        Modifier
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(56.dp)
                .shadow(4.dp, SquircleShape)
                .clip(SquircleShape),
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = app.icon.asImageBitmap(),
                contentDescription = app.name,
                modifier = Modifier.fillMaxSize()
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = app.name,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun GlassDock(
    dockApps: List<SystemControllers.DockApp>,
    onAppClick: (String) -> Unit,
    onDrawerClick: () -> Unit,
    onControlClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.88f))
            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(26.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        dockApps.take(3).forEach { dock ->
            Box(
                Modifier
                    .size(46.dp)
                    .clip(SquircleShape)
                    .clickable { onAppClick(dock.packageName) },
                contentAlignment = Alignment.Center
            ) {
                if (dock.icon != null) {
                    Image(
                        bitmap = dock.icon.asImageBitmap(),
                        contentDescription = dock.label,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(Icons.Default.Apps, contentDescription = dock.label, tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
        DockIcon(Icons.Default.Apps, "All Apps") { onDrawerClick() }
        DockIcon(Icons.Default.Tune, "Control Center") { onControlClick() }
    }
}

@Composable
fun DockIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(46.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
    }
}

@Composable
fun NotificationCenterPanel(
    notifications: List<android.service.notification.StatusBarNotification>,
    onDismiss: () -> Unit,
    onOpen: (android.service.notification.StatusBarNotification) -> Unit,
    onRemove: (String) -> Unit,
    onClearAll: () -> Unit
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable { onDismiss() }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.97f))
                .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(28.dp))
                .padding(16.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Notification Center", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurface)
                if (notifications.isNotEmpty()) {
                    TextButton(onClick = onClearAll) { Text("Clear All") }
                }
            }
            Spacer(Modifier.height(8.dp))
            if (notifications.isEmpty()) {
                Text("কোনো নোটিফিকেশন নেই। Settings → Notification Access চালু করুন।", fontSize = 13.sp, color = Color.Gray)
            } else {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    notifications.forEach { sbn ->
                        val title = sbn.notification.extras.getString("android.title") ?: "Notification"
                        val text = sbn.notification.extras.getString("android.text") ?: ""
                        Card(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable { onOpen(sbn) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background)
                        ) {
                            Row(
                                Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    if (text.isNotEmpty()) Text(text, fontSize = 12.sp, color = Color.Gray)
                                }
                                IconButton(onClick = { onRemove(sbn.key) }) {
                                    Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = Color.Gray)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ControlCenterPanel(
    darkTheme: Boolean,
    torchOn: Boolean,
    onToggleTorch: () -> Unit,
    volume: Int,
    maxVolume: Int,
    onVolumeChange: (Int) -> Unit,
    brightness: Int,
    onBrightnessChange: (Int) -> Unit,
    silent: Boolean,
    onToggleSilent: () -> Unit,
    onWifiPanel: () -> Unit,
    onBluetooth: () -> Unit,
    onLock: () -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable { onDismiss() }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.97f))
                .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(28.dp))
                .padding(16.dp)
        ) {
            Text("Control Center", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(12.dp))

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                ControlToggle(Icons.Default.FlashlightOn, "Torch", torchOn, onToggleTorch)
                ControlToggle(Icons.Default.NotificationsOff, "Silent", silent, onToggleSilent)
                ControlToggle(Icons.Default.Wifi, "Wi-Fi", false, onWifiPanel)
                ControlToggle(Icons.Default.Bluetooth, "Bluetooth", false, onBluetooth)
            }

            Spacer(Modifier.height(16.dp))
            Text("Volume ($volume/$maxVolume)", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
            Slider(
                value = volume.toFloat(),
                onValueChange = { onVolumeChange(it.toInt()) },
                valueRange = 0f..maxVolume.toFloat()
            )

            Spacer(Modifier.height(8.dp))
            Text("Brightness", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
            Slider(
                value = brightness.toFloat(),
                onValueChange = { onBrightnessChange(it.toInt()) },
                valueRange = 1f..255f
            )

            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onLock,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Lock Screen")
            }
        }
    }
}

@Composable
fun ControlToggle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.background)
                .clickable { onClick() },
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, label, tint = if (active) Color.White else MaterialTheme.colorScheme.onSurface)
        }
        Spacer(Modifier.height(4.dp))
        Text(label, fontSize = 11.sp)
    }
}

@Composable
fun SettingsPanel(
    darkTheme: Boolean,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    notifGranted: Boolean,
    writeSettingsGranted: Boolean,
    hiddenApps: Set<String>,
    allApps: List<AppInfo>,
    onOpenNotificationAccess: () -> Unit,
    onOpenWriteSettings: () -> Unit,
    onPickWallpaper: () -> Unit,
    onResetWallpaper: () -> Unit,
    onUnhide: (String) -> Unit,
    checkingUpdate: Boolean,
    updateInfo: SystemControllers.UpdateInfo?,
    onCheckUpdate: () -> Unit,
    onOpenUpdatePage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable { onDismiss() }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.97f))
                .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(28.dp))
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text("Settings", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(8.dp))

            Text("Theme Mode", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeChip("System", themeMode == ThemeMode.SYSTEM) { onThemeModeChange(ThemeMode.SYSTEM) }
                ThemeChip("Light", themeMode == ThemeMode.LIGHT) { onThemeModeChange(ThemeMode.LIGHT) }
                ThemeChip("Dark", themeMode == ThemeMode.DARK) { onThemeModeChange(ThemeMode.DARK) }
            }
            Spacer(Modifier.height(10.dp))

            SettingsRow(
                "Notification Access",
                if (notifGranted) "Granted ✓" else "Not granted — tap to open",
                onOpenNotificationAccess
            )
            SettingsRow(
                "System Brightness Permission",
                if (writeSettingsGranted) "Granted ✓" else "Not granted — tap to open",
                onOpenWriteSettings
            )
            SettingsRow("Set Launcher Wallpaper", "Pick from gallery", onPickWallpaper)
            SettingsRow("Reset Launcher Wallpaper", "Back to glass gradient", onResetWallpaper)

            Spacer(Modifier.height(10.dp))
            Text("Hidden Apps (${hiddenApps.size})", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            if (hiddenApps.isEmpty()) {
                Text("কোনো হাইড করা অ্যাপ নেই", fontSize = 12.sp, color = Color.Gray)
            } else {
                hiddenApps.forEach { pkg ->
                    val name = allApps.firstOrNull { it.packageName == pkg }?.name ?: pkg
                    SettingsRow(name, "Tap to restore", { onUnhide(pkg) })
                }
            }

            Spacer(Modifier.height(10.dp))
            Text("Updates", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            SettingsRow(
                if (checkingUpdate) "Checking..." else "Check for Updates",
                "GitHub Releases API",
                { if (!checkingUpdate) onCheckUpdate() }
            )
            updateInfo?.let { info ->
                if (info.error != null) {
                    Text("Error: ${info.error}", fontSize = 12.sp, color = Color.Red)
                } else {
                    Text("Latest: ${info.latestVersion} (${info.releaseTitle})", fontSize = 12.sp)
                    if (info.apkUrl != null) {
                        SettingsRow("Download APK", info.apkUrl, { onOpenUpdatePage(info.apkUrl) })
                    }
                }
                SettingsRow("Open Releases Page", "Browser", { onOpenUpdatePage(info.pageUrl) })
            }

            Spacer(Modifier.height(10.dp))
            SettingsRow("About", "iPhone 27 Concept • Vivo Launcher v3.0", {})
        }
    }
}

@Composable
fun ThemeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.background)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(label, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface, fontSize = 12.sp)
    }
}

@Composable
fun SettingsRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium, fontSize = 15.sp)
            Text(subtitle, fontSize = 12.sp, color = Color.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Default.ChevronRight, null, tint = Color.Gray)
    }
}

@Composable
fun AppActionDialog(
    app: AppInfo,
    isHidden: Boolean,
    onOpen: () -> Unit,
    onInfo: () -> Unit,
    onUninstall: () -> Unit,
    onToggleHide: () -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier
                .fillMaxWidth(0.85f)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    bitmap = app.icon.asImageBitmap(),
                    contentDescription = app.name,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(SquircleShape)
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(app.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(app.packageName, fontSize = 11.sp, color = Color.Gray)
                }
            }
            Spacer(Modifier.height(12.dp))
            SettingsRow("Open", "Launch app", onOpen)
            SettingsRow("App Info", "System app details", onInfo)
            SettingsRow("Uninstall", "Remove app", onUninstall)
            SettingsRow(if (isHidden) "Restore App" else "Hide App", "From launcher only", onToggleHide)
        }
    }
}