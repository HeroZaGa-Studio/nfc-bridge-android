package com.nfcbridge.toolsapp

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.hardware.usb.UsbManager
import android.nfc.NfcAdapter
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SyncDisabled
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nfcbridge.bridge.BridgeActivitySupport
import com.nfcbridge.bridge.BridgeEngine
import com.nfcbridge.bridge.BridgeSessionHolder
import com.nfcbridge.bridge.BridgeShortcutManager
import com.nfcbridge.bridge.LedStatus
import com.nfcbridge.bridge.nfc.NfcReaderManager
import com.nfcbridge.bridge.settings.SettingsRepository
import com.nfcbridge.bridge.transport.ConnectionState
import com.nfcbridge.bridge.transport.TransportType
import com.nfcbridge.bridge.ui.BridgeScreenContent
import com.nfcbridge.bridge.ui.BridgeTopHeader
import com.nfcbridge.tools.R as ToolsR
import com.nfcbridge.tools.ToolsController
import com.nfcbridge.tools.ui.ToolsOtherScreen
import com.nfcbridge.tools.ui.ToolsNfcTapDialog
import com.nfcbridge.tools.ui.ToolsProSettingsView
import com.nfcbridge.tools.ui.ToolsReadScreen
import com.nfcbridge.tools.ui.ToolsTasksScreen
import com.nfcbridge.tools.ui.ToolsWriteScreen
import com.nfcbridge.ui.R
import com.nfcbridge.ui.settings.AppThemeMode
import com.nfcbridge.ui.settings.NfcBridgeLog
import com.nfcbridge.ui.settings.ParallaxSettingsHost
import com.nfcbridge.ui.settings.SettingsScreen
import com.nfcbridge.ui.settings.SmoothCollapseSlot
import com.nfcbridge.ui.theme.AmberPause
import com.nfcbridge.ui.theme.LedGreen
import com.nfcbridge.ui.theme.NfcBridgeTheme
import com.nfcbridge.ui.theme.NfcTheme
import com.nfcbridge.ui.theme.RedDisconnect
import com.nfcbridge.ui.update.AppUpdateManager
import java.util.Locale

