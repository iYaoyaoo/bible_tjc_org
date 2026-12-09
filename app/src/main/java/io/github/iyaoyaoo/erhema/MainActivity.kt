package io.github.iyaoyaoo.erhema

import android.Manifest
import android.annotation.SuppressLint
import android.app.Dialog
import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Message
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.ImageButton
import android.widget.PopupMenu
import android.widget.ProgressBar
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.webkit.WebViewAssetLoader

class MainActivity : AppCompatActivity() {

    private lateinit var root: View
    private lateinit var webView: WebView
    private lateinit var progress: ProgressBar
    private lateinit var quickMenu: ImageButton
    private lateinit var backToTop: ImageButton
    private lateinit var prefs: AppPrefs

    private var backToTopVisible = false

    private var popupDialog: Dialog? = null
    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private var lastBackPressAt = 0L

    private val homeUrl = "https://bible.tjc.org/home?lang=zhs"
    private val errorUrl = "https://appassets.androidplatform.net/assets/error.html"

    private val assetLoader: WebViewAssetLoader by lazy {
        WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()
    }

    // Generated from OpenCC TSCharacters.txt (Apache-2.0), BMP-only character pairs.
    private val t2sTableScript: String by lazy {
        val text = runCatching {
            assets.open("t2s.txt").bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrDefault("")
        val lines = text.replace("\r", "").trim().split('\n')
        val traditional = lines.getOrNull(0).orEmpty()
        val simplified = lines.getOrNull(1).orEmpty()
        if (traditional.isEmpty() || traditional.length != simplified.length) {
            "window.__erhemaT2SMap=['',''];"
        } else {
            "window.__erhemaT2SMap=['$traditional','$simplified'];"
        }
    }

    private val pageFixScript = """
        (function(){
          if(!document.body){return;}
          function ensureCss(){
            if(document.getElementById('erhema-page-fix')){return;}
            var style=document.createElement('style');
            style.id='erhema-page-fix';
            style.textContent=
              'html{padding-top:0!important;scroll-padding-top:72px!important}'+
              'header.appbar{top:0!important;background:var(--paper)!important;'+
              'backdrop-filter:none!important;-webkit-backdrop-filter:none!important}'+
              'a[href^="http://tjc.org"],a[href^="https://tjc.org"],'+
              'a[href*="//tjc.org"],'+
              'a[href*=".tjc.org"]:not([href*="bible.tjc.org"]),'+
              'a[href*="truejesus"]{display:none!important}';
            (document.head||document.documentElement).appendChild(style);
          }
          function fixBar(){
            ensureCss();
            var bar=document.querySelector('header.appbar');
            if(bar){
              bar.style.setProperty('top','0','important');
              bar.style.setProperty('background','var(--paper)','important');
              bar.style.setProperty('backdrop-filter','none','important');
              bar.style.setProperty('-webkit-backdrop-filter','none','important');
            }
          }
          var brandPatterns=[
            '真耶稣教会国际联合总会（International Assembly of the True Jesus Church）',
            '（International Assembly of the True Jesus Church）',
            '(International Assembly of the True Jesus Church)',
            '真耶稣教会国际联合总会',
            'International Assembly of the True Jesus Church',
            'True Jesus Church',
            '真耶稣教会'
          ];
          function stripBrand(s){
            for(var i=0;i<brandPatterns.length;i++){
              s=s.split(brandPatterns[i]).join('');
            }
            return s;
          }
          function hasBrand(s){
            for(var i=0;i<brandPatterns.length;i++){
              if(s.indexOf(brandPatterns[i])>=0){return true;}
            }
            return false;
          }
          function onlyBrand(s){
            if(!hasBrand(s)){return false;}
            return stripBrand(s).replace(/[\s:：·|,，。.\-—]/g,'')==='';
          }
          function hideBrand(){
            if(window.__erhemaHiding){return;}
            window.__erhemaHiding=true;
            try{
              var links=document.querySelectorAll('a[href]');
              for(var i=0;i<links.length;i++){
                var a=links[i];
                var text=(a.textContent||'').trim();
                var href=a.getAttribute('href')||'';
                var hide=false;
                if(href){
                  try{
                    var u=new URL(href,location.href);
                    var h=u.hostname.toLowerCase();
                    if(h!=='bible.tjc.org'&&h!=='www.bible.tjc.org'&&
                      (h==='tjc.org'||h.indexOf('tjc.org')===0||h.indexOf('.tjc.org')>=0||h.indexOf('truejesus')>=0)){
                      hide=true;
                    }
                  }catch(e){}
                }
                if(!hide&&onlyBrand(text)){hide=true;}
                if(hide){a.style.setProperty('display','none','important');}
              }
              var walker=document.createTreeWalker(document.body,NodeFilter.SHOW_TEXT,null);
              var nodes=[];
              while(walker.nextNode()){
                var node=walker.currentNode;
                if(node.nodeValue&&hasBrand(node.nodeValue)){
                  var parent=node.parentElement;
                  if(parent&&!/^(SCRIPT|STYLE|NOSCRIPT|TEXTAREA)$/.test(parent.tagName)){nodes.push(node);}
                }
              }
              for(var j=0;j<nodes.length;j++){
                var n=nodes[j],p=n.parentElement;
                if(!p){continue;}
                var t=(p.textContent||'').trim();
                if(onlyBrand(t)){
                  p.style.setProperty('display','none','important');
                }else{
                  var cleaned=stripBrand(n.nodeValue);
                  if(cleaned!==n.nodeValue){n.nodeValue=cleaned;}
                  if(!p.textContent.trim()&&!p.children.length){p.style.setProperty('display','none','important');}
                }
              }
            }catch(e){}
            setTimeout(function(){window.__erhemaHiding=false;},0);
          }
          var html=document.documentElement;
          html.style.setProperty('padding-top','0','important');
          html.style.setProperty('scroll-padding-top','72px','important');
          fixBar();
          hideBrand();
          function setupScroll(){
            if(window.__erhemaScrollWatch){return;}
            window.__erhemaScrollWatch=true;
            var shown=false,raf=0;
            function scrollEl(t){
              if(!t||t===document||t===document.documentElement||t===document.body){
                return document.scrollingElement||document.documentElement;
              }
              return t;
            }
            function report(el){
              var top=Math.max(el?el.scrollTop:0,window.pageYOffset||0);
              var can=shown?top>280:top>400;
              if(can!==shown){
                shown=can;
                try{if(window.ErhemaScroll){window.ErhemaScroll.setScrollState(can);}}catch(e){}
              }
            }
            document.addEventListener('scroll',function(e){
              var el=scrollEl(e.target);
              window.__erhemaScrollEl=el;
              if(raf){return;}
              raf=requestAnimationFrame(function(){raf=0;report(el);});
            },true);
            window.__erhemaScrollTop=function(){
              var el=window.__erhemaScrollEl;
              var start=Math.max(window.pageYOffset||0,el&&el.isConnected!==false?el.scrollTop||0:0);
              try{
                if(el&&el.isConnected!==false&&el!==document.documentElement&&el!==document.body&&el!==document.scrollingElement){
                  el.scrollTo({top:0,behavior:'smooth'});
                }
                window.scrollTo({top:0,behavior:'smooth'});
              }catch(e){
                if(el){el.scrollTop=0;}
                window.scrollTo(0,0);
                return;
              }
              if(start>0){
                setTimeout(function(){
                  var now=Math.max(window.pageYOffset||0,el&&el.isConnected!==false?el.scrollTop||0:0);
                  if(now>=start-1){
                    if(el){el.scrollTop=0;}
                    window.scrollTo(0,0);
                  }
                },800);
              }
            };
            report(document.scrollingElement||document.documentElement);
          }
          setupScroll();
          function setupConvert(){
            if(window.__erhemaT2S===false||window.__erhemaConvertWatch){return;}
            function isHans(){
              if(location.hostname==='appassets.androidplatform.net'){return true;}
              var l=((document.documentElement.lang||'')+' '+(document.body.lang||'')).toLowerCase();
              if(l.indexOf('zh-cn')>=0||l.indexOf('zh-hans')>=0||l.indexOf('zhs')>=0){return true;}
              try{
                var v=(new URLSearchParams(location.search).get('lang')||'').toLowerCase();
                if(v==='zhs'||v==='zh-cn'||v==='zh-hans'){return true;}
              }catch(e){}
              return false;
            }
            if(isHans()){return;}
            var data=window.__erhemaT2SMap;
            if(!data||!data[0]||data[0].length!==data[1].length){return;}
            window.__erhemaConvertWatch=true;
            var MAP={};
            for(var i=0;i<data[0].length;i++){MAP[data[0].charAt(i)]=data[1].charAt(i);}
            var PRE=[
              ['坐著','坐着'],['站著','站着'],['看著','看着'],['拿著','拿着'],
              ['說著','说着'],['笑著','笑着'],['睡著','睡着'],['活著','活着'],
              ['接著','接着'],['隨著','随着'],['走著','走着'],['穿著','穿着'],
              ['帶著','带着'],['開著','开着'],['關著','关着'],['記著','记着'],
              ['聽著','听着'],['想著','想着'],['等著','等着'],['留著','留着'],
              ['為著','为着'],['因著','因着'],['靠著','靠着'],['憑著','凭着'],
              ['本著','本着'],['向著','向着'],['望著','望着'],['藉著','借着'],
              ['沉著','沉着'],['著手','着手'],['著眼','着眼'],['著重','着重'],
              ['著想','着想'],['著急','着急'],['著迷','着迷'],['著實','着实'],
              ['著落','着落'],['著陸','着陆'],['著墨','着墨'],
              ['藉口','借口'],['藉故','借故'],['藉由','借由'],['藉此','借此'],
              ['藉助','借助'],['藉機','借机'],['憑藉','凭借'],
              ['藉基督','借基督'],['藉耶穌','借耶穌'],['藉聖靈','借聖靈'],
              ['瞭解','了解'],['明瞭','明了'],['一目瞭然','一目了然'],
              ['項鍊','项链'],['鎖鍊','锁链'],['鐵鍊','铁链'],['鍊子','链子'],
              ['鍊條','链条'],['手鍊','手链'],['拉鍊','拉链'],['金鍊','金链'],
              ['銀鍊','银链'],['鉸鍊','铰链'],
              ['傢俱','家具'],['傢俬','家私'],['瀋陽','沈阳']
            ];
            var POST=[
              ['干坤','乾坤'],['干隆','乾隆'],['干卦','乾卦']
            ];
            function convertPart(s){
              for(var i=0;i<PRE.length;i++){if(s.indexOf(PRE[i][0])>=0){s=s.split(PRE[i][0]).join(PRE[i][1]);}}
              s=s.replace(/[\u3400-\u9FFF]/g,function(ch){return MAP[ch]||ch;});
              for(var j=0;j<POST.length;j++){if(s.indexOf(POST[j][0])>=0){s=s.split(POST[j][0]).join(POST[j][1]);}}
              return s;
            }
            var URL_RE=/((?:https?:\/\/|mailto:|tel:|www\.)[^\s<>"'，。；、）】]+)/gi;
            function convertText(s){
              if(!s){return s;}
              var parts=s.split(URL_RE);
              for(var i=0;i<parts.length;i+=2){parts[i]=convertPart(parts[i]);}
              return parts.join('');
            }
            function skipText(node){
              var p=node.parentElement;
              if(!p){return true;}
              if(p.isContentEditable){return true;}
              if(p.closest){
                if(p.closest('script,style,noscript,textarea,input,select,option,code,pre,kbd,samp,[contenteditable]:not([contenteditable="false"]),[translate="no"]')){return true;}
              }else if(/^(SCRIPT|STYLE|NOSCRIPT|TEXTAREA|INPUT|SELECT|OPTION|CODE|PRE|KBD|SAMP)$/.test(p.tagName)){
                return true;
              }
              return false;
            }
            var done=new WeakMap();
            function convertNode(node){
              if(!node||node.nodeType!==3||skipText(node)){return;}
              var cur=node.nodeValue;
              if(done.get(node)===cur){return;}
              var next=convertText(cur);
              if(next!==cur){done.set(node,next);node.nodeValue=next;}
              else{done.set(node,cur);}
            }
            var schedule=window.requestIdleCallback?function(fn){requestIdleCallback(fn,{timeout:800});}:function(fn){setTimeout(fn,16);};
            function walk(w){
              window.__erhemaConverting=true;
              var n=0;
              while(n<250){
                var node=w.nextNode();
                if(!node){window.__erhemaConverting=false;return;}
                convertNode(node);n++;
              }
              setTimeout(function(){window.__erhemaConverting=false;},0);
              schedule(function(){walk(w);});
            }
            walk(document.createTreeWalker(document.body,NodeFilter.SHOW_TEXT,null));
            var pending=[],timer=0;
            function flush(){
              timer=0;
              var list=pending;pending=[];
              for(var i=0;i<list.length;i++){
                var item=list[i];
                if(item.nodeType===3){convertNode(item);}
                else if(item.nodeType===1&&item.isConnected!==false){walk(document.createTreeWalker(item,NodeFilter.SHOW_TEXT,null));}
              }
            }
            new MutationObserver(function(records){
              if(window.__erhemaConverting){return;}
              for(var i=0;i<records.length;i++){
                var r=records[i];
                if(r.type==='characterData'){pending.push(r.target);}
                else{for(var j=0;j<r.addedNodes.length;j++){pending.push(r.addedNodes[j]);}}
              }
              if(pending.length&&!timer){timer=setTimeout(flush,250);}
            }).observe(document.body,{childList:true,subtree:true,characterData:true});
          }
          setupConvert();
          function send(){
            try{
              var bg=getComputedStyle(document.body).backgroundColor;
              var m=bg.match(/rgba?\((\d+),\s*(\d+),\s*(\d+)/);
              var dark;
              if(m){dark=(0.299*+m[1]+0.587*+m[2]+0.114*+m[3])/255<0.5;}
              else{dark=matchMedia('(prefers-color-scheme: dark)').matches;}
              var hex='';
              if(m){hex='#'+[m[1],m[2],m[3]].map(function(x){return ('0'+parseInt(x,10).toString(16)).slice(-2);}).join('');}
              if(window.ErhemaTheme){window.ErhemaTheme.setTheme(dark,hex);}
            }catch(e){}
          }
          send();
          if(!window.__erhemaThemeObserver){
            window.__erhemaThemeObserver=true;
            new MutationObserver(function(){fixBar();send();}).observe(document.documentElement,{attributes:true,attributeFilter:['data-reader-theme','class','style']});
            new MutationObserver(function(){fixBar();send();}).observe(document.body,{attributes:true,attributeFilter:['class','style']});
          }
          if(!window.__erhemaBrandObserver){
            window.__erhemaBrandObserver=true;
            var brandTimer=null;
            new MutationObserver(function(){
              if(window.__erhemaHiding||brandTimer){return;}
              brandTimer=setTimeout(function(){brandTimer=null;hideBrand();},350);
            }).observe(document.body,{childList:true,subtree:true,characterData:true});
          }
        })();
    """.trimIndent()

    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        filePathCallback?.onReceiveValue(
            if (uris.isNullOrEmpty()) null else uris.toTypedArray()
        )
        filePathCallback = null
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            Toast.makeText(
                this,
                R.string.notification_permission_denied,
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT

        setContentView(R.layout.activity_main)

        root = findViewById(R.id.root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            view.updatePadding(
                left = bars.left,
                top = bars.top,
                right = bars.right,
                bottom = bars.bottom
            )
            insets
        }

        webView = findViewById(R.id.web_view)
        progress = findViewById(R.id.progress)
        quickMenu = findViewById(R.id.quick_menu)
        quickMenu.setOnClickListener { showQuickMenu() }
        backToTop = findViewById(R.id.back_to_top)
        backToTop.setOnClickListener {
            webView.evaluateJavascript(
                "window.__erhemaScrollTop&&window.__erhemaScrollTop();",
                null
            )
        }
        prefs = AppPrefs(this)

        val initialDark = (resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        applyPageChrome(initialDark, null)

        setupWebView()

        val restored = savedInstanceState?.let { webView.restoreState(it) }
        if (restored == null) {
            webView.loadUrl(homeUrl)
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                handleBack()
            }
        })

        if (savedInstanceState == null) {
            handleShortcutIntent(intent)
        }
    }

