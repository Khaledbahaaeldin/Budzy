package com.benegedeniz.budsdynamiceq.ui.main

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.di.ServiceLocator
import com.benegedeniz.budsdynamiceq.ui.components.ExpressiveNavBar
import com.benegedeniz.budsdynamiceq.ui.buds.BudsScreen
import com.benegedeniz.budsdynamiceq.ui.buds.HomeRequest
import com.benegedeniz.budsdynamiceq.ui.connect.ConnectFirstDialog
import com.benegedeniz.budsdynamiceq.ui.connect.ExperimentalDialog
import com.benegedeniz.budsdynamiceq.ui.headshake.HeadShakeScreen
import com.benegedeniz.budsdynamiceq.ui.headshake.HeadShakeViewModel
import com.benegedeniz.budsdynamiceq.ui.rules.RulesScreen
import com.benegedeniz.budsdynamiceq.ui.rules.RulesViewModel
import com.benegedeniz.budsdynamiceq.ui.buds.BudsViewModel
import com.benegedeniz.budsdynamiceq.ui.kit.NoticeHost
import com.benegedeniz.budsdynamiceq.ui.search.SearchOverlay
import com.benegedeniz.budsdynamiceq.ui.search.SearchPlaces
import com.benegedeniz.budsdynamiceq.ui.search.searchItems
import com.benegedeniz.budsdynamiceq.ui.settings.SettingsPage
import com.benegedeniz.budsdynamiceq.ui.settings.SettingsScreen
import com.benegedeniz.budsdynamiceq.ui.settings.SettingsSheet
import com.benegedeniz.budsdynamiceq.ui.sound.BalanceScreen
import com.benegedeniz.budsdynamiceq.ui.sound.EqualizerScreen
import com.benegedeniz.budsdynamiceq.ui.sound.HearIdScreen
import com.benegedeniz.budsdynamiceq.ui.sound.HearTestScreen
import com.benegedeniz.budsdynamiceq.ui.sound.FindScreen
import com.benegedeniz.budsdynamiceq.ui.sound.FitTestScreen
import com.benegedeniz.budsdynamiceq.ui.sound.HearingTestScreen
import com.benegedeniz.budsdynamiceq.ui.wearstate.WearStateScreen
import com.benegedeniz.budsdynamiceq.ui.wearstate.WearStateViewModel
import kotlinx.coroutines.launch

// Sub-screen enum for flag-based navigation (no NavHost lifecycle transitions)
private enum class SubScreen { NONE, FIT_TEST, WEAR_STATE, SOUND_BALANCE_OPTIONS, SOUND_BALANCE_TEST, SETTINGS, FIND_MY_BUDS, EQUALIZER, HEAR_ID, HEAR_TEST }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MainScreen(startByConnecting: Boolean = false, showUpdate: Boolean = false, onUpdateShown: () -> Unit = {}) {
    val headShakeViewModel: HeadShakeViewModel = viewModel()
    val wearStateViewModel: WearStateViewModel = viewModel()
    val rulesViewModel: RulesViewModel = viewModel()
    val budsViewModel: BudsViewModel = viewModel()