enum class ToolsTab(val titleRes: Int, val icon: ImageVector) {
    READ(R.string.nav_tab_read, Icons.Default.Nfc),
    WRITE(R.string.nav_tab_write, Icons.Default.Edit),
    OTHER(R.string.nav_tab_other, Icons.Default.Build),
    TASKS(R.string.nav_tab_tasks, Icons.Default.TaskAlt),
    SYNC(R.string.nav_tab_sync, Icons.Default.Sync)
}

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(BridgeActivitySupport.wrapBaseContext(newBase))
    }

    private var nfcAdapter: NfcAdapter? = null
    private lateinit var nfcManager: NfcReaderManager
    private lateinit var bridgeEngine: BridgeEngine
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var toolsController: ToolsController
    private var isForeground by mutableStateOf(false)
    private var isActivityResumed by mutableStateOf(false)
    private var pendingOpenSleepMode by mutableStateOf(false)
    private var pendingOpenPairing by mutableStateOf(false)
    private var pendingReconnectProfileId by mutableStateOf<String?>(null)
    private var pendingTargetTab by mutableStateOf<ToolsTab?>(null)

    private fun handleShortcutIntent(intent: Intent?) {
        when (val action = BridgeShortcutManager.consumeShortcutAction(intent)) {
            BridgeShortcutManager.ShortcutLaunchAction.Pair -> pendingOpenPairing = true
            is BridgeShortcutManager.ShortcutLaunchAction.Reconnect -> pendingReconnectProfileId = action.profileId
            is BridgeShortcutManager.ShortcutLaunchAction.OpenTab -> {
                pendingTargetTab = when (action.tabKey) {
                    BridgeShortcutManager.TAB_READ -> ToolsTab.READ
                    BridgeShortcutManager.TAB_WRITE -> ToolsTab.WRITE
                    BridgeShortcutManager.TAB_OTHER -> ToolsTab.OTHER
                    BridgeShortcutManager.TAB_TASKS -> ToolsTab.TASKS
                    BridgeShortcutManager.TAB_SYNC -> ToolsTab.SYNC
                    else -> null
                }
            }
            null -> Unit
        }
    }

    private fun syncNfcReaderMode() {
        val hasNfc = settingsRepository.settingsState.value.isNfcHardwareAvailable
        val syncEnabled = hasNfc && if (::toolsController.isInitialized) {
            toolsController.isSyncModeEnabled.value
        } else {
            false
        }
        BridgeSessionHolder.syncNfcSession(
            activity = this,
            nfcAdapter = nfcAdapter,
            isForeground = isForeground,
            isActivityResumed = isActivityResumed,
            syncModeEnabled = syncEnabled,
            allowLocalWhenPaused = true
        )
    }

    private val nfcStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == NfcAdapter.ACTION_ADAPTER_STATE_CHANGED) {
                val state = intent.getIntExtra(NfcAdapter.EXTRA_ADAPTER_STATE, NfcAdapter.STATE_OFF)
                val isEnabled = (state == NfcAdapter.STATE_ON)
                settingsRepository.updateNfcHardwareState(
                    isAvailable = (nfcAdapter != null),
                    isEnabled = isEnabled
                )
                BridgeSessionHolder.refreshEnvironmentState(context ?: this@MainActivity, nfcAdapter = nfcAdapter)
                syncNfcReaderMode()
            }
        }
    }

    private val screenStateReceiver = BridgeActivitySupport.createScreenStateReceiver {
        syncNfcReaderMode()
    }

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val ctx = context ?: return
            BridgeActivitySupport.handleUsbBroadcast(
                context = ctx,
                intent = intent,
                engine = bridgeEngine,
                autoUsbPriority = settingsRepository.settingsState.value.autoUsbPriority
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val startupAppearance = BridgeActivitySupport.prepareStartupTheme(this)
        super.onCreate(savedInstanceState)
        BridgeActivitySupport.applyWindowSystemBars(
            window = window,
            pureBlackBackground = startupAppearance.pureBlackBackground,
            isDarkTheme = startupAppearance.isDarkTheme
        )
        nfcAdapter = NfcAdapter.getDefaultAdapter(this)
        settingsRepository = SettingsRepository(this)
        settingsRepository.updateAppBuildInfo(
            versionName = BuildConfig.BASE_VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            buildId = BuildConfig.BUILD_ID
        )
        NfcBridgeLog.init(applicationContext)
        bridgeEngine = BridgeSessionHolder.getOrCreateEngine(this)
        nfcManager = bridgeEngine.nfcManager
        toolsController = ToolsController(applicationContext, bridgeEngine, settingsRepository)

        val isAvailable = (nfcAdapter != null)
        val isEnabled = (nfcAdapter?.isEnabled == true)
        settingsRepository.updateNfcHardwareState(isAvailable, isEnabled)

        registerReceiver(nfcStateReceiver, IntentFilter(NfcAdapter.ACTION_ADAPTER_STATE_CHANGED))
        registerReceiver(
            screenStateReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_USER_PRESENT)
            }
        )

        if (BridgeActivitySupport.consumeOpenSleepModeExtra(intent)) {
            pendingOpenSleepMode = true
        }
        handleShortcutIntent(intent)
        BridgeActivitySupport.handleUsbAccessoryIntent(
            this,
            intent,
            bridgeEngine,
            settingsRepository.settingsState.value.autoUsbPriority
        )
        BridgeActivitySupport.handleDeepLinkIntent(intent, bridgeEngine)

        setContent {
            var selectedTabIndex by rememberSaveable { mutableIntStateOf(ToolsTab.READ.ordinal) }
            var showSettings by rememberSaveable { mutableStateOf(false) }
            var writeSubHeader by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
            var tasksSubHeader by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
            var otherSubHeader by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

            val settingsState by settingsRepository.settingsState.collectAsState()
            val updateUiState by AppUpdateManager.state.collectAsState()
            val savedProfiles by bridgeEngine.profileRepository.savedProfiles.collectAsState()
            val activeProfile by bridgeEngine.profileRepository.activeProfile.collectAsState()
            val ledStatus by bridgeEngine.ledStatus.collectAsState()
            val isPaused by bridgeEngine.isPaused.collectAsState()
            val isSyncEnabled by toolsController.isSyncModeEnabled.collectAsState()

            LaunchedEffect(pendingOpenSleepMode) {
                if (pendingOpenSleepMode) {
                    showSettings = false
                    if (settingsState.isNfcHardwareAvailable) {
                        toolsController.setSyncModeEnabled(true)
                    }
                    selectedTabIndex = ToolsTab.SYNC.ordinal
                }
            }

            LaunchedEffect(pendingTargetTab) {
                val tab = pendingTargetTab ?: return@LaunchedEffect
                pendingTargetTab = null
                showSettings = false
                selectedTabIndex = tab.ordinal
            }

            LaunchedEffect(pendingOpenPairing) {
                if (pendingOpenPairing) {
                    showSettings = false
                    if (settingsState.isNfcHardwareAvailable) {
                        toolsController.setSyncModeEnabled(true)
                    }
                    selectedTabIndex = ToolsTab.SYNC.ordinal
                }
            }

            LaunchedEffect(pendingReconnectProfileId) {
                val targetId = pendingReconnectProfileId ?: return@LaunchedEffect
                pendingReconnectProfileId = null
                showSettings = false
                bridgeEngine.profileRepository.selectProfile(targetId)
                if (settingsState.isNfcHardwareAvailable) {
                    toolsController.setSyncModeEnabled(true)
                }
                selectedTabIndex = ToolsTab.SYNC.ordinal
                val target = bridgeEngine.profileRepository.savedProfiles.value.firstOrNull { it.id == targetId }
                if (target != null && target.transportType != TransportType.USB) {
                    bridgeEngine.connectToProfile(target)
                }
            }

            LaunchedEffect(
                activeProfile,
                ledStatus,
                isPaused,
                settingsState.isNfcEnabled,
                isForeground,
                isActivityResumed,
                isSyncEnabled
            ) {
                syncNfcReaderMode()
            }

            LaunchedEffect(selectedTabIndex) {
                NfcBridgeLog.log("Nav", "Tools tab -> ${ToolsTab.entries.getOrNull(selectedTabIndex)?.name ?: selectedTabIndex}")
            }

            LaunchedEffect(settingsState.autoReconnect, isSyncEnabled) {
                if (isSyncEnabled && settingsState.autoReconnect) {
                    val conn = bridgeEngine.connectionState.value
                    if (conn !is ConnectionState.Connected && conn !is ConnectionState.Connecting) {
                        val active = bridgeEngine.profileRepository.activeProfile.value
                        if (active != null && active.transportType != TransportType.USB) {
                            NfcBridgeLog.log("ToolsSync", "Startup/Effect reconnect -> ${active.name} (${active.transportType.name})")
                            bridgeEngine.connectToProfile(active)
                        }
                    }
                }
            }

            LaunchedEffect(settingsState.vibrateOnTag, settingsState.soundConfirmation, settingsState.readOnlyMode) {
                bridgeEngine.vibrateOnTag = settingsState.vibrateOnTag
                bridgeEngine.soundConfirmation = settingsState.soundConfirmation
                bridgeEngine.isReadOnlyMode = settingsState.readOnlyMode
            }

            LaunchedEffect(bridgeEngine) {
                bridgeEngine.usbAutoPriorityHint.collect { enabled ->
                    val current = settingsRepository.settingsState.value
                    if (current.autoUsbPriority != enabled) {
                        settingsRepository.updateSettings(current.copy(autoUsbPriority = enabled))
                    }
                }
            }

            val currentConfiguration = LocalConfiguration.current
            val systemAppContext = applicationContext ?: this@MainActivity
            val systemLocaleTag = systemAppContext.resources.configuration.let { cfg ->
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                    cfg.locales.toLanguageTags()
                } else {
                    @Suppress("DEPRECATION")
                    cfg.locale?.toLanguageTag().orEmpty()
                }
            }
            val currentLocale = remember(settingsState.language, systemLocaleTag, currentConfiguration.locales) {
                BridgeActivitySupport.resolveLocale(settingsState.language, systemAppContext).also {
                    Locale.setDefault(it)
                }
            }

            LaunchedEffect(settingsState.language, currentLocale) {
                BridgeActivitySupport.updateLocaleConfiguration(this@MainActivity, settingsState.language)
            }

            val localizedConfiguration = remember(currentLocale, settingsState.language, currentConfiguration.uiMode) {
                Configuration(currentConfiguration).apply {
                    setLocale(currentLocale)
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                        setLocales(android.os.LocaleList(currentLocale))
                    }
                }
            }

            val localizedContext = remember(localizedConfiguration, currentLocale, settingsState.language) {
                createConfigurationContext(localizedConfiguration)
            }

            LaunchedEffect(savedProfiles, settingsState.language) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    BridgeShortcutManager.updateToolsShortcuts(
                        activity = this@MainActivity,
                        localizedContext = localizedContext,
                        profiles = savedProfiles
                    )
                }
            }

            val composeSystemIsDark = isSystemInDarkTheme()
            val isDarkTheme = BridgeActivitySupport.resolveIsDarkTheme(
                context = this@MainActivity,
                themeMode = settingsState.themeMode,
                composeSystemIsDark = composeSystemIsDark
            )

            LaunchedEffect(
                settingsState.themeMode,
                settingsState.dynamicColors,
                settingsState.pureBlackBackground,
                isDarkTheme
            ) {
                BridgeActivitySupport.applyWindowSystemBars(
                    window = this@MainActivity.window,
                    pureBlackBackground = settingsState.pureBlackBackground,
                    isDarkTheme = isDarkTheme
                )
                BridgeActivitySupport.applyWindowBackground(
                    window = this@MainActivity.window,
                    context = this@MainActivity,
                    isDarkTheme = isDarkTheme,
                    dynamicColors = settingsState.dynamicColors,
                    pureBlackBackground = settingsState.pureBlackBackground
                )
                BridgeActivitySupport.syncSplashScreenTheme(
                    activity = this@MainActivity,
                    isDarkTheme = isDarkTheme,
                    dynamicColors = settingsState.dynamicColors,
                    pureBlackBackground = settingsState.pureBlackBackground
                )
            }

            CompositionLocalProvider(
                LocalConfiguration provides localizedConfiguration,
                LocalContext provides localizedContext,
                LocalActivityResultRegistryOwner provides this@MainActivity
            ) {
                NfcBridgeTheme(
                    darkTheme = isDarkTheme,
                    dynamicColor = settingsState.dynamicColors,
                    customAccent = if (settingsState.dynamicColors) null else settingsState.accentColor,
                    pureBlackBackground = settingsState.pureBlackBackground,
                    adaptiveContrast = settingsState.adaptiveAccentContrast
                ) {
                    ParallaxSettingsHost(
                        showSettings = showSettings,
                        mainContent = {
                            val currentTab = ToolsTab.entries[selectedTabIndex]
                            val activeTasksHeader = when (currentTab) {
                                ToolsTab.WRITE -> writeSubHeader
                                ToolsTab.TASKS -> tasksSubHeader
                                ToolsTab.OTHER -> otherSubHeader
                                else -> null
                            }
                            val pagerState = rememberPagerState(
                                initialPage = selectedTabIndex,
                                pageCount = { ToolsTab.entries.size }
                            )
                            var pendingTargetPage by remember { mutableStateOf<Int?>(null) }
                            var directJump by remember { mutableStateOf<DirectTabJump?>(null) }
                            val directJumpProgress = remember { Animatable(0f) }

                            LaunchedEffect(pagerState) {
                                androidx.compose.runtime.snapshotFlow {
                                    pagerState.settledPage to pagerState.isScrollInProgress
                                }
                                    .distinctUntilChanged()
                                    .collect { (settled, scrolling) ->
                                        if (!scrolling && pendingTargetPage == null && directJump == null && selectedTabIndex != settled) {
                                            selectedTabIndex = settled
                                        }
                                    }
                            }
                            LaunchedEffect(selectedTabIndex) {
                                val targetPage = selectedTabIndex
                                val startPage = pagerState.currentPage
                                if (startPage != targetPage || pagerState.currentPageOffsetFraction != 0f) {
                                    pendingTargetPage = targetPage
                                    try {
                                        if (kotlin.math.abs(targetPage - startPage) >= 2 && directJump == null) {
                                            directJump = DirectTabJump(fromPage = startPage, toPage = targetPage)
                                            directJumpProgress.snapTo(0f)
                                            pagerState.scrollToPage(targetPage)
                                            directJumpProgress.animateTo(
                                                targetValue = 1f,
                                                animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
                                            )
                                        } else {
                                            directJump = null
                                            pagerState.animateScrollToPage(
                                                page = targetPage,
                                                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
                                            )
                                        }
                                    } finally {
                                        if (pendingTargetPage == targetPage) {
                                            pendingTargetPage = null
                                            directJump = null
                                        }
                                    }
                                }
                            }
                            val navAnimatedOffset = directJump?.let { jump ->
                                jump.fromPage + (jump.toPage - jump.fromPage) * directJumpProgress.value
                            } ?: (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                                .coerceIn(0f, (ToolsTab.entries.size - 1).toFloat())

                            Scaffold(
                                modifier = Modifier.fillMaxSize(),
                                containerColor = NfcTheme.colors.canvasDark,
                                bottomBar = {
                                    ToolsSlidingNavigationBar(
                                        tabs = ToolsTab.entries,
                                        animatedPageOffset = navAnimatedOffset,
                                        onTabSelected = { selectedTabIndex = it }
                                    )
                                }
                            ) { innerPadding ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(innerPadding)
                                        .padding(top = 16.dp)
                                ) {

                                    // Doble gesto Atrás para salir en todas las pestañas de Tools (paridad con Sync / Lite)
                                    var lastBackPressTime by remember { mutableLongStateOf(0L) }
                                    BackHandler(
                                        enabled = currentTab != ToolsTab.SYNC &&
                                            !showSettings &&
                                            activeTasksHeader == null
                                    ) {
                                        val now = System.currentTimeMillis()
                                        if (now - lastBackPressTime < 2000L) {
                                            this@MainActivity.finish()
                                        } else {
                                            lastBackPressTime = now
                                            Toast.makeText(
                                                localizedContext,
                                                localizedContext.getString(R.string.bridge_press_back_again_to_exit),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }

                                    AnimatedContent(
                                        targetState = activeTasksHeader,
                                        modifier = Modifier.padding(horizontal = 20.dp),
                                        transitionSpec = {
                                            if (targetState != null) {
                                                (fadeIn(tween(220)) + slideInHorizontally(tween(240)) { it / 6 }) togetherWith
                                                    (fadeOut(tween(180)) + slideOutHorizontally(tween(200)) { -it / 6 })
                                            } else {
                                                (fadeIn(tween(220)) + slideInHorizontally(tween(240)) { -it / 6 }) togetherWith
                                                    (fadeOut(tween(180)) + slideOutHorizontally(tween(200)) { it / 6 })
                                            }
                                        },
                                        label = "ToolsTopHeaderTransition"
                                    ) { subHeader ->
                                        if (subHeader != null) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(48.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                IconButton(onClick = subHeader.second, modifier = Modifier.size(40.dp)) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                        contentDescription = stringResource(R.string.action_back),
                                                        tint = NfcTheme.colors.textPrimary
                                                    )
                                                }
                                                Text(
                                                    text = subHeader.first,
                                                    style = MaterialTheme.typography.titleLarge,
                                                    fontSize = 22.sp,
                                                    color = NfcTheme.colors.textPrimary,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        } else {
                                            BridgeTopHeader(
                                                title = stringResource(R.string.app_name_tools),
                                                hasUpdateAvailable = updateUiState.hasUpdateAvailable,
                                                onSettingsClick = { showSettings = true },
                                                extraActions = {
                                                    ToolsSyncHeaderIcon(
                                                        isSyncEnabled = isSyncEnabled,
                                                        hasActiveSession = activeProfile != null && (ledStatus == LedStatus.GREEN || ledStatus == LedStatus.AMBER),
                                                        ledStatus = ledStatus,
                                                        isNfcHardwareAvailable = settingsState.isNfcHardwareAvailable,
                                                        onClick = { toolsController.toggleSyncMode() }
                                                    )
                                                }
                                            )
                                        }
                                    }

                                    val tabStateHolder = rememberSaveableStateHolder()
                                    val isReadEmpty = if (currentTab == ToolsTab.READ || pagerState.settledPage == ToolsTab.READ.ordinal) {
                                        val lastScan by toolsController.lastScan.collectAsState()
                                        val scanHistory by toolsController.historyRepository.history.collectAsState()
                                        lastScan == null && scanHistory.isEmpty()
                                    } else {
                                        false
                                    }

                                    Spacer(modifier = Modifier.height(16.dp))

                                    val density = LocalDensity.current
                                    var measuredBannerSlotHeightPx by remember { mutableIntStateOf(0) }
                                    val bannerTargetDp = if (isSyncEnabled) {
                                        if (measuredBannerSlotHeightPx > 0) {
                                            with(density) { measuredBannerSlotHeightPx.toDp() }
                                        } else {
                                            62.dp
                                        }
                                    } else {
                                        0.dp
                                    }
                                    val bannerTopReserve by animateDpAsState(
                                        targetValue = bannerTargetDp,
                                        animationSpec = tween(durationMillis = 200),
                                        label = "ToolsSyncBannerReserve"
                                    )
                                    var pagerContainerWidthPx by remember { mutableIntStateOf(0) }
                                    val syncOrdinal = ToolsTab.SYNC.ordinal
                                    val syncBannerSlideFraction = directJump?.let { jump ->
                                        when {
                                            jump.fromPage != syncOrdinal && jump.toPage == syncOrdinal -> directJumpProgress.value
                                            jump.fromPage == syncOrdinal && jump.toPage != syncOrdinal -> 1f - directJumpProgress.value
                                            else -> 0f
                                        }
                                    } ?: (navAnimatedOffset - (syncOrdinal - 1).toFloat()).coerceIn(0f, 1f)

                                    @Composable
                                    fun RenderToolsTabPage(activeTab: ToolsTab) {
                                        tabStateHolder.SaveableStateProvider(activeTab.name) {
                                            val nonSyncModifier = Modifier
                                                .fillMaxSize()
                                                .padding(top = bannerTopReserve, start = 20.dp, end = 20.dp)
                                            when (activeTab) {
                                                ToolsTab.READ -> Box(modifier = nonSyncModifier) {
                                                    if (isReadEmpty) {
                                                        com.nfcbridge.tools.ui.ToolsReadEmptyCard(
                                                            isNfcEnabled = settingsState.isNfcEnabled,
                                                            modifier = Modifier
                                                                .align(Alignment.Center)
                                                                .fillMaxWidth()
                                                                .padding(bottom = 16.dp),
                                                            isNfcHardwareAvailable = settingsState.isNfcHardwareAvailable
                                                        )
                                                    }
                                                    ToolsReadScreen(
                                                        controller = toolsController,
                                                        onEditRecordsInWriteTab = { specs ->
                                                            toolsController.updateWriteRecords(specs)
                                                            selectedTabIndex = ToolsTab.WRITE.ordinal
                                                        },
                                                        isNfcEnabled = settingsState.isNfcEnabled,
                                                        showEmptyCardInline = false,
                                                        isNfcHardwareAvailable = settingsState.isNfcHardwareAvailable
                                                    )
                                                }
                                                ToolsTab.WRITE -> Box(modifier = nonSyncModifier) {
                                                    ToolsWriteScreen(
                                                        controller = toolsController,
                                                        onSubViewHeaderChange = { title, onBack ->
                                                            writeSubHeader = if (title != null && onBack != null) title to onBack else null
                                                        }
                                                    )
                                                }
                                                ToolsTab.OTHER -> Box(modifier = nonSyncModifier) {
                                                    ToolsOtherScreen(
                                                        controller = toolsController,
                                                        onSubViewHeaderChange = { title, onBack ->
                                                            otherSubHeader = if (title != null && onBack != null) title to onBack else null
                                                        }
                                                    )
                                                }
                                                ToolsTab.TASKS -> Box(modifier = nonSyncModifier) {
                                                    ToolsTasksScreen(
                                                        controller = toolsController,
                                                        onSubViewHeaderChange = { title, onBack ->
                                                            tasksSubHeader = if (title != null && onBack != null) title to onBack else null
                                                        }
                                                    )
                                                }
                                                ToolsTab.SYNC -> Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .padding(horizontal = 20.dp)
                                                        .padding(bottom = 16.dp)
                                                ) {
                                                    AnimatedContent(
                                                        targetState = isSyncEnabled,
                                                        transitionSpec = {
                                                            if (!targetState) {
                                                                EnterTransition.None togetherWith ExitTransition.None
                                                            } else {
                                                                fadeIn(tween(200)) togetherWith fadeOut(tween(120))
                                                            }
                                                        },
                                                        label = "ToolsSyncEnabledState"
                                                    ) { syncEnabled ->
                                                        if (syncEnabled) {
                                                            BridgeScreenContent(
                                                                engine = bridgeEngine,
                                                                settingsState = settingsState,
                                                                onSettingsChanged = { updated ->
                                                                    settingsRepository.updateSettings(updated)
                                                                },
                                                                showHeader = false,
                                                                useOuterScaffold = false,
                                                                externalShowSettings = showSettings,
                                                                onExternalShowSettingsChange = { showSettings = it },
                                                                externalOpenSleepMode = pendingOpenSleepMode,
                                                                onExternalOpenSleepModeConsumed = { pendingOpenSleepMode = false },
                                                                externalOpenPairing = pendingOpenPairing,
                                                                onExternalOpenPairingConsumed = { pendingOpenPairing = false },
                                                                syncOffBanner = null
                                                            )
                                                        } else {
                                                            ToolsSyncDisabledScreen(
                                                                isNfcHardwareAvailable = settingsState.isNfcHardwareAvailable,
                                                                onEnableClick = { toolsController.setSyncModeEnabled(true) },
                                                                modifier = Modifier.fillMaxSize()
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                            .clipToBounds()
                                            .onSizeChanged { pagerContainerWidthPx = it.width }
                                    ) {
                                        HorizontalPager(
                                            state = pagerState,
                                            userScrollEnabled = activeTasksHeader == null && !showSettings && directJump == null,
                                            beyondViewportPageCount = 1,
                                            flingBehavior = PagerDefaults.flingBehavior(
                                                state = pagerState,
                                                pagerSnapDistance = PagerSnapDistance.atMost(1),
                                                snapPositionalThreshold = 0.38f
                                            ),
                                            modifier = Modifier.fillMaxSize()
                                        ) { pageIndex ->
                                            val jump = directJump
                                            if (jump != null && (pageIndex == jump.fromPage || pageIndex == jump.toPage)) {
                                                Spacer(modifier = Modifier.fillMaxSize())
                                            } else {
                                                RenderToolsTabPage(ToolsTab.entries[pageIndex])
                                            }
                                        }

                                        val activeJump = directJump
                                        if (activeJump != null) {
                                            val dir = if (activeJump.toPage > activeJump.fromPage) 1f else -1f
                                            val progress = directJumpProgress.value
                                            val fromTab = ToolsTab.entries[activeJump.fromPage]
                                            val toTab = ToolsTab.entries[activeJump.toPage]

                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(NfcTheme.colors.canvasDark)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .graphicsLayer {
                                                            translationX = -dir * progress * size.width
                                                        }
                                                ) {
                                                    RenderToolsTabPage(fromTab)
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .graphicsLayer {
                                                            translationX = dir * (1f - progress) * size.width
                                                        }
                                                ) {
                                                    RenderToolsTabPage(toTab)
                                                }
                                            }
                                        }

                                        // Aviso de Sync fijo en Leer..Tareas y acoplado horizontalmente a Tareas <-> Sync
                                        androidx.compose.animation.AnimatedVisibility(
                                            visible = isSyncEnabled,
                                            enter = fadeIn(tween(180)) + expandVertically(tween(200)),
                                            exit = fadeOut(tween(150)) + shrinkVertically(tween(180)),
                                            modifier = Modifier
                                                .align(Alignment.TopCenter)
                                                .fillMaxWidth()
                                                .graphicsLayer {
                                                    translationX = -syncBannerSlideFraction * pagerContainerWidthPx.toFloat()
                                                    alpha = if (syncBannerSlideFraction >= 0.999f) 0f else 1f
                                                }
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 20.dp)
                                                    .onSizeChanged { measuredBannerSlotHeightPx = it.height }
                                            ) {
                                                ToolsSyncActiveBanner(
                                                    pcName = activeProfile?.name,
                                                    ledStatus = ledStatus,
                                                    isPaused = isPaused,
                                                    onSleepClick = {
                                                        pendingOpenSleepMode = true
                                                        selectedTabIndex = ToolsTab.SYNC.ordinal
                                                    },
                                                    onTogglePauseClick = {
                                                        bridgeEngine.setPaused(!isPaused)
                                                    },
                                                    onTurnOffClick = {
                                                        toolsController.setSyncModeEnabled(false)
                                                    }
                                                )
                                                Spacer(modifier = Modifier.height(12.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        },
                        settingsContent = {
                            SettingsScreen(
                                onDismissRequest = { showSettings = false },
                                settingsState = settingsState,
                                onSettingsChanged = { updated ->
                                    settingsRepository.updateSettings(updated)
                                },
                                antennaProbeEvents = bridgeEngine.nfcManager.antennaProbeHits,
                                onAntennaProbeActiveChange = { active ->
                                    bridgeEngine.nfcManager.isAntennaProbeActive = active
                                },
                                proMenuTitle = stringResource(ToolsR.string.tools_pro_settings_title),
                                proMenuSubtitle = stringResource(ToolsR.string.tools_pro_settings_subtitle),
                                proSettingsView = { onBack ->
                                    ToolsProSettingsView(
                                        controller = toolsController,
                                        onBackClick = onBack
                                    )
                                }
                            )
                        }
                    )
                    ToolsNfcTapDialog(
                        controller = toolsController,
                        isNfcEnabled = settingsState.isNfcEnabled,
                        isNfcHardwareAvailable = settingsState.isNfcHardwareAvailable
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (BridgeActivitySupport.consumeOpenSleepModeExtra(intent)) {
            pendingOpenSleepMode = true
        }
        handleShortcutIntent(intent)
        BridgeActivitySupport.handleUsbAccessoryIntent(
            this,
            intent,
            bridgeEngine,
            settingsRepository.settingsState.value.autoUsbPriority
        )
        BridgeActivitySupport.handleDeepLinkIntent(intent, bridgeEngine)
    }

    override fun onStart() {
        super.onStart()
        isForeground = true
        syncNfcReaderMode()
    }

    override fun onResume() {
        super.onResume()
        isForeground = true
        isActivityResumed = true
        settingsRepository.refreshDeviceName()
        val isEnabled = (nfcAdapter?.isEnabled == true)
        settingsRepository.updateNfcHardwareState(nfcAdapter != null, isEnabled)
        syncNfcReaderMode()
        val usbFilter = IntentFilter().apply {
            addAction(UsbManager.ACTION_USB_ACCESSORY_ATTACHED)
            addAction(UsbManager.ACTION_USB_ACCESSORY_DETACHED)
            addAction("android.hardware.usb.action.USB_STATE")
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        registerReceiver(usbReceiver, usbFilter)
    }

    override fun onPause() {
        super.onPause()
        isActivityResumed = false
        syncNfcReaderMode()
        try {
            unregisterReceiver(usbReceiver)
        } catch (_: Exception) {}
    }

    override fun onStop() {
        super.onStop()
        isForeground = false
        syncNfcReaderMode()
        BridgeActivitySupport.syncApplicationNightMode(this, settingsRepository.settingsState.value.themeMode)
    }

    override fun onDestroy() {
        super.onDestroy()
        isForeground = false
        isActivityResumed = false
        try {
            unregisterReceiver(nfcStateReceiver)
        } catch (_: Exception) {}
        try {
            unregisterReceiver(screenStateReceiver)
        } catch (_: Exception) {}
        if (!isChangingConfigurations) {
            nfcManager.disableReaderMode(this, nfcAdapter)
        }
        if (isFinishing) {
            bridgeEngine.stop()
        }
    }
}

@Composable
private fun ToolsSyncHeaderIcon(
    isSyncEnabled: Boolean,
    hasActiveSession: Boolean,
    ledStatus: LedStatus,
    isNfcHardwareAvailable: Boolean = true,
    onClick: () -> Unit
) {
    val tint = when {
        !isNfcHardwareAvailable -> NfcTheme.colors.textMuted.copy(alpha = 0.38f)
        !isSyncEnabled -> NfcTheme.colors.textMuted
        ledStatus == LedStatus.GREEN && hasActiveSession -> LedGreen
        ledStatus == LedStatus.AMBER && hasActiveSession -> AmberPause
        else -> NfcTheme.colors.accentContent
    }
    IconButton(
        onClick = onClick,
        enabled = isNfcHardwareAvailable
    ) {
        Icon(
            imageVector = if (isNfcHardwareAvailable && isSyncEnabled) Icons.Default.Sync else Icons.Default.SyncDisabled,
            contentDescription = stringResource(R.string.tools_sync_toggle_cd),
            tint = tint,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
private fun ToolsSyncActiveBanner(
    pcName: String?,
    ledStatus: LedStatus,
    isPaused: Boolean,
    onSleepClick: () -> Unit,
    onTogglePauseClick: () -> Unit,
    onTurnOffClick: () -> Unit
) {
    val isConnected = ledStatus == LedStatus.GREEN || ledStatus == LedStatus.AMBER
    val dotColor = when (ledStatus) {
        LedStatus.GREEN -> LedGreen
        LedStatus.AMBER -> AmberPause
        LedStatus.RED -> RedDisconnect
    }
    val label = when {
        isConnected && isPaused -> stringResource(R.string.tools_sync_banner_paused)
        isConnected && !pcName.isNullOrBlank() -> stringResource(R.string.tools_sync_banner_active, pcName)
        else -> stringResource(R.string.tools_sync_banner_standby)
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = NfcTheme.colors.surfaceCard,
        border = BorderStroke(
            width = 1.dp,
            color = if (isPaused && isConnected) AmberPause.copy(alpha = 0.5f) else NfcTheme.colors.accentOutline.copy(alpha = 0.55f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(dotColor, CircleShape)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = NfcTheme.colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (isConnected) {
                    IconButton(onClick = onSleepClick, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.Bedtime,
                            contentDescription = stringResource(R.string.tools_sync_banner_sleep),
                            tint = NfcTheme.colors.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onTogglePauseClick, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                            contentDescription = stringResource(
                                if (isPaused) R.string.action_resume else R.string.action_pause
                            ),
                            tint = if (isPaused) AmberPause else NfcTheme.colors.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onTurnOffClick)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PowerSettingsNew,
                        contentDescription = null,
                        tint = NfcTheme.colors.accentContent,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = stringResource(R.string.tools_sync_banner_off),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = NfcTheme.colors.accentContent
                    )
                }
            }
        }
    }
}

private data class DirectTabJump(
    val fromPage: Int,
    val toPage: Int
)

@Composable
private fun ToolsSlidingNavigationBar(
    tabs: List<ToolsTab>,
    animatedPageOffset: Float,
    onTabSelected: (Int) -> Unit
) {
    Surface(
        color = NfcTheme.colors.surfaceCard,
        contentColor = NfcTheme.colors.textPrimary,
        modifier = Modifier.fillMaxWidth()
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(80.dp)
                .padding(horizontal = 4.dp)
        ) {
            val tabCount = tabs.size.coerceAtLeast(1)
            val tabWidth = maxWidth / tabCount
            val clampedOffset = animatedPageOffset.coerceIn(0f, (tabCount - 1).toFloat())
            val pillWidth = 64.dp
            val pillHeight = 32.dp
            val pillOffsetX = (tabWidth * clampedOffset) + (tabWidth - pillWidth) / 2f

            // Sliding Material 3 pill synchronized with HorizontalPager scroll/snap progress.
            Box(
                modifier = Modifier
                    .padding(top = 12.dp)
                    .offset(x = pillOffsetX)
                    .size(width = pillWidth, height = pillHeight)
                    .clip(RoundedCornerShape(16.dp))
                    .background(NfcTheme.colors.accentSoft)
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.Top
            ) {
                tabs.forEachIndexed { index, tab ->
                    val selectionFraction = (1f - kotlin.math.abs(clampedOffset - index)).coerceIn(0f, 1f)
                    val tintColor = lerp(NfcTheme.colors.textMuted, NfcTheme.colors.accentContent, selectionFraction)
                    val interactionSource = remember { MutableInteractionSource() }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = { onTabSelected(index) }
                            )
                            .padding(top = 12.dp, bottom = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Top
                    ) {
                        Box(
                            modifier = Modifier.size(width = pillWidth, height = pillHeight),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = stringResource(tab.titleRes),
                                tint = tintColor
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(tab.titleRes),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selectionFraction > 0.5f) FontWeight.SemiBold else FontWeight.Medium,
                            color = tintColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolsSyncDisabledScreen(
    onEnableClick: () -> Unit,
    modifier: Modifier = Modifier,
    isNfcHardwareAvailable: Boolean = true
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(NfcTheme.colors.canvasDark),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = NfcTheme.colors.surfaceCard,
            border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(NfcTheme.colors.surfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.SyncDisabled,
                        contentDescription = null,
                        tint = NfcTheme.colors.textMuted,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.tools_sync_disabled_screen_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = NfcTheme.colors.textPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(
                            if (isNfcHardwareAvailable) {
                                R.string.tools_sync_disabled_screen_desc
                            } else {
                                R.string.tools_sync_disabled_screen_hw_missing
                            }
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = NfcTheme.colors.textMuted,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Button(
                    onClick = onEnableClick,
                    enabled = isNfcHardwareAvailable,
                    shape = RoundedCornerShape(14.dp),
                    border = if (isNfcHardwareAvailable) NfcTheme.filledButtonBorder() else null,
                    colors = NfcTheme.filledButtonColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Sync,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.tools_sync_off_banner_enable),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
