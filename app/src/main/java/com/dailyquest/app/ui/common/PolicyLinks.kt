package com.dailyquest.app.ui.common

import android.content.Context
import android.content.Intent
import android.net.Uri

object PolicyLinks {
    const val TERMS = "https://54-116-59-224.sslip.io/terms"
    const val PRIVACY = "https://54-116-59-224.sslip.io/privacy"
    const val ACCOUNT_DELETION = "https://54-116-59-224.sslip.io/account-deletion"
}

fun openExternalLink(context: Context, url: String): Boolean {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return runCatching { context.startActivity(intent) }.isSuccess
}
