package ua.com.radiokot.photoprism.features.gallery.view

import androidx.core.view.isVisible
import androidx.lifecycle.LifecycleOwner
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.mikepenz.fastadapter.FastAdapter
import com.mikepenz.fastadapter.adapters.ItemAdapter
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers
import io.reactivex.rxjava3.kotlin.subscribeBy
import org.koin.core.component.KoinScopeComponent
import org.koin.core.component.inject
import org.koin.core.scope.Scope
import ua.com.radiokot.photoprism.R
import ua.com.radiokot.photoprism.databinding.ViewGallerySearchHomeBinding
import ua.com.radiokot.photoprism.di.DI_SCOPE_SESSION
import ua.com.radiokot.photoprism.extension.autoDispose
import ua.com.radiokot.photoprism.extension.kLogger
import ua.com.radiokot.photoprism.extension.subscribe
import ua.com.radiokot.photoprism.features.gallery.logic.MediaPreviewUrlFactory
import ua.com.radiokot.photoprism.features.gallery.view.model.GalleryViewModel
import ua.com.radiokot.photoprism.features.labels.data.storage.LabelsRepository
import ua.com.radiokot.photoprism.features.labels.view.model.LabelListItem
import ua.com.radiokot.photoprism.features.people.data.storage.PeopleRepository
import ua.com.radiokot.photoprism.features.people.view.model.SelectablePersonListItem

/**
 * The search page, opened with the search button: people, places and categories to browse.
 * The search bar stays on top of it to type a query or set filters.
 */
class GallerySearchHomeView(
    private val viewModel: GalleryViewModel,
    private val lifecycleOwner: LifecycleOwner,
) : KoinScopeComponent {
    override val scope: Scope
        get() = getKoin().getScope(DI_SCOPE_SESSION)

    private val log = kLogger("GallerySearchHomeView")
    private val peopleRepository: PeopleRepository by inject()
    private val labelsRepositoryFactory: LabelsRepository.Factory by inject()
    private val previewUrlFactory: MediaPreviewUrlFactory by inject()
    private val peopleAdapter = ItemAdapter<SelectablePersonListItem>()
    private val labelsAdapter = ItemAdapter<LabelListItem>()
    private var isDataLoaded = false
    private lateinit var view: ViewGallerySearchHomeBinding

    fun init(view: ViewGallerySearchHomeBinding) {
        this.view = view

        with(view.peopleRowRecyclerView) {
            layoutManager = LinearLayoutManager(context, RecyclerView.HORIZONTAL, false)
            adapter = FastAdapter.with(peopleAdapter).apply {
                onClickListener = { _, _, item: SelectablePersonListItem, _ ->
                    item.source?.also(viewModel::onSearchHomePersonClicked)
                    true
                }
            }
        }

        with(view.labelsRowRecyclerView) {
            layoutManager = LinearLayoutManager(context, RecyclerView.HORIZONTAL, false)
            adapter = FastAdapter.with(labelsAdapter).apply {
                onClickListener = { _, _, item: LabelListItem, _ ->
                    item.source?.also(viewModel::onSearchHomeLabelClicked)
                    true
                }
            }
        }

        view.peopleSeeAllButton.setOnClickListener {
            viewModel.onPeopleClicked()
        }

        view.labelsSeeAllButton.setOnClickListener {
            viewModel.onLabelsClicked()
        }

        view.placesSectionLayout.isVisible = viewModel.canSeePlaces
        with(view.placesEntry) {
            iconImageView.setImageResource(R.drawable.ic_map)
            titleTextView.setText(R.string.map)
            root.setOnClickListener {
                viewModel.onPlacesClicked()
            }
        }
    }

    /**
     * Loads the people and the categories the first time the page is shown,
     * to avoid the requests if the page is never opened.
     */
    fun onShown() {
        if (isDataLoaded) {
            return
        }
        isDataLoaded = true

        log.debug {
            "onShown(): loading_data"
        }

        peopleRepository.items
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe(lifecycleOwner) { people ->
                // Named people first, as faces without names are hard to tell apart.
                val namedPeople = people.filter { it.hasName }
                val shownPeople = namedPeople.ifEmpty { people }
                    .take(MAX_ITEMS_IN_ROW)

                peopleAdapter.setNewList(
                    shownPeople.map { person ->
                        SelectablePersonListItem(
                            source = person,
                            isPersonSelected = false,
                            isNameShown = true,
                            previewUrlFactory = previewUrlFactory,
                        )
                    }
                )
                view.peopleSectionLayout.isVisible = shownPeople.isNotEmpty()
            }

        peopleRepository.updateIfNotFresh()
            .subscribeBy(
                onError = { error ->
                    log.error(error) {
                        "onShown(): failed_loading_people"
                    }
                }
            )
            .autoDispose(lifecycleOwner)

        val labelsRepository = labelsRepositoryFactory.get(isAllLabels = false)

        labelsRepository.items
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe(lifecycleOwner) { labels ->
                val shownLabels = labels.take(MAX_ITEMS_IN_ROW)

                labelsAdapter.setNewList(
                    shownLabels.map { label ->
                        LabelListItem(
                            source = label,
                            previewUrlFactory = previewUrlFactory,
                        )
                    }
                )
                view.labelsSectionLayout.isVisible = shownLabels.isNotEmpty()
            }

        labelsRepository.updateIfNotFresh()
            .subscribeBy(
                onError = { error ->
                    log.error(error) {
                        "onShown(): failed_loading_labels"
                    }
                }
            )
            .autoDispose(lifecycleOwner)
    }

    private companion object {
        private const val MAX_ITEMS_IN_ROW = 20
    }
}
