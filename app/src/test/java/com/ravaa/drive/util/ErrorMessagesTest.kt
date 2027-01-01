package com.ravaa.drive.util

import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/** Fase 5 (sisa Fase 2 B9): mapper tidak membocorkan pesan mentah/teknis. */
class ErrorMessagesTest {

    private fun http(code: Int) = HttpException(
        Response.error<Any>(code, "" .toResponseBody(null))
    )

    @Test
    fun httpCodesMapToShortEnglish() {
        assertEquals("SESSION_EXPIRED", ErrorMessages.userMessage(http(401)))
        assertEquals("Not found.", ErrorMessages.userMessage(http(404)))
        assertEquals("This file already exists.", ErrorMessages.userMessage(http(409)))
        assertEquals("Server error. Please try again.", ErrorMessages.userMessage(http(503)))
        assertEquals("Something went wrong. Please try again.", ErrorMessages.userMessage(http(418)))
    }

    @Test
    fun ioMapsToNoConnection() {
        assertEquals(
            "No connection. Check your network and try again.",
            ErrorMessages.userMessage(IOException("timeout"))
        )
    }

    @Test
    fun serverMessagesTranslatedOrSanitized() {
        assertEquals(
            "Incorrect email or password.",
            ErrorMessages.fromMessage("Email atau password salah")
        )
        assertEquals("SESSION_EXPIRED", ErrorMessages.fromMessage("Sesi habis, login ulang"))
        // Leak teknis panjang diganti generik.
        val leaky = ErrorMessages.fromMessage("java.lang.IllegalStateException: " + "x".repeat(120))
        assertEquals("Something went wrong. Please try again.", leaky)
        assertFalse(ErrorMessages.fromMessage("line1\nline2").contains("\n"))
        assertEquals("Something went wrong. Please try again.", ErrorMessages.fromMessage(null))
        // Pesan server pendek yang sudah ramah diteruskan apa adanya.
        assertEquals("File already exists", ErrorMessages.fromMessage("File already exists"))
    }
}
