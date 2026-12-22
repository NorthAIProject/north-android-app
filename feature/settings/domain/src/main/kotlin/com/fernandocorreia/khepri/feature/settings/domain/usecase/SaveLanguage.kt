package com.fernandocorreia.khepri.feature.settings.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.language.LanguageChoice
import com.fernandocorreia.khepri.feature.settings.domain.model.Profile
import javax.inject.Inject

/**
 * Saves the profile, then puts the app in the language the account now holds, even if the page has been left. The
 * server writes in that language too, so every screen reloads what it holds, not only those that show the profile.
 */
class SaveLanguage
@Inject
constructor(
    private val saveProfile: SaveProfile,
    private val language: LanguageChoice,
    private val bus: DataChangeBus,
    private val writes: AccountWrites,
) {
    suspend operator fun invoke(profile: Profile): Outcome<Profile> = writes.run {
        saveProfile(profile).also {
            if (it is Outcome.Ok) {
                (DataScope.entries - DataScope.Profile).forEach(bus::changed)
                language.saved(it.value.locale)
            }
        }
    }
}
