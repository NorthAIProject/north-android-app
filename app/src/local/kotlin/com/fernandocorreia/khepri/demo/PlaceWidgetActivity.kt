package com.fernandocorreia.khepri.demo

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.os.Bundle

/** Asks the launcher to place a widget, for the flows: neither adb nor Maestro can drag one from the picker. */
internal class PlaceWidgetActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val widgets = AppWidgetManager.getInstance(this)
        val wanted = intent.getStringExtra("widget").orEmpty()
        widgets
            .getInstalledProvidersForPackage(packageName, null)
            .firstOrNull { it.provider.className.endsWith(".$wanted") }
            ?.let { widgets.requestPinAppWidget(it.provider, null, null) }
        finish()
    }
}
