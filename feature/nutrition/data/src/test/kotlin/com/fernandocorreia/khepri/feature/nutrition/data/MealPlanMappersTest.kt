package com.fernandocorreia.khepri.feature.nutrition.data

import com.fernandocorreia.khepri.core.api.ApiJson
import com.fernandocorreia.khepri.core.api.model.MealPlanListDto
import com.fernandocorreia.khepri.feature.nutrition.data.remote.toDto
import com.fernandocorreia.khepri.feature.nutrition.data.remote.toSummaries
import com.fernandocorreia.khepri.feature.nutrition.domain.model.MealPlanEdit
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlanMode
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class MealPlanMappersTest {
    @Test
    fun `a mode this build does not know follows the stricter rules`() {
        val golden = NutritionServer.golden("nutrition-plans").replace("\"advanced\"", "\"someday\"")
        val plan = ApiJson.default.decodeFromString<MealPlanListDto>(golden).toSummaries().single()
        assertEquals(PlanMode.Easy, plan.mode)
    }

    @Test
    fun `settings are sent whole, with what was confirmed`() {
        val back = MealPlanEdit.Settings("Week", "Mine", "mid_carb", PlanMode.Easy, confirmReset = true)
        assertEquals(
            """{"name":"Week","planType":"mid_carb","mode":"easy","description":"Mine",""" +
                """"confirmReset":true,"confirmOverage":false}""",
            ApiJson.default.encodeToString(back.toDto(confirmOverage = false)),
        )
    }
}
