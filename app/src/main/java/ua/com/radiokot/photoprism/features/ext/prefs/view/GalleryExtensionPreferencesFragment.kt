package ua.com.radiokot.photoprism.features.ext.prefs.view

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.text.format.DateUtils
import android.view.View
import androidx.activity.result.ActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.preference.EditTextPreference
import androidx.preference.MaterialPreferenceDialogDisplay
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceFragmentCompat.OnPreferenceDisplayDialogCallback
import androidx.preference.SwitchPreferenceCompat
import org.koin.android.ext.android.getKoin
import org.koin.android.ext.android.inject
import org.koin.android.scope.AndroidScopeComponent
import org.koin.androidx.scope.createFragmentScope
import org.koin.core.qualifier._q
import org.koin.core.scope.Scope
import ua.com.radiokot.photoprism.R
import ua.com.radiokot.photoprism.base.data.storage.ObjectPersistence
import ua.com.radiokot.photoprism.di.DI_SCOPE_SESSION
import ua.com.radiokot.photoprism.featureflags.extension.hasMemoriesExtension
import ua.com.radiokot.photoprism.featureflags.logic.FeatureFlags
import ua.com.radiokot.photoprism.features.ext.memories.data.storage.MemoriesPreferences
import ua.com.radiokot.photoprism.features.ext.memories.logic.UpdateMemoriesNowUseCase
import ua.com.radiokot.photoprism.features.ext.memories.logic.UpdateMemoriesWorker
import ua.com.radiokot.photoprism.features.ext.memories.view.MemoriesNotificationsManager
import ua.com.radiokot.photoprism.features.people.view.PeopleSelectionActivity
import ua.com.radiokot.photoprism.features.prefs.extension.bindToSubject
import ua.com.radiokot.photoprism.features.prefs.extension.requirePreference


