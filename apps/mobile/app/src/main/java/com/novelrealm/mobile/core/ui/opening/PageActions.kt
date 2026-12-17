package com.novelrealm.mobile.core.ui.opening

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import com.novelrealm.mobile.R

fun Context.sharePage(url: String) {
    val share = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url)

    startActivity(Intent.createChooser(share, getString(R.string.common_share)))
}

// A device may have no browser, and then the page has nowhere else to open.
fun Context.openInBrowser(url: String) {
    runCatching { startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addCategory(Intent.CATEGORY_BROWSABLE)) }
}