    val uiState by rulesViewModel.uiState.collectAsState()
    val effectiveModel = uiState.effectiveModel

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { if (effectiveModel.supportsHeadGestures) 3 else 2 })
    val coroutineScope = rememberCoroutineScope()
    val selectedTab = pagerState.targetPage

    var showGesturesDisabledDialog by remember { mutableStateOf(false) }
    // Why a page needs earbuds, while the dialog that says so is open.
    var missingEarbudsFor by remember { mutableStateOf<String?>(null) }
    var settingsSheet by remember { mutableStateOf<SettingsSheet?>(null) }
    var settingsPage by rememberSaveable { mutableStateOf<SettingsPage?>(null) }
    var homeRequest by remember { mutableStateOf(if (startByConnecting) HomeRequest.CONNECT else null) }
    val gesturesNeedBuds = stringResource(R.string.need_gestures)

    val appContext = LocalContext.current
    val budsController = ServiceLocator.provideBudsController(appContext)
    val savedMac by budsController.savedDeviceMac.collectAsState()
    val prefs = appContext.getSharedPreferences("BudsPrefs", Context.MODE_PRIVATE)
    var experimentalGesturesEnabled by remember(savedMac) {
        mutableStateOf(prefs.getBoolean("experimental_gestures_enabled_${savedMac ?: ""}", false))
    }

    val gestures by headShakeViewModel.uiState.collectAsState()
    val canRecordGesture = gestures.isConnected && !gestures.isMissingEarbud && !gestures.spatialAudioConflict && !gestures.doubleTapEdgeConflict

    val budsUiState by budsViewModel.uiState.collectAsState()

    LaunchedEffect(effectiveModel, experimentalGesturesEnabled) {
        if ((!effectiveModel.supportsHeadGestures || (effectiveModel.isExperimentalGestures && !experimentalGesturesEnabled)) && selectedTab == 2) {
            pagerState.animateScrollToPage(0)
        }
    }

    var activeSubScreen by rememberSaveable { mutableStateOf(SubScreen.NONE) }
    // Tracks the last real sub-screen so exit animation has content to slide out
    var lastVisibleSubScreen by remember { mutableStateOf(SubScreen.NONE) }
    
    var isAppSearchVisible by remember { mutableStateOf(false) }

    // Update synchronously during composition to avoid "instant open" glitches
    if (activeSubScreen != SubScreen.NONE) {
        lastVisibleSubScreen = activeSubScreen
    }

    LaunchedEffect(budsUiState.isConnected, budsUiState.placementL, budsUiState.placementR) {
        val bothDisconnected = !budsUiState.isConnected || (
            (budsUiState.placementL == com.benegedeniz.budsdynamiceq.data.model.PlacementState.DISCONNECTED || budsUiState.placementL == com.benegedeniz.budsdynamiceq.data.model.PlacementState.UNKNOWN) &&
            (budsUiState.placementR == com.benegedeniz.budsdynamiceq.data.model.PlacementState.DISCONNECTED || budsUiState.placementR == com.benegedeniz.budsdynamiceq.data.model.PlacementState.UNKNOWN)
        )
        if (bothDisconnected) {
            if (activeSubScreen == SubScreen.FIT_TEST || 
                activeSubScreen == SubScreen.WEAR_STATE || 
                activeSubScreen == SubScreen.FIND_MY_BUDS) {
                activeSubScreen = SubScreen.NONE
            }
        }
    }

    LaunchedEffect(showUpdate) {
        if (!showUpdate) return@LaunchedEffect
        settingsPage = null
        settingsSheet = SettingsSheet.UPDATE
        isAppSearchVisible = false
        activeSubScreen = SubScreen.SETTINGS
        onUpdateShown()
    }

    val context = LocalContext.current
    var backPressedTime by remember { mutableLongStateOf(0L) }
    
    BackHandler(enabled = isAppSearchVisible || activeSubScreen != SubScreen.NONE) {
        if (isAppSearchVisible) {
            isAppSearchVisible = false
        } else {
            activeSubScreen = SubScreen.NONE
        }
    }

    val pages = updateTransition(activeSubScreen, label = "subScreenTransition")
    // Only presses made on Home count towards leaving the app, not those that closed a page or came before it.
    LaunchedEffect(activeSubScreen, isAppSearchVisible) { backPressedTime = 0L }

    BackHandler(enabled = !isAppSearchVisible && activeSubScreen == SubScreen.NONE) {
        if (pages.isRunning) return@BackHandler
        val currentTime = System.currentTimeMillis()
        if (currentTime - backPressedTime < 2000) {
            (context as? android.app.Activity)?.finish()
        } else {
            backPressedTime = currentTime
            android.widget.Toast.makeText(context, context.getString(R.string.press_back_again_to_exit), android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    NoticeHost(if (activeSubScreen == SubScreen.NONE) 96.dp else 16.dp) {
    Box(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize()) {
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 2,
                userScrollEnabled = false,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                when (page) {
                    0 -> BudsScreen(
                        viewModel = budsViewModel,
                        rulesViewModel = rulesViewModel,
                        isActive = selectedTab == 0 && activeSubScreen == SubScreen.NONE && !isAppSearchVisible,
                        onFitTestClick = { activeSubScreen = SubScreen.FIT_TEST },
                        onWearStateClick = { activeSubScreen = SubScreen.WEAR_STATE },
                        onSoundBalanceTestClick = { activeSubScreen = SubScreen.SOUND_BALANCE_OPTIONS },
                        onSettingsClick = {
                            settingsPage = null
                            settingsSheet = null
                            activeSubScreen = SubScreen.SETTINGS
                        },
                        onFindMyBudsClick = { activeSubScreen = SubScreen.FIND_MY_BUDS },
                        onEqualizerClick = { activeSubScreen = SubScreen.EQUALIZER },
                        onOpenSearch = { isAppSearchVisible = true },
                        onNeedsConnection = { missingEarbudsFor = it },
                        request = homeRequest,
                        onRequestSeen = { homeRequest = null },
                        modifier = Modifier.fillMaxSize()
                    )
                    1 -> RulesScreen(
                        viewModel = rulesViewModel,
                        onOpenSearch = { isAppSearchVisible = true },
                        modifier = Modifier.fillMaxSize()
                    )
                    2 -> HeadShakeScreen(
                        viewModel = headShakeViewModel,
                        model = effectiveModel,
                        finish = budsUiState.finish,
                        onOpenSearch = { isAppSearchVisible = true },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            val showBottomBar = activeSubScreen == SubScreen.NONE
            AnimatedVisibility(
                visible = showBottomBar,
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars),
                enter = slideInVertically(initialOffsetY = { it }),
                exit = slideOutVertically(targetOffsetY = { it })
            ) {
                ExpressiveNavBar(
                    selectedTab = selectedTab,
                    disabledTabs = if (effectiveModel.supportsHeadGestures && effectiveModel.isExperimentalGestures && !experimentalGesturesEnabled) listOf(2) else emptyList(),
                    supportsHeadGestures = effectiveModel.supportsHeadGestures,
                    onTabSelected = { targetTabIndex ->
                        if (targetTabIndex == 2 && effectiveModel.supportsHeadGestures && effectiveModel.isExperimentalGestures && !experimentalGesturesEnabled) {
                            if (savedMac == null) {
                                missingEarbudsFor = gesturesNeedBuds
                            } else {
                                showGesturesDisabledDialog = true
                            }
                        } else {
                            coroutineScope.launch {
                                pagerState.animateScrollToPage(targetTabIndex, animationSpec = spring(.8f, 380f))
                            }
                        }
                    },
                    showFab = selectedTab == 1 || selectedTab == 2,
                    fabEnabled = selectedTab != 2 || canRecordGesture,
                    onFabClick = {
                        if (selectedTab == 1) {
                            rulesViewModel.isEditScreenOpen = true
                        } else if (selectedTab == 2) {
                            if (!canRecordGesture) return@ExpressiveNavBar
                            // Whoever records a gesture wants gestures on.
                            if (!gestures.headShakeEnabled) headShakeViewModel.toggleHeadShake(true)
                            headShakeViewModel.startNewGesture()
                        }
                    }
                )
            }

            // ── Sub-screen overlays (flag-based, no NavHost) ───────────────────
            pages.AnimatedContent(
                transitionSpec = {
                    if (initialState == SubScreen.NONE && targetState != SubScreen.NONE) {
                        slideInHorizontally(initialOffsetX = { it }, animationSpec = spring(.86f, 380f))
                            .togetherWith(ExitTransition.KeepUntilTransitionsFinished)
                            .apply { targetContentZIndex = 1f }
                    } else if (initialState != SubScreen.NONE && targetState == SubScreen.NONE) {
                        EnterTransition.None
                            .togetherWith(slideOutHorizontally(targetOffsetX = { it }, animationSpec = spring(.86f, 380f)))
                            .apply { targetContentZIndex = -1f }
                    } else {
                        val isPush = targetState == SubScreen.SOUND_BALANCE_TEST || targetState == SubScreen.HEAR_TEST ||
                            targetState == SubScreen.HEAR_ID && initialState != SubScreen.HEAR_TEST
                        if (isPush) {
                            slideInHorizontally(initialOffsetX = { it }, animationSpec = spring(.86f, 380f))
                                .togetherWith(slideOutHorizontally(targetOffsetX = { -it / 3 }, animationSpec = spring(.86f, 380f)))
                                .apply { targetContentZIndex = 1f }
                        } else {
                            slideInHorizontally(initialOffsetX = { -it / 3 }, animationSpec = spring(.86f, 380f))
                                .togetherWith(slideOutHorizontally(targetOffsetX = { it }, animationSpec = spring(.86f, 380f)))
                                .apply { targetContentZIndex = -1f }
                        }
                    }
                },
            ) { targetScreen ->
                Box(modifier = Modifier.fillMaxSize()) {
                    when (targetScreen) {
                        SubScreen.FIT_TEST -> FitTestScreen(
                            viewModel = budsViewModel,
                            onBack = { activeSubScreen = SubScreen.NONE },
                            modifier = Modifier.fillMaxSize()
                        )
                        SubScreen.WEAR_STATE -> WearStateScreen(
                            viewModel = wearStateViewModel,
                            model = effectiveModel,
                            finish = budsUiState.finish,
                            onBack = { activeSubScreen = SubScreen.NONE },
                            modifier = Modifier.fillMaxSize()
                        )
                        SubScreen.SOUND_BALANCE_OPTIONS -> BalanceScreen(
                            viewModel = budsViewModel,
                            onBack = { activeSubScreen = SubScreen.NONE },
                            onTest = { activeSubScreen = SubScreen.SOUND_BALANCE_TEST },
                            modifier = Modifier.fillMaxSize()
                        )
                        SubScreen.SOUND_BALANCE_TEST -> HearingTestScreen(
                            viewModel = budsViewModel,
                            onBack = { activeSubScreen = SubScreen.SOUND_BALANCE_OPTIONS },
                            modifier = Modifier.fillMaxSize()
                        )
                        SubScreen.SETTINGS -> SettingsScreen(
                            budsViewModel = budsViewModel,
                            rulesViewModel = rulesViewModel,
                            page = settingsPage,
                            onPage = {
                                settingsPage = it
                                settingsSheet = null
                            },
                            sheet = settingsSheet,
                            onSheet = { settingsSheet = it },
                            onHome = { homeRequest = it },
                            onBack = { activeSubScreen = SubScreen.NONE },
                            modifier = Modifier.fillMaxSize()
                        )
                        SubScreen.FIND_MY_BUDS -> FindScreen(
                            viewModel = budsViewModel,
                            onBack = { activeSubScreen = SubScreen.NONE },
                            modifier = Modifier.fillMaxSize()
                        )
                        SubScreen.EQUALIZER -> EqualizerScreen(
                            viewModel = rulesViewModel,
                            onBack = { activeSubScreen = SubScreen.NONE },
                            onHearIdPage = { activeSubScreen = SubScreen.HEAR_ID },
                            modifier = Modifier.fillMaxSize()
                        )
                        SubScreen.HEAR_ID -> HearIdScreen(
                            viewModel = budsViewModel,
                            onBack = { activeSubScreen = SubScreen.EQUALIZER },
                            onTest = { activeSubScreen = SubScreen.HEAR_TEST },
                            modifier = Modifier.fillMaxSize()
                        )
                        SubScreen.HEAR_TEST -> HearTestScreen(
                            viewModel = budsViewModel,
                            onBack = { activeSubScreen = SubScreen.HEAR_ID },
                            modifier = Modifier.fillMaxSize()
                        )
                        SubScreen.NONE -> {}
                    }
                }
            }
        }

        val gesturesTabEnabled = effectiveModel.supportsHeadGestures && !(effectiveModel.isExperimentalGestures && !experimentalGesturesEnabled)

        // The reason is given for pages that are no use without earbuds.
        fun leaveTo(screen: SubScreen, reason: String? = null): () -> Unit = {
            isAppSearchVisible = false
            if (reason != null && !budsUiState.isConnected) missingEarbudsFor = reason else activeSubScreen = screen
        }
        val needSound = stringResource(R.string.need_sound)
        val needFind = stringResource(R.string.need_find)
        val needFit = stringResource(R.string.need_fit)
        val needWear = stringResource(R.string.need_wear)
        SearchOverlay(
            isOpen = isAppSearchVisible,
            items = {
                searchItems(
                    budsViewModel, rulesViewModel, headShakeViewModel, gesturesTabEnabled,
                    SearchPlaces(
                        tab = {
                            isAppSearchVisible = false
                            activeSubScreen = SubScreen.NONE
                            coroutineScope.launch { pagerState.animateScrollToPage(it, animationSpec = spring(.8f, 380f)) }
                        },
                        equalizer = leaveTo(SubScreen.EQUALIZER, needSound),
                        hearId = leaveTo(SubScreen.HEAR_ID, needSound),
                        balance = leaveTo(SubScreen.SOUND_BALANCE_OPTIONS, needSound),
                        fitTest = leaveTo(SubScreen.FIT_TEST, needFit),
                        find = leaveTo(SubScreen.FIND_MY_BUDS, needFind),
                        wearActions = leaveTo(SubScreen.WEAR_STATE, needWear),
                        settings = { page, sheet ->
                            settingsPage = page
                            settingsSheet = sheet
                            leaveTo(SubScreen.SETTINGS)()
                        },
                    ),
                )
            },
            onClose = { isAppSearchVisible = false },
        )

        // ── Dialogs ────────────────────────────────────────────────────────
        if (showGesturesDisabledDialog) {
            ExperimentalDialog(
                effectiveModel,
                onTurnOn = {
                    prefs.edit().putBoolean("experimental_gestures_enabled_${savedMac ?: ""}", true).apply()
                    experimentalGesturesEnabled = true
                    coroutineScope.launch { pagerState.animateScrollToPage(2, animationSpec = spring(.8f, 380f)) }
                },
                onClose = { showGesturesDisabledDialog = false },
            )
        }

        missingEarbudsFor?.let { reason ->
            ConnectFirstDialog(
                effectiveModel, reason,
                onConnect = {
                    coroutineScope.launch { pagerState.animateScrollToPage(0, animationSpec = spring(.8f, 380f)) }
                    homeRequest = HomeRequest.CONNECT
                },
                onClose = { missingEarbudsFor = null },
            )
        }
    }
    }
}
