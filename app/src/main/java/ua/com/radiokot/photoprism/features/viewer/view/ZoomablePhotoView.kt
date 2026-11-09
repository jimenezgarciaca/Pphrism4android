package ua.com.radiokot.photoprism.features.viewer.view

import com.github.chrisbanes.photoview.PhotoView

class ZoomablePhotoView(
    val photoView: PhotoView,
) : ZoomableView {
    // The scale is computed from a matrix, so it may be slightly off 1
    // even when the photo is not zoomed. An exact comparison made
    // the viewer treat such photos as zoomed and ignore swipes.
    override val isZoomed: Boolean
        get() = photoView.scale > ZOOM_SCALE_THRESHOLD

    private companion object {
        private const val ZOOM_SCALE_THRESHOLD = 1.01f
    }

    override fun canPanHorizontally(direction: Int): Boolean = with(photoView) {
        val displayRect = attacher?.displayRect

        if (displayRect == null)
            // Possible due to the attacher nullability.
            false
        else if (direction < 0)
            displayRect.left < left
        else
            displayRect.right > right
    }
}
