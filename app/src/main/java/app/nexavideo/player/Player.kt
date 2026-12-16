package app.nexavideo.player

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

private fun Context.browse(uri: Uri) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE))
    } catch (_: ActivityNotFoundException) {
        android.widget.Toast.makeText(this, "Nenhum navegador instalado.", android.widget.Toast.LENGTH_SHORT).show()
    }
}

internal fun playbackError(code: String) = when (code) {
    "101", "150" -> "O responsável pelo vídeo não permite reprodução incorporada ($code)."
    "153" -> "O YouTube não reconheceu o aplicativo (153). Atualize o Android System WebView."
    "100" -> "Vídeo privado ou removido (100)."
    "2" -> "Identificador de vídeo inválido (2)."
    else -> "Falha na reprodução. Verifique a conexão e tente novamente."
}

@Composable
fun Player(
    videoId: String,
    modifier: Modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp).aspectRatio(16f / 9),
    startSeconds: Int = 0,
    autoplay: Boolean = false,
    onProgress: (Int) -> Unit = {}
) = key(videoId) {
    val context = LocalContext.current
    var attempt by remember { mutableIntStateOf(0) }
    key(attempt) {
        var error by remember { mutableStateOf<String?>(null) }
        if (!videoId.matches(Regex("[a-zA-Z0-9_-]{11}"))) {
            Text(playbackError("2"))
        } else if (error != null) {
            Column(Modifier.padding(12.dp)) {
                Text(error.orEmpty())
                TextButton({ attempt++ }) { Text("Tentar novamente") }
                Button({ context.browse(Uri.parse("https://www.youtube.com/watch?v=$videoId")) }) {
                    Text("Abrir no YouTube")
                }
            }
        } else {
            EmbeddedPlayer(videoId, modifier, startSeconds, autoplay, onProgress) { error = it }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun EmbeddedPlayer(
    id: String,
    modifier: Modifier,
    start: Int,
    autoplay: Boolean,
    onProgress: (Int) -> Unit,
    fail: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val progress by rememberUpdatedState(onProgress)
    var ready by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }
    var pendingPlay by remember { mutableStateOf(autoplay) }
    var resumed by remember { mutableStateOf(false) }
    var exitFullScreen by remember { mutableStateOf<(() -> Unit)?>(null) }
    val web = remember {
        runCatching { WebView(context) }.getOrNull()
    }
    if (web == null) {
        LaunchedEffect(Unit) { fail("Instale ou atualize o Android System WebView.") }
        return
    }
    BackHandler(exitFullScreen != null) { exitFullScreen?.invoke() }
    LaunchedEffect(ready) {
        if (!ready) {
            delay(25_000)
            fail("O player demorou para responder. Verifique a conexão.")
        }
    }
    // Only start scripted playback with a foreground, majority-visible player.
    LaunchedEffect(ready, visible, resumed, exitFullScreen) {
        if (ready && visible && resumed && pendingPlay) {
            pendingPlay = false
            web.evaluateJavascript("player.playVideo()", null)
        } else if (ready && !visible && exitFullScreen == null) {
            web.evaluateJavascript("pauseVideo()", null)
        }
    }
    DisposableEffect(web, lifecycle) {
        val listener = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    resumed = false
                    web.evaluateJavascript("window.pauseVideo && pauseVideo()", null)
                    web.onPause()
                }
                Lifecycle.Event.ON_RESUME -> {
                    web.onResume()
                    resumed = true
                }
                else -> Unit
            }
        }
        lifecycle.addObserver(listener)
        onDispose {
            lifecycle.removeObserver(listener)
            exitFullScreen?.invoke()
        }
    }
    AndroidView(
        modifier = modifier.background(Color.Black).onGloballyPositioned {
            val bounds = it.boundsInWindow()
            visible = bounds.width * bounds.height > it.size.width.toFloat() * it.size.height / 2
        },
        factory = {
            web.apply {
                setBackgroundColor(android.graphics.Color.BLACK)
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    allowFileAccess = false
                    allowContentAccess = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    mediaPlaybackRequiresUserGesture = !autoplay
                }
                webViewClient = object : WebViewClient() {
                    override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                        fail(playbackError("renderer"))
                        return true
                    }
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        if (!request.isForMainFrame) return false
                        if (request.url.scheme == "https") context.browse(request.url)
                        return true
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                        val activity = context.activity()
                        if (activity == null || exitFullScreen != null) {
                            callback.onCustomViewHidden()
                            return
                        }
                        val root = activity.window.decorView as ViewGroup
                        val controller = WindowCompat.getInsetsController(activity.window, root)
                        val orientation = activity.requestedOrientation
                        root.addView(view, ViewGroup.LayoutParams(-1, -1))
                        controller.hide(WindowInsetsCompat.Type.systemBars())
                        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        exitFullScreen = {
                            exitFullScreen = null
                            root.removeView(view)
                            controller.show(WindowInsetsCompat.Type.systemBars())
                            activity.requestedOrientation = orientation
                            callback.onCustomViewHidden()
                        }
                    }

                    override fun onHideCustomView() { exitFullScreen?.invoke() }

                    // The local top-level HTML reports only bounded values. No native JS bridge.
                    override fun onReceivedTitle(view: WebView, title: String?) {
                        when {
                            title == "ready" -> {
                                ready = true
                                if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
                                    web.evaluateJavascript("pauseVideo()", null)
                            }
                            title?.startsWith("error:") == true -> fail(playbackError(title.substringAfter(':')))
                            title?.startsWith("time:") == true ->
                                title.substringAfter(':').toIntOrNull()?.takeIf { it >= 0 }?.let(progress)
                        }
                    }
                }
                // YouTube requires the application's HTTPS origin as HTTP Referer.
                val origin = "https://${context.packageName}"
                loadDataWithBaseURL("$origin/", html(id, origin, start), "text/html", "UTF-8", null)
            }
        },
        onRelease = {
            exitFullScreen?.invoke()
            it.stopLoading()
            it.webChromeClient = null
            it.webViewClient = WebViewClient()
            it.destroy()
        },
        update = {}
    )
}

private fun html(id: String, origin: String, start: Int) = """
<!doctype html><html><head>
<meta name="viewport" content="width=device-width,initial-scale=1">
<meta name="referrer" content="strict-origin-when-cross-origin">
<style>body,html,#video{margin:0;width:100%;height:100%;border:0;background:black}</style>
</head><body><div id="video"></div><script>
let player, timer;
function report() {
    document.title='time:'+Math.floor(player.getCurrentTime());
}
function pauseVideo() {
    if(player && player.pauseVideo) player.pauseVideo();
}
function onYouTubeIframeAPIReady(){
    player = new YT.Player('video', {
        videoId:'$id',width:'100%',height:'100%',
        playerVars:{origin:'$origin',playsinline:1,controls:1,autoplay:0,start:${start.coerceAtLeast(0)}},
        events:{
            onReady(){ document.title='ready'; },
            onError(e){clearInterval(timer); document.title='error:'+e.data;},
            onStateChange(e){
                clearInterval(timer);
                if(e.data===1){ report(); timer=setInterval(report,10000); }
                if(e.data===2) report();
                if(e.data===0) document.title='time:0';
            }
        }
    });
}
</script><script src="https://www.youtube.com/iframe_api"></script></body></html>
""".trimIndent()
