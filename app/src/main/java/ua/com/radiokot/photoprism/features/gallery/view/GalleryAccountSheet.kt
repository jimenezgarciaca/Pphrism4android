package ua.com.radiokot.photoprism.features.gallery.view

import android.content.Context
import android.view.LayoutInflater
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import org.koin.core.component.KoinScopeComponent
import org.koin.core.qualifier._q
import org.koin.core.scope.Scope
import ua.com.radiokot.photoprism.R
import ua.com.radiokot.photoprism.base.data.storage.ObjectPersistence
import ua.com.radiokot.photoprism.databinding.DialogGalleryAccountBinding
import ua.com.radiokot.photoprism.databinding.ListItemGalleryCollectionEntryBinding
import ua.com.radiokot.photoprism.di.DI_SCOPE_SESSION
import ua.com.radiokot.photoprism.env.data.model.EnvAuth
import ua.com.radiokot.photoprism.env.data.model.EnvSession

/**
 * The sheet opened from the account button of the gallery:
 * the connected library, the preferences and the disconnection.
 */
class GalleryAccountSheet(
    private val context: Context,
    private val onPreferencesClicked: () -> Unit,
    private val onDisconnectConfirmed: () -> Unit,
) : KoinScopeComponent {
    override val scope: Scope
        get() = getKoin().getScope(DI_SCOPE_SESSION)

    fun show() {
        val dialog = BottomSheetDialog(context)
        val view = DialogGalleryAccountBinding.inflate(LayoutInflater.from(context))

        val session = scope.get<EnvSession>()
        val auth = scope
            .getOrNull<ObjectPersistence<EnvAuth>>(_q<EnvAuth>())
            ?.loadItem()

        view.userNameTextView.text =
            (auth as? EnvAuth.Credentials)?.username
                ?: context.getString(R.string.public_access)
        view.libraryUrlTextView.text =
            session.envConnectionParams.rootUrl.toString()

        view.preferencesEntry.bind(
            iconRes = R.drawable.ic_gear,
            titleRes = R.string.preferences,
        ) {
            dialog.dismiss()
            onPreferencesClicked()
        }

        view.disconnectEntry.bind(
            iconRes = R.drawable.ic_logout,
            titleRes = R.string.disconnect_from_library,
        ) {
            dialog.dismiss()
            confirmDisconnection()
        }

        dialog.setContentView(view.root)
        dialog.show()
    }

    private fun confirmDisconnection() {
        MaterialAlertDialogBuilder(context)
            .setMessage(R.string.disconnect_from_library_confirmation)
            .setPositiveButton(R.string.disconnect_from_library) { _, _ ->
                onDisconnectConfirmed()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun ListItemGalleryCollectionEntryBinding.bind(
        iconRes: Int,
        titleRes: Int,
        onClicked: () -> Unit,
    ) {
        iconImageView.setImageResource(iconRes)
        titleTextView.setText(titleRes)
        root.setOnClickListener { onClicked() }
    }
}
