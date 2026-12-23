package com.jc.pdf

import android.content.Intent
import android.net.Uri

/** Separate public Android "Open with" activity. No Hub permission is relaxed. */
class ExternalPdfActivity : PdfActivity() {
    override val externalEntry = true
}

/** Never accept file://, non-PDF MIME, SEND extras or network URLs. */
internal fun externalPdfUri(intent: Intent?, resolveMime: (Uri) -> String? = { null }): Uri? {
    if (intent?.action != Intent.ACTION_VIEW) return null
    val uri = intent.data ?: return null
    if (uri.scheme != "content" || uri.authority.isNullOrBlank()) return null
    val mime = intent.type ?: resolveMime(uri)
    return uri.takeIf { "application/pdf".equals(mime, ignoreCase = true) }
}
