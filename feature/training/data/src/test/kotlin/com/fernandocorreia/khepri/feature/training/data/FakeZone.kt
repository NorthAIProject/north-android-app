package com.fernandocorreia.khepri.feature.training.data

import com.fernandocorreia.khepri.core.common.AccountZone
import java.time.ZoneId

internal class FakeZone(override var zone: ZoneId?) : AccountZone
