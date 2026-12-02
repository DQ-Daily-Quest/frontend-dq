package com.dailyquest.app.ui.common

import android.content.Context
import android.content.Intent
import android.net.Uri

object PolicyLinks {
    const val TERMS = "https://playdailyquest.com/terms"
    const val PRIVACY = "https://playdailyquest.com/privacy"
    const val ACCOUNT_DELETION = "https://playdailyquest.com/account-deletion"
}

fun openExternalLink(context: Context, url: String): Boolean {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return runCatching { context.startActivity(intent) }.isSuccess
}
