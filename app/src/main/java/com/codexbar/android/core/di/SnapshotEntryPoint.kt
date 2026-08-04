package com.codexbar.android.core.di

import com.codexbar.android.core.domain.repository.SnapshotRepository
import com.codexbar.android.core.settings.SettingsStore
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Hilt access for components it cannot inject into directly.
 *
 * `GlanceAppWidget` is instantiated by the framework and is not an `@AndroidEntryPoint`, so the
 * widget resolves its dependencies through this instead of constructor injection.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface SnapshotEntryPoint {
    fun snapshotRepository(): SnapshotRepository
    fun settingsStore(): SettingsStore
    fun widgetPrefsManager(): com.codexbar.android.core.widget.WidgetPrefsManager
}
