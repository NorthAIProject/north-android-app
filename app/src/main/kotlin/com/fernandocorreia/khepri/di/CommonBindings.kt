package com.fernandocorreia.khepri.di

import com.fernandocorreia.khepri.BuildConfig
import com.fernandocorreia.khepri.background.ServiceGraceStarter
import com.fernandocorreia.khepri.core.api.ApiJson
import com.fernandocorreia.khepri.core.common.AccountClock
import com.fernandocorreia.khepri.core.common.AccountZone
import com.fernandocorreia.khepri.core.common.AccountZoneClock
import com.fernandocorreia.khepri.core.common.ApiBaseUrl
import com.fernandocorreia.khepri.core.common.AppVersion
import com.fernandocorreia.khepri.core.common.ApplicationScope
import com.fernandocorreia.khepri.core.common.BackgroundGrace
import com.fernandocorreia.khepri.core.common.ConsentSignal
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.DefaultDispatcherProvider
import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.common.GraceKeeper
import com.fernandocorreia.khepri.core.common.GraceStarter
import com.fernandocorreia.khepri.core.common.SharedFlowConsentSignal
import com.fernandocorreia.khepri.core.common.SharedFlowDataChangeBus
import com.fernandocorreia.khepri.core.common.SignOutAction
import com.fernandocorreia.khepri.core.common.SystemZoneClock
import com.fernandocorreia.khepri.core.common.WireJson
import com.fernandocorreia.khepri.session.ExplicitSignOut
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Provider
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.json.Json

/** Hilt bindings for `:core:model` and `:core:common`, which are plain Kotlin and cannot hold Hilt modules. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class CommonBindings {
    @Binds @Singleton abstract fun dataChangeBus(bus: SharedFlowDataChangeBus): DataChangeBus

    @Binds @Singleton abstract fun consentSignal(signal: SharedFlowConsentSignal): ConsentSignal

    @Binds abstract fun dispatchers(provider: DefaultDispatcherProvider): DispatcherProvider

    @Binds abstract fun backgroundGrace(keeper: GraceKeeper): BackgroundGrace

    @Binds abstract fun graceStarter(starter: ServiceGraceStarter): GraceStarter

    @Binds abstract fun signOutAction(action: ExplicitSignOut): SignOutAction

    companion object {
        @Provides fun clock(): Clock = SystemZoneClock

        /** A Provider: what holds the account may itself need a clock. */
        @Provides
        @AccountClock
        fun accountClock(clock: Clock, account: Provider<AccountZone>): Clock =
            AccountZoneClock(clock) { account.get().zone }

        @Provides
        @Singleton
        @ApplicationScope
        fun applicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

        @Provides @ApiBaseUrl fun apiBaseUrl(): String = BuildConfig.API_BASE_URL

        @Provides @WireJson fun wireJson(): Json = ApiJson.default

        @Provides fun appVersion(): AppVersion = AppVersion(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE.toLong())
    }
}
