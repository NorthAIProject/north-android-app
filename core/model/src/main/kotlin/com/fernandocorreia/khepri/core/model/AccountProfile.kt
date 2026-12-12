package com.fernandocorreia.khepri.core.model

/** Who the signed-in account is, as `/me` answered. [displayName] is required by the server but may be empty. */
public data class AccountProfile(val userId: String, val displayName: String)
