package com.fernandocorreia.khepri.core.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import android.text.format.DateFormat
import androidx.core.app.LocaleManagerCompat
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Words for what is shown outside the app's own screens, as a notification or a widget is. From Android 13 the process
 * speaks the app's language; before, only an activity does, and this reads it from a file, so never on the main thread.
 */
@SuppressLint("AppBundleLocaleChanges") // `:app` turns the split by language off; lint does not see it from here.
public fun Context.inAppLanguage(): Context {
    val own = LocaleManagerCompat.getApplicationLocales(this)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU || own.isEmpty) return this
    val configuration = Configuration(resources.configuration)
    configuration.setLocales(LocaleList.forLanguageTags(own.toLanguageTags()))
    return createConfigurationContext(configuration)
}

/** The language these words are in. */
public val Context.language: Locale
    get() = resources.configuration.locales[0]

/** [timeOfDay] outside a composition. */
public fun Context.clock(time: LocalTime): String {
    val skeleton = if (DateFormat.is24HourFormat(this)) "Hm" else "hm"
    return DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(language, skeleton), language).format(time)
}
