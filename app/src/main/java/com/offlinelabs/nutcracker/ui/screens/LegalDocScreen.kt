package com.offlinelabs.nutcracker.ui.screens

import android.content.Intent
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.ui.components.AppTopBar

/** Raw HTML resource of [type]. */
private fun LegalDocumentType.rawRes(): Int = when (this) {
    LegalDocumentType.TERMS -> R.raw.terms
    LegalDocumentType.PRIVACY -> R.raw.privacy
}

/** Wraps [raw] so its text takes [textHex] and its background stays transparent. */
internal fun themedLegalHtml(raw: String, textHex: String): String {
    val css = """
        <style>
          html, body { background: transparent !important; }
          body { color: $textHex !important; }
          h1, h2, h3, h4, h5, h6 { color: $textHex !important; }
          a { color: inherit; text-decoration: underline; }
          html, body { overflow-x: hidden; }
          img, table, pre, code, div { max-width: 100%; box-sizing: border-box; }
        </style>
    """.trimIndent()
    return if (raw.contains("</head>", ignoreCase = true)) {
        raw.replace(Regex("</head>", RegexOption.IGNORE_CASE), css + "</head>")
    } else {
        "<head>$css</head>$raw"
    }
}

/**
 * The one screen for the Terms of Use and the Privacy Policy. With [onAccept] it is the first-launch
 * gate: no back arrow, and an Accept button pinned at the bottom that unlocks once the text is
 * scrolled to its end (system Back leaves the app, so the terms can't be bypassed).
 */
@Composable
fun LegalDocScreen(
    documentType: LegalDocumentType,
    onBackClick: () -> Unit,
    onAccept: (() -> Unit)? = null
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var isLoading by remember { mutableStateOf(true) }
    var hasError by remember { mutableStateOf(false) }
    var reachedEnd by remember { mutableStateOf(false) }
    val acceptMode = onAccept != null
    val textHex = String.format("#%06X", 0xFFFFFF and MaterialTheme.colorScheme.onBackground.toArgb())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        AppTopBar(
            title = stringResource(
                when (documentType) {
                    LegalDocumentType.TERMS -> R.string.terms_of_use
                    LegalDocumentType.PRIVACY -> R.string.privacy_policy
                }
            ),
            onBack = if (acceptMode) null else onBackClick
        )

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (hasError) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = stringResource(R.string.error_loading_document),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = {
                        hasError = false
                        isLoading = true
                    }) {
                        Text(stringResource(R.string.retry))
                    }
                }
            } else {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.apply {
                                javaScriptEnabled = false
                                domStorageEnabled = false
                                loadWithOverviewMode = true
                                useWideViewPort = true
                                defaultTextEncodingName = "utf-8"
                            }
                            setBackgroundColor(0x00000000)
                            isHorizontalScrollBarEnabled = false
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    isLoading = false
                                    reachedEnd = !this@apply.canScrollVertically(1)
                                }

                                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                    val uri = request?.url ?: return false
                                    return try {
                                        view?.context?.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                        true
                                    } catch (_: Exception) {
                                        false
                                    }
                                }
                            }
                            setOnScrollChangeListener { _, _, _, _, _ ->
                                reachedEnd = !canScrollVertically(1)
                            }
                        }
                    },
                    update = { webView ->
                        try {
                            val raw = webView.context.resources.openRawResource(documentType.rawRes())
                                .bufferedReader().use { it.readText() }
                            // Reload only when the document or the text colour changed, not on every scroll
                            val html = themedLegalHtml(raw, textHex)
                            if (webView.tag != html) {
                                webView.tag = html
                                webView.loadDataWithBaseURL("file:///android_res/raw/", html, "text/html", "utf-8", null)
                            }
                        } catch (_: Exception) {
                            hasError = true
                            isLoading = false
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (isLoading && !hasError) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        }

        if (onAccept != null) {
            HorizontalDivider()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!reachedEnd) {
                    Text(
                        text = stringResource(R.string.terms_of_use_scroll_to_continue),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Button(
                    onClick = onAccept,
                    enabled = reachedEnd,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text(
                        text = stringResource(R.string.terms_of_use_agree),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

enum class LegalDocumentType(val key: String) {
    TERMS("terms"),
    PRIVACY("privacy");

    companion object {
        fun fromKey(key: String): LegalDocumentType? = entries.firstOrNull { it.key == key }
    }
}
