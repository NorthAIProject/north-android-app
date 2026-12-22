package com.fernandocorreia.khepri.core.model

/**
 * A file the person picked: a content [uri] with its display [name], reported [mimeType] and [size] in bytes (-1 when
 * its provider does not say).
 */
public data class PickedFile(val uri: String, val name: String, val mimeType: String, val size: Long)
