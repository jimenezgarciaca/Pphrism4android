package ua.com.radiokot.photoprism.features.gallery.view

import android.view.Menu
import android.view.MenuItem
import android.view.View
import androidx.activity.OnBackPressedCallback
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.navigationrail.NavigationRailView
import ua.com.radiokot.photoprism.R
import ua.com.radiokot.photoprism.databinding.ListItemGalleryCollectionEntryBinding
import ua.com.radiokot.photoprism.databinding.ViewGalleryCollectionsBinding
import ua.com.radiokot.photoprism.extension.barsAndCutout
import ua.com.radiokot.photoprism.features.gallery.view.model.GalleryViewModel
import com.google.android.material.appbar.AppBarLayout
import ua.com.radiokot.photoprism.databinding.ViewGallerySearchHomeBinding

class GalleryNavigationView(
    private val viewModel: GalleryViewModel,
) {
    private var onBackPressed: (() -> Unit)? = null
    private var showPhotos: (() -> Unit)? = null
    val backPressedCallback: OnBackPressedCallback =
        object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() {
                onBackPressed?.invoke()
            }
        }

    /**
     * Phone layout: bottom navigation with Photos, Collections and Search.
     * Collections is a page shown over the gallery.
     * Search is a page shown under the search bar, which stays on top.
     */
    fun initWithBottomNavigation(
        bottomNavigation: BottomNavigationView,
        contentLayout: View,
        appBarLayout: AppBarLayout,
        collections: ViewGalleryCollectionsBinding,
        searchHome: ViewGallerySearchHomeBinding,
        onSearchHomeShown: () -> Unit,
        onPhotosReselected: () -> Unit,
    ) {
        initCollections(collections)

        fun showPage(
            isCollectionsVisible: Boolean,
            isSearchHomeVisible: Boolean,
        ) {
            collections.root.isVisible = isCollectionsVisible
            searchHome.root.isVisible = isSearchHomeVisible
            backPressedCallback.isEnabled = isCollectionsVisible || isSearchHomeVisible
        }

        showPhotos = {
            showPage(isCollectionsVisible = false, isSearchHomeVisible = false)
            bottomNavigation.menu.findItem(R.id.photos_tab).isChecked = true
        }
        onBackPressed = showPhotos

        bottomNavigation.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.photos_tab -> {
                    showPage(isCollectionsVisible = false, isSearchHomeVisible = false)
                    true
                }

                R.id.collections_tab -> {
                    showPage(isCollectionsVisible = true, isSearchHomeVisible = false)
                    true
                }

                R.id.search_tab -> {
                    // The search bar is on top of the page, it must be fully shown.
                    appBarLayout.setExpanded(true, false)
                    showPage(isCollectionsVisible = false, isSearchHomeVisible = true)
                    onSearchHomeShown()
                    true
                }

                else ->
                    false
            }
        }

        bottomNavigation.setOnItemReselectedListener { item ->
            if (item.itemId == R.id.photos_tab) {
                onPhotosReselected()
            }
        }

        // The bottom navigation takes care of the bottom system bar,
        // so the content above it must not reserve space for it.
        ViewCompat.setOnApplyWindowInsetsListener(contentLayout) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val navigationBars = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            WindowInsetsCompat.Builder(insets)
                .setInsets(
                    WindowInsetsCompat.Type.systemBars(),
                    Insets.of(systemBars.left, systemBars.top, systemBars.right, 0)
                )
                .setInsets(
                    WindowInsetsCompat.Type.navigationBars(),
                    Insets.of(navigationBars.left, navigationBars.top, navigationBars.right, 0)
                )
                .build()
        }

        // Scrolling these pages must not collapse the search bar,
        // which reacts to nested scrolling in the coordinator layout.
        ViewCompat.setNestedScrollingEnabled(collections.root, false)
        ViewCompat.setNestedScrollingEnabled(searchHome.root, false)

        // The search page starts under the app bar, which includes the status bar.
        appBarLayout.addOnLayoutChangeListener { appBar, _, _, _, _, _, _, _, _ ->
            if (searchHome.root.paddingTop != appBar.bottom) {
                searchHome.root.updatePadding(top = appBar.bottom)
            }
        }

        ViewCompat.setOnApplyWindowInsetsListener(collections.root) { view, insets ->
            val safeContent = insets.barsAndCutout()
            view.updatePadding(
                top = safeContent.top,
                left = safeContent.left,
                right = safeContent.right,
            )
            insets
        }
    }

    /**
     * Shows the photos, closing the Collections or Search page if open.
     */
    fun showPhotosTab() {
        showPhotos?.invoke()
    }

    fun initWithRail(
        navigationRail: NavigationRailView,
    ) {
        initMenu(
            navigationMenu = navigationRail.menu,
        )
    }

    private fun initCollections(collections: ViewGalleryCollectionsBinding) = with(collections) {
        fun ListItemGalleryCollectionEntryBinding.bind(
            @DrawableRes iconRes: Int,
            @StringRes titleRes: Int,
            isVisible: Boolean = true,
            onClicked: () -> Unit,
        ) {
            root.isVisible = isVisible
            iconImageView.setImageResource(iconRes)
            titleTextView.setText(titleRes)
            root.setOnClickListener { onClicked() }
        }

        peopleEntry.bind(
            iconRes = R.drawable.ic_account,
            titleRes = R.string.people,
            onClicked = viewModel::onPeopleClicked,
        )
        albumsEntry.bind(
            iconRes = R.drawable.ic_album,
            titleRes = R.string.albums,
            onClicked = viewModel::onAlbumsClicked,
        )
        favoritesEntry.bind(
            iconRes = R.drawable.ic_favorite,
            titleRes = R.string.favorites,
            onClicked = viewModel::onFavoritesClicked,
        )
        videosEntry.bind(
            iconRes = R.drawable.ic_video,
            titleRes = R.string.videos,
            onClicked = viewModel::onVideosClicked,
        )
        archiveEntry.bind(
            iconRes = R.drawable.ic_archive,
            titleRes = R.string.archive_collection,
            onClicked = viewModel::onArchiveClicked,
        )
        placesEntry.bind(
            iconRes = R.drawable.ic_map,
            titleRes = R.string.map,
            isVisible = viewModel.canSeePlaces,
            onClicked = viewModel::onPlacesClicked,
        )
        calendarEntry.bind(
            iconRes = R.drawable.ic_calendar,
            titleRes = R.string.calendar,
            onClicked = viewModel::onCalendarClicked,
        )
        labelsEntry.bind(
            iconRes = R.drawable.ic_label,
            titleRes = R.string.labels,
            onClicked = viewModel::onLabelsClicked,
        )
        foldersEntry.bind(
            iconRes = R.drawable.ic_folder,
            titleRes = R.string.folders,
            onClicked = viewModel::onFoldersClicked,
        )
        preferencesEntry.bind(
            iconRes = R.drawable.ic_gear,
            titleRes = R.string.preferences,
            onClicked = viewModel::onPreferencesClicked,
        )
    }

    private fun initMenu(
        navigationMenu: Menu,
        onItemClicked: () -> Unit = {},
    ) {
        fun getClickListener(extraAction: () -> Any) = MenuItem.OnMenuItemClickListener {
            extraAction()
            onItemClicked()
            true
        }

        navigationMenu.findItem(R.id.albums)
            .setOnMenuItemClickListener(getClickListener(viewModel::onAlbumsClicked))

        navigationMenu.findItem(R.id.favorites)
            .setOnMenuItemClickListener(getClickListener(viewModel::onFavoritesClicked))

        with(navigationMenu.findItem(R.id.places)) {
            isVisible = viewModel.canSeePlaces
            setOnMenuItemClickListener(getClickListener(viewModel::onPlacesClicked))
        }

        navigationMenu.findItem(R.id.calendar)
            .setOnMenuItemClickListener(getClickListener(viewModel::onCalendarClicked))

        navigationMenu.findItem(R.id.labels)
            .setOnMenuItemClickListener(getClickListener(viewModel::onLabelsClicked))

        navigationMenu.findItem(R.id.folders)
            .setOnMenuItemClickListener(getClickListener(viewModel::onFoldersClicked))

        navigationMenu.findItem(R.id.preferences)
            .setOnMenuItemClickListener(getClickListener(viewModel::onPreferencesClicked))
    }
}
