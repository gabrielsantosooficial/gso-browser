package com.gso.browser

import android.app.Activity
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.webkit.*
import android.widget.*
import android.text.InputType

class MainActivity : Activity() {
    private val bg = Color.rgb(8, 6, 15)
    private val panel = Color.rgb(24, 18, 36)
    private val ink = Color.rgb(247, 242, 255)
    private lateinit var address: EditText
    private lateinit var stage: FrameLayout
    private lateinit var browser: WebView
    private lateinit var status: TextView
    private val saved = linkedSetOf<String>()
    private var home = true

    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        saved.addAll(getSharedPreferences("gso", MODE_PRIVATE).getStringSet("saved", emptySet()) ?: emptySet())
        buildInterface()
        configureBrowser()
        showHome()
    }

    private fun makeButton(label: String, action: () -> Unit) = TextView(this).apply {
        text = label; textSize = 19f; gravity = Gravity.CENTER; setTextColor(ink)
        background = android.graphics.drawable.GradientDrawable().apply {
            setColor(panel); cornerRadius = dp(14).toFloat()
            setStroke(dp(1), Color.rgb(76, 43, 105))
        }
        setOnClickListener { action() }
    }

    private fun buildInterface() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(bg)
            setPadding(dp(12), dp(9), dp(12), dp(7))
        }
        val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val logo = TextView(this).apply {
            text = "G"; textSize = 23f; gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE)
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(192,132,252), Color.rgb(91,33,182))
            ).apply { cornerRadius = dp(13).toFloat() }
        }
        header.addView(logo, LinearLayout.LayoutParams(dp(43), dp(43)))
        val branding = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(10),0,0,0) }
        branding.addView(TextView(this).apply { text="GSO BROWSER"; textSize=15f; typeface=Typeface.DEFAULT_BOLD; setTextColor(ink) })
        branding.addView(TextView(this).apply { text="THE INTERNET, YOUR WAY."; textSize=9f; setTextColor(Color.rgb(190,145,235)) })
        header.addView(branding, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(makeButton("+") { showHome() }, LinearLayout.LayoutParams(dp(46), dp(43)))
        root.addView(header)

        val search = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(dp(12),0,dp(5),0)
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(panel); cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.rgb(126,67,176))
            }
        }
        address = EditText(this).apply {
            hint = "Pesquisar ou digitar endereço"; setHintTextColor(Color.rgb(155,143,174))
            setTextColor(ink); textSize=14f; setSingleLine(true); background=null
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            imeOptions = EditorInfo.IME_ACTION_GO
            setOnEditorActionListener { _, action, _ ->
                if (action == EditorInfo.IME_ACTION_GO || action == EditorInfo.IME_ACTION_DONE) {
                    openAddress(this.text.toString()); true
                } else false
            }
        }
        search.addView(address, LinearLayout.LayoutParams(0, dp(49), 1f))
        search.addView(makeButton("↵") { openAddress(address.text.toString()) }, LinearLayout.LayoutParams(dp(43), dp(41)))
        root.addView(search, LinearLayout.LayoutParams(-1, -2).apply { topMargin=dp(13); bottomMargin=dp(10) })

        stage = FrameLayout(this)
        root.addView(stage, LinearLayout.LayoutParams(-1, 0, 1f))
        val nav = LinearLayout(this).apply { gravity = Gravity.CENTER; setPadding(0,dp(8),0,0) }
        nav.addView(makeButton("‹") { if (!home && browser.canGoBack()) browser.goBack() else showHome() }, LinearLayout.LayoutParams(0,dp(45),1f))
        nav.addView(makeButton("›") { if (!home && browser.canGoForward()) browser.goForward() }, LinearLayout.LayoutParams(0,dp(45),1f))
        nav.addView(makeButton("⌂") { showHome() }, LinearLayout.LayoutParams(0,dp(45),1f))
        nav.addView(makeButton("☆") { bookmark() }, LinearLayout.LayoutParams(0,dp(45),1f))
        nav.addView(makeButton("⋮") { menu() }, LinearLayout.LayoutParams(0,dp(45),1f))
        root.addView(nav)
        status = TextView(this).apply { text="GSO • Pronto para explorar"; textSize=10f; gravity=Gravity.CENTER; setTextColor(Color.rgb(145,125,170)) }
        root.addView(status, LinearLayout.LayoutParams(-1,dp(23)))
        setContentView(root)
    }

    private fun configureBrowser() {
        browser = WebView(this).apply {
            setBackgroundColor(bg)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadsImagesAutomatically = true
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.javaScriptCanOpenWindowsAutomatically = false
            settings.setSupportMultipleWindows(false)
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val target = request?.url?.toString() ?: return false
                    return !(target.startsWith("https://") || target.startsWith("http://"))
                }
                override fun onPageStarted(view: WebView?, url: String?, icon: android.graphics.Bitmap?) {
                    home = false
                    if (url != null) address.setText(url)
                    status.text = "GSO • Carregando…"
                }
                override fun onPageFinished(view: WebView?, url: String?) {
                    if (url != null) address.setText(url)
                    status.text = if (url?.contains("html.duckduckgo.com/html") == true) "GSO • Pesquisa independente" else "GSO • Navegação ativa"
                    if (url?.contains("html.duckduckgo.com/html") == true) {
                        val css = """
                            (function(){
                              var s=document.getElementById('gso-theme');
                              if(!s){s=document.createElement('style');s.id='gso-theme';document.head.appendChild(s);}
                              s.textContent='
                                body{background:#08060f!important;color:#f7f2ff!important;font-family:Arial,sans-serif!important}
                                #header,#logo_homepage_link,#duckbar_static,#duckbar,#footer_homepage,.feedback-btn,.badge-link{display:none!important}
                                #content_wrapper,#content{background:#08060f!important;max-width:900px!important;margin:0 auto!important;padding:14px!important}
                                .results{padding:0!important}
                                .result{background:linear-gradient(145deg,#191225,#100c19)!important;border:1px solid #493064!important;border-radius:16px!important;padding:16px!important;margin:12px 0!important}
                                .result__title a{color:#c99aff!important;font-size:18px!important;font-weight:700!important}
                                .result__url{color:#a98abf!important}
                                .result__snippet{color:#e4d9ef!important;font-size:14px!important;line-height:1.55!important}
                                a{color:#c99aff!important}
                                input{background:#191225!important;color:#fff!important;border:1px solid #7544a0!important;border-radius:12px!important;padding:12px!important}
                                .no-results{color:#eee!important}
                              ';
                            })();
                        """.trimIndent()
                        view?.evaluateJavascript(css, null)
                    }
                }
            }
            webChromeClient = WebChromeClient()
            setDownloadListener { url, agent, disposition, mime, _ ->
                try {
                    val request = DownloadManager.Request(Uri.parse(url))
                    request.addRequestHeader("User-Agent", agent)
                    request.setMimeType(mime)
                    request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS,
                        URLUtil.guessFileName(url, disposition, mime))
                    (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
                    Toast.makeText(this@MainActivity, "Download iniciado", Toast.LENGTH_SHORT).show()
                } catch (_: Exception) { Toast.makeText(this@MainActivity, "Falha no download", Toast.LENGTH_SHORT).show() }
            }
        }
    }

    private fun openAddress(raw: String) {
        val value = raw.trim()
        if (value.isEmpty()) return
        val target = when {
            value.matches(Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://.*")) -> value
            value.contains(" ") || !value.contains(".") -> "https://html.duckduckgo.com/html/?q=" + Uri.encode(value)
            else -> "https://$value"
        }
        home = false
        stage.removeAllViews()
        stage.addView(browser, FrameLayout.LayoutParams(-1,-1))
        browser.loadUrl(target)
    }

    private fun showHome() {
        home = true
        address.setText("")
        stage.removeAllViews()
        val landing = WebView(this).apply {
            setBackgroundColor(bg)
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val url = request?.url?.toString() ?: return false
                    if (url.startsWith("https://") || url.startsWith("http://")) openAddress(url)
                    return true
                }
            }
            val html = """
            <!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">
            <style>
            *{box-sizing:border-box}body{margin:0;background:#08060f;color:#f7f2ff;font-family:Arial,sans-serif}
            .scene{min-height:100%;padding:22px 18px;display:flex;flex-direction:column;justify-content:space-between;
            background:radial-gradient(ellipse at 50% 23%,rgba(126,34,206,.28),transparent 42%),
            radial-gradient(ellipse at 80% 55%,rgba(88,28,135,.18),transparent 35%),#08060f;position:relative;overflow:hidden}
            .scene:before{content:'';position:absolute;width:270px;height:270px;border:2px solid #9b4dff;
            border-radius:48% 52% 61% 39%;transform:rotate(35deg);top:28px;right:-90px;
            box-shadow:0 0 24px #8b35ed, inset 0 0 35px #7e22ce;opacity:.6}
            .scene:after{content:'';position:absolute;width:190px;height:190px;border:1px solid #c084fc;
            border-radius:50%;top:72px;right:-48px;box-shadow:0 0 40px #9333ea;opacity:.55}
            .front{position:relative;z-index:1}.eyebrow{color:#c4a2ff;letter-spacing:3px;font-size:10px;font-weight:bold;margin-top:8px}
            h1{font-size:37px;line-height:1.02;margin:22px 0 9px;letter-spacing:-1.8px}
            .sub{color:#a99ab9;font-size:13px;line-height:1.6}.grid{display:grid;grid-template-columns:repeat(2,1fr);gap:11px;margin-top:32px}
            a{color:#f7f2ff;text-decoration:none}.tile{border:1px solid #42265f;background:linear-gradient(145deg,rgba(44,27,64,.94),rgba(18,13,29,.92));border-radius:18px;padding:18px 15px}
            .ico{font-size:23px;color:#c084fc}.label{font-size:12px;color:#d7c8e9;margin-top:8px}
            .foot{font-size:9px;color:#796b8b;letter-spacing:2px;margin-top:30px;position:relative;z-index:1}
            </style></head><body><main class="scene"><div class="front">
            <div class="eyebrow">GSO • BROWSER EXPERIENCE</div><h1>Explore sem<br><span style="color:#b56cff">limites.</span></h1>
            <div class="sub">Um novo jeito de navegar.<br>Pesquisa independente. Experiência GSO.</div>
            <div class="grid">
            <a href="https://html.duckduckgo.com/html/?q=novidades"><div class="tile"><div class="ico">⌕</div><div class="label">GSO Search</div></div></a>
            <a href="https://www.youtube.com"><div class="tile"><div class="ico">▶</div><div class="label">YouTube</div></div></a>
            <a href="https://www.instagram.com"><div class="tile"><div class="ico">◎</div><div class="label">Instagram</div></div></a>
            <a href="https://www.wikipedia.org"><div class="tile"><div class="ico">◈</div><div class="label">Wikipedia</div></div></a>
            </div></div><div class="foot">PESQUISA INDEPENDENTE • THE INTERNET, YOUR WAY. / GSO</div></main></body></html>
            """.trimIndent()
            loadDataWithBaseURL("https://gso.local/", html, "text/html", "UTF-8", null)
        }
        stage.addView(landing, FrameLayout.LayoutParams(-1,-1))
        status.text = "GSO • Página inicial"
    }

    private fun bookmark() {
        val url = if (!home) browser.url else null
        if (url.isNullOrBlank()) { Toast.makeText(this, "Abra um site primeiro", Toast.LENGTH_SHORT).show(); return }
        saved.add(url)
        getSharedPreferences("gso", MODE_PRIVATE).edit().putStringSet("saved", saved).apply()
        Toast.makeText(this, "Favorito salvo", Toast.LENGTH_SHORT).show()
    }

    private fun menu() {
        val items = arrayOf("Favoritos", "Compartilhar página", "Recarregar", "Página inicial", "Sobre")
        android.app.AlertDialog.Builder(this).setTitle("GSO BROWSER").setItems(items) { _, which ->
            when (which) {
                0 -> {
                    val list = saved.toTypedArray()
                    if (list.isEmpty()) Toast.makeText(this, "Nenhum favorito salvo", Toast.LENGTH_SHORT).show()
                    else android.app.AlertDialog.Builder(this).setTitle("Favoritos").setItems(list) { _, i -> openAddress(list[i]) }.show()
                }
                1 -> browser.url?.let { url ->
                    startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,url), "Compartilhar"))
                }
                2 -> if (!home) browser.reload()
                3 -> showHome()
                4 -> android.app.AlertDialog.Builder(this).setTitle("GSO Browser 1.0").setMessage("Navegador independente criado por Gabriel Santos Oficial.").setPositiveButton("OK", null).show()
            }
        }.show()
    }

    @Deprecated("Deprecated in Android API")
    override fun onBackPressed() {
        if (!home && browser.canGoBack()) browser.goBack() else showHome()
    }
}
