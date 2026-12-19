package com.fernandocorreia.khepri.core.common

/** This build's version, as Settings' footer shows it: "1.0 (42)" (iOS `Bundle.versionDescription`). */
public data class AppVersion(val name: String, val code: Long) {
    override fun toString(): String = "$name ($code)"
}
