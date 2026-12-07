package ua.com.radiokot.photoprism.view

import android.content.Context
import android.util.AttributeSet
import android.view.View
import androidx.coordinatorlayout.widget.CoordinatorLayout
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.color.MaterialColors
import com.google.android.material.search.SearchBar

/**
 * A [SearchBar.ScrollingViewBehavior] that keeps the app bar opaque.
 *
 * The original behavior makes the app bar transparent the first time it is laid out,
 * so the list scrolling under the bar shows through the title and the status bar.
 */
class OpaqueSearchBarScrollingViewBehavior(
    context: Context,
    attrs: AttributeSet?,
) : SearchBar.ScrollingViewBehavior(context, attrs) {

    private var isAppBarColorSet = false

    override fun onDependentViewChanged(
        parent: CoordinatorLayout,
        child: View,
        dependency: View,
    ): Boolean {
        val changed = super.onDependentViewChanged(parent, child, dependency)

        if (!isAppBarColorSet && dependency is AppBarLayout) {
            isAppBarColorSet = true
            dependency.setBackgroundColor(
                MaterialColors.getColor(
                    dependency,
                    com.google.android.material.R.attr.colorSurface,
                )
            )
        }

        return changed
    }
}
