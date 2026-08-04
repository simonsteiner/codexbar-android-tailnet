package com.codexbar.android.di

import com.codexbar.android.core.data.SnapshotRepositoryImpl
import com.codexbar.android.core.domain.repository.SnapshotRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Replaces the previous per-provider qualifiers (ClaudeRepository / CodexRepository /
 * GeminiRepository). There is one repository now because there is one endpoint.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindSnapshotRepository(impl: SnapshotRepositoryImpl): SnapshotRepository
}