// When renaming or moving this fragment,
// make sure to manually update the preference "fragment" value in preferences.xml.
class GalleryExtensionPreferencesFragment :
    PreferenceFragmentCompat(),
    AndroidScopeComponent,
    OnPreferenceDisplayDialogCallback by MaterialPreferenceDialogDisplay() {

    override val scope: Scope by lazy {
        getKoin().getScope(DI_SCOPE_SESSION)
            .apply { linkTo(createFragmentScope()) }
    }

    private val featureFlags: FeatureFlags by inject()
    private val memoriesNotificationsManager: MemoriesNotificationsManager by inject()
    private val memoriesPreferences: MemoriesPreferences by inject()
    private val updateMemoriesNowUseCase: UpdateMemoriesNowUseCase by inject()
    private val updateStatusPersistence: ObjectPersistence<UpdateMemoriesWorker.Status>
            by inject(_q<UpdateMemoriesWorker.Status>())
    private val peopleToForgetSelectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
        this::onPeopleToForgetSelectionResult
    )

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.extensions_preferences, rootKey)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        initExtensionSpecificPreferences()
    }

    private fun initExtensionSpecificPreferences() = with(preferenceScreen) {
        with(requirePreference(R.string.pk_ext_memories)) {
            isVisible = featureFlags.hasMemoriesExtension
        }

        if (featureFlags.hasMemoriesExtension) {
            with(requirePreference(R.string.pk_ext_memories_enabled)) {
                this as SwitchPreferenceCompat
                bindToSubject(memoriesPreferences.isEnabled, viewLifecycleOwner)
            }

            with(requirePreference(R.string.pk_ext_memories_max_entry_count)) {
                this as EditTextPreference
                text = memoriesPreferences.maxEntriesInMemory.toString()
                summary = text
                setOnBindEditTextListener { editText ->
                    editText.inputType = InputType.TYPE_CLASS_NUMBER
                    editText.filters = arrayOf(InputFilter.LengthFilter(2))
                    editText.setSelection(editText.text.length)
                }
                setOnPreferenceChangeListener { _, newValue ->
                    val newCount = newValue.toString().toIntOrNull() ?: 0
                    if (newCount > 0) {
                        memoriesPreferences.maxEntriesInMemory = newCount
                        text = newCount.toString()
                        summary = text
                        true
                    } else {
                        false
                    }
                }
            }

            with(requirePreference(R.string.pk_ext_memories_people_to_forget)) {
                setOnPreferenceClickListener {
                    openPeopleToForgetSelection()
                    true
                }
                updatePeopleToForgetSummary()
            }

            with(requirePreference(R.string.pk_ext_memories_search_now)) {
                setOnPreferenceClickListener {
                    searchMemoriesNow()
                    true
                }
                updateLastSearchSummary()
            }

            with(requirePreference(R.string.pk_ext_memories_notifications)) {
                setOnPreferenceChangeListener { _, newValue ->
                    if (!memoriesNotificationsManager.areNotificationsEnabled
                        || android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O
                    ) {
                        // Open system settings if the notifications are disabled globally
                        // or the notification channel settings are available (since Oreo).
                        startActivity(memoriesNotificationsManager.getSystemSettingsIntent())
                    } else {
                        memoriesPreferences.areNotificationsEnabled = newValue == true
                        updateMemoriesNotificationsChecked()
                    }
                    false
                }

                updateMemoriesNotificationsChecked()
            }
        }
    }

    private fun openPeopleToForgetSelection() {
        peopleToForgetSelectionLauncher.launch(
            Intent(requireActivity(), PeopleSelectionActivity::class.java)
                .putExtras(
                    PeopleSelectionActivity.getBundle(
                        notSelectedPersonIds = memoriesPreferences.personIdsToForget,
                    )
                )
        )
    }

    private fun onPeopleToForgetSelectionResult(result: ActivityResult) {
        val bundle = result.data?.extras
        if (result.resultCode == Activity.RESULT_OK && bundle != null) {
            memoriesPreferences.personIdsToForget =
                PeopleSelectionActivity.getNotSelectedPersonIds(bundle)
            updatePeopleToForgetSummary()
        }
    }

    private fun updatePeopleToForgetSummary(
    ) = with(preferenceScreen.requirePreference(R.string.pk_ext_memories_people_to_forget)) {
        val hiddenCount = memoriesPreferences.personIdsToForget.size
        summary =
            if (hiddenCount == 0)
                getString(R.string.extension_memories_nobody_hidden)
            else
                getString(R.string.template_extension_memories_people_hidden, hiddenCount)
    }

    private fun searchMemoriesNow() {
        val preference = preferenceScreen.requirePreference(R.string.pk_ext_memories_search_now)
        preference.isSelectable = false
        preference.summary = getString(R.string.extension_memories_searching)

        updateMemoriesNowUseCase().observe(viewLifecycleOwner) { workInfo ->
            if (workInfo?.state?.isFinished == true) {
                preference.isSelectable = true
                updateLastSearchSummary()
            }
        }
    }

    private fun updateLastSearchSummary(
    ) = with(preferenceScreen.requirePreference(R.string.pk_ext_memories_search_now)) {
        val status = updateStatusPersistence.loadItem()
        val searchedAt = status?.lastSearchAtMs?.let { searchAtMs ->
            DateUtils.formatDateTime(
                requireContext(),
                searchAtMs,
                DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH,
            )
        }
        val foundCount = status?.lastFoundCount

        summary = when {
            searchedAt == null ->
                getString(R.string.extension_memories_never_searched)

            foundCount != null ->
                getString(
                    R.string.template_extension_memories_last_search_found,
                    searchedAt,
                    foundCount,
                )

            else ->
                getString(
                    R.string.template_extension_memories_last_search_failed,
                    searchedAt,
                    status?.lastError.orEmpty(),
                )
        }
    }

    override fun onResume() {
        super.onResume()

        updateMemoriesNotificationsChecked()
    }

    private fun updateMemoriesNotificationsChecked(
    ) = with(preferenceScreen.requirePreference(R.string.pk_ext_memories_notifications)) {
        this as SwitchPreferenceCompat
        isChecked = memoriesNotificationsManager.areMemoriesNotificationsEnabled
    }
}
