/*
 * Copyright (c) 2024 MSi Martínez Alvarado
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.msi.music.ui.component.base

import android.animation.Animator
import android.annotation.SuppressLint
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.GestureDetector
import android.view.GestureDetector.SimpleOnGestureListener
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import androidx.activity.OnBackPressedCallback
import androidx.core.animation.doOnCancel
import androidx.core.animation.doOnEnd
import androidx.core.content.edit
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.get
import androidx.core.view.isGone
import androidx.core.view.isVisible
import androidx.core.view.size
import androidx.core.view.updateLayoutParams
import androidx.fragment.app.commit
import androidx.media3.session.MediaController
import androidx.navigation.findNavController
import androidx.navigation.fragment.NavHostFragment
import androidx.preference.PreferenceManager
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetBehavior.BottomSheetCallback
import com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_COLLAPSED
import com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED
import com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_HIDDEN
import com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_SETTLING
import com.google.android.material.bottomsheet.BottomSheetBehavior.from
import com.google.android.material.navigation.NavigationBarView
import com.google.android.material.navigationrail.NavigationRailView
import com.msi.music.MediaControllerOwner
import com.msi.music.R
import com.msi.music.core.model.CategoryInfo
import com.msi.music.core.model.LibraryMargin
import com.msi.music.core.model.action.QueueClearingBehavior
import com.msi.music.core.model.theme.NowPlayingScreen
import com.msi.music.core.storage.StorageAccessManager
import com.msi.music.core.storage.StoragePurpose
import com.msi.music.data.model.search.SearchQuery
import com.msi.music.databinding.SlidingMusicPanelLayoutBinding
import com.msi.music.extensions.applyWindowInsets
import com.msi.music.extensions.currentFragment
import com.msi.music.extensions.dip
import com.msi.music.extensions.getBottomInsets
import com.msi.music.extensions.hideSoftKeyboard
import com.msi.music.extensions.isLandscape
import com.msi.music.extensions.launchAndRepeatWithViewLifecycle
import com.msi.music.extensions.resources.darkenColor
import com.msi.music.extensions.resources.hide
import com.msi.music.extensions.resources.isColorLight
import com.msi.music.extensions.resources.peekHeightAnimate
import com.msi.music.extensions.resources.show
import com.msi.music.extensions.whichFragment
import com.msi.music.ui.IBackConsumer
import com.msi.music.ui.screen.library.LibraryViewModel
import com.msi.music.ui.screen.library.search.SearchFragment
import com.msi.music.ui.screen.lyrics.LyricsViewModel
import com.msi.music.ui.screen.onboard.OnboardActivity
import com.msi.music.ui.screen.onboard.OnboardParams
import com.msi.music.ui.screen.other.MiniPlayerFragment
import com.msi.music.ui.screen.player.PlayerViewModel
import com.msi.music.ui.screen.player.styles.defaultstyle.DefaultPlayerFragment
import com.msi.music.ui.screen.player.styles.expressivestyle.ExpressivePlayerFragment
import com.msi.music.ui.screen.player.styles.fullcoverstyle.FullCoverPlayerFragment
import com.msi.music.ui.screen.player.styles.gradientstyle.GradientPlayerFragment
import com.msi.music.ui.screen.player.styles.m3style.M3PlayerFragment
import com.msi.music.ui.screen.player.styles.peekplayerstyle.PeekPlayerFragment
import com.msi.music.ui.screen.player.styles.plainstyle.PlainPlayerFragment
import com.msi.music.ui.screen.queue.SplitQueueFragment
import com.msi.music.util.ADAPTIVE_CONTROLS
import com.msi.music.util.ADD_EXTRA_CONTROLS
import com.msi.music.util.CAROUSEL_EFFECT
import com.msi.music.util.CIRCLE_PLAY_BUTTON
import com.msi.music.util.ENABLE_ROTATION_LOCK
import com.msi.music.util.FOLDER_ART_PROMPT_SHOWN
import com.msi.music.util.HOLD_TAB_TO_SEARCH
import com.msi.music.util.LIBRARY_CATEGORIES
import com.msi.music.util.NOW_PLAYING_IMAGE_CORNER_RADIUS
import com.msi.music.util.NOW_PLAYING_SCREEN
import com.msi.music.util.NOW_PLAYING_SMALL_IMAGE
import com.msi.music.util.ONBOARD_SHOWN
import com.msi.music.util.PLAYER_BLUR_RADIUS
import com.msi.music.util.Preferences
import com.msi.music.util.SQUIGGLY_SEEK_BAR
import com.msi.music.util.SWIPE_DOWN_TO_DISMISS
import com.msi.music.util.TAB_TITLES_MODE
import com.msi.music.util.USE_FOLDER_ART
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

/**
 * @author MSi M. A. (Sirajul)
 */
