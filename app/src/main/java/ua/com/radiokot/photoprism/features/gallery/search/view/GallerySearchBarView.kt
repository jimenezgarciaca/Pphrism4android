package ua.com.radiokot.photoprism.features.gallery.search.view

import android.annotation.SuppressLint
import android.content.res.ColorStateList
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import androidx.annotation.MenuRes
import androidx.appcompat.view.SupportMenuInflater
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnAttach
import androidx.core.view.forEach
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.lifecycle.LifecycleOwner
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.color.MaterialColors
import com.google.android.material.search.SearchBar
import com.squareup.picasso.Picasso
import org.koin.core.component.KoinScopeComponent
import org.koin.core.component.inject
import org.koin.core.scope.Scope
import ua.com.radiokot.photoprism.R
import ua.com.radiokot.photoprism.di.DI_SCOPE_SESSION
import ua.com.radiokot.photoprism.extension.barsAndCutout
import ua.com.radiokot.photoprism.extension.kLogger
import ua.com.radiokot.photoprism.extension.setThrottleOnClickListener
import ua.com.radiokot.photoprism.extension.subscribe
import ua.com.radiokot.photoprism.features.gallery.search.logic.TvDetector
import ua.com.radiokot.photoprism.features.gallery.search.view.model.AppliedGallerySearch
import ua.com.radiokot.photoprism.features.gallery.search.view.model.GallerySearchViewModel

/**
 * A view binding gallery search and [SearchBar].
 *
 * With no search applied and the search page closed, the bar looks like a plain top bar:
 * the menu button, the app name in the middle and the account button.
 * Otherwise, it looks like a search field.
 */
