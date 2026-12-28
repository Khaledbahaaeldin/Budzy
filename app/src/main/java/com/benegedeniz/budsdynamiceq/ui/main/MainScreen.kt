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
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.blur
import androidx.compose.animation.core.animateDpAsState
import androidx.activity.compose.BackHandler
import com.benegedeniz.budsdynamiceq.ui.buds.components.AppSearchOverlay
import androidx.lifecycle.viewmodel.compose.viewModel
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.di.ServiceLocator
import com.benegedeniz.budsdynamiceq.ui.components.ExpressiveNavBar
import com.benegedeniz.budsdynamiceq.ui.balance.SoundBalanceTestScreen
import com.benegedeniz.budsdynamiceq.ui.balance.SoundBalanceOptionsScreen
import com.benegedeniz.budsdynamiceq.ui.buds.BudsScreen
import com.benegedeniz.budsdynamiceq.ui.fittest.FitTestScreen
import com.benegedeniz.budsdynamiceq.ui.headshake.HeadShakeScreen
import com.benegedeniz.budsdynamiceq.ui.headshake.HeadShakeViewModel
import com.benegedeniz.budsdynamiceq.ui.rules.RulesScreen
import com.benegedeniz.budsdynamiceq.ui.rules.RulesViewModel
import com.benegedeniz.budsdynamiceq.ui.buds.BudsViewModel
import com.benegedeniz.budsdynamiceq.ui.settings.AppSettingsScreen
import com.benegedeniz.budsdynamiceq.ui.settings.AboutBudBuddyScreen
import com.benegedeniz.budsdynamiceq.ui.wearstate.WearStateScreen
import com.benegedeniz.budsdynamiceq.ui.wearstate.WearStateViewModel
import kotlinx.coroutines.launch

// Sub-screen enum for flag-based navigation (no NavHost lifecycle transitions)
private enum class SubScreen { NONE, FIT_TEST, WEAR_STATE, SOUND_BALANCE_OPTIONS, SOUND_BALANCE_TEST, SETTINGS, FIND_MY_BUDS, EQUALIZER, ABOUT_APP }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MainScreen() {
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
    var showNoDeviceDialog by remember { mutableStateOf(false) }

    val appContext = LocalContext.current
    val budsController = ServiceLocator.provideBudsController(appContext)
    val savedMac by budsController.savedDeviceMac.collectAsState()
    val prefs = appContext.getSharedPreferences("BudsPrefs", Context.MODE_PRIVATE)
    var experimentalGesturesEnabled by remember(savedMac) {
        mutableStateOf(prefs.getBoolean("experimental_gestures_enabled_${savedMac ?: ""}", false))
    }

    val locked = headShakeViewModel.isUiLocked.collectAsState().value
    val isSensorDebugScreenOpen = headShakeViewModel.isSensorDebugScreenOpen

    val budsUiState by budsViewModel.uiState.collectAsState()

    LaunchedEffect(effectiveModel, experimentalGesturesEnabled) {
        if ((!effectiveModel.supportsHeadGestures || (effectiveModel.isExperimentalGestures && !experimentalGesturesEnabled)) && selectedTab == 2) {
            pagerState.animateScrollToPage(0)
        }
    }

    var activeSubScreen by remember { mutableStateOf(SubScreen.NONE) }
    // Tracks the last real sub-screen so exit animation has content to slide out
    var lastVisibleSubScreen by remember { mutableStateOf(SubScreen.NONE) }
    
    var isAppSearchVisible by remember { mutableStateOf(false) }

    BackHandler(enabled = isAppSearchVisible) {
        isAppSearchVisible = false
    }
    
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

    val context = LocalContext.current
    var backPressedTime by remember { mutableLongStateOf(0L) }
    
    BackHandler(enabled = isAppSearchVisible || activeSubScreen != SubScreen.NONE) {
        if (isAppSearchVisible) {
            isAppSearchVisible = false
        } else {
            activeSubScreen = SubScreen.NONE
        }
    }