abstract class AbsSlidingMusicPanelActivity : AbsBaseActivity(),
    MediaController.Listener, SharedPreferences.OnSharedPreferenceChangeListener {

    protected lateinit var binding: SlidingMusicPanelLayoutBinding

    protected val mediaControllerOwner by lazy { MediaControllerOwner(this, this) }

    protected val libraryViewModel: LibraryViewModel by viewModel()
    protected val playerViewModel: PlayerViewModel by viewModel()
    protected val lyricsViewModel: LyricsViewModel by viewModel()

    private val sam: StorageAccessManager by inject()

    private lateinit var bottomSheetBehavior: BottomSheetBehavior<FrameLayout>
    private lateinit var nowPlayingScreen: NowPlayingScreen

    private var miniPlayerFragment: MiniPlayerFragment? = null
    private var windowInsets: WindowInsetsCompat? = null

    var isInOneTabMode: Boolean = false

    val navigationView: NavigationBarView
        get() = binding.navigationView
    val slidingPanel: FrameLayout
        get() = binding.sheetView

    private var playerFragment: AbsPlayerFragment? = null
    private var paletteColor: Int = 0

    var panelState: Int
        get() = bottomSheetBehavior.state
        set(value) { bottomSheetBehavior.state = value }
    private var panelStateBefore: Int? = null
    private var panelStateCurrent: Int? = null
    val isBottomNavVisible: Boolean
        get() = navigationView.isVisible && navigationView is BottomNavigationView

    val isBottomSheetHidden: Boolean
        get() = ::bottomSheetBehavior.isInitialized &&
            panelState == STATE_COLLAPSED &&
            bottomSheetBehavior.peekHeight == 0

    protected var isFinishingForOnboard: Boolean = false
        private set

    /**
     * Set while a destination is holding the sheet down.
     * Queue changes must not slide the mini player back in until the next destination.
     */
    private var isHiddenByDestination = false
    private var isNavHiddenByPlayer = false
    private var isBottomNavRequestedVisible = true
    private var peekHeightAnimator: Animator? = null
    private var navigationLayoutListener: View.OnLayoutChangeListener? = null

    private val onBackPressedCallback = object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() {
            if (handleBackPress()) {
                return
            }
            val navHostFragment = whichFragment<NavHostFragment>(R.id.fragment_container)
            val currentFragment = navHostFragment.currentFragment()
            if (currentFragment is IBackConsumer && currentFragment.handleBackPress()) {
                return
            }
            if (!navHostFragment.navController.navigateUp()) {
                finish()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (launchOnboardIfNecessary()) {
            isFinishingForOnboard = true
            finish()
            return
        }
        binding = SlidingMusicPanelLayoutBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            insets.also { windowInsets = it }
        }

        chooseFragmentForTheme()
        if (binding.playerQueueContainer != null &&
            supportFragmentManager.findFragmentById(R.id.player_queue_container) == null
        ) {
            supportFragmentManager.commit {
                replace(R.id.player_queue_container, SplitQueueFragment())
            }
        }
        setupNavigationView()
        setupSlidingUpPanel()
        setupBottomSheet()

        launchAndRepeatWithViewLifecycle {
            playerViewModel.colorSchemeFlow.collect { scheme ->
                paletteColor = scheme.surfaceColor
                onPaletteColorChanged()
            }
        }

        launchAndRepeatWithViewLifecycle {
            playerViewModel.queueFlow.collect { queue ->
                if (!isHiddenByDestination) {
                    hideBottomSheet(queue.isEmpty())
                }
            }
        }

        launchAndRepeatWithViewLifecycle {
            playerViewModel.currentSongFlow.collect { currentSong ->
                lyricsViewModel.updateSong(currentSong)
            }
        }

        launchAndRepeatWithViewLifecycle {
            mediaControllerOwner.isConnected.collect { event ->
                val isConnected = event.getContentIfNotConsumed()
                if (isConnected == true) {
                    mediaControllerOwner.get()?.let { onConnected(it) }
                }
            }
        }

        mediaControllerOwner.attachTo(this)
        onBackPressedDispatcher.addCallback(this, onBackPressedCallback)
    }

    protected open fun onConnected(controller: MediaController) {
        mediaControllerOwner.addPlayerListener(playerViewModel, lifecycle)
        playerViewModel.setMediaController(controller)
    }

    override fun onDisconnected(controller: MediaController) {
        playerViewModel.setMediaController(null)
    }

    override fun onRestoreInstanceState(savedInstanceState: Bundle) {
        super.onRestoreInstanceState(savedInstanceState)
        if (playerViewModel.queue.isEmpty() || savedInstanceState.getBoolean(BOTTOM_SHEET_HIDDEN)) {
            hideBottomSheet(true)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(BOTTOM_SHEET_HIDDEN, isBottomSheetHidden)
    }

    override fun onResume() {
        super.onResume()
        if (!::bottomSheetBehavior.isInitialized) return
        Preferences.registerOnSharedPreferenceChangeListener(this)
        if (bottomSheetBehavior.state == STATE_EXPANDED) {
            setMiniPlayerAlphaProgress(1f)
        }
    }

    override fun onPause() {
        super.onPause()
        if (!::bottomSheetBehavior.isInitialized) return
        Preferences.unregisterOnSharedPreferenceChangeListener(this)
    }

    override fun onDestroy() {
        super.onDestroy()
        peekHeightAnimator?.cancel()
        peekHeightAnimator = null
        navigationLayoutListener?.let { listener ->
            if (::binding.isInitialized) {
                navigationView.removeOnLayoutChangeListener(listener)
            }
        }
        navigationLayoutListener = null
        if (::bottomSheetBehavior.isInitialized) {
            clearNavigationViewGestures()
            bottomSheetBehavior.removeBottomSheetCallback(bottomSheetCallback)
        }
        miniPlayerFragment = null
        playerFragment = null
    }

    override fun onHasPermissionsChanged(hasPermissions: Boolean) {
        super.onHasPermissionsChanged(hasPermissions)
        libraryViewModel.onPermissionsChanged(hasPermissions)
    }

    private fun setupNavigationView() {
        navigationView.labelVisibilityMode = Preferences.bottomTitlesMode
        if (navigationView is NavigationRailView) {
            navigationView.applyWindowInsets(left = true, top = true)
        } else if (navigationView is BottomNavigationView) {
            val listener = View.OnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
                val newHeight = bottom - top
                val oldHeight = oldBottom - oldTop
                if (newHeight > 0 &&
                    newHeight != oldHeight &&
                    isBottomNavRequestedVisible &&
                    navigationView.isVisible &&
                    !isHiddenByDestination &&
                    ::bottomSheetBehavior.isInitialized &&
                    panelState != STATE_EXPANDED &&
                    playerViewModel.queue.isNotEmpty()
                ) {
                    hideBottomSheet(hide = false, animate = false, isBottomNavVisible = true)
                }
            }
            navigationLayoutListener = listener
            navigationView.addOnLayoutChangeListener(listener)
        }
    }

    private fun setupBottomSheet() {
        bottomSheetBehavior = from(binding.sheetView)
        bottomSheetBehavior.addBottomSheetCallback(bottomSheetCallback)
        bottomSheetBehavior.isHideable = Preferences.swipeDownToDismiss
        bottomSheetBehavior.significantVelocityThreshold = 300
        setMiniPlayerAlphaProgress(0F)
    }

    private fun setupSlidingUpPanel() {
        binding.sheetView.viewTreeObserver.addOnGlobalLayoutListener(object :
            ViewTreeObserver.OnGlobalLayoutListener {
            override fun onGlobalLayout() {
                binding.sheetView.viewTreeObserver.removeOnGlobalLayoutListener(this)
                if (nowPlayingScreen == NowPlayingScreen.Peek && binding.playerQueueContainer == null) {
                    slidingPanel.updateLayoutParams<ViewGroup.LayoutParams> {
                        height = ViewGroup.LayoutParams.WRAP_CONTENT
                    }
                } else if (binding.playerQueueContainer != null) {
                    slidingPanel.updateLayoutParams<ViewGroup.LayoutParams> {
                        height = ViewGroup.LayoutParams.MATCH_PARENT
                    }
                }
                when (panelState) {
                    STATE_EXPANDED -> onPanelExpanded()
                    STATE_COLLAPSED -> onPanelCollapsed()
                    else -> {
                        // playerFragment!!.onHide()
                    }
                }
            }
        })
    }

    /**
     * @param hideBottomSheet `true` hides the sheet. `null` lets the queue decide
     */
    fun setBottomNavVisibility(
        visible: Boolean,
        animate: Boolean = false,
        hideBottomSheet: Boolean? = null,
    ) {
        isHiddenByDestination = (hideBottomSheet == true)
        isNavHiddenByPlayer = false
        val hide = hideBottomSheet ?: playerViewModel.queue.isEmpty()
        if (isInOneTabMode) {
            isBottomNavRequestedVisible = false
            hideBottomSheet(hide = hide, animate = animate, isBottomNavVisible = false)
            return
        }
        val isBottomNavView = (navigationView is BottomNavigationView)
        isBottomNavRequestedVisible = visible && isBottomNavView
        if (visible xor navigationView.isVisible) {
            if (visible) {
                navigationView.setWillNotDraw(false)
            }
            val mAnimate = animate && isBottomNavView && panelState == STATE_COLLAPSED
            if (mAnimate) {
                if (visible) {
                    navigationView.bringToFront()
                    navigationView.translationY = 0f
                    navigationView.show()
                } else {
                    navigationView.hide()
                }
            } else {
                navigationView.isVisible = visible
                if (visible && isBottomNavView && panelState != STATE_EXPANDED) {
                    navigationView.translationY = 0f
                    navigationView.alpha = 1f
                    navigationView.bringToFront()
                }
            }
        } else if (visible && isBottomNavView && panelState != STATE_EXPANDED) {
            navigationView.setWillNotDraw(false)
            navigationView.translationY = 0f
            navigationView.alpha = 1f
            navigationView.bringToFront()
        }
        hideBottomSheet(
            hide = hide,
            animate = animate,
            isBottomNavVisible = isBottomNavRequestedVisible
        )
    }

    private fun hideBottomSheet(
        hide: Boolean,
        animate: Boolean = false,
        isBottomNavVisible: Boolean = isBottomNavRequestedVisible && navigationView is BottomNavigationView
    ) {
        val miniPlayerHeight = dip(R.dimen.mini_player_height)
        val bottomNavHeight = dip(R.dimen.bottom_nav_height)

        val currentInsets = ViewCompat.getRootWindowInsets(binding.root) ?: windowInsets
        val bottomInsets = currentInsets.getBottomInsets(this)
        val fabExtraSpace = dip(R.dimen.fab_margin_top_left_right)
        val heightOfBar = bottomInsets + miniPlayerHeight
        val resolvedBottomNavHeight = if (isBottomNavVisible && navigationView.height > 0) {
            maxOf(bottomNavHeight + bottomInsets, navigationView.height)
        } else {
            bottomNavHeight + bottomInsets
        }
        val heightOfBarWithTabs = miniPlayerHeight + resolvedBottomNavHeight
        if (hide) {
            peekHeightAnimator?.cancel()
            peekHeightAnimator = null
            val collapsedPeek = (-bottomInsets).coerceAtLeast(0)
            if (bottomSheetBehavior.peekHeight != collapsedPeek) {
                bottomSheetBehavior.peekHeight = collapsedPeek
            }
            if (panelState != STATE_COLLAPSED) {
                panelState = STATE_COLLAPSED
            }
            libraryViewModel.setLibraryMargins(
                fabBottomMargin = LibraryMargin(
                    margin = if (isBottomNavVisible) bottomNavHeight else 0,
                    additionalSpace = fabExtraSpace,
                    bottomInsets = bottomInsets
                ),
                bottomSheetMargin = LibraryMargin(
                    margin = 0,
                    bottomInsets = bottomInsets
                )
            )
        } else {
            if (playerViewModel.queue.isNotEmpty()) {
                if (panelState == STATE_HIDDEN) {
                    panelState = STATE_COLLAPSED
                }
                if (panelState == STATE_COLLAPSED) {
                    setMiniPlayerAlphaProgress(0f)
                }
                if (slidingPanel.elevation != 0f) slidingPanel.elevation = 0f
                if (navigationView.elevation != 5f) navigationView.elevation = 5f
                if (isBottomNavVisible) {
                    if (panelState != STATE_EXPANDED) {
                        navigationView.bringToFront()
                    }
                    peekHeightAnimator?.cancel()
                    if (animate && bottomSheetBehavior.peekHeight != heightOfBarWithTabs) {
                        peekHeightAnimator = bottomSheetBehavior.peekHeightAnimate(heightOfBarWithTabs)
                    } else {
                        peekHeightAnimator = null
                        if (bottomSheetBehavior.peekHeight != heightOfBarWithTabs) {
                            bottomSheetBehavior.peekHeight = heightOfBarWithTabs
                        }
                    }
                    libraryViewModel.setLibraryMargins(
                        fabBottomMargin = LibraryMargin(
                            margin = miniPlayerHeight + bottomNavHeight,
                            additionalSpace = fabExtraSpace,
                            bottomInsets = bottomInsets
                        ),
                        bottomSheetMargin = LibraryMargin(
                            margin = miniPlayerHeight,
                            bottomInsets = bottomInsets
                        )
                    )
                } else {
                    peekHeightAnimator?.cancel()
                    if (animate && bottomSheetBehavior.peekHeight != heightOfBar) {
                        var isCanceled = false
                        peekHeightAnimator = bottomSheetBehavior.peekHeightAnimate(heightOfBar).apply {
                            doOnCancel { isCanceled = true }
                            doOnEnd {
                                if (!isCanceled && !isBottomNavRequestedVisible) {
                                    slidingPanel.bringToFront()
                                }
                            }
                        }
                    } else {
                        peekHeightAnimator = null
                        if (bottomSheetBehavior.peekHeight != heightOfBar) {
                            bottomSheetBehavior.peekHeight = heightOfBar
                        }
                        slidingPanel.bringToFront()
                    }
                    libraryViewModel.setLibraryMargins(
                        fabBottomMargin = LibraryMargin(
                            margin = miniPlayerHeight,
                            additionalSpace = fabExtraSpace,
                            bottomInsets = bottomInsets
                        ),
                        bottomSheetMargin = LibraryMargin(
                            margin = miniPlayerHeight,
                            bottomInsets = bottomInsets
                        )
                    )
                }
            }
        }
    }

    fun collapsePanel() {
        panelState = STATE_COLLAPSED
    }

    fun expandPanel() {
        if (panelState != STATE_EXPANDED) {
            panelState = STATE_EXPANDED
        }
    }

    fun getBottomSheetBehavior() = bottomSheetBehavior

    protected open fun onPanelCollapsed() {
        setMiniPlayerAlphaProgress(0f)
        // restore values
        setLightStatusBar()
        setLightNavigationBar()
        playerFragment?.onHide()
        releaseExpandedPanelFocus()
    }

    protected open fun onPanelExpanded() {
        setMiniPlayerAlphaProgress(1f)
        if (nowPlayingScreen != NowPlayingScreen.Peek || binding.playerQueueContainer != null) {
            binding.fragmentContainer.setWillNotDraw(true)
            binding.fragmentContainer.isVisible = false
            if (binding.navigationView !is NavigationRailView && binding.navigationView.isVisible) {
                isNavHiddenByPlayer = true
                binding.navigationView.setWillNotDraw(true)
                binding.navigationView.isVisible = false
            }
        }
        onPaletteColorChanged()
        playerFragment?.onShow()
        hideSoftKeyboard()
        takeFocusToExpandedPanel()
    }

    private fun takeFocusToExpandedPanel() {
        val player = binding.playerContainer
        player.isFocusable = true
        player.isFocusableInTouchMode = true
        player.requestFocus()
    }

    private fun releaseExpandedPanelFocus() {
        val player = binding.playerContainer
        if (player.hasFocus()) {
            currentFocus?.clearFocus()
        }
        player.isFocusable = false
        player.isFocusableInTouchMode = false
    }

    protected fun updateTabs() {
        clearNavigationViewGestures()
        navigationView.menu.clear()
        val currentTabs: List<CategoryInfo> = Preferences.libraryCategories
        for (tab in currentTabs) {
            if (tab.visible) {
                val menu = tab.category
                navigationView.menu.add(0, menu.id, 0, menu.titleRes)
                    .setIcon(menu.iconRes)
            }
        }
        setupNavigationViewGestures()
        if (navigationView.menu.size == 1) {
            isInOneTabMode = true
            navigationView.isVisible = false
        } else {
            isInOneTabMode = false
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupNavigationViewGestures() {
        if (!Preferences.holdTabToSearch)
            return

        val selectedCategories = Preferences.libraryCategories.filter { it.visible }
        for (info in selectedCategories) {
            val filterMode = SearchQuery.FilterMode.entries.firstOrNull {
                it.name == info.category.name
            }

            val gestureDetector = GestureDetector(this, object : SimpleOnGestureListener() {
                override fun onLongPress(e: MotionEvent) {
                    findNavController(R.id.fragment_container)
                        .navigate(R.id.nav_search, Bundle().apply {
                            putSerializable(SearchFragment.MODE, filterMode)
                        })
                }
            })
            navigationView.setItemOnTouchListener(info.category.id) { _: View, event: MotionEvent ->
                gestureDetector.onTouchEvent(event)
            }
        }
    }

    private fun clearNavigationViewGestures() {
        for (index in 0 until navigationView.menu.size) {
            navigationView.setItemOnTouchListener(navigationView.menu[index].itemId, null)
        }
    }

    private fun setMiniPlayerAlphaProgress(progress: Float) {
        if (progress < 0) return
        val miniAlpha = (1f - (progress / 0.2F)).coerceIn(0f, 1f)
        val miniVisible = miniAlpha > 0f
        miniPlayerFragment?.view?.apply {
            this.alpha = miniAlpha
            setWillNotDraw(!miniVisible)
            isGone = !miniVisible
        }
        miniPlayerFragment?.setMiniPlayerVisible(miniVisible)

        if (progress < 1f && binding.fragmentContainer.isGone) {
            binding.fragmentContainer.setWillNotDraw(false)
            binding.fragmentContainer.isVisible = true
        }
        if (binding.navigationView !is NavigationRailView) {
            if (progress < 1f && isNavHiddenByPlayer) {
                isNavHiddenByPlayer = false
                binding.navigationView.setWillNotDraw(false)
                binding.navigationView.isVisible = !isInOneTabMode
            }
            val navTravel = binding.navigationView.height.toFloat()
                .takeIf { it > 0f } ?: dip(R.dimen.bottom_nav_height).toFloat()
            binding.navigationView.translationY = progress * navTravel
            binding.navigationView.alpha = (1f - progress).coerceIn(0f, 1f)
        }

        val playerAlpha = ((progress - 0.2F) / 0.2F).coerceIn(0f, 1f)
        val wasPlayerVisible = binding.playerContainer.isVisible
        if (playerAlpha <= 0f) {
            binding.playerContainer.alpha = 0f
            binding.playerContainer.setWillNotDraw(true)
            binding.playerContainer.isVisible = false
            binding.playerQueueContainer?.let { queuePane ->
                queuePane.alpha = 0f
                queuePane.setWillNotDraw(true)
                queuePane.isVisible = false
            }
            binding.playerSplitDivider?.let { divider ->
                divider.alpha = 0f
                divider.isVisible = false
            }
        } else {
            binding.playerContainer.setWillNotDraw(false)
            binding.playerContainer.isVisible = true
            binding.playerContainer.alpha = playerAlpha
            binding.playerQueueContainer?.let { queuePane ->
                queuePane.setWillNotDraw(false)
                queuePane.isVisible = true
                queuePane.alpha = playerAlpha
            }
            binding.playerSplitDivider?.let { divider ->
                divider.isVisible = true
                divider.alpha = playerAlpha
            }
            if (!wasPlayerVisible) {
                playerFragment?.prepareForDisplay()
            }
        }
    }

    private fun onPaletteColorChanged() {
        if (panelState == STATE_EXPANDED) {
            val isColorLight = paletteColor.isColorLight
            when (nowPlayingScreen) {
                NowPlayingScreen.Default,
                NowPlayingScreen.Plain,
                NowPlayingScreen.Peek,
                NowPlayingScreen.M3,
                NowPlayingScreen.Expressive -> {
                    setLightStatusBar(isColorLight)
                    setLightNavigationBar(isColorLight)
                }
                NowPlayingScreen.FullCover -> {
                    setLightNavigationBar(isColorLight)
                    setLightStatusBar(false)
                }
                NowPlayingScreen.Gradient -> {
                    val navigationbarColor = paletteColor.darkenColor
                    setLightNavigationBar(navigationbarColor.isColorLight)
                    setLightStatusBar(isColorLight)
                }
            }
        }
    }

    private fun handleBackPress(): Boolean {
        if (panelState == STATE_EXPANDED || (panelState == STATE_SETTLING && panelStateBefore != STATE_EXPANDED)) {
            collapsePanel()
            return true
        }
        return false
    }

    override fun onSharedPreferenceChanged(preferences: SharedPreferences, key: String?) {
        when (key) {
            TAB_TITLES_MODE -> navigationView.labelVisibilityMode = Preferences.bottomTitlesMode
            HOLD_TAB_TO_SEARCH -> {
                if (preferences.getBoolean(key, true)) {
                    setupNavigationViewGestures()
                } else {
                    clearNavigationViewGestures()
                }
            }
            LIBRARY_CATEGORIES -> updateTabs()
            NOW_PLAYING_SCREEN -> {
                chooseFragmentForTheme()
                val shouldUseWrapHeight = nowPlayingScreen == NowPlayingScreen.Peek && binding.playerQueueContainer == null
                slidingPanel.updateLayoutParams<ViewGroup.LayoutParams> {
                    height = if (shouldUseWrapHeight) {
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    } else {
                        ViewGroup.LayoutParams.MATCH_PARENT
                    }
                }
                miniPlayerFragment?.setupButtonStyle()
            }

            ADAPTIVE_CONTROLS -> miniPlayerFragment?.setupButtonStyle()
            ADD_EXTRA_CONTROLS -> miniPlayerFragment?.setupExtraControls()
            SQUIGGLY_SEEK_BAR -> miniPlayerFragment?.setUpProgressStyle()

            CAROUSEL_EFFECT,
            NOW_PLAYING_SMALL_IMAGE,
            PLAYER_BLUR_RADIUS,
            CIRCLE_PLAY_BUTTON -> {
                chooseFragmentForTheme()
            }

            NOW_PLAYING_IMAGE_CORNER_RADIUS -> {
                miniPlayerFragment?.setupImageStyle()
                chooseFragmentForTheme()
            }

            SWIPE_DOWN_TO_DISMISS -> bottomSheetBehavior.isHideable =
                Preferences.swipeDownToDismiss

            ENABLE_ROTATION_LOCK -> {
                requestedOrientation = if (preferences.getBoolean(key, false)) {
                    ActivityInfo.SCREEN_ORIENTATION_LOCKED
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                }
            }

            USE_FOLDER_ART -> {
                if (preferences.getBoolean(key, false) && !sam.hasGrant(StoragePurpose.COVERS)) {
                    launchOnboardIfNecessary(needsMusicFolderAccess = true)
                }
            }
        }
    }

    private fun launchOnboardIfNecessary(
        needsMusicFolderAccess: Boolean = false
    ): Boolean {
        val preferences = PreferenceManager.getDefaultSharedPreferences(this)
        val onboardShown = preferences.getBoolean(ONBOARD_SHOWN, false)
        val params = if (onboardShown) {
            // Check permissions state
            val hasPermissions = hasPermissions()

            // Check music folders access state
            val isUseFolderArt = preferences.getBoolean(USE_FOLDER_ART, false)
            val hasMusicFolderAccess = sam.hasGrant(StoragePurpose.COVERS)
            val isFolderAccessRequired = (isUseFolderArt && !hasMusicFolderAccess)

            // Check music folders request state
            val musicFolderPromptShown = preferences.getBoolean(FOLDER_ART_PROMPT_SHOWN, false)
            val mayShowFolderAccessRequest =
                !musicFolderPromptShown || needsMusicFolderAccess || !hasPermissions

            OnboardParams(
                requestPermissions = !hasPermissions,
                requestMusicFolders = mayShowFolderAccessRequest && isFolderAccessRequired,
                mustBeCompleted = !hasPermissions
            )
        } else {
            OnboardParams()
        }
        if (!onboardShown || params.requestPermissions || params.requestMusicFolders) {
            if (params.requestMusicFolders) {
                preferences.edit { putBoolean(FOLDER_ART_PROMPT_SHOWN, true) }
            }
            startActivity(
                Intent(this, OnboardActivity::class.java)
                    .putExtra(OnboardActivity.EXTRA_ONBOARD_PARAMS, params)
            )
            return params.mustBeCompleted
        }
        return false
    }

    private fun chooseFragmentForTheme() {
        nowPlayingScreen = Preferences.nowPlayingScreen

        val fragment: AbsPlayerFragment = when (nowPlayingScreen) {
            NowPlayingScreen.FullCover -> FullCoverPlayerFragment()
            NowPlayingScreen.Gradient -> GradientPlayerFragment()
            NowPlayingScreen.Peek -> PeekPlayerFragment()
            NowPlayingScreen.Plain -> PlainPlayerFragment()
            NowPlayingScreen.M3 -> M3PlayerFragment()
            NowPlayingScreen.Expressive -> ExpressivePlayerFragment()
            else -> DefaultPlayerFragment()
        }

        supportFragmentManager.commit {
            replace(R.id.player_container, fragment)
        }
        supportFragmentManager.executePendingTransactions()
        playerFragment = whichFragment(R.id.player_container)
        miniPlayerFragment = whichFragment(R.id.mini_player_container)
    }

    private val bottomSheetCallback = object : BottomSheetCallback() {
        @SuppressLint("SwitchIntDef")
        override fun onStateChanged(bottomSheet: View, newState: Int) {
            if (panelStateCurrent != null) {
                panelStateBefore = panelStateCurrent
            }
            panelStateCurrent = newState
            when (newState) {
                STATE_EXPANDED -> onPanelExpanded()
                STATE_COLLAPSED -> onPanelCollapsed()
                STATE_HIDDEN -> {
                    releaseExpandedPanelFocus()
                    playerViewModel.clearQueue(QueueClearingBehavior.RemoveAllSongs)
                }
            }
        }

        override fun onSlide(bottomSheet: View, slideOffset: Float) {
            setMiniPlayerAlphaProgress(slideOffset)
        }
    }

    companion object {
        private const val BOTTOM_SHEET_HIDDEN = "is_bottom_sheet_hidden"
    }
}
