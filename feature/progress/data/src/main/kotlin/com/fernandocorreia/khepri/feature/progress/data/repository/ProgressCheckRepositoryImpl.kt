package com.fernandocorreia.khepri.feature.progress.data.repository

import com.fernandocorreia.khepri.core.api.ApiJson
import com.fernandocorreia.khepri.core.api.endpoint.ProgressApi
import com.fernandocorreia.khepri.core.api.model.BodyFatSetupDto
import com.fernandocorreia.khepri.core.api.model.ProgressCheckInputDto
import com.fernandocorreia.khepri.core.api.model.SetProgressScheduleRequestDto
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.progress.data.remote.ProgressUploadApi
import com.fernandocorreia.khepri.feature.progress.data.remote.toAnswer
import com.fernandocorreia.khepri.feature.progress.data.remote.toChecks
import com.fernandocorreia.khepri.feature.progress.data.remote.toDto
import com.fernandocorreia.khepri.feature.progress.data.remote.toInput
import com.fernandocorreia.khepri.feature.progress.data.remote.toReader
import com.fernandocorreia.khepri.feature.progress.data.remote.toReminder
import com.fernandocorreia.khepri.feature.progress.data.remote.wire
import com.fernandocorreia.khepri.feature.progress.domain.model.Cadence
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckReminder
import com.fernandocorreia.khepri.feature.progress.domain.model.NewCheck
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressChecks
import com.fernandocorreia.khepri.feature.progress.domain.model.ReadingAnswer
import com.fernandocorreia.khepri.feature.progress.domain.model.ReadingSetup
import com.fernandocorreia.khepri.feature.progress.domain.photo.PhotoCopy
import com.fernandocorreia.khepri.feature.progress.domain.repository.ProgressCheckRepository
import javax.inject.Inject
import kotlinx.serialization.KSerializer
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

/** iOS `ProgressCheckService`. Nothing is kept: photo links are private and last two hours. */
internal class ProgressCheckRepositoryImpl
@Inject
constructor(private val api: ProgressApi, private val upload: ProgressUploadApi) : ProgressCheckRepository {
    override suspend fun checks(most: Int?): Outcome<ProgressChecks> =
        apiCall(map = { it.toChecks() }) { api.listProgressChecks(most) }

    override suspend fun reader(): Outcome<PhotoReader?> = apiCall(map = { it.toReader() }) { api.getProgressAssist() }

    override suspend fun save(check: NewCheck, photos: Map<Pose, PhotoCopy>): Outcome<String> =
        apiCall(map = { it.check.id }) {
            upload.create(listOf(json("check", ProgressCheckInputDto.serializer(), check.toInput())) + parts(photos))
        }

    override suspend fun read(setup: ReadingSetup, photos: Map<Pose, PhotoCopy>): Outcome<ReadingAnswer> =
        apiCall(map = { it.toAnswer() }) {
            upload.read(listOf(json("setup", BodyFatSetupDto.serializer(), setup.toDto())) + parts(photos))
        }

    override suspend fun compare(): Outcome<Unit> = apiCall(map = {}) { api.compareProgressChecks() }

    override suspend fun delete(id: String): Outcome<ProgressChecks> =
        apiCall(map = { it.toChecks() }) { api.deleteProgressCheck(id) }

    override suspend fun deletePhotos(): Outcome<ProgressChecks> =
        apiCall(map = { it.toChecks() }) { api.deleteProgressPhotos() }

    override suspend fun remind(cadence: Cadence?): Outcome<CheckReminder> =
        apiCall(map = { it.toReminder() }) {
            api.setProgressSchedule(SetProgressScheduleRequestDto(cadence?.wire.orEmpty()))
        }

    /** Without a filename: the server takes a part that has one for a file, and goes on without what is in it. */
    private fun <T> json(name: String, serializer: KSerializer<T>, value: T): MultipartBody.Part {
        val text = ApiJson.default.encodeToString(serializer, value)
        return MultipartBody.Part.createFormData(name, null, text.toRequestBody("application/json".toMediaType()))
    }

    private fun parts(photos: Map<Pose, PhotoCopy>): List<MultipartBody.Part> =
        Pose.entries.mapNotNull { pose ->
            photos[pose]?.let {
                val body = it.bytes.toRequestBody("image/jpeg".toMediaType())
                MultipartBody.Part.createFormData(pose.wire, "${pose.wire}.jpg", body)
            }
        }
}