    @SuppressLint("AddJavascriptInterface")
    private fun setupWebView() {
        WebView.setWebContentsDebuggingEnabled(BuildConfig.DEBUG)
        webView.setBackgroundColor(ContextCompat.getColor(this, R.color.window_background))

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            allowFileAccess = false
            allowContentAccess = false
            allowFileAccessFromFileURLs = false
            allowUniversalAccessFromFileURLs = false
            javaScriptCanOpenWindowsAutomatically = true
            setSupportMultipleWindows(true)
            loadsImagesAutomatically = true
            mediaPlaybackRequiresUserGesture = true
            textZoom = 100
            builtInZoomControls = false
            displayZoomControls = false
            safeBrowsingEnabled = true
            userAgentString = prefs.effectiveUa(this@MainActivity)
        }

        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)
        webView.addJavascriptInterface(ThemeBridge(), "ErhemaTheme")
        webView.addJavascriptInterface(ScrollBridge(), "ErhemaScroll")

        webView.webViewClient = createWebViewClient()
        webView.webChromeClient = createWebChromeClient()
        webView.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            handleDownload(url, userAgent, contentDisposition, mimeType)
        }
    }

    private fun createWebViewClient(): WebViewClient = object : WebViewClient() {
        override fun shouldInterceptRequest(
            view: WebView?,
            request: WebResourceRequest?
        ): WebResourceResponse? {
            val url = request?.url ?: return null
            return assetLoader.shouldInterceptRequest(url)
        }

        override fun shouldOverrideUrlLoading(
            view: WebView?,
            request: WebResourceRequest?
        ): Boolean {
            val url = request?.url ?: return false
            return handleUrl(url)
        }

        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            super.onPageStarted(view, url, favicon)
            resetBackToTop()
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            super.onPageFinished(view, url)
            if (url != null &&
                (url.startsWith("https://bible.tjc.org") || url.startsWith(errorUrl))
            ) {
                val enabled = prefs.convertTraditional && !url.startsWith(errorUrl)
                val prefix = if (enabled) {
                    "window.__erhemaT2S=true;" + t2sTableScript
                } else {
                    "window.__erhemaT2S=false;"
                }
                view?.evaluateJavascript(prefix + pageFixScript, null)
            }
        }

        override fun onReceivedError(
            view: WebView?,
            request: WebResourceRequest?,
            error: WebResourceError?
        ) {
            if (request?.isForMainFrame == true) {
                showError(error?.errorCode ?: -1)
            }
        }

        override fun onReceivedHttpError(
            view: WebView?,
            request: WebResourceRequest?,
            response: WebResourceResponse?
        ) {
            if (request?.isForMainFrame != true || response == null) return
            val code = response.statusCode
            when {
                code == 429 || code == 403 -> {
                    Toast.makeText(
                        this@MainActivity,
                        R.string.http_blocked,
                        Toast.LENGTH_LONG
                    ).show()
                }

                code >= 500 -> showError(code)
            }
        }
    }

    private fun createWebChromeClient(): WebChromeClient = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView?, newProgress: Int) {
            progress.visibility = if (newProgress >= 100) View.GONE else View.VISIBLE
        }

        override fun onCreateWindow(
            view: WebView?,
            isDialog: Boolean,
            isUserGesture: Boolean,
            resultMsg: Message?
        ): Boolean {
            if (resultMsg == null) return false

            val popup = WebView(this@MainActivity)
            popup.setBackgroundColor(ContextCompat.getColor(this@MainActivity, R.color.window_background))
            popup.settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                allowFileAccess = false
                allowContentAccess = false
                mediaPlaybackRequiresUserGesture = true
                setSupportMultipleWindows(true)
                userAgentString = prefs.effectiveUa(this@MainActivity)
            }
            popup.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val url = request?.url ?: return false
                    return handleUrl(url)
                }
            }
            popup.webChromeClient = object : WebChromeClient() {
                override fun onCloseWindow(window: WebView?) {
                    popupDialog?.dismiss()
                }
            }
            popup.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
                handleDownload(url, userAgent, contentDisposition, mimeType)
            }

            val dialog = Dialog(this@MainActivity)
            dialog.setContentView(popup)
            dialog.setOnDismissListener {
                popup.destroy()
                if (popupDialog === dialog) popupDialog = null
            }
            dialog.show()
            dialog.window?.setLayout(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT
            )
            popupDialog = dialog

            val transport = resultMsg.obj as? WebView.WebViewTransport
            if (transport == null) {
                dialog.dismiss()
                return false
            }
            transport.webView = popup
            resultMsg.sendToTarget()
            return true
        }

        override fun onCloseWindow(window: WebView?) {
            popupDialog?.dismiss()
        }

        override fun onShowFileChooser(
            webView: WebView?,
            filePathCallback: ValueCallback<Array<Uri>>?,
            fileChooserParams: WebChromeClient.FileChooserParams?
        ): Boolean {
            this@MainActivity.filePathCallback?.onReceiveValue(null)
            this@MainActivity.filePathCallback = filePathCallback
            return try {
                fileChooserLauncher.launch(arrayOf("*/*"))
                true
            } catch (e: Exception) {
                this@MainActivity.filePathCallback = null
                false
            }
        }

        override fun onPermissionRequest(request: PermissionRequest?) {
            request?.deny()
        }
    }

    private fun handleUrl(uri: Uri): Boolean {
        val scheme = uri.scheme?.lowercase() ?: return false

        if (scheme == "erhema") {
            if (uri.host == "open-browser") {
                openExternal(currentSiteUrl())
            }
            return true
        }

        if (scheme == "http" || scheme == "https") {
            val host = uri.host?.lowercase() ?: return false
            if (host == "bible.tjc.org" || host == "www.bible.tjc.org" || isAuthHost(host)) {
                return false
            }
            openExternal(uri.toString())
            return true
        }

        return try {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
            true
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, R.string.download_unsupported, Toast.LENGTH_SHORT).show()
            true
        }
    }

    private fun isAuthHost(host: String): Boolean {
        return host == "accounts.google.com" ||
            host == "accounts.googleusercontent.com" ||
            host == "myaccount.google.com" ||
            host == "ssl.gstatic.com" ||
            host == "www.gstatic.com" ||
            host == "apis.google.com"
    }

    private fun currentSiteUrl(): String {
        val url = webView.url
        return if (url != null && url.startsWith("https://bible.tjc.org")) url else homeUrl
    }

    private fun openExternal(url: String) {
        if (url.isBlank()) return
        try {
            CustomTabsIntent.Builder()
                .setShowTitle(true)
                .build()
                .launchUrl(this, Uri.parse(url))
        } catch (e: Exception) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            } catch (e2: Exception) {
                Toast.makeText(this, R.string.download_unsupported, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun applyUserAgent(ua: String) {
        webView.settings.userAgentString = ua
        webView.loadUrl(currentSiteUrl())
        Toast.makeText(this, R.string.ua_applied, Toast.LENGTH_SHORT).show()
    }

    private fun applyPageChrome(dark: Boolean, backgroundHex: String?) {
        val fallback = if (dark) "#13151c" else "#fbfbf8"
        val color = try {
            if (backgroundHex.isNullOrBlank()) Color.parseColor(fallback)
            else Color.parseColor(backgroundHex)
        } catch (e: Exception) {
            Color.parseColor(fallback)
        }

        root.setBackgroundColor(color)
        window.decorView.setBackgroundColor(color)
        if (::webView.isInitialized) {
            webView.setBackgroundColor(color)
        }
        if (::quickMenu.isInitialized) {
            styleSideButton(quickMenu, dark)
        }
        if (::backToTop.isInitialized) {
            styleSideButton(backToTop, dark)
        }
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }

    private fun styleSideButton(button: ImageButton, dark: Boolean) {
        val radius = 10 * resources.displayMetrics.density
        val iconColor = if (dark) Color.parseColor("#F2F2F2") else Color.parseColor("#303030")
        val pillColor = if (dark) Color.parseColor("#66000000") else Color.parseColor("#66FFFFFF")
        button.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(pillColor)
            cornerRadii = floatArrayOf(radius, radius, 0f, 0f, 0f, 0f, radius, radius)
        }
        button.imageTintList = ColorStateList.valueOf(iconColor)
    }

    private fun showBackToTop(show: Boolean) {
        if (!::backToTop.isInitialized || show == backToTopVisible) return
        backToTopVisible = show
        if (show) {
            backToTop.visibility = View.VISIBLE
            backToTop.animate().alpha(SIDE_BUTTON_ALPHA).setDuration(180L).start()
        } else {
            backToTop.animate().alpha(0f).setDuration(140L).withEndAction {
                if (!backToTopVisible) {
                    backToTop.visibility = View.INVISIBLE
                }
            }.start()
        }
    }

    private fun resetBackToTop() {
        backToTopVisible = false
        if (::backToTop.isInitialized) {
            backToTop.animate().cancel()
            backToTop.alpha = 0f
            backToTop.visibility = View.INVISIBLE
        }
    }

    private fun handleDownload(
        url: String,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?
    ) {
        val uri = Uri.parse(url)
        if (uri.scheme != "http" && uri.scheme != "https") {
            Toast.makeText(this, R.string.download_unsupported, Toast.LENGTH_LONG).show()
            openExternal(currentSiteUrl())
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
        val request = DownloadManager.Request(uri).apply {
            setTitle(fileName)
            setDescription("eRhema")
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            setAllowedOverMetered(true)
            setAllowedOverRoaming(true)
            CookieManager.getInstance().getCookie(url)?.let { addRequestHeader("Cookie", it) }
            addRequestHeader(
                "User-Agent",
                userAgent ?: prefs.effectiveUa(this@MainActivity)
            )
        }

        try {
            val manager = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            manager.enqueue(request)
            Toast.makeText(this, R.string.download_started, Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, R.string.download_failed, Toast.LENGTH_LONG).show()
        }
    }

    private fun showError(code: Int) {
        if (webView.url?.startsWith(errorUrl) == true) return
        progress.visibility = View.GONE
        webView.loadUrl("$errorUrl?code=$code")
    }

    private fun handleBack() {
        if (popupDialog?.isShowing == true) {
            popupDialog?.dismiss()
            return
        }
        if (webView.canGoBack()) {
            webView.goBack()
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastBackPressAt <= 2000L) {
            finish()
        } else {
            lastBackPressAt = now
            Toast.makeText(this, R.string.back_again_to_exit, Toast.LENGTH_SHORT).show()
        }
    }

    private fun showQuickMenu() {
        val popup = PopupMenu(this, quickMenu, Gravity.END)
        popup.menuInflater.inflate(R.menu.menu_quick, popup.menu)
        popup.menu.findItem(R.id.quick_convert)?.isChecked = prefs.convertTraditional
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.quick_ua -> showSettings()
                R.id.quick_browser -> openExternal(currentSiteUrl())
                R.id.quick_refresh -> webView.reload()
                R.id.quick_convert -> toggleTraditionalConversion()
                R.id.quick_share -> shareCurrentUrl()
                R.id.quick_about -> showAbout()
                else -> return@setOnMenuItemClickListener false
            }
            true
        }
        popup.show()
    }

    private fun toggleTraditionalConversion() {
        val enabled = !prefs.convertTraditional
        prefs.convertTraditional = enabled
        Toast.makeText(
            this,
            if (enabled) R.string.convert_t2s_on else R.string.convert_t2s_off,
            Toast.LENGTH_SHORT
        ).show()
        webView.reload()
    }

    private fun showSettings() {
        SettingsDialog.show(
            this,
            prefs,
            webView.settings.userAgentString
        ) { ua -> applyUserAgent(ua) }
    }

    private fun shareCurrentUrl() {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, currentSiteUrl())
        }
        try {
            startActivity(Intent.createChooser(send, getString(R.string.menu_share)))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, R.string.download_unsupported, Toast.LENGTH_SHORT).show()
        }
    }

    private fun showAbout() {
        AlertDialog.Builder(this)
            .setTitle(R.string.about_title)
            .setMessage(
                getString(
                    R.string.about_message,
                    BuildConfig.VERSION_NAME,
                    BuildConfig.VERSION_CODE
                )
            )
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    private fun handleShortcutIntent(intent: Intent?) {
        when (intent?.action) {
            ACTION_OPEN_SETTINGS -> webView.post { showSettings() }
            ACTION_OPEN_BROWSER -> openExternal(currentSiteUrl())
            ACTION_REFRESH -> webView.reload()
            ACTION_SHARE -> shareCurrentUrl()
            ACTION_ABOUT -> showAbout()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShortcutIntent(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::webView.isInitialized) {
            webView.saveState(outState)
        }
    }

    override fun onPause() {
        super.onPause()
        if (::webView.isInitialized) {
            webView.onPause()
            webView.pauseTimers()
        }
        CookieManager.getInstance().flush()
    }

    override fun onResume() {
        super.onResume()
        if (::webView.isInitialized) {
            webView.resumeTimers()
            webView.onResume()
        }
    }

    override fun onDestroy() {
        popupDialog?.dismiss()
        if (::webView.isInitialized) {
            webView.stopLoading()
            webView.destroy()
        }
        super.onDestroy()
    }

    inner class ThemeBridge {
        @JavascriptInterface
        fun setTheme(dark: Boolean, backgroundHex: String) {
            if (!::webView.isInitialized) return
            runOnUiThread {
                val host = webView.url?.let { Uri.parse(it).host } ?: return@runOnUiThread
                if (host != "bible.tjc.org" && host != "appassets.androidplatform.net") {
                    return@runOnUiThread
                }
                applyPageChrome(dark, backgroundHex)
            }
        }
    }

    inner class ScrollBridge {
        @JavascriptInterface
        fun setScrollState(canScrollTop: Boolean) {
            if (!::webView.isInitialized) return
            runOnUiThread {
                val host = webView.url?.let { Uri.parse(it).host } ?: return@runOnUiThread
                if (host != "bible.tjc.org" && host != "appassets.androidplatform.net") {
                    return@runOnUiThread
                }
                showBackToTop(canScrollTop)
            }
        }
    }

    companion object {
        private const val SIDE_BUTTON_ALPHA = 0.45f
        private const val ACTION_OPEN_SETTINGS = "io.github.iyaoyaoo.erhema.OPEN_SETTINGS"
        private const val ACTION_OPEN_BROWSER = "io.github.iyaoyaoo.erhema.OPEN_BROWSER"
        private const val ACTION_REFRESH = "io.github.iyaoyaoo.erhema.REFRESH"
        private const val ACTION_SHARE = "io.github.iyaoyaoo.erhema.SHARE"
        private const val ACTION_ABOUT = "io.github.iyaoyaoo.erhema.ABOUT"
    }
}
