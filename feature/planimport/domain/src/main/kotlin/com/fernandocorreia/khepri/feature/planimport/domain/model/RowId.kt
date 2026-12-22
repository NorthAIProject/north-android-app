package com.fernandocorreia.khepri.feature.planimport.domain.model

import java.util.UUID

/**
 * A row's identity while a draft is reviewed. It never leaves the phone, and a draft fresh from the server has new
 * ones.
 */
internal fun newRowId(): String = UUID.randomUUID().toString()
