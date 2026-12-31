package ua.com.radiokot.photoprism.features.envconnection.view

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.security.KeyChain
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import androidx.activity.result.ActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers
import io.reactivex.rxjava3.core.Single
import io.reactivex.rxjava3.disposables.Disposable
import io.reactivex.rxjava3.schedulers.Schedulers
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.koin.androidx.viewmodel.ext.android.viewModel
import ua.com.radiokot.photoprism.R
import ua.com.radiokot.photoprism.base.view.BaseActivity
import ua.com.radiokot.photoprism.databinding.ActivityEnvConnectionBinding
import ua.com.radiokot.photoprism.databinding.IncludeEnvConnectionFieldsBinding
import ua.com.radiokot.photoprism.extension.bindTextTwoWay
import ua.com.radiokot.photoprism.extension.kLogger
import ua.com.radiokot.photoprism.extension.subscribe
import ua.com.radiokot.photoprism.features.envconnection.view.model.EnvConnectionViewModel
import ua.com.radiokot.photoprism.features.gallery.view.GalleryActivity
import ua.com.radiokot.photoprism.features.webview.view.WebViewActivity
import ua.com.radiokot.photoprism.util.LocalNetworkPermissionRequester
import ua.com.radiokot.photoprism.util.SoftInputVisibility

class EnvConnectionActivity : BaseActivity() {
    private val log = kLogger("EEnvConnectionActivity")

    private lateinit var view: ActivityEnvConnectionBinding
    private lateinit var fields: IncludeEnvConnectionFieldsBinding
    private val viewModel: EnvConnectionViewModel by viewModel()
    private val localNetworkPermissionRequester = LocalNetworkPermissionRequester(this)
    private var httpCheckDisposable: Disposable? = null
    private val webViewerForRedirectHandlingLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
        this::onWebViewerRedirectHandlingResult,
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        view = ActivityEnvConnectionBinding.inflate(layoutInflater)
        // Notice: there are layouts for multiple dimens.
        fields = IncludeEnvConnectionFieldsBinding.bind(view.root)
        setContentView(view.root)

        viewModel.initOnce(
            rootUrl = intent.getStringExtra(ROOT_URL_KEY),
        )

        initFields()
        initButtons()
        initTfaCodeDialog()

