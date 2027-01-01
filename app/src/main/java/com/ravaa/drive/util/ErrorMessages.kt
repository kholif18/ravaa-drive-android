package com.ravaa.drive.util

import retrofit2.HttpException
import java.io.IOException

/**
 * Pemetaan error → pesan Inggris singkat untuk pengguna (B9 audit v2).
 * Tidak ada stacktrace/pesan mentah server yang lolos ke UI sebisa mungkin.
 * Sentinel "SESSION_EXPIRED" dipertahankan persis — dikonsumsi DriveScreen
 * untuk me-logout ke layar login.
 */
object ErrorMessages {

    fun userMessage(e: Throwable): String = when (e) {
        is HttpException -> when (e.code()) {
            401 -> "SESSION_EXPIRED"
            403 -> "You don't have permission to do that."
            404 -> "Not found."
            409 -> "This file already exists."
            413 -> "File is too large."
            429 -> "Too many requests. Try again in a moment."
            in 500..599 -> "Server error. Please try again."
            else -> "Something went wrong. Please try again."
        }
        is IOException -> "No connection. Check your network and try again."
        is IllegalStateException -> fromMessage(e.message)
        else -> fromMessage(e.message)
    }

    /**
     * Pesan dari envelope server (`error`) atau exception lokal.
     * String server yang dikenal diterjemahkan; yang panjang/berbau teknis
     * (leak 500 chunk, dsb.) diganti generik.
     */
    fun fromMessage(msg: String?): String {
        if (msg.isNullOrBlank()) return "Something went wrong. Please try again."
        val m = msg.trim()
        return when {
            m == "SESSION_EXPIRED" -> m
            m.contains("Email atau password salah") || m.contains("Email atau password") ->
                "Incorrect email or password."
            m.contains("sesi habis", ignoreCase = true) || m.contains("Sesi habis") ->
                "SESSION_EXPIRED"
            m.contains("Tidak ada aplikasi", ignoreCase = true) ->
                "No app available to open this file."
            m.length > 90 || m.contains("\n") || m.contains("Exception") ||
                m.contains("http", ignoreCase = true) && m.contains("://") ->
                "Something went wrong. Please try again."
            else -> m
        }
    }
}
