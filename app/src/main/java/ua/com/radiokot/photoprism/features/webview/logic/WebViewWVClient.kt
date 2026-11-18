package ua.com.radiokot.photoprism.features.webview.logic

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Looper
import android.webkit.ClientCertRequest
import android.webkit.HttpAuthHandler
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.ColorInt
import com.google.android.material.color.MaterialColors
import kotlin.concurrent.thread
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import ua.com.radiokot.photoprism.extension.kLogger

/**
 * [WebViewClient] for the internal web-viewer.
 * It enables mTLS and HTTP basic auth, does script injection.
 *
 * The session is only injected into pages of the library ([libraryRootUrl] origin),
 * and links to other sites followed from the library open in the browser.
 *
 * @see Factory
 */
class WebViewWVClient(
    private val clientCertRequestHandler: WebViewClientCertRequestHandler?,
    private val httpAuthRequestHandler: WebViewHttpAuthRequestHandler?,
    private val injectionScriptFactory: WebViewInjectionScriptFactory,
    private val pageStartedInjectionScripts: Set<WebViewInjectionScriptFactory.Script>,
    private val pageFinishedInjectionScripts: Set<WebViewInjectionScriptFactory.Script>,
    private val sessionId: String?,
    private val libraryRootUrl: HttpUrl?,
) : WebViewClient() {
    private val log = kLogger("WebViewWVClient")

    private lateinit var webView: WebView

    @get:ColorInt
    private val windowBackgroundColor: Int by lazy {
        MaterialColors.getColor(
            webView, android.R.attr.colorBackground, Color.RED
        )
    }

    @get:ColorInt
    private val windowTextColor: Int by lazy {
        MaterialColors.getColor(
            webView, com.google.android.material.R.attr.colorOnBackground, Color.BLUE
        )
    }

    @get:ColorInt
    @get:SuppressLint("PrivateResource")
    private val surfaceVariantColor: Int by lazy {
        MaterialColors.getColor(
            webView, com.google.android.material.R.attr.colorSurfaceVariant, Color.YELLOW
        )
    }

    @get:ColorInt
    private val primaryColor: Int by lazy {
        MaterialColors.getColor(
            webView, com.google.android.material.R.attr.colorPrimary, Color.YELLOW
        )
    }

    override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
        webView = view
        injectScripts(pageStartedInjectionScripts, url)
    }

    override fun onPageFinished(view: WebView, url: String) {
        webView = view
        injectScripts(pageFinishedInjectionScripts, url)
    }

    override fun shouldOverrideUrlLoading(
        view: WebView,
        request: WebResourceRequest,
    ): Boolean {
        val isLibraryViewer =
            WebViewInjectionScriptFactory.Script.PHOTOPRISM_AUTO_LOGIN in pageStartedInjectionScripts

        // Only links the user follows: redirects, such as proxy sign-in, stay here.
        if (!isLibraryViewer
            || !request.isForMainFrame
            || !request.hasGesture()
            || isLibraryUrl(request.url.toString())
        ) {
            return false
        }

        log.debug {
            "shouldOverrideUrlLoading(): opening_external_link_in_browser"
        }

        try {
            view.context.startActivity(
                Intent(Intent.ACTION_VIEW, request.url)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: Exception) {
            log.warn(e) {
                "shouldOverrideUrlLoading(): failed_opening_browser"
            }
        }

        return true
    }

    private fun isLibraryUrl(url: String): Boolean {
        val libraryRootUrl = libraryRootUrl
            ?: return false
        val httpUrl = url.toHttpUrlOrNull()
            ?: return false

        return httpUrl.scheme == libraryRootUrl.scheme
                && httpUrl.host.equals(libraryRootUrl.host, ignoreCase = true)
                && httpUrl.port == libraryRootUrl.port
    }

    override fun onReceivedClientCertRequest(view: WebView, request: ClientCertRequest) {
        log.debug {
            "onReceivedClientCertRequest(): handling_cert_request:" +
                    "\nhost=${request.host}," +
                    "\nhandler=$clientCertRequestHandler"
        }

        val doHandle = {
            // The handler must be called from a non-main thread.
            clientCertRequestHandler
                ?.handleClientCertRequest(view, request)
                ?: request.cancel()
        }

        // Sometimes it is, sometimes it is not.
        if (Thread.currentThread() == Looper.getMainLooper().thread) {
            thread(block = doHandle)
        } else {
            doHandle()
        }
    }

    override fun onReceivedHttpAuthRequest(
        view: WebView,
        handler: HttpAuthHandler,
        host: String,
        realm: String
    ) {
        log.debug {
            "onReceivedHttpAuthRequest(): handling_http_auth_request:" +
                    "\nhost=$host," +
                    "\nhandler=$httpAuthRequestHandler"
        }

        httpAuthRequestHandler
            ?.handleHttpAuthRequest(view, host, handler)
            ?: handler.cancel()
    }

    private fun injectScripts(
        scripts: Set<WebViewInjectionScriptFactory.Script>,
        url: String,
    ) = scripts.forEach { script ->
        if (script == WebViewInjectionScriptFactory.Script.PHOTOPRISM_AUTO_LOGIN
            && !isLibraryUrl(url)
        ) {
            log.debug {
                "injectScripts(): skipping_session_outside_library"
            }
            return@forEach
        }

        log.debug {
            "injectScripts(): injecting:" +
                    "\nscript=$script"
        }

        val scriptJs = when (script) {
            WebViewInjectionScriptFactory.Script.PHOTOPRISM_AUTO_LOGIN ->
                injectionScriptFactory.getPhotoPrismAutoLoginScript(
                    sessionId = checkNotNull(sessionId) {
                        "There must be a session to inject this script"
                    },
                )

            WebViewInjectionScriptFactory.Script.PHOTOPRISM_IMMERSIVE ->
                injectionScriptFactory.getPhotoPrismImmersiveScript(
                    backgroundColor = windowBackgroundColor,
                )

            WebViewInjectionScriptFactory.Script.GITHUB_WIKI_IMMERSIVE ->
                injectionScriptFactory.getGitHubWikiImmersiveScript(
                    textColor = windowTextColor,
                    backgroundColor = windowBackgroundColor,
                    primaryColor = primaryColor,
                )

            WebViewInjectionScriptFactory.Script.PHOTOPRISM_HELP_IMMERSIVE ->
                injectionScriptFactory.getPhotoPrismHelpImmersiveScript(
                    backgroundColor = windowBackgroundColor,
                    textColor = windowTextColor,
                )

            WebViewInjectionScriptFactory.Script.SIMPLE_HTML_IMMERSIVE ->
                injectionScriptFactory.getSimpleHtmlImmersiveScript(
                    backgroundColor = windowBackgroundColor,
                    textColor = windowTextColor,
                    codeBlockColor = surfaceVariantColor,
                    primaryColor = primaryColor,
                )
        }

        webView.evaluateJavascript(scriptJs, null)

        log.debug {
            "injectScripts(): injected:" +
                    "\nscript=$script"
        }
    }

    class Factory(
        private val sessionId: String?,
        private val libraryRootUrl: HttpUrl?,
        private val clientCertRequestHandler: WebViewClientCertRequestHandler?,
        private val httpAuthRequestHandler: WebViewHttpAuthRequestHandler?,
        private val injectionScriptFactory: WebViewInjectionScriptFactory,
    ) {
        fun getClient(
            pageStartedInjectionScripts: Set<WebViewInjectionScriptFactory.Script>,
            pageFinishedInjectionScripts: Set<WebViewInjectionScriptFactory.Script>,
        ): WebViewWVClient = WebViewWVClient(
            clientCertRequestHandler = clientCertRequestHandler,
            httpAuthRequestHandler = httpAuthRequestHandler,
            injectionScriptFactory = injectionScriptFactory,
            pageStartedInjectionScripts = pageStartedInjectionScripts,
            pageFinishedInjectionScripts = pageFinishedInjectionScripts,
            sessionId = sessionId,
            libraryRootUrl = libraryRootUrl,
        )
    }
}