        subscribeToState()
        subscribeToEvents()
    }

    private fun initFields() = fields.apply {
        with(rootUrlTextInput) {
            editText!!.bindTextTwoWay(viewModel.rootUrl)

            viewModel.rootUrlError.observe(this@EnvConnectionActivity) { rootUrlError ->
                if (rootUrlError != null) {
                    isErrorEnabled = true
                    error = rootUrlError.localizedMessage
                } else {
                    isErrorEnabled = false
                    error = null
                }
            }
        }

        with(usernameTextInput) {
            editText!!.bindTextTwoWay(viewModel.username)
        }

        with(passwordTextInput) {
            editText!!.bindTextTwoWay(viewModel.password)

            editText!!.setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_GO) {
                    // Consumed unless the connection starts right away.
                    var isConsumed = true
                    requestLocalNetworkAccessThen {
                        isConsumed = viewModel.onPasswordSubmitted()
                    }
                    isConsumed
                } else {
                    false
                }
            }

            viewModel.passwordError.observe(this@EnvConnectionActivity) { passwordError ->
                if (passwordError != null) {
                    isErrorEnabled = true
                    error = passwordError.localizedMessage
                } else {
                    isErrorEnabled = false
                    error = null
                }
            }
        }

        with(certificateTextInput) {
            isVisible = viewModel.isClientCertificateSelectionAvailable

            setOnClickListener {
                viewModel.onCertificateFieldClicked()
            }
            editText!!.setOnClickListener {
                viewModel.onCertificateFieldClicked()
            }

            viewModel.clientCertificateAlias.observe(this@EnvConnectionActivity) { alias ->
                editText?.setText(alias ?: "")
                isEndIconVisible = alias != null
            }

            isEndIconVisible = false
            setEndIconOnClickListener {
                viewModel.onCertificateClearButtonClicked()
            }
        }
    }

    private fun initButtons() {
        with(view.connectButton) {
            viewModel.isConnectButtonEnabled
                .observe(this@EnvConnectionActivity, this::setEnabled)

            setOnClickListener {
                requestLocalNetworkAccessThen(viewModel::onConnectButtonClicked)
            }
        }

        view.titleTextView.setOnLongClickListener {
            viewModel.onTitleLongClicked()
            true
        }
    }

    private fun initTfaCodeDialog() {
        supportFragmentManager.setFragmentResultListener(
            TfaCodeDialogFragment.REQUEST_KEY,
            this
        ) { _, bundle ->
            viewModel.onTfaCodeEntered(
                enteredTfaCode = TfaCodeDialogFragment.getResult(bundle),
            )
        }
    }

    private fun subscribeToState() = viewModel.state.subscribe(this) { state ->
        log.debug {
            "subscribeToState(): received_new_state:" +
                    "\nstate=$state"
        }

        view.progressIndicator.visibility = when (state) {
            EnvConnectionViewModel.State.Connecting ->
                View.VISIBLE

            EnvConnectionViewModel.State.Idle ->
                View.GONE
        }

        view.connectButton.visibility = when (state) {
            EnvConnectionViewModel.State.Connecting ->
                View.GONE

            EnvConnectionViewModel.State.Idle ->
                View.VISIBLE
        }

        when (state) {
            EnvConnectionViewModel.State.Connecting -> {
                SoftInputVisibility.hide(window)
                // Ensure the keyboard will not re-appear.
                window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN)
            }

            EnvConnectionViewModel.State.Idle -> {
                // No special handling is needed.
            }
        }

        log.debug {
            "subscribeToState(): handled_new_state:" +
                    "\nstate=$state"
        }
    }

    private fun subscribeToEvents() = viewModel.events.subscribe(this) { event ->
        log.debug {
            "subscribeToEvents(): received_new_event:" +
                    "\nevent=$event"
        }

        when (event) {
            EnvConnectionViewModel.Event.GoToGallery ->
                goToGallery()

            EnvConnectionViewModel.Event.ChooseClientCertificateAlias ->
                chooseClientCertificateAlias()

            EnvConnectionViewModel.Event.ShowMissingClientCertificatesNotice ->
                showMissingClientCertificatesNotice()

            is EnvConnectionViewModel.Event.OpenWebViewerForRedirectHandling ->
                openWebViewerForRedirectHandling(
                    url = event.url,
                )

            is EnvConnectionViewModel.Event.RequestTfaCodeInput ->
                showTfaCodeDialog()

            is EnvConnectionViewModel.Event.ShowFloatingError ->
                showFloatingError(
                    error = event.error,
                )
        }

        log.debug {
            "subscribeToEvents(): handled_new_event:" +
                    "\nevent=$event"
        }
    }

    /**
     * Asks for the local network permission if the library is on the local network,
     * then calls [action] whatever the answer: a denial ends in a connection error.
     */
    private fun requestLocalNetworkAccessThen(action: () -> Unit) {
        val url = viewModel.rootUrl.value
            ?.trim()
            ?.toHttpUrlOrNull()

        localNetworkPermissionRequester.requestIfNeeded(
            host = url?.host,
            onResult = { warnAboutPublicHttpThen(url, action) },
        )
    }

    /**
     * Over plain HTTP the password and the photos travel unencrypted.
     * That is fine on a private network or Tailscale, but not on the Internet.
     */
    private fun warnAboutPublicHttpThen(url: HttpUrl?, action: () -> Unit) {
        if (url == null || url.isHttps) {
            action()
            return
        }

        httpCheckDisposable?.dispose()
        httpCheckDisposable = Single
            .fromCallable { LocalNetworkPermissionRequester.isPrivateHost(url.host) }
            // If the name can't be resolved, the connection fails anyway.
            .onErrorReturnItem(true)
            .subscribeOn(Schedulers.io())
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe { isPrivate ->
                if (isPrivate) {
                    action()
                } else {
                    MaterialAlertDialogBuilder(this)
                        .setTitle(R.string.public_http_warning_title)
                        .setMessage(R.string.public_http_warning_message)
                        .setPositiveButton(R.string.continuee) { _, _ -> action() }
                        .setNegativeButton(R.string.cancel, null)
                        .show()
                }
            }
    }

    override fun onDestroy() {
        httpCheckDisposable?.dispose()
        super.onDestroy()
    }

    private fun chooseClientCertificateAlias() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return
        }

        log.debug {
            "chooseClientCertificateAlias(): opening_chooser"
        }

        val now = System.currentTimeMillis()
        KeyChain.choosePrivateKeyAlias(this, { alias ->
            if (alias != null) {
                viewModel.onCertificateAliasChosen(alias)
            } else {
                val elapsed = System.currentTimeMillis() - now

                // 🤡 An elegant way to determine whether the request is cancelled,
                // or there are not certificates.
                // Thanks, Android, for a meaningful result callback.
                if (elapsed < 1000) {
                    viewModel.onNoCertificatesAvailable()
                } else {
                    log.debug {
                        "chooseClientCertificateAlias(): no_alias_chosen"
                    }
                }
            }
        }, null, null, null, null)
    }

    private fun showMissingClientCertificatesNotice() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.how_to_use_client_certificate)
            .setMessage(R.string.p12_certificate_guide)
            .setPositiveButton(R.string.ok) { _, _ -> }
            .show()
    }

    private fun openWebViewerForRedirectHandling(url: String) =
        webViewerForRedirectHandlingLauncher.launch(
            Intent(this, WebViewActivity::class.java)
                .putExtras(
                    WebViewActivity.getBundle(
                        url = url,
                        titleRes = R.string.connect_to_a_library,
                        finishOnRedirectEnd = true,
                    )
                )
        )

    private fun onWebViewerRedirectHandlingResult(result: ActivityResult) {
        if (result.resultCode == RESULT_OK) {
            viewModel.onWebViewerHandledRedirect()
        }
    }

    private fun showTfaCodeDialog() {
        if (supportFragmentManager.findFragmentByTag(TfaCodeDialogFragment.TAG) == null) {
            TfaCodeDialogFragment()
                .show(supportFragmentManager, TfaCodeDialogFragment.TAG)
        }
    }

    private fun showFloatingError(error: EnvConnectionViewModel.Error) {
        Snackbar.make(view.root, error.localizedMessage, Snackbar.LENGTH_SHORT)
            .show()
    }

    private val EnvConnectionViewModel.Error.localizedMessage: String
        get() = when (this) {
            EnvConnectionViewModel.Error.InvalidTfaCode ->
                getString(R.string.error_invalid_tfa_code)

            EnvConnectionViewModel.Error.PasswordError.Invalid ->
                getString(R.string.error_invalid_password)

            is EnvConnectionViewModel.Error.RootUrlError.Inaccessible ->
                getString(
                    R.string.template_error_inaccessible_library_url,
                    shortSummary,
                )

            EnvConnectionViewModel.Error.RootUrlError.InvalidFormat ->
                getString(R.string.error_invalid_library_url_format)

            EnvConnectionViewModel.Error.RootUrlError.RequiresCredentials ->
                getString(R.string.error_library_requires_credentials)
        }

    private fun goToGallery() {
        log.debug {
            "goToGallery(): going_to_gallery"
        }

        startActivity(Intent(this, GalleryActivity::class.java))
        finishAffinity()
    }

    companion object {
        private const val ROOT_URL_KEY = "root_url"

        fun getBundle(rootUrl: String?) = Bundle().apply {
            putString(ROOT_URL_KEY, rootUrl)
        }
    }
}
