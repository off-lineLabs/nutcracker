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
import androidx.compose.runtime.saveable.rememberSaveable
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
 * Whether the reader has seen the end of a document: the content must be measured
 * ([contentHeightPx] > 0, [viewHeightPx] > 0) and the visible window ([scrollY] + [viewHeightPx])
 * must reach its end within [tolerancePx]. Content that fits on screen counts as read at once.
 * Unmeasured content is never "read".
 */
internal fun hasReachedEnd(contentHeightPx: Int, scrollY: Int, viewHeightPx: Int, tolerancePx: Int = 4): Boolean =
    contentHeightPx > 0 && viewHeightPx > 0 && scrollY + viewHeightPx >= contentHeightPx - tolerancePx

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
    // Latched: once the end was seen it stays seen (also across rotation)
    var reachedEnd by rememberSaveable(documentType) { mutableStateOf(false) }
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
                        object : WebView(ctx) {
                            /** Height of the whole laid-out document in px (0 until it has one). */
                            fun contentRangePx(): Int = computeVerticalScrollRange()
                        }.apply {
                            fun check() {
                                if (!reachedEnd && hasReachedEnd(contentRangePx().let { r -> if (contentHeight > 0) r else 0 }, scrollY, height)) {
                                    reachedEnd = true
                                }
                            }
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
                                    // The page has no height yet here: look again once it has been laid out
                                    listOf(0L, 150L, 400L, 900L).forEach { d -> postDelayed({ check() }, d) }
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
                            setOnScrollChangeListener { _, _, _, _, _ -> check() }
                            addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> check() }
                        }
                    },
                    update = { webView ->
                        try {
                            // Read and reload only when the document or the text colour changed
                            val key = "${documentType.key}|$textHex"
                            if (webView.tag != key) {
                                val raw = webView.context.resources.openRawResource(documentType.rawRes())
                                    .bufferedReader().use { it.readText() }
                                webView.tag = key
                                webView.loadDataWithBaseURL("file:///android_res/raw/", themedLegalHtml(raw, textHex), "text/html", "utf-8", null)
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