    BackHandler(enabled = !isAppSearchVisible && activeSubScreen == SubScreen.NONE) {
        val currentTime = System.currentTimeMillis()
        if (currentTime - backPressedTime < 2000) {
            (context as? android.app.Activity)?.finish()
        } else {
            backPressedTime = currentTime
            android.widget.Toast.makeText(context, context.getString(R.string.press_back_again_to_exit), android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    val blurRadius by animateDpAsState(
        targetValue = if (isAppSearchVisible) 16.dp else 0.dp,
        animationSpec = tween(300), label = "mainBlur"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (blurRadius > 0.dp) Modifier.blur(blurRadius) else Modifier)
        ) {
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
                        onSettingsClick = { activeSubScreen = SubScreen.SETTINGS },
                        onFindMyBudsClick = { activeSubScreen = SubScreen.FIND_MY_BUDS },
                        onEqualizerClick = { activeSubScreen = SubScreen.EQUALIZER },
                        onOpenSearch = { isAppSearchVisible = true },
                        modifier = Modifier.fillMaxSize()
                    )
                    1 -> RulesScreen(
                        viewModel = rulesViewModel,
                        onOpenSearch = { isAppSearchVisible = true },
                        modifier = Modifier.fillMaxSize()
                    )
                    2 -> HeadShakeScreen(
                        viewModel = headShakeViewModel,
                        onOpenSearch = { isAppSearchVisible = true },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            val showBottomBar = !isSensorDebugScreenOpen && activeSubScreen == SubScreen.NONE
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
                                showNoDeviceDialog = true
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
                    fabEnabled = if (selectedTab == 2) !locked else true,
                    onFabClick = {
                        if (selectedTab == 1) {
                            rulesViewModel.isEditScreenOpen = true
                        } else if (selectedTab == 2) {
                            if (locked) return@ExpressiveNavBar
                            if (headShakeViewModel.isMovementCancellingScreenOpen) {
                                headShakeViewModel.startNewNoiseProfileSetup()
                            } else {
                                headShakeViewModel.startNewGesture()
                            }
                        }
                    }
                )
            }

            // ── Sub-screen overlays (flag-based, no NavHost) ───────────────────
            AnimatedContent(
                targetState = activeSubScreen,
                transitionSpec = {
                    if (initialState == SubScreen.NONE && targetState != SubScreen.NONE) {
                        slideInHorizontally(initialOffsetX = { it }, animationSpec = spring(stiffness = Spring.StiffnessLow))
                            .togetherWith(ExitTransition.KeepUntilTransitionsFinished)
                            .apply { targetContentZIndex = 1f }
                    } else if (initialState != SubScreen.NONE && targetState == SubScreen.NONE) {
                        EnterTransition.None
                            .togetherWith(slideOutHorizontally(targetOffsetX = { it }, animationSpec = spring(stiffness = Spring.StiffnessLow)))
                            .apply { targetContentZIndex = -1f }
                    } else {
                        val isPush = targetState == SubScreen.SOUND_BALANCE_TEST || targetState == SubScreen.ABOUT_APP
                        if (isPush) {
                            slideInHorizontally(initialOffsetX = { it }, animationSpec = spring(stiffness = Spring.StiffnessLow))
                                .togetherWith(slideOutHorizontally(targetOffsetX = { -it / 3 }, animationSpec = spring(stiffness = Spring.StiffnessLow)))
                                .apply { targetContentZIndex = 1f }
                        } else {
                            slideInHorizontally(initialOffsetX = { -it / 3 }, animationSpec = spring(stiffness = Spring.StiffnessLow))
                                .togetherWith(slideOutHorizontally(targetOffsetX = { it }, animationSpec = spring(stiffness = Spring.StiffnessLow)))
                                .apply { targetContentZIndex = -1f }
                        }
                    }
                },
                label = "subScreenTransition"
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
                            onBack = { activeSubScreen = SubScreen.NONE },
                            modifier = Modifier.fillMaxSize()
                        )
                        SubScreen.SOUND_BALANCE_OPTIONS -> SoundBalanceOptionsScreen(
                            viewModel = budsViewModel,
                            onBack = { activeSubScreen = SubScreen.NONE },
                            onTakeTestClick = { activeSubScreen = SubScreen.SOUND_BALANCE_TEST },
                            modifier = Modifier.fillMaxSize()
                        )
                        SubScreen.SOUND_BALANCE_TEST -> SoundBalanceTestScreen(
                            viewModel = budsViewModel,
                            onBack = { activeSubScreen = SubScreen.SOUND_BALANCE_OPTIONS },
                            modifier = Modifier.fillMaxSize()
                        )
                        SubScreen.SETTINGS -> AppSettingsScreen(
                            onBack = { activeSubScreen = SubScreen.NONE },
                            onAboutClick = { activeSubScreen = SubScreen.ABOUT_APP },
                            modifier = Modifier.fillMaxSize()
                        )
                        SubScreen.ABOUT_APP -> AboutBudBuddyScreen(
                            onBack = { activeSubScreen = SubScreen.SETTINGS },
                            modifier = Modifier.fillMaxSize()
                        )
                        SubScreen.FIND_MY_BUDS -> com.benegedeniz.budsdynamiceq.ui.findmybuds.FindMyBudsScreen(
                            viewModel = budsViewModel,
                            onBack = { activeSubScreen = SubScreen.NONE },
                            modifier = Modifier.fillMaxSize()
                        )
                        SubScreen.EQUALIZER -> com.benegedeniz.budsdynamiceq.ui.equalizer.EqualizerScreen(
                            viewModel = rulesViewModel,
                            onBack = { activeSubScreen = SubScreen.NONE },
                            modifier = Modifier.fillMaxSize()
                        )
                        SubScreen.NONE -> {}
                    }
                }
            }
        } // End of blurred Box

        val gesturesTabEnabled = effectiveModel.supportsHeadGestures && !(effectiveModel.isExperimentalGestures && !experimentalGesturesEnabled)

        AppSearchOverlay(
            isVisible = isAppSearchVisible,
            onClose = { isAppSearchVisible = false },
            onNavigateToTab = { coroutineScope.launch { pagerState.animateScrollToPage(it) } },
            gesturesTabEnabled = gesturesTabEnabled,
            budsViewModel = budsViewModel,
            rulesViewModel = rulesViewModel,
            headShakeViewModel = headShakeViewModel,
            onFitTestClick = { activeSubScreen = SubScreen.FIT_TEST },
            onWearStateClick = { activeSubScreen = SubScreen.WEAR_STATE },
            onSoundBalanceTestClick = { activeSubScreen = SubScreen.SOUND_BALANCE_OPTIONS },
            onFindMyBudsClick = { activeSubScreen = SubScreen.FIND_MY_BUDS },
            onEqualizerClick = { activeSubScreen = SubScreen.EQUALIZER }
        )

        // ── Dialogs ────────────────────────────────────────────────────────
        if (showGesturesDisabledDialog) {
            AlertDialog(
                onDismissRequest = { showGesturesDisabledDialog = false },
                title = { Text(stringResource(R.string.gestures_not_supported)) },
                text = { Text(stringResource(R.string.experimental_gestures_warning)) },
                confirmButton = {
                    TextButton(onClick = {
                        prefs.edit()
                            .putBoolean("experimental_gestures_enabled_${savedMac ?: ""}", true)
                            .apply()
                        experimentalGesturesEnabled = true
                        showGesturesDisabledDialog = false
                        coroutineScope.launch { pagerState.animateScrollToPage(2) }
                    }) {
                        Text(stringResource(R.string.enable))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showGesturesDisabledDialog = false }) {
                        Text(stringResource(R.string.cancel))
                    }
                },
                containerColor = MaterialTheme.colorScheme.surface,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                textContentColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (showNoDeviceDialog) {
            AlertDialog(
                onDismissRequest = { showNoDeviceDialog = false },
                title = { Text(stringResource(R.string.no_device_connected)) },
                text = { Text(stringResource(R.string.connect_the_buds_first_to_access_this_fe)) },
                confirmButton = {
                    TextButton(onClick = { showNoDeviceDialog = false }) {
                        Text(stringResource(R.string.got_it))
                    }
                },
                containerColor = MaterialTheme.colorScheme.surface,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                textContentColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
