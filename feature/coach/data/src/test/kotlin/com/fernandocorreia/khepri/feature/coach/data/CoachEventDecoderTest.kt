package com.fernandocorreia.khepri.feature.coach.data

import com.fernandocorreia.khepri.core.network.sse.SseEvent
import com.fernandocorreia.khepri.feature.coach.data.remote.CoachEventDecoder
import com.fernandocorreia.khepri.feature.coach.data.remote.uploadName
import com.fernandocorreia.khepri.feature.coach.data.remote.uploadType
import com.fernandocorreia.khepri.feature.coach.domain.model.ApprovalCall
import com.fernandocorreia.khepri.feature.coach.domain.model.CoachEvent
import com.fernandocorreia.khepri.feature.coach.domain.model.ToolApproval
import kotlinx.serialization.SerializationException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class CoachEventDecoderTest {
    @Test
    fun `decodes each frame by name`() {
        assertEquals(CoachEvent.Token("Hi"), decode("token", """{"text":"Hi"}"""))
        assertEquals(
            CoachEvent.Exercises(listOf("goblet-squat")),
            decode("exercises", """{"slugs":["goblet-squat"]}"""),
        )
        assertEquals(
            CoachEvent.Approval(ToolApproval("m1", listOf(ApprovalCall("log_water", "Log water\nAmount ml: 250")))),
            decode(
                "approval",
                """{"messageId":"m1","calls":[{"name":"log_water","summary":"Log water\nAmount ml: 250"}]}""",
            ),
        )
        assertEquals(CoachEvent.Failed("The coach is busy."), decode("error", """{"message":"The coach is busy."}"""))
        assertEquals(CoachEvent.Done("m2"), decode("done", """{"messageId":"m2"}"""))
        assertEquals(CoachEvent.Done(null), decode("done", "{}"))
        assertEquals(CoachEvent.Working, decode("status", """{"line":"is looking up exercises"}"""))
    }

    @Test
    fun `skips events it does not know`() {
        assertNull(decode("thinking", """{"line":"is looking up exercises"}"""))
        assertNull(decode("thinking", """{"anything":1}"""))
        assertNull(decode(null, "keep-alive"))
    }

    @Test
    fun `a frame it cannot read fails`() {
        assertThrows<SerializationException> { decode("token", "{}") }
    }

    @Test
    fun `a document goes up under its extension's type`() {
        assertEquals("application/pdf", uploadType("dieta.pdf", "").toString())
        val docx = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        assertEquals(docx, uploadType("plano.docx", "application/octet-stream").toString())
        assertEquals("image/jpeg", uploadType("photo.JPG", "").toString())
        assertEquals("application/octet-stream", uploadType("mystery", "").toString())
    }

    @Test
    fun `a file without a known extension goes up under the picker's type`() {
        assertEquals("image/png", uploadType("1000012345", "image/png").toString())
        assertEquals("application/pdf", uploadType("scan.pdf", "image/png").toString())
        assertEquals("application/octet-stream", uploadType("mystery", "not a type").toString())
    }

    @Test
    fun `a document without an extension goes up with its type's`() {
        assertEquals("notes.pdf", uploadName("notes", uploadType("notes", "application/pdf")))
        assertEquals("1000012345.png", uploadName("1000012345", uploadType("1000012345", "image/png")))
        assertEquals("dieta.PDF", uploadName("dieta.PDF", uploadType("dieta.PDF", "")))
        assertEquals("mystery", uploadName("mystery", uploadType("mystery", "")))
    }

    private fun decode(name: String?, data: String) = CoachEventDecoder.decode(SseEvent(name, data))
}
