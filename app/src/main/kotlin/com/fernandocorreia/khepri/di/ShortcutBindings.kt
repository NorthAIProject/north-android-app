package com.fernandocorreia.khepri.di

import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.shortcuts.LauncherShortcuts
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

@Module
@InstallIn(SingletonComponent::class)
internal abstract class ShortcutBindings {
    @Binds @IntoSet abstract fun cleaner(impl: LauncherShortcuts): SignOutCleaner
}
