package ua.com.radiokot.photoprism.features.albums.view.model

import android.view.View
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import com.mikepenz.fastadapter.FastAdapter
import com.mikepenz.fastadapter.items.AbstractItem
import com.squareup.picasso.Picasso
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers
import io.reactivex.rxjava3.disposables.Disposable
import io.reactivex.rxjava3.kotlin.subscribeBy
import org.koin.core.component.KoinScopeComponent
import org.koin.core.component.inject
import org.koin.core.qualifier.named
import org.koin.core.scope.Scope
import ua.com.radiokot.photoprism.R
import ua.com.radiokot.photoprism.databinding.ListItemMonthPreviewBinding
import ua.com.radiokot.photoprism.databinding.ListItemMonthPreviewTileBinding
import ua.com.radiokot.photoprism.di.DI_SCOPE_SESSION
import ua.com.radiokot.photoprism.di.UTC_MONTH_YEAR_DATE_FORMAT
import ua.com.radiokot.photoprism.extension.capitalized
import ua.com.radiokot.photoprism.extension.hardwareOr565
import ua.com.radiokot.photoprism.extension.kLogger
import ua.com.radiokot.photoprism.features.albums.data.model.Album
import ua.com.radiokot.photoprism.features.albums.logic.MonthPreviewLoader
import ua.com.radiokot.photoprism.features.gallery.data.storage.SimpleGalleryMediaRepository
import ua.com.radiokot.photoprism.features.gallery.logic.MediaPreviewUrlFactory
import java.text.DateFormat

/**
 * A month of the calendar shown the Google Photos way:
 * its name and the first thumbnails, the last of them showing
 * how many more photos the month has.
 *
 * @param onTileClicked called with the thumbnail index and the loaded preview.
 * @param onTitleClicked called when the month name is clicked.
 */
class MonthPreviewListItem(
    val source: Album,
    val repositoryParams: SimpleGalleryMediaRepository.Params,
    private val onTileClicked: (item: MonthPreviewListItem, index: Int, preview: MonthPreviewLoader.MonthPreview) -> Unit,
    private val onTitleClicked: (item: MonthPreviewListItem) -> Unit,
) : AbstractItem<MonthPreviewListItem.ViewHolder>() {

    override val layoutRes: Int =
        R.layout.list_item_month_preview

    override val type: Int =
        R.layout.list_item_month_preview

    override var identifier: Long =
        source.hashCode().toLong()

    override fun getViewHolder(v: View): ViewHolder =
        ViewHolder(v)

    class ViewHolder(itemView: View) :
        FastAdapter.ViewHolder<MonthPreviewListItem>(itemView), KoinScopeComponent {
        override val scope: Scope
            get() = getKoin().getScope(DI_SCOPE_SESSION)

        private val log = kLogger("MonthPreviewListItemVH")
        private val view = ListItemMonthPreviewBinding.bind(itemView)
        private val tiles: List<ListItemMonthPreviewTileBinding> = listOf(
            view.tile0, view.tile1, view.tile2,
            view.tile3, view.tile4, view.tile5,
        )
        private val picasso: Picasso by inject()
        private val previewUrlFactory: MediaPreviewUrlFactory by inject()
        private val monthPreviewLoader: MonthPreviewLoader by inject()
        private val monthYearDateFormat: DateFormat by inject(named(UTC_MONTH_YEAR_DATE_FORMAT))
        private var previewDisposable: Disposable? = null

        override fun bindView(item: MonthPreviewListItem, payloads: List<Any>) {
            view.titleTextView.text =
                monthYearDateFormat.format(item.source.ymdLocalDate).capitalized()
            view.titleTextView.setOnClickListener {
                item.onTitleClicked(item)
            }

            showLoading()

            val query = item.repositoryParams.query
                ?: return

            previewDisposable?.dispose()
            previewDisposable = monthPreviewLoader
                .get(query)
                .observeOn(AndroidSchedulers.mainThread())
                .subscribeBy(
                    onSuccess = { preview ->
                        showPreview(item, preview)
                    },
                    onError = { error ->
                        log.error(error) {
                            "bindView(): failed_loading_preview:" +
                                    "\nalbumUid=${item.source.uid}"
                        }
                    }
                )
        }

        private fun showLoading() {
            view.row0.isVisible = true
            view.row1.isVisible = true
            tiles.forEach { tile ->
                picasso.cancelRequest(tile.imageView)
                tile.root.isInvisible = false
                tile.imageView.setImageDrawable(null)
                tile.moreLayout.isVisible = false
                tile.root.setOnClickListener(null)
                tile.root.isClickable = false
            }
        }

        private fun showPreview(
            item: MonthPreviewListItem,
            preview: MonthPreviewLoader.MonthPreview,
        ) {
            val hashes = preview.thumbnailHashes
            val hasMore = preview.isCountLimited || preview.count > tiles.size
            val sizePx = tiles.first().root.width
                .takeIf { it > 0 }
                ?: DEFAULT_THUMBNAIL_SIZE_PX

            view.row0.isVisible = hashes.isNotEmpty()
            // The second row is only needed for more than 3 photos.
            view.row1.isVisible = hashes.size > 3

            tiles.forEachIndexed { index, tile ->
                val hash = hashes.getOrNull(index)
                // Missing tiles keep their place to keep the others square.
                tile.root.isInvisible = hash == null
                if (hash == null) {
                    return@forEachIndexed
                }

                picasso
                    .load(previewUrlFactory.getThumbnailUrl(hash, sizePx))
                    .hardwareOr565()
                    .fit()
                    .centerCrop()
                    .into(tile.imageView)

                val isMoreTile = hasMore && index == tiles.lastIndex
                tile.moreLayout.isVisible = isMoreTile
                if (isMoreTile) {
                    // The more tile counts the photos not shown before it.
                    val moreCount = preview.count - tiles.lastIndex
                    tile.moreTextView.text =
                        if (preview.isCountLimited)
                            "+${MonthPreviewLoader.MAX_MORE_COUNT}"
                        else
                            moreCount.toString()
                }

                tile.root.setOnClickListener {
                    item.onTileClicked(item, index, preview)
                }
            }
        }

        override fun unbindView(item: MonthPreviewListItem) {
            previewDisposable?.dispose()
            previewDisposable = null
            tiles.forEach { tile ->
                picasso.cancelRequest(tile.imageView)
            }
        }
    }

    private companion object {
        private const val DEFAULT_THUMBNAIL_SIZE_PX = 300
    }
}
