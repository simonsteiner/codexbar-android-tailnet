package com.codexbar.android.core.data

import com.codexbar.android.core.domain.model.AppError
import com.codexbar.android.core.domain.model.Result
import com.codexbar.android.core.domain.model.Snapshot
import com.codexbar.android.core.domain.repository.SnapshotRepository
import com.codexbar.android.core.network.dashboard.DashboardApiService
import com.codexbar.android.core.network.dashboard.SnapshotDto
import com.codexbar.android.core.network.dashboard.toDomain
import com.codexbar.android.core.settings.SettingsStore
import kotlinx.coroutines.flow.first
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SnapshotRepositoryImpl @Inject constructor(
    private val api: DashboardApiService,
    private val settings: SettingsStore,
    private val json: Json
) : SnapshotRepository {

    override suspend fun fetch(): Result<Snapshot, AppError> {
        val baseUrl = settings.serverUrl.first()
        if (baseUrl.isBlank()) return Result.Failure(AppError.ServerNotConfigured)

        val token = settings.dashboardToken.first()
        val url = SettingsStore.snapshotUrl(baseUrl, hasToken = token.isNotBlank())
        val header = token.takeIf { it.isNotBlank() }?.let { "Bearer $it" }

        return try {
            val dto = api.snapshot(url, header)
            // Persist the decoded shape, not the raw body: re-encoding here means the cache is
            // always something this build can read back, even if the host later adds fields.
            settings.setLastSnapshotJson(json.encodeToString(SnapshotDto.serializer(), dto))
            Result.Success(dto.toDomain())
        } catch (e: HttpException) {
            Result.Failure(AppError.HttpError(e.code(), e.message()))
        } catch (e: IOException) {
            Result.Failure(AppError.NetworkError(e.message ?: "network unavailable", e))
        } catch (e: SerializationException) {
            Result.Failure(AppError.ParseError(e.message ?: "malformed snapshot", e))
        }
    }

    override suspend fun cached(): Snapshot? {
        val raw = settings.lastSnapshotJson.first()
        if (raw.isBlank()) return null
        return runCatching { json.decodeFromString(SnapshotDto.serializer(), raw).toDomain() }
            .getOrNull()
    }
}
