package com.rodrigo.financas

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewAssetLoader

/**
 * Minhas Finanças Controladas: a tela é a página assets/index.html, aberta num WebView.
 * Os dados ficam no localStorage do próprio app (só neste celular).
 */
@Suppress("DEPRECATION") // caminhos antigos para Android 10
class MainActivity : Activity() {

    private lateinit var web: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        actionBar?.hide()
        if (Build.VERSION.SDK_INT >= 30) window.setDecorFitsSystemWindows(false)
        else {
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        }
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT

        // Servido como https://appassets.androidplatform.net/assets/... (origem segura e fixa,
        // para o localStorage não se perder entre versões).
        val loader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        web = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            setBackgroundColor(Color.TRANSPARENT)
            addJavascriptInterface(Bridge(), "Android")
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                    loader.shouldInterceptRequest(request.url)

                // Links externos não abrem dentro do app.
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) =
                    request.url.host != "appassets.androidplatform.net"

                override fun onPageFinished(view: WebView, url: String) = pushInsets()
            }
        }
        setContentView(web)

        web.setOnApplyWindowInsetsListener { v, insets ->
            var l: Int; var r: Int
            if (Build.VERSION.SDK_INT >= 30) {
                val b = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                top = b.top; bottom = b.bottom; l = b.left; r = b.right
            } else {
                top = insets.systemWindowInsetTop; bottom = insets.systemWindowInsetBottom
                l = insets.systemWindowInsetLeft; r = insets.systemWindowInsetRight
            }
            v.setPadding(l, 0, r, 0)
            pushInsets()
            insets
        }
        applyBarIcons()

        if (savedInstanceState != null) web.restoreState(savedInstanceState)
        else web.loadUrl("https://appassets.androidplatform.net/assets/index.html")
    }

    private var top = 0
    private var bottom = 0

    /** Passa as alturas da barra de status e da barra de navegação para o CSS (--sat e --sab). */
    private fun pushInsets() {
        if (!::web.isInitialized) return
        val d = resources.displayMetrics.density
        val js = "document.documentElement.style.setProperty('--sat','${top / d}px');" +
            "document.documentElement.style.setProperty('--sab','${bottom / d}px');"
        web.evaluateJavascript(js, null)
    }

    /** Ícones claros na barra de status (o cabeçalho é colorido); na de baixo, segue o tema. */
    private fun applyBarIcons() {
        if (Build.VERSION.SDK_INT < 30) return
        val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        window.insetsController?.setSystemBarsAppearance(
            if (night) 0 else WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        )
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applyBarIcons()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        web.saveState(outState)
    }

    @Deprecated("Botão voltar: fecha a janela aberta no app, senão sai.")
    override fun onBackPressed() {
        web.evaluateJavascript("window.appBack ? window.appBack() : false") { handled ->
            if (handled != "true") finish()
        }
    }

    inner class Bridge {
        /** Botão "Copiar dados" da cópia de segurança. */
        @JavascriptInterface
        fun copy(text: String) {
            runOnUiThread {
                getSystemService(ClipboardManager::class.java)
                    .setPrimaryClip(ClipData.newPlainText("Minhas Finanças", text))
            }
        }
    }
}
