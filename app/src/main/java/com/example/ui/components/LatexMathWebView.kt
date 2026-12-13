package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONObject

private class MathWebViewBridge(
    private val onHeightUpdated: (Int) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun onHeightChanged(heightDp: Int) {
        if (heightDp > 0) {
            mainHandler.post {
                onHeightUpdated(heightDp)
            }
        }
    }
}

private fun Color.toCssHex(): String {
    val argb = toArgb()
    val r = (argb shr 16) and 0xFF
    val g = (argb shr 8) and 0xFF
    val b = argb and 0xFF
    return String.format("#%02X%02X%02X", r, g, b)
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LatexMathWebView(
    markdown: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme

    var measuredHeightDp by remember { mutableIntStateOf(64) }
    var isPageReady by remember { mutableStateOf(false) }

    val fgHex = colorScheme.onSurface.toCssHex()
    val mutedHex = colorScheme.onSurfaceVariant.toCssHex()
    val accentHex = colorScheme.primary.toCssHex()
    val amberHex = colorScheme.secondary.toCssHex()
    val emeraldHex = colorScheme.tertiary.toCssHex()
    val codeBgHex = colorScheme.surfaceVariant.toCssHex()
    val borderHex = colorScheme.outlineVariant.toCssHex()

    val bridge = remember {
        MathWebViewBridge { newHeight ->
            if (kotlin.math.abs(newHeight - measuredHeightDp) > 2) {
                measuredHeightDp = newHeight.coerceAtLeast(40)
            }
        }
    }

    val webView = remember {
        WebView(context).apply {
            setBackgroundColor(AndroidColor.TRANSPARENT)
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = true
            overScrollMode = WebView.OVER_SCROLL_NEVER
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = false
                allowFileAccess = true
                cacheMode = WebSettings.LOAD_NO_CACHE
                builtInZoomControls = false
                displayZoomControls = false
            }
            addJavascriptInterface(bridge, "AndroidBridge")
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    isPageReady = true
                }
            }
            loadUrl("file:///android_asset/katex/math_renderer.html")
        }
    }

    DisposableEffect(webView) {
        onDispose {
            webView.removeJavascriptInterface("AndroidBridge")
            webView.destroy()
        }
    }

    LaunchedEffect(
        isPageReady,
        markdown,
        fgHex,
        mutedHex,
        accentHex,
        amberHex,
        emeraldHex,
        codeBgHex,
        borderHex
    ) {
        if (!isPageReady) return@LaunchedEffect
        val payload = JSONObject().apply {
            put("markdown", markdown)
            put(
                "colors",
                JSONObject().apply {
                    put("fg", fgHex)
                    put("muted", mutedHex)
                    put("accent", accentHex)
                    put("amber", amberHex)
                    put("emerald", emeraldHex)
                    put("codeBg", codeBgHex)
                    put("border", borderHex)
                }
            )
        }
        webView.evaluateJavascript("window.renderLesson($payload);", null)
    }

    AndroidView(
        factory = { webView },
        modifier = modifier
            .fillMaxWidth()
            .height(measuredHeightDp.dp)
    )
}
