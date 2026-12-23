package com.fernandocorreia.khepri.core.network.multipart

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class UploadNamesTest {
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

    @Test
    fun `an old Excel file keeps its name, so the server can say how to convert it`() {
        assertEquals("plan.xls", uploadName("plan.xls", uploadType("plan.xls", "text/plain")))
    }
}
