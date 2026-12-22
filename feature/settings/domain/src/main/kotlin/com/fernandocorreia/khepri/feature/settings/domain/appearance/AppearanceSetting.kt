package com.fernandocorreia.khepri.feature.settings.domain.appearance

/** How the person wants the app drawn: as the phone, or always light or dark. [wire] is what the profile stores. */
enum class AppearanceSetting(val wire: String) {
    System("system"),
    Light("light"),
    Dark("dark");

    companion object {
        /** The stored value. Missing, or one added after this build shipped, means following the phone. */
        fun of(wire: String?): AppearanceSetting = entries.firstOrNull { it.wire == wire } ?: System
    }
}
