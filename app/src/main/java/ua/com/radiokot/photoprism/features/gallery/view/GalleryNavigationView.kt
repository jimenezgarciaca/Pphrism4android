package ua.com.radiokot.photoprism.features.gallery.view

import android.view.Menu
import android.view.View
import androidx.activity.OnBackPressedCallback
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.drawerlayout.widget.DrawerLayout
import androidx.drawerlayout.widget.DrawerLayout.SimpleDrawerListener
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.navigation.NavigationView
import ua.com.radiokot.photoprism.R
import ua.com.radiokot.photoprism.databinding.ViewGallerySearchHomeBinding
import ua.com.radiokot.photoprism.extension.barsAndCutout
import ua.com.radiokot.photoprism.features.gallery.search.view.GallerySearchBarView
import ua.com.radiokot.photoprism.features.gallery.view.model.GalleryViewModel

/**
 * Navigation of the gallery: the side menu with the photos and the collections,
 * opened from the top bar, and the search page shown under the search bar.
 */
class GalleryNavigationView(
    private val viewModel: GalleryViewModel,
) {
    private var isDrawerSignificantlyOpen = false
    private var closeDrawer: (() -> Unit)? = null
    private var setSearchPageVisible: ((Boolean) -> Unit)? = null

    var isSearchPageVisible = false
        private set

    val backPressedCallback: OnBackPressedCallback =
        object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() {
                if (isDrawerSignificantlyOpen) {
                    closeDrawer?.invoke()
                } else {
                    setSearchPageVisible?.invoke(false)
                }
            }
        }

    fun initWithDrawer(
        drawerLayout: DrawerLayout,
        navigationView: NavigationView,
        searchBarView: GallerySearchBarView,
        appBarLayout: AppBarLayout,
        searchPage: ViewGallerySearchHomeBinding,
        onSearchPageVisibilityChanged: (isVisible: Boolean) -> Unit,
        onPhotosClicked: () -> Unit,
    ) {
        setSearchPageVisible = { isVisible ->
            if (isVisible) {
                // The search bar is on top of the page, it must be fully shown.
                appBarLayout.setExpanded(true, false)
            }
            searchPage.root.isVisible = isVisible
            searchBarView.isSearchPageShown = isVisible
            isSearchPageVisible = isVisible
            updateBackPressedCallback()
            onSearchPageVisibilityChanged(isVisible)
        }

        initMenu(
            navigationMenu = navigationView.menu,
            onItemClicked = drawerLayout::close,
        )
        navigationView.menu.findItem(R.id.all).setOnMenuItemClickListener {
            showPhotos()
            onPhotosClicked()
            drawerLayout.close()
            true
        }

        searchBarView.setNavigation(
            onMenuClicked = {
                drawerLayout.openDrawer(navigationView, true)
            },
            onBackClicked = ::showPhotos,
        )

        // Close the drawer on back press
        // if a significant part of it is visible.
        closeDrawer = drawerLayout::closeDrawers
        drawerLayout.addDrawerListener(object : SimpleDrawerListener() {
            override fun onDrawerSlide(drawerView: View, slideOffset: Float) {
                isDrawerSignificantlyOpen = slideOffset >= 0.4f
                updateBackPressedCallback()
            }
        })

        ViewCompat.setOnApplyWindowInsetsListener(navigationView) { _, insets ->
            val safeContent = insets.barsAndCutout()
            navigationView.updatePadding(
                top = safeContent.top,
                left = safeContent.left,
                bottom = safeContent.bottom,
            )
            WindowInsetsCompat.CONSUMED
        }

        // Scrolling the search page must not collapse the search bar,
        // which reacts to nested scrolling in the coordinator layout.
        ViewCompat.setNestedScrollingEnabled(searchPage.root, false)

        // The search page starts under the app bar, which includes the status bar.
        appBarLayout.addOnLayoutChangeListener { appBar, _, _, _, _, _, _, _, _ ->
            if (searchPage.root.paddingTop != appBar.bottom) {
                searchPage.root.updatePadding(top = appBar.bottom)
            }
        }
    }

    /**
     * Shows the search page under the search bar.
     */
    fun showSearchPage() {
        setSearchPageVisible?.invoke(true)
    }

    /**
     * Shows the photos, closing the search page if open.
     */
    fun showPhotos() {
        setSearchPageVisible?.invoke(false)
    }

    private fun updateBackPressedCallback() {
        backPressedCallback.isEnabled = isDrawerSignificantlyOpen || isSearchPageVisible
    }

    private fun initMenu(
        navigationMenu: Menu,
        onItemClicked: () -> Unit,
    ) {
        fun bind(
            itemId: Int,
            isVisible: Boolean = true,
            onClicked: () -> Unit,
        ) = with(navigationMenu.findItem(itemId)) {
            this.isVisible = isVisible
            setOnMenuItemClickListener {
                onClicked()
                onItemClicked()
                true
            }
        }

        bind(R.id.archive, onClicked = viewModel::onArchiveClicked)
        bind(R.id.people, onClicked = viewModel::onPeopleClicked)
        bind(R.id.albums, onClicked = viewModel::onAlbumsClicked)
        bind(R.id.favorites, onClicked = viewModel::onFavoritesClicked)
        bind(R.id.videos, onClicked = viewModel::onVideosClicked)
        bind(R.id.places, isVisible = viewModel.canSeePlaces, onClicked = viewModel::onPlacesClicked)
        bind(R.id.calendar, onClicked = viewModel::onCalendarClicked)
        bind(R.id.labels, onClicked = viewModel::onLabelsClicked)
        bind(R.id.folders, onClicked = viewModel::onFoldersClicked)
        bind(R.id.importt, isVisible = viewModel.canImport, onClicked = viewModel::onImportClicked)
    }
}
