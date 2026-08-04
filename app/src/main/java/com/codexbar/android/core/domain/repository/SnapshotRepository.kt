package com.codexbar.android.core.domain.repository

import com.codexbar.android.core.domain.model.AppError
import com.codexbar.android.core.domain.model.Result
import com.codexbar.android.core.domain.model.Snapshot

/**
 * The app's only repository. One host, one document — the fan-out across providers happens on the
 * CodexBar machine, not here.
 */
interface SnapshotRepository {

    /** Fetches a fresh snapshot and, on success, records it as last-good. */
    suspend fun fetch(): Result<Snapshot, AppError>

    /** Last successfully decoded snapshot, or null. Lets cold starts and widgets render instantly. */
    suspend fun cached(): Snapshot?
}