class GallerySearchBarView(
    private val viewModel: GallerySearchViewModel,
    @MenuRes
    private val menuRes: Int,
    lifecycleOwner: LifecycleOwner,
    private val onAccountClicked: () -> Unit = {},
) : LifecycleOwner by lifecycleOwner, KoinScopeComponent {
    override val scope: Scope
        get() = getKoin().getScope(DI_SCOPE_SESSION)

    private val log = kLogger("GallerySearchBarView")

    private lateinit var searchBar: SearchBar
    private val menuItems = mutableMapOf<Int, MenuItem>()
    private val picasso: Picasso by inject()
    private val tvDetector: TvDetector by inject()
    private lateinit var searchSummaryFactory: AppliedGallerySearchSummaryFactory
    private var viewToFocusDown: View? = null
    private var viewToFocusLeft: View? = null
    private var currentState: GallerySearchViewModel.State? = null
    private var onMenuClicked: (() -> Unit)? = null
    private var onBackClicked: (() -> Unit)? = null
    private var defaultTextSizePx = 0f
    private var defaultHintTextColors: ColorStateList? = null
    private var titleTextColor = 0

    /**
     * Whether the search page is shown under the bar,
     * which then looks like a search field with the back button.
     */
    var isSearchPageShown = false
        set(value) {
            field = value
            updateAppearance()
        }

    /**
     * Whether the bar looks like a plain top bar.
     */
    private val isIdle: Boolean
        get() = !isSearchPageShown && when (val state = currentState) {
            null,
            GallerySearchViewModel.State.NoSearch ->
                true

            is GallerySearchViewModel.State.Configuring ->
                state.alreadyAppliedSearch == null

            is GallerySearchViewModel.State.Applied ->
                false
        }

    fun init(
        searchBar: SearchBar,
    ) {
        this.searchBar = searchBar
        this.searchSummaryFactory = AppliedGallerySearchSummaryFactory(
            picasso = picasso,
            viewModel = viewModel,
        )

        initBar()

        subscribeToState()
    }

    private fun initBar() = with(searchBar) {
        ViewCompat.setOnApplyWindowInsetsListener(this.parent as AppBarLayout) { view, insets ->
            val safeContent = insets.barsAndCutout()
            view.updatePadding(
                top = safeContent.top,
                left = safeContent.left,
                right = safeContent.right,
            )
            WindowInsetsCompat.CONSUMED
        }

        // An opaque app bar, so the list scrolling under it doesn't show through
        // the top bar and the status bar. With Material 1.14 it is transparent
        // around a search bar, so the color is set again once attached.
        val appBarLayout = parent as AppBarLayout
        val appBarColor = MaterialColors.getColor(
            this,
            com.google.android.material.R.attr.colorSurface,
        )
        appBarLayout.setBackgroundColor(appBarColor)
        appBarLayout.doOnAttach {
            appBarLayout.setBackgroundColor(appBarColor)
        }

        textView.ellipsize = TextUtils.TruncateAt.END
        // The text spans the bar so it can be centered.
        textView.updateLayoutParams {
            width = ViewGroup.LayoutParams.MATCH_PARENT
        }
        defaultTextSizePx = textView.textSize
        defaultHintTextColors = textView.hintTextColors
        titleTextColor = MaterialColors.getColor(
            this,
            com.google.android.material.R.attr.colorOnSurface,
        )

        // Override the default bar click listener
        // to make the ViewModel in charge of the state.
        // The plain top bar is not clickable, the search starts from the search page.
        post {
            setThrottleOnClickListener {
                if (!isIdle) {
                    viewModel.onSearchSummaryClicked()
                }
            }
        }

        // Important. The external inflater is used to avoid setting SearchBar.menuResId
        // Otherwise, this ding-dong tries to animate the menu which makes
        // all the items visible during the animation 🤦🏻‍
        @SuppressLint("RestrictedApi")
        SupportMenuInflater(context).inflate(menuRes, searchBar.menu)
        searchBar.menu.forEach { item ->
            menuItems[item.itemId] = item
        }
        searchBar.setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                R.id.reset_search ->
                    viewModel.onResetClicked()

                R.id.add_search_bookmark ->
                    viewModel.onAddBookmarkClicked()

                R.id.edit_search_bookmark ->
                    viewModel.onEditBookmarkClicked()

                R.id.account ->
                    onAccountClicked()
            }
            true
        }

        searchBar.setOnKeyListener { _, keyCode, event ->
            if (event.action == KeyEvent.ACTION_DOWN) {
                when (keyCode) {
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        viewToFocusLeft?.requestFocus()
                        return@setOnKeyListener true
                    }

                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        viewToFocusDown?.requestFocus()
                        return@setOnKeyListener true
                    }
                }
            }
            false
        }

        // Important for focusing the bar on an emulator.
        searchBar.isFocusableInTouchMode = tvDetector.isRunningOnTv

        updateAppearance()
    }

    private fun updateAppearance() = with(searchBar) {
        val idle = isIdle

        setHint(
            if (idle)
                R.string.app_name
            else
                R.string.search_the_library
        )

        if (idle) {
            textView.gravity = Gravity.CENTER
            textView.setTextSize(TypedValue.COMPLEX_UNIT_SP, IDLE_TITLE_TEXT_SIZE_SP)
            textView.setHintTextColor(titleTextColor)
        } else {
            textView.gravity = Gravity.START or Gravity.CENTER_VERTICAL
            textView.setTextSize(TypedValue.COMPLEX_UNIT_PX, defaultTextSizePx)
            defaultHintTextColors?.also { textView.setHintTextColor(it) }
        }

        // The plain top bar has no field background.
        background?.alpha = if (idle) 0 else 255

        if (isSearchPageShown) {
            navigationIcon = ContextCompat.getDrawable(context, R.drawable.ic_arrow_back)
            setNavigationContentDescription(R.string.back)
            setNavigationOnClickListener { onBackClicked?.invoke() }
        } else if (onMenuClicked != null) {
            navigationIcon = ContextCompat.getDrawable(context, R.drawable.ic_menu)
            setNavigationContentDescription(R.string.menu)
            setNavigationOnClickListener { onMenuClicked?.invoke() }
        }

        menuItems[R.id.account]?.isVisible =
            idle && !tvDetector.isRunningOnTv
    }

    private fun subscribeToState() = viewModel.state.subscribe(this) { state ->
        log.debug {
            "subscribeToState(): received_new_state:" +
                    "\nstate=$state"
        }

        currentState = state

        // Override logic of the SearchBar text.
        searchBar.post {
            searchBar.setText(
                when (state) {
                    is GallerySearchViewModel.State.Applied ->
                        searchSummaryFactory.getSummary(
                            search = state.search,
                            textView = searchBar.textView,
                        )

                    is GallerySearchViewModel.State.Configuring ->
                        if (state.alreadyAppliedSearch != null)
                            searchSummaryFactory.getSummary(
                                search = state.alreadyAppliedSearch,
                                textView = searchBar.textView,
                            )
                        else
                            null

                    GallerySearchViewModel.State.NoSearch ->
                        null
                }
            )
        }

        menuItems[R.id.reset_search]?.isVisible =
            state is GallerySearchViewModel.State.Applied

        menuItems[R.id.add_search_bookmark]?.isVisible =
            state is GallerySearchViewModel.State.Applied
                    && state.search !is AppliedGallerySearch.Bookmarked

        menuItems[R.id.edit_search_bookmark]?.isVisible =
            state is GallerySearchViewModel.State.Applied
                    && state.search is AppliedGallerySearch.Bookmarked

        updateAppearance()

        log.debug {
            "subscribeToState(): handled_new_state:" +
                    "\nstate=$state"
        }
    }

    /**
     * Sets the actions of the navigation button:
     * the menu one on the plain top bar and the back one on the search page.
     */
    fun setNavigation(
        onMenuClicked: () -> Unit,
        onBackClicked: () -> Unit,
    ) {
        this.onMenuClicked = onMenuClicked
        this.onBackClicked = onBackClicked
        updateAppearance()
    }

    fun setFocusDownView(view: View) {
        this.viewToFocusDown = view
    }

    fun setFocusLeftView(view: View) {
        this.viewToFocusLeft = view
    }

    private companion object {
        private const val IDLE_TITLE_TEXT_SIZE_SP = 22f
    }
}
