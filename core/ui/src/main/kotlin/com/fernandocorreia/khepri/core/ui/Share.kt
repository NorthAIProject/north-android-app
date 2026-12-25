package com.fernandocorreia.khepri.core.ui

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri

/** The system share sheet for [text] (iOS `ShareLink`). */
public fun Context.shareText(text: String): Unit =
    choose(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text))

/**
 * The system share sheet for the picture at [uri], an address of `SharedPictures`, with [text], if any, beside it for
 * the apps that take both. The sheet shows the picture under [title].
 */
@SuppressLint("UseKtx") // core-ktx is not in the catalog; a new dependency needs the owner.
public fun Context.sharePicture(uri: String, title: String, text: String? = null) {
    val picture = Uri.parse(uri)
    choose(
        Intent(Intent.ACTION_SEND)
            .setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, picture)
            .putExtra(Intent.EXTRA_TITLE, title)
            .putExtra(Intent.EXTRA_TEXT, text)
            .apply {
                // The grant travels with the clip, to the sheet's own preview too.
                clipData = ClipData.newRawUri(title, picture)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
    )
}

private fun Context.choose(send: Intent) =
    startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
