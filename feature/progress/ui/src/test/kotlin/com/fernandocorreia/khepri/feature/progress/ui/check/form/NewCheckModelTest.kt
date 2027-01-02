package com.fernandocorreia.khepri.feature.progress.ui.check.form

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import com.fernandocorreia.khepri.core.common.AiSharing
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckPerson
import com.fernandocorreia.khepri.feature.progress.domain.model.EquationProfile
import com.fernandocorreia.khepri.feature.progress.domain.model.Measure
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.photo.CopySize
import com.fernandocorreia.khepri.feature.progress.domain.photo.MaskedPhoto
import com.fernandocorreia.khepri.feature.progress.domain.usecase.CheckPhotoFiles
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadCheckPerson
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadPhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadProgressChecks
import com.fernandocorreia.khepri.feature.progress.domain.usecase.ReadBodyFat
import com.fernandocorreia.khepri.feature.progress.domain.usecase.SaveProgressCheck
import com.fernandocorreia.khepri.feature.progress.ui.check.CheckModelTest
import com.fernandocorreia.khepri.feature.progress.ui.check.SentCheck
import com.fernandocorreia.khepri.feature.progress.ui.check.noGrace
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** The form with everything it talks to made up, and what its tests do again and again. */
abstract class NewCheckModelTest : CheckModelTest() {
    protected val pictures = FakeFormFiles()
    protected val captures = FakeCaptures()
    protected val copies = FakeCopies()
    protected val faces = FakeFaces()
    protected val files = CheckPhotoFiles(pictures, captures, CoroutineScope(Dispatchers.Unconfined))
    protected val declined = MutableStateFlow(false)
    protected var person: Outcome<CheckPerson> = Outcome.Ok(CheckPerson(80.0, 180.0, EquationProfile.Male))
    protected val saved = SavedStateHandle()
    private var opened: NewCheckViewModel? = null

    /** Made in the test, once its Main is there. */
    protected val model
        get() = opened ?: open()

    protected val state
        get() = model.state.value

    /** The form as the process that has [saved] opens it: at first, and again after Android ended the last one. */
    protected fun open(): NewCheckViewModel {
        val sharing =
            object : AiSharing {
                override val declined = this@NewCheckModelTest.declined
            }
        val sources =
            NewCheckSources(
                LoadProgressChecks(repository),
                LoadCheckPerson { person },
                LoadPhotoReader(repository),
                units,
                sharing,
            )
        val send =
            SendCheck(
                ReadBodyFat(repository, copies, noGrace),
                SaveProgressCheck(repository, copies, bus, writes, noGrace, files),
            )
        val photos = NewCheckPhotos(files, FaceHiding(faces, copies, frames), kept)
        return NewCheckViewModel(sources, photos, send, navigator, clock, saved).also { opened = it }
    }

    protected fun reopen() {
        open()
        watch(model.state)
    }

    protected fun send(vararg events: NewCheckEvent) {
        events.forEach { model.onEvent(it) }
        settle()
    }

    protected fun choose(pose: Pose, uri: String) = send(NewCheckEvent.PickPhoto(pose), NewCheckEvent.PhotoPicked(uri))

    protected fun effect() = runBlocking { model.effects.first() }

    protected val addresses
        get() = state.chosen.files.mapValues { it.value.uri }

    protected fun typeTape() = send(NewCheckEvent.Type(Measure.Weight, "81"), NewCheckEvent.Type(Measure.Waist, "84"))

    /** The photos are read, and then the save does not get through. */
    protected fun estimateThenFail(error: AppError = offline) {
        repository.unsaved = error
        send(NewCheckEvent.Save(Finish.WithEstimate))
    }

    protected fun sentChecks() = repository.sent.filterIsInstance<SentCheck>()

    protected fun file(name: String) = PickedFile("file:///$name", "photo.jpg", "image/jpeg", 1)

    protected fun hidden(name: String, size: CopySize) =
        FakeCopies.textOf(MaskedPhoto(file(name), FakeFaces.FACE), size)

    /** As navigation does when the sheet leaves the stack. */
    protected fun close() = ViewModelStore().apply { put("form", model) }.clear()
}
