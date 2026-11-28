package com.ofand04.virtualandroid.net

import com.ofand04.virtualandroid.model.ProxyProtocol
import com.ofand04.virtualandroid.model.ProxySettings
import com.ofand04.virtualandroid.model.Validation
import java.io.DataInputStream
import java.io.IOException
import java.net.ConnectException
import java.net.InetSocketAddress
import java.net.NoRouteToHostException
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Base64

sealed interface ProxyTestResult {
    data class Success(val latencyMs: Long, val detail: String) : ProxyTestResult
    data class Failure(val reason: String) : ProxyTestResult
}

/**
 * Performs a real handshake with the configured proxy (SOCKS5 or HTTP CONNECT, with optional credentials) and asks it to
 * open a tunnel to a test target. It proves the proxy works from the host app; it does not inspect guest traffic.
 * Result text never contains credentials.
 */
object ProxyTester {
    const val DEFAULT_TARGET_HOST = "example.com"
    const val DEFAULT_TARGET_PORT = 443

    fun test(
        settings: ProxySettings,
        targetHost: String = DEFAULT_TARGET_HOST,
        targetPort: Int = DEFAULT_TARGET_PORT,
        timeoutMs: Int = 8_000
    ): ProxyTestResult {
        Validation.proxy(settings)?.let { return ProxyTestResult.Failure(it) }
        val started = System.nanoTime()
        return try {
            Socket().use { socket ->
                socket.soTimeout = timeoutMs
                socket.connect(InetSocketAddress(settings.host.trim(), settings.port), timeoutMs)
                val failure = when (settings.protocol) {
                    ProxyProtocol.SOCKS5 -> socks5(socket, settings, targetHost, targetPort)
                    ProxyProtocol.HTTP_CONNECT -> httpConnect(socket, settings, targetHost, targetPort)
                }
                if (failure != null) {
                    ProxyTestResult.Failure(failure)
                } else {
                    val ms = (System.nanoTime() - started) / 1_000_000
                    ProxyTestResult.Success(ms, "Proxy accepted a tunnel request to $targetHost:$targetPort.")
                }
            }
        } catch (e: UnknownHostException) {
            ProxyTestResult.Failure("The proxy host name could not be resolved.")
        } catch (e: SocketTimeoutException) {
            ProxyTestResult.Failure("The proxy did not answer in time.")
        } catch (e: ConnectException) {
            ProxyTestResult.Failure("Connection to the proxy was refused or failed.")
        } catch (e: NoRouteToHostException) {
            ProxyTestResult.Failure("There is no route to the proxy.")
        } catch (e: IOException) {
            ProxyTestResult.Failure("Network error while talking to the proxy (${e.javaClass.simpleName}).")
        }
    }

    /** Returns null on success or a failure reason. */
    private fun socks5(socket: Socket, s: ProxySettings, host: String, port: Int): String? {
        val out = socket.getOutputStream()
        val input = DataInputStream(socket.getInputStream())
        if (s.hasCredentials) out.write(byteArrayOf(5, 2, 0, 2)) else out.write(byteArrayOf(5, 1, 0))
        out.flush()
        val greeting = ByteArray(2)
        input.readFully(greeting)
        if (greeting[0].toInt() != 5) return "The server is not a SOCKS5 proxy."
        when (greeting[1].toInt() and 0xff) {
            0x00 -> Unit
            0x02 -> {
                if (!s.hasCredentials) return "The proxy requires a username and password."
                val user = s.username.toByteArray(Charsets.UTF_8)
                val pass = s.password.toByteArray(Charsets.UTF_8)
                val auth = ByteArray(3 + user.size + pass.size)
                auth[0] = 1
                auth[1] = user.size.toByte()
                user.copyInto(auth, 2)
                auth[2 + user.size] = pass.size.toByte()
                pass.copyInto(auth, 3 + user.size)
                out.write(auth)
                out.flush()
                val status = ByteArray(2)
                input.readFully(status)
                if (status[1].toInt() != 0) return "The proxy rejected the username or password."
            }
            else -> return "The proxy offered no supported authentication method."
        }
        val name = host.toByteArray(Charsets.US_ASCII)
        val request = ByteArray(7 + name.size)
        request[0] = 5; request[1] = 1; request[2] = 0; request[3] = 3
        request[4] = name.size.toByte()
        name.copyInto(request, 5)
        request[5 + name.size] = (port shr 8).toByte()
        request[6 + name.size] = (port and 0xff).toByte()
        out.write(request)
        out.flush()
        val head = ByteArray(4)
        input.readFully(head)
        val reply = head[1].toInt() and 0xff
        if (reply != 0) return "The SOCKS5 proxy refused the tunnel request (code $reply)."
        val skip = when (head[3].toInt() and 0xff) {
            1 -> 4 + 2
            4 -> 16 + 2
            3 -> (input.readUnsignedByte()) + 2
            else -> return "The SOCKS5 proxy sent an unreadable reply."
        }
        input.skipBytes(skip)
        return null
    }

    private fun httpConnect(socket: Socket, s: ProxySettings, host: String, port: Int): String? {
        val auth = if (s.hasCredentials) {
            val token = Base64.getEncoder().encodeToString("${s.username}:${s.password}".toByteArray(Charsets.UTF_8))
            "Proxy-Authorization: Basic $token\r\n"
        } else ""
        val request = "CONNECT $host:$port HTTP/1.1\r\nHost: $host:$port\r\n$auth\r\n"
        val out = socket.getOutputStream()
        out.write(request.toByteArray(Charsets.US_ASCII))
        out.flush()
        val input = socket.getInputStream()
        val line = StringBuilder()
        while (line.length < 1024) {
            val b = input.read()
            if (b == -1) return "The proxy closed the connection without answering."
            if (b == '\n'.code) break
            if (b != '\r'.code) line.append(b.toChar())
        }
        val parts = line.toString().split(" ")
        val code = if (parts.size >= 2 && parts[0].startsWith("HTTP/")) parts[1].toIntOrNull() else null
        return when (code) {
            null -> "The server is not an HTTP proxy."
            200 -> null
            407 -> "The proxy requires valid credentials."
            else -> "The proxy answered HTTP $code."
        }
    }
}
