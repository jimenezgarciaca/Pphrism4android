package ua.com.radiokot.photoprism.features.albums.logic

import io.reactivex.rxjava3.core.Single
import io.reactivex.rxjava3.schedulers.Schedulers
import java.util.concurrent.ConcurrentHashMap
import ua.com.radiokot.photoprism.api.photos.service.PhotoPrismPhotosService
import ua.com.radiokot.photoprism.extension.kLogger
import ua.com.radiokot.photoprism.extension.toSingle

/**
 * Loads the first thumbnails and the number of photos of a month (or any search query),
 * caching the result.
 *
 * PhotoPrism doesn't return the total number of search results,
 * and its album photo count is always 0 for months.
 * So the photos are counted with the lightweight primary file search:
 * one page, then, for bigger months, single-item probes doubling the offset
 * followed by a binary search.
 */
class MonthPreviewLoader(
    private val photoPrismPhotosService: PhotoPrismPhotosService,
) {
    private val log = kLogger("MonthPreviewLoader")
    private val cache = ConcurrentHashMap<String, Single<MonthPreview>>()

    class MonthPreview(
        val thumbnailHashes: List<String>,
        val count: Int,
        /**
         * Whether there are more photos than [count], which is then the counting limit.
         */
        val isCountLimited: Boolean,
    )

    /**
     * @param query PhotoPrism search query of the month.
     */
    fun get(query: String): Single<MonthPreview> =
        cache.getOrPut(query) {
            load(query)
                .doOnError { cache.remove(query) }
                .cache()
        }

    fun invalidate() {
        cache.clear()
    }

    private fun load(query: String): Single<MonthPreview> = {
        val firstPage = photoPrismPhotosService.getPrimaryFiles(
            count = FIRST_PAGE_SIZE,
            offset = 0,
            q = query,
        )

        val (count, isCountLimited) =
            if (firstPage.size < FIRST_PAGE_SIZE)
                firstPage.size to false
            else
                countKnowingAtLeast(query, FIRST_PAGE_SIZE)

        log.debug {
            "load(): loaded:" +
                    "\nquery=$query," +
                    "\ncount=$count," +
                    "\nisCountLimited=$isCountLimited"
        }

        MonthPreview(
            thumbnailHashes = firstPage
                .take(THUMBNAIL_COUNT)
                .map { it.hash },
            count = count,
            isCountLimited = isCountLimited,
        )
    }
        .toSingle()
        .subscribeOn(Schedulers.io())

    private fun countKnowingAtLeast(
        query: String,
        knownMinCount: Int,
    ): Pair<Int, Boolean> {
        fun hasPhotoAt(index: Int): Boolean =
            photoPrismPhotosService.getPrimaryFiles(
                count = 1,
                offset = index,
                q = query,
            ).isNotEmpty()

        // The count is at least low and less than high.
        var low = knownMinCount
        var high = knownMinCount * 2
        while (hasPhotoAt(high - 1)) {
            low = high
            if (high >= MAX_COUNT) {
                return low to true
            }
            high *= 2
        }

        // Find the biggest count in [low, high - 1].
        var top = high - 1
        while (low < top) {
            val middle = (low + top + 1) / 2
            if (hasPhotoAt(middle - 1)) {
                low = middle
            } else {
                top = middle - 1
            }
        }

        return low to false
    }

    companion object {
        /**
         * How many thumbnails a preview has.
         */
        const val THUMBNAIL_COUNT = 6
        private const val FIRST_PAGE_SIZE = 50
        private const val MAX_COUNT = 50_000
    }
}
