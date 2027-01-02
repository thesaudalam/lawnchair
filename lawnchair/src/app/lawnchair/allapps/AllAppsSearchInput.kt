package app.lawnchair.allapps

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.provider.SearchRecentSuggestions
import android.text.Selection
import android.text.SpannableStringBuilder
import android.text.Spanned.SPAN_POINT_MARK
import android.text.method.TextKeyListener
import android.text.style.ForegroundColorSpan
import android.util.AttributeSet
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.WindowInsets
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import android.widget.Toast
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.ViewCompat
import androidx.core.view.isGone
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.core.widget.addTextChangedListener
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import androidx.lifecycle.lifecycleScope
import app.lawnchair.launcher
import app.lawnchair.preferences.PreferenceManager
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.preferences2.asState
import app.lawnchair.preferences2.firstCached
import app.lawnchair.qsb.LawnQsbLayout.Companion.getLensIntent
import app.lawnchair.qsb.LawnQsbLayout.Companion.getSearchProvider
import app.lawnchair.qsb.LawnQsbLayout.Companion.getVoiceIntent
import app.lawnchair.qsb.LawnQsbUi
import app.lawnchair.qsb.QsbActions
import app.lawnchair.qsb.QsbIconId
import app.lawnchair.qsb.buildQsbStyle
import app.lawnchair.qsb.providers.Google
import app.lawnchair.qsb.providers.PixelSearch
import app.lawnchair.qsb.rememberAllAppsQsbState
import app.lawnchair.search.LawnchairRecentSuggestionProvider
import app.lawnchair.search.algorithms.LawnchairSearchAlgorithm
import app.lawnchair.theme.blur.BlurTokens
import app.lawnchair.theme.blur.GlassDrawable
import app.lawnchair.theme.color.tokens.ColorTokens
import app.lawnchair.ui.preferences.PreferenceActivity
import app.lawnchair.ui.preferences.navigation.AppDrawerHiddenApps
import app.lawnchair.ui.theme.LawnchairTheme
import app.lawnchair.util.ProvideLifecycleState
import com.android.launcher3.DeviceProfile
import com.android.launcher3.DeviceProfile.OnDeviceProfileChangeListener
import com.android.launcher3.Insettable
import com.android.launcher3.InvariantDeviceProfile.OnIDPChangeListener
import com.android.launcher3.LauncherState
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.android.launcher3.allapps.ActivityAllAppsContainerView
import com.android.launcher3.allapps.AllAppsStore
import com.android.launcher3.allapps.BaseAllAppsAdapter.AdapterItem
import com.android.launcher3.allapps.SearchUiManager
import com.android.launcher3.allapps.search.AllAppsSearchBarController
import com.android.launcher3.search.SearchCallback
import com.android.launcher3.util.Themes
import com.android.launcher3.widget.picker.WidgetsFullSheet
import com.android.systemui.shared.system.BlurUtils
import java.util.Locale
import kotlin.math.max
import kotlinx.coroutines.launch

