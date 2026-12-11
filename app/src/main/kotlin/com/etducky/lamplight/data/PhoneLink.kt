package com.etducky.lamplight.data

import java.io.Closeable
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import kotlin.concurrent.thread

private const val MAX_TEXT = 100
private const val READ_TIMEOUT_MS = 5000
private const val CODE_FROM = 100_000
private const val CODE_TO = 999_999

/** What a request to the phone page gets back, and the search text it carried, if any. */
@DoNotMutate
data class PhoneReply(val response: String, val text: String? = null)

/**
 * A page a phone on the same network can open to type or speak a search into the television.
 * It exists only while the television is showing its address. It takes search text and nothing
 * else, and only at an address that includes a code made up fresh each time.
 */
class PhoneLink(private val onText: (String) -> Unit) : Closeable {
    private val code = (CODE_FROM..CODE_TO).random().toString()
    private val socket = ServerSocket(0)

    /** The address to show, or null when the television has no home network address. */
    val url: String? = localAddress()?.let { "http://$it:${socket.localPort}/$code/" }

    init {
        thread(isDaemon = true, name = "phone-link") { serve() }
    }

    private fun serve() {
        while (!socket.isClosed) {
            runCatching { socket.accept().use(::answer) }
        }
    }

    private fun answer(client: Socket) {
        client.soTimeout = READ_TIMEOUT_MS
        val requestLine = client.getInputStream().bufferedReader().readLine().orEmpty()
        val reply = phoneReply(requestLine, code)
        client.getOutputStream().write(reply.response.toByteArray())
        reply.text?.let(onText)
    }

    override fun close() = socket.close()
}

/** Answers one request line such as "GET /123456/q?t=dune HTTP/1.1". Anything unexpected is not found. */
fun phoneReply(requestLine: String, code: String): PhoneReply {
    val path = requestLine.split(' ').getOrNull(1).orEmpty()
    val query = "/$code/q?t="
    return when {
        path == "/$code/" -> PhoneReply(http("200 OK", "text/html; charset=utf-8", PHONE_PAGE))
        path.startsWith(query) -> PhoneReply(http("204 No Content"), decoded(path.removePrefix(query)))
        else -> PhoneReply(http("404 Not Found"))
    }
}

private fun decoded(text: String): String =
    runCatching { URLDecoder.decode(text, "UTF-8") }.getOrDefault("").take(MAX_TEXT)

private fun http(status: String, type: String = "text/plain", body: String = ""): String =
    "HTTP/1.1 $status\r\nContent-Type: $type\r\nContent-Length: ${body.toByteArray().size}\r\n" +
        "Cache-Control: no-store\r\nConnection: close\r\n\r\n$body"

private fun localAddress(): String? =
    NetworkInterface.getNetworkInterfaces().asSequence()
        .flatMap { it.inetAddresses.asSequence() }
        .firstOrNull { it is Inet4Address && it.isSiteLocalAddress }
        ?.hostAddress

private val PHONE_PAGE = """
<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Lamplight search</title>
<style>
  body { margin: 0; padding: 32px 20px; background: #10131A; color: #F2EEE6; font: 18px/1.4 system-ui, sans-serif; }
  h1 { font-size: 22px; margin: 0 0 20px; }
  input { width: 100%; box-sizing: border-box; padding: 16px; font-size: 20px; border-radius: 12px;
          border: 2px solid #5A4A2C; background: #1B2029; color: #F2EEE6; }
  input:focus { outline: none; border-color: #F2B45C; }
  p { color: #AEB6C2; font-size: 16px; }
</style>
</head>
<body>
<h1>Search on your TV</h1>
<input id="q" type="search" autofocus autocomplete="off" placeholder="Type or speak a title">
<p>Use the microphone on your phone's keyboard to speak. The TV updates as you go.</p>
<script>
  var box = document.getElementById('q'), timer;
  box.addEventListener('input', function () {
    clearTimeout(timer);
    timer = setTimeout(function () { fetch('q?t=' + encodeURIComponent(box.value)); }, 250);
  });
</script>
</body>
</html>
""".trimIndent()
