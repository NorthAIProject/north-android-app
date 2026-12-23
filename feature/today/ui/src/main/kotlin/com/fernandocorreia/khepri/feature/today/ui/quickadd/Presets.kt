package com.fernandocorreia.khepri.feature.today.ui.quickadd

import androidx.annotation.StringRes
import com.fernandocorreia.khepri.core.ui.R

/** iOS `DayMath`'s presets. The server knows each by its [key]. */
@Suppress("MagicNumber") // The milligrams are the presets.
enum class CaffeinePreset(val key: String, @StringRes val label: Int, val mg: Int) {
    Espresso("espresso", R.string.espresso, 63),
    Coffee("coffee", R.string.coffee, 100),
    Tea("tea", R.string.tea, 45),
    EnergyDrink("energy_drink", R.string.energy_drink, 80),
    Cola("cola", R.string.cola, 35),
}

enum class SupplementPreset(val key: String, @StringRes val label: Int) {
    Omega3("omega3", R.string.omega_3_epa_dha),
    VitaminD3("vitamin_d3", R.string.vitamin_d3),
    Multivitamin("multivitamin", R.string.multivitamin),
    Magnesium("magnesium", R.string.magnesium),
    VitaminC("vitamin_c", R.string.vitamin_c),
    B12("b12", R.string.vitamin_b12),
    Iron("iron", R.string.iron),
    Zinc("zinc", R.string.zinc),
    Calcium("calcium", R.string.calcium),
    Psyllium("psyllium", R.string.psyllium_husk),
    Creatine("creatine", R.string.creatine),
}

internal val WaterPresets = listOf(250, 330, 500)