class AllAppsSearchInput(context: Context, attrs: AttributeSet?) :
    FrameLayout(context, attrs),
    Insettable,
    OnIDPChangeListener,
    OnDeviceProfileChangeListener,
    SearchUiManager,
    SearchCallback<AdapterItem>,
    AllAppsStore.OnUpdateListener,
    ViewTreeObserver.OnGlobalLayoutListener {

    private lateinit var hint: TextView
    private lateinit var input: FallbackSearchInputView
    private lateinit var qsbShell: ComposeView
    private lateinit var menuButton: TextView
    private var menuPopup: PopupWindow? = null
    private var drawerTabs: DrawerTabs? = null

    private val launcher = context.launcher
    private val searchBarController = AllAppsSearchBarController()
    private val searchQueryBuilder = SpannableStringBuilder().apply {
        Selection.setSelection(this, 0)
    }

    private lateinit var apps: LawnchairAlphabeticalAppsList<*>
    private lateinit var appsView: ActivityAllAppsContainerView<*>
    private var searchAlgorithm: LawnchairSearchAlgorithm? = null

    private var isDirectFocus = false
    private var focusedResultTitle = ""
    private var canShowHint = false
    private var queryEmpty by mutableStateOf(true)

    private var bgAlphaState by mutableFloatStateOf(1f)
    private val supportBlur = BlurUtils.supportsBlursOnWindows()
    private val bgAlphaAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 300
        interpolator = DecelerateInterpolator()
    }
    private var bgVisible = true
    private var bgAlpha = 1f
    private val suggestionsRecent = SearchRecentSuggestions(launcher, LawnchairRecentSuggestionProvider.AUTHORITY, LawnchairRecentSuggestionProvider.MODE)
    private val prefs = PreferenceManager.getInstance(launcher)
    private val prefs2 = PreferenceManager2.getInstance(launcher)

    private var initialPaddingLeft: Int = 0
    private var initialPaddingRight: Int = 0
    private var paddingAnimator: ValueAnimator? = null
    private var hideSearchBar = false

    override fun onFinishInflate() {
        super.onFinishInflate()

        setupPadding()
        bgAlphaAnimator.addUpdateListener { updateBgAlpha() }

        hint = ViewCompat.requireViewById(this, R.id.hint)

        input = ViewCompat.requireViewById(this, R.id.input)

        qsbShell = ViewCompat.requireViewById(this, R.id.qsb_shell)

        qsbShell.apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)

            setContent {
                val searchProviderPref by prefs2.hotseatQsbProvider.asState()
                val searchProvider = remember(searchProviderPref, context) {
                    getSearchProvider(context, searchProviderPref)
                }
                val themedQsb by prefs2.themedHotseatQsb.asState()
                val shouldShowIcons by prefs2.matchHotseatQsbStyle.asState()

                val supportsLens = searchProvider == Google || searchProvider == PixelSearch
                val voiceIntent = remember(searchProvider, context) {
                    getVoiceIntent(searchProvider, context)
                }
                val lensIntent = remember(supportsLens, context) {
                    if (supportsLens) getLensIntent(context) else null
                }

                val state = rememberAllAppsQsbState(
                    searchProvider = searchProvider,
                    themed = themedQsb,
                    shouldShowIcons = shouldShowIcons,
                    queryEmpty = queryEmpty,
                    // The end of the bar holds the 3-dot menu instead.
                    showMic = false,
                    showLens = false,
                )

                val backgroundColor = if (supportBlur) {
                    ColorTokens.SearchboxHighlightBlur.resolveColor(context)
                } else {
                    ColorTokens.SearchboxHighlight.resolveColor(context)
                }

                // The pill stays filled, also while typing.
                val backgroundAlpha = 100
                val glassBackground = remember(context) {
                    BlurTokens.SearchBarBackground.resolve(context) as? GlassDrawable
                }

                // Ignore other theme attributes to preserve existing behavior
                val style = buildQsbStyle(
                    context = context,
                    themed = themedQsb,
                    backgroundColor = backgroundColor,
                    // With glass on, the glass background draws the tinted fill.
                    backgroundAlpha = if (glassBackground != null) 0 else backgroundAlpha,
                    cornerRadius = 1f,
                    strokeColor = null,
                    strokeWidth = 0f,
                )

                val actions = QsbActions(
                    onQsbClick = {
                        if (input.text.isNullOrEmpty()) {
                            searchAlgorithm?.doZeroStateSearch(this@AllAppsSearchInput)
                        }
                        input.requestFocus()
                        postShowKeyboard()
                    },
                    onStartIconClick = if (shouldShowIcons) {
                        {
                            val launcher = context.launcher
                            launcher.lifecycleScope.launch {
                                searchProvider.launch(launcher)
                            }
                        }
                    } else {
                        null
                    },
                    onEndIconClick = { id ->
                        when (id) {
                            QsbIconId.MIC -> voiceIntent?.let { context.startActivity(it) }

                            QsbIconId.LENS -> lensIntent?.let { context.startActivity(it) }

                            QsbIconId.CLEAR -> {
                                input.reset()
                                searchAlgorithm?.doZeroStateSearch(this@AllAppsSearchInput)
                                updateHint()
                            }

                            else -> Unit
                        }
                    },
                )

                if (glassBackground != null) {
                    SideEffect {
                        glassBackground.setColor(backgroundColor)
                        glassBackground.cornerRadius = style.cornerRadiusPx
                        // Fades out while typing, like the flat background did. The fade covers
                        // the blur, grain and Liquid layers too; the text and icons stay.
                        glassBackground.setFade(backgroundAlpha / 100f)
                        qsbShell.background = glassBackground
                    }
                }

                LawnchairTheme {
                    ProvideLifecycleState {
                        LawnQsbUi(
                            state = state,
                            style = style,
                            actions = actions,
                        )
                    }
                }
            }
        }

        // Stop Compose QSB from disappearing
        // https://stackoverflow.com/questions/72781705/jetpack-compose-view-not-drawing-when-coming-back-to-fragment/77496737#77496737
        qsbShell.addOnAttachStateChangeListener(object : OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                requestLayout()
                qsbShell.disposeComposition()
            }
            override fun onViewDetachedFromWindow(v: View) {
                qsbShell.disposeComposition()
            }
        })

        setupMenuButton()

        // Activate zero search on tap
        @SuppressLint("ClickableViewAccessibility")
        input.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_DOWN && !input.hasFocus()) {
                setDirectFocus(true)
            }
            false
        }

        input.onFocusChangeListener = { _, hasFocus ->
            if (hasFocus) {
                if (prefs2.searchAlgorithm.firstCached() != LawnchairSearchAlgorithm.APP_SEARCH) {
                    input.setHint(R.string.all_apps_device_search_hint)
                } else {
                    input.setHint(R.string.all_apps_search_bar_hint)
                }

                if (isDirectFocus) {
                    if (input.text.isNullOrEmpty()) {
                        // Removing the apps list can transfer focus here mid-rebind.
                        // Wait until its replacement is attached before search can clear results.
                        input.post {
                            if (input.isAttachedToWindow && input.hasFocus() && input.text.isNullOrEmpty()) {
                                searchAlgorithm?.doZeroStateSearch(this)
                            }
                        }
                    }
                    setDirectFocus(false)
                    postShowKeyboard()
                }

                setBackgroundVisibility(false, 0f)
                animateHintVisibility(true)
                animatePadding(initialPaddingLeft / 2, initialPaddingRight / 2)
            } else {
                setBackgroundVisibility(true, 1f)
                animateHintVisibility(false)
                if (prefs.searchResulRecentSuggestion.get()) {
                    val query = editText.text.toString()
                    suggestionsRecent.saveRecentQuery(query, null)
                }

                if (input.text.isNullOrEmpty()) {
                    animatePadding(initialPaddingLeft, initialPaddingRight)
                }
                focusedResultTitle = ""
                input.setHint("")
                hint.text = ""
            }

            updateMenuButton()

            if (::appsView.isInitialized) {
                appsView.mSearchRecyclerView.invalidate()
            }
        }

        input.addTextChangedListener(
            beforeTextChanged = { _, _, _, _ ->
                hint.isInvisible = true
            },
            afterTextChanged = {
                updateHint()
                if (input.text.isNullOrEmpty() && input.hasFocus() && !input.isResetting) {
                    searchAlgorithm?.doZeroStateSearch(this)
                }
                if (input.text.toString() == "/lawnchairdebug") {
                    val enableDebugMenu = prefs.enableDebugMenu
                    enableDebugMenu.set(!enableDebugMenu.get())
                    launcher.stateManager.goToState(LauncherState.NORMAL)
                }

                val isEmpty = it.isNullOrEmpty()
                if (isEmpty && !input.hasFocus()) {
                    animatePadding(initialPaddingLeft, initialPaddingRight)
                }
                queryEmpty = isEmpty
                updateMenuButton()
            },
        )

        hideSearchBar = prefs2.hideAppDrawerSearchBar.firstCached()
        if (hideSearchBar) {
            // GONE so top margin/height do not reserve empty space above the app list.
            isGone = true
            layoutParams.height = 0
        }
    }

    private fun dpToPx(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun setupMenuButton() {
        menuButton = TextView(context).apply {
            text = "\u22EE"
            textSize = 24f
            gravity = Gravity.CENTER
            contentDescription = "Menu"
            setTextColor(Themes.getAttrColor(context, android.R.attr.textColorSecondary))
            setOnClickListener { showMenu() }
        }
        val params = LayoutParams(dpToPx(48), dpToPx(48), Gravity.END or Gravity.CENTER_VERTICAL)
        params.marginEnd = dpToPx(8)
        addView(menuButton, params)
    }

    private fun updateMenuButton() {
        val isTyping = input.hasFocus() || !input.text.isNullOrEmpty()
        menuButton.isVisible = !isTyping
        drawerTabs?.setVisible(!isTyping)
        if (isTyping) menuPopup?.dismiss()
    }

    private fun showMenu() {
        val menu = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        val popup = PopupWindow(
            menu,
            dpToPx(230),
            ViewGroup.LayoutParams.WRAP_CONTENT,
            true,
        )
        val sortPrefs = context.getSharedPreferences("drawer_sort", Context.MODE_PRIVATE)
        val reversed = sortPrefs.getBoolean("reverse", false)
        val sortLabel = if (reversed) "Sort Z-A" else "Sort A-Z"
        addMenuRow(menu, R.drawable.ic_apps, sortLabel, isFirst = true, isLast = false) {
            popup.dismiss()
            sortPrefs.edit().putBoolean("reverse", !reversed).apply()
            launcher.appsView.appsStore.notifyUpdate()
        }
        addMenuRow(menu, R.drawable.ic_apps, "Categories", isFirst = false, isLast = false) {
            popup.dismiss()
            CategoryDrawer(launcher).show()
        }
        addMenuRow(menu, R.drawable.ic_widget, "Widgets", isFirst = false, isLast = false) {
            popup.dismiss()
            WidgetsFullSheet.show(launcher, true)
        }
        addMenuRow(menu, R.drawable.ic_setting, "App drawer", isFirst = false, isLast = false) {
            popup.dismiss()
            val intent = Intent(Intent.ACTION_APPLICATION_PREFERENCES)
                .setPackage(context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
        }

        addMenuRow(menu, R.drawable.ic_lock, "Hidden apps", isFirst = false, isLast = true) {
            popup.dismiss()
            openHiddenApps()
        }

        menu.measure(
            MeasureSpec.makeMeasureSpec(dpToPx(230), MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
        )
        popup.showAsDropDown(
            menuButton,
            menuButton.width - dpToPx(230),
            -(menuButton.height + menu.measuredHeight + dpToPx(16)),
        )
        menuPopup = popup
    }

    /** Asks for the phone's screen lock, then opens the hidden apps screen. */
    private fun openHiddenApps() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            Toast.makeText(context, "Needs Android 11 or newer", Toast.LENGTH_SHORT).show()
            return
        }
        BiometricPrompt.Builder(context)
            .setTitle("Hidden apps")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL,
            )
            .build()
            .authenticate(
                CancellationSignal(),
                context.mainExecutor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        context.startActivity(PreferenceActivity.createIntent(context, AppDrawerHiddenApps))
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        Toast.makeText(context, errString, Toast.LENGTH_SHORT).show()
                    }
                },
            )
    }

    private fun addMenuRow(
        menu: LinearLayout,
        iconRes: Int,
        label: String,
        isFirst: Boolean,
        isLast: Boolean,
        onClick: () -> Unit,
    ) {
        val textColor = Themes.getAttrColor(context, android.R.attr.textColorPrimary)
        val big = dpToPx(24).toFloat()
        val small = dpToPx(4).toFloat()
        val top = if (isFirst) big else small
        val bottom = if (isLast) big else small

        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpToPx(18), 0, dpToPx(18), 0)
            background = GradientDrawable().apply {
                setColor(ColorTokens.SearchboxHighlight.resolveColor(context))
                cornerRadii = floatArrayOf(top, top, top, top, bottom, bottom, bottom, bottom)
            }
            setOnClickListener { onClick() }
        }
        val icon = ImageView(context).apply {
            setImageResource(iconRes)
            setColorFilter(textColor)
        }
        val title = TextView(context).apply {
            text = label
            textSize = 16f
            setTextColor(textColor)
            setPadding(dpToPx(18), 0, 0, 0)
        }
        row.addView(icon, LinearLayout.LayoutParams(dpToPx(22), dpToPx(22)))
        row.addView(title)

        val params = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(56))
        params.topMargin = if (isFirst) 0 else dpToPx(2)
        menu.addView(row, params)
    }

    private fun setupPadding() {
        launcher.deviceProfile.let { dp ->
            val padding = dp.getAllAppsIconStartMargin(context)
            initialPaddingLeft = padding
            initialPaddingRight = padding
            // Keep the narrower padding of an active search (see the focus and text listeners)
            paddingAnimator?.cancel()
            val isSearchActive = ::input.isInitialized && (input.hasFocus() || !input.text.isNullOrEmpty())
            val currentPadding = if (isSearchActive) padding / 2 else padding
            setPadding(currentPadding, paddingTop, currentPadding, paddingBottom)
        }
    }

    private fun animateHintVisibility(visible: Boolean) {
        val targetAlpha = if (visible) 1f else 0f
        val duration = if (visible) 300L else 200L

        if (visible) {
            hint.alpha = 0f
            hint.isVisible = true
        }

        hint.animate()
            .alpha(targetAlpha)
            .setDuration(duration)
            .setInterpolator(FastOutSlowInInterpolator())
            .withEndAction {
                if (!visible) hint.isVisible = false
            }
            .start()
    }

    private fun animatePadding(newPaddingLeft: Int, newPaddingRight: Int) {
        val currentPaddingLeft = paddingLeft
        val currentPaddingRight = paddingRight

        paddingAnimator?.cancel()
        paddingAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 300
            interpolator = FastOutSlowInInterpolator()
            addUpdateListener { animation ->
                val fraction = animation.animatedFraction
                val leftPadding = currentPaddingLeft + (newPaddingLeft - currentPaddingLeft) * fraction
                val rightPadding = currentPaddingRight + (newPaddingRight - currentPaddingRight) * fraction
                setPadding(leftPadding.toInt(), paddingTop, rightPadding.toInt(), paddingBottom)
            }
            start()
        }
    }

    override fun setFocusedResultTitle(title: CharSequence?, sub: CharSequence?, showArrow: Boolean) {
        focusedResultTitle = title?.toString().orEmpty()
        updateHint()
    }

    override fun refreshResults() {
        onAppsUpdated()
    }

    private fun updateHint() {
        val inputString = input.text.toString()
        val inputLowerCase = inputString.lowercase(Locale.getDefault())
        val focusedLowerCase = focusedResultTitle.lowercase(Locale.getDefault())
        if (canShowHint &&
            inputLowerCase.isNotEmpty() &&
            focusedLowerCase.isNotEmpty() &&
            focusedLowerCase.matches(Regex("^[\\x00-\\x7F]*$")) &&
            focusedLowerCase.startsWith(inputLowerCase)
        ) {
            val hintColor = Themes.getAttrColor(context, android.R.attr.textColorTertiary)
            val hintText = SpannableStringBuilder(inputString)
                .append(focusedLowerCase.substring(inputLowerCase.length))
            hintText.setSpan(ForegroundColorSpan(Color.TRANSPARENT), 0, inputLowerCase.length, SPAN_POINT_MARK)
            hintText.setSpan(ForegroundColorSpan(hintColor), inputLowerCase.length, hintText.length, SPAN_POINT_MARK)
            hint.text = hintText
            hint.isVisible = true
        }
    }

    override fun onGlobalLayout() {
        canShowHint = input.layout?.getEllipsisCount(0) == 0
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        launcher.deviceProfile.inv.addOnChangeListener(this)
        launcher.addOnDeviceProfileChangeListener(this)
        if (::appsView.isInitialized) {
            appsView.appsStore?.addUpdateListener(this)
        }
        input.viewTreeObserver.addOnGlobalLayoutListener(this)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        menuPopup?.dismiss()
        launcher.deviceProfile.inv.removeOnChangeListener(this)
        launcher.removeOnDeviceProfileChangeListener(this)
        if (::appsView.isInitialized) {
            appsView.appsStore?.removeUpdateListener(this)
        }
        input.viewTreeObserver.removeOnGlobalLayoutListener(this)
        setDirectFocus(false)
    }

    override fun onAppsUpdated() {
        searchBarController.refreshSearchResult()
    }

    override fun initializeSearch(appsView: ActivityAllAppsContainerView<*>) {
        apps = appsView.searchResultList as LawnchairAlphabeticalAppsList<*>
        this.appsView = appsView
        val algorithm = LawnchairSearchAlgorithm.create(context)
        this.searchAlgorithm = algorithm
        searchBarController.initialize(
            algorithm,
            input,
            launcher,
            this,
        )
        input.initialize(appsView)
        if (drawerTabs == null) drawerTabs = DrawerTabs(launcher, appsView)
    }

    override fun resetSearch() {
        searchBarController.reset()
    }

    override fun setDirectFocus(directFocus: Boolean) {
        isDirectFocus = directFocus
    }

    /**
     * Posts IME show until after focus/layout settle so InputMethodManager has bound [input].
     */
    private fun postShowKeyboard() {
        input.post {
            if (input.hasFocus()) {
                input.showKeyboard()
            }
        }
    }

    override fun preDispatchKeyEvent(event: KeyEvent) {
        // Determine if the key event was actual text, if so, focus the search bar and then dispatch
        // the key normally so that it can process this key event
        if (!searchBarController.isSearchFieldFocused && event.action == KeyEvent.ACTION_DOWN) {
            val unicodeChar = event.unicodeChar
            val isKeyNotWhitespace = unicodeChar > 0 &&
                !Character.isWhitespace(unicodeChar) &&
                !Character.isSpaceChar(unicodeChar)
            if (isKeyNotWhitespace) {
                val gotKey = TextKeyListener.getInstance().onKeyDown(input, searchQueryBuilder, event.keyCode, event)
                if (gotKey && searchQueryBuilder.isNotEmpty()) {
                    searchBarController.focusSearchField()
                }
            }
        }
    }

    override fun onSearchResult(query: String, items: ArrayList<AdapterItem>?) {
        if (items != null) {
            apps.setSearchResults(items)
            notifyResultChanged()
            appsView.setSearchResults(items)
        }
    }

    override fun clearSearchResult() {
        if (apps.setSearchResults(null)) {
            notifyResultChanged()
        }

        // Clear the search query
        searchQueryBuilder.clear()
        searchQueryBuilder.clearSpans()
        Selection.setSelection(searchQueryBuilder, 0)
        appsView.onClearSearchResult()
        appsView.floatingHeaderView?.setFloatingRowsCollapsed(false)
    }

    private fun notifyResultChanged() {
        appsView.mSearchRecyclerView.onSearchResultsChanged()
    }

    override fun setInsets(insets: Rect) {
        // The search bar sits at the bottom, so only the navigation bar needs clearing.
        (layoutParams as MarginLayoutParams).apply {
            topMargin = 0
            bottomMargin = insets.bottom
        }
        requestLayout()
    }

    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        // Move the search bar above the keyboard.
        if (Utilities.ATLEAST_R) {
            val types = WindowInsets.Type.systemBars() or WindowInsets.Type.ime()
            (layoutParams as MarginLayoutParams).bottomMargin = insets.getInsets(types).bottom
            requestLayout()
        }
        return super.onApplyWindowInsets(insets)
    }

    override fun getEditText() = input

    override fun setBackgroundVisibility(visible: Boolean, maxAlpha: Float) {
        if (bgVisible != visible) {
            bgVisible = visible
            bgAlpha = maxAlpha
            if (visible) {
                bgAlphaAnimator.start()
            } else {
                bgAlphaAnimator.reverse()
            }
        } else if (bgAlpha != maxAlpha && !bgAlphaAnimator.isRunning && visible) {
            bgAlpha = maxAlpha
            bgAlphaAnimator.setCurrentFraction(maxAlpha)
            updateBgAlpha()
        }
    }

    override fun getBackgroundVisibility(): Boolean {
        return bgVisible
    }

    private fun updateBgAlpha() {
        val fraction = bgAlphaAnimator.animatedFraction
        bgAlphaState = Utilities.mapRange(fraction, 0f, bgAlpha)
    }

    override fun onDeviceProfileChanged(dp: DeviceProfile) {
        // LC-Note: The paddings follow the device profile, which also changes without an IDP
        // change, e.g. on rotation or when a foldable is folded or unfolded.
        setupPadding()
        requestLayout()
    }

    override fun onIdpChanged(modelPropertiesChanged: Boolean) {
        setupPadding()
        invalidate()
        requestLayout()
    }
}
