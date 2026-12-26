package com.fernandocorreia.khepri.feature.progress.data.repository

import com.fernandocorreia.khepri.core.api.ApiJson
import com.fernandocorreia.khepri.core.api.endpoint.ProgressApi
import com.fernandocorreia.khepri.core.api.model.ProgressCheckInputDto
import com.fernandocorreia.khepri.core.api.model.SetProgressScheduleRequestDto
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.core.network.multipart.PickedFileBodies
import com.fernandocorreia.khepri.core.network.multipart.part
import com.fernandocorreia.khepri.feature.progress.data.remote.ProgressUploadApi
import com.fernandocorreia.khepri.feature.progress.data.remote.toChecks
import com.fernandocorreia.khepri.feature.progress.data.remote.toEstimate
import com.fernandocorreia.khepri.feature.progress.data.remote.toInput
import com.fernandocorreia.khepri.feature.progress.data.remote.toReader
import com.fernandocorreia.khepri.feature.progress.data.remote.toReminder
import com.fernandocorreia.khepri.feature.progress.data.remote.wire
import com.fernandocorreia.khepri.feature.progress.domain.model.Cadence
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckDraft
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckReminder
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoEstimate
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressChecks
import com.fernandocorreia.khepri.feature.progress.domain.repository.ProgressCheckRepository
import javax.inject.Inject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

/** iOS `ProgressCheckService`. Nothing is kept: photo links are private and last two hours. */
internal class ProgressCheckRepositoryImpl
@Inject
constructor(
    private val api: ProgressApi,
    private val upload: ProgressUploadApi,
    private val bodies: PickedFileBodies,
) : ProgressCheckRepository {
    override suspend fun checks(): Outcome<ProgressChecks> =
        apiCall(map = { it.toChecks() }) { api.listProgressChecks() }

    override suspend fun reader(): Outcome<PhotoReader?> = apiCall(map = { it.toReader() }) { api.getProgressAssist() }

    override suspend fun save(draft: CheckDraft, photos: Map<Pose, PickedFile>): Outcome<Unit> =
        apiCall(map = {}) { upload.create(listOf(numbers(draft)) + parts(photos)) }

    override suspend fun estimate(photos: Map<Pose, PickedFile>): Outcome<PhotoEstimate> =
        apiCall(map = { it.estimate.toEstimate() }) { upload.estimate(parts(photos)) }

    override suspend fun compare(): Outcome<Unit> = apiCall(map = {}) { api.compareProgressChecks() }

    override suspend fun delete(id: String): Outcome<ProgressChecks> =
        apiCall(map = { it.toChecks() }) { api.deleteProgressCheck(id) }

    override suspend fun remind(cadence: Cadence?): Outcome<CheckReminder> =
        apiCall(map = { it.toReminder() }) {
            api.setProgressSchedule(SetProgressScheduleRequestDto(cadence?.wire.orEmpty()))
        }

    /** Without a filename: the server takes a part that has one for a file, and saves the check without its numbers. */
    private fun numbers(draft: CheckDraft): MultipartBody.Part {
        val json = ApiJson.default.encodeToString(ProgressCheckInputDto.serializer(), draft.toInput())
        return MultipartBody.Part.createFormData("check", null, json.toRequestBody("application/json".toMediaType()))
    }

    private fun parts(photos: Map<Pose, PickedFile>): List<MultipartBody.Part> =
        Pose.entries.mapNotNull { pose ->
            photos[pose]?.let { bodies.part(pose.wire, it.copy(name = "${pose.wire}.jpg")) }
        }
}
