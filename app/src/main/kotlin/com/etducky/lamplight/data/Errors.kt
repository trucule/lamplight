package com.etducky.lamplight.data

import io.ktor.client.plugins.ResponseException
import java.io.IOException

private const val UNAUTHORIZED = 401

/** Turns a failure into a sentence that says what happened and what to check. */
fun friendlyMessage(error: Throwable): String = when {
    error is ResponseException && error.response.status.value == UNAUTHORIZED ->
        "The server did not accept that sign-in. Check the username and password."
    error is ResponseException -> "The server answered with error ${error.response.status.value}."
    error is IOException -> "Can't reach the server. Check the address and your network."
    else -> error.message ?: "Something went wrong."
}
