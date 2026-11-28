package com.ofand04.virtualandroid.net

import com.ofand04.virtualandroid.model.ProxyProtocol
import com.ofand04.virtualandroid.model.ProxySettings
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.DataInputStream
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

class ProxyTesterTest {
    private var server: ServerSocket? = null

    @After fun close() { server?.close() }

    private fun serve(handler: (Socket) -> Unit): Int {
        val s = ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1"))
        server = s
        thread(isDaemon = true) { runCatching { s.accept().use(handler) } }
        return s.localPort
    }

    private fun socksServer(requireAuth: Boolean, user: String = "", pass: String = "", replyCode: Int = 0): Int = serve { c ->
        val i = DataInputStream(c.getInputStream()); val o = c.getOutputStream()
        val head = ByteArray(2); i.readFully(head); i.readFully(ByteArray(head[1].toInt()))
        if (requireAuth) {
            o.write(byteArrayOf(5, 2)); o.flush()
            i.readByte()
            val u = ByteArray(i.readUnsignedByte()); i.readFully(u)
            val p = ByteArray(i.readUnsignedByte()); i.readFully(p)
            val ok = String(u) == user && String(p) == pass
            o.write(byteArrayOf(1, if (ok) 0 else 1)); o.flush()
            if (!ok) return@serve
        } else { o.write(byteArrayOf(5, 0)); o.flush() }
        val req = ByteArray(4); i.readFully(req)
        val len = i.readUnsignedByte(); i.readFully(ByteArray(len + 2))
        o.write(byteArrayOf(5, replyCode.toByte(), 0, 1, 0, 0, 0, 0, 0, 0)); o.flush()
    }

    private fun settings(port: Int, protocol: ProxyProtocol, user: String = "", pass: String = "") =
        ProxySettings(true, protocol, "127.0.0.1", port, user, pass)

    @Test fun socks5NoAuthSucceeds() {
        val r = ProxyTester.test(settings(socksServer(false), ProxyProtocol.SOCKS5), timeoutMs = 3000)
        assertTrue(r.toString(), r is ProxyTestResult.Success)
    }

    @Test fun socks5AuthSucceedsAndWrongPasswordFailsWithoutLeakingIt() {
        val ok = ProxyTester.test(settings(socksServer(true, "u", "pw"), ProxyProtocol.SOCKS5, "u", "pw"), timeoutMs = 3000)
        assertTrue(ok is ProxyTestResult.Success)
        val bad = ProxyTester.test(settings(socksServer(true, "u", "pw"), ProxyProtocol.SOCKS5, "u", "wrong-secret"), timeoutMs = 3000)
        assertTrue(bad is ProxyTestResult.Failure)
        assertFalse(bad.toString().contains("wrong-secret"))
    }

    @Test fun socks5RefusalIsReported() {
        val r = ProxyTester.test(settings(socksServer(false, replyCode = 5), ProxyProtocol.SOCKS5), timeoutMs = 3000)
        assertTrue(r is ProxyTestResult.Failure)
    }

    private fun httpServer(status: String): Int = serve { c ->
        val input = c.getInputStream()
        val buf = StringBuilder()
        while (!buf.endsWith("\r\n\r\n")) { val b = input.read(); if (b < 0) return@serve; buf.append(b.toChar()) }
        c.getOutputStream().write("HTTP/1.1 $status\r\n\r\n".toByteArray()); c.getOutputStream().flush()
    }

    @Test fun httpConnectStatuses() {
        assertTrue(ProxyTester.test(settings(httpServer("200 Connection established"), ProxyProtocol.HTTP_CONNECT, "u", "pw"), timeoutMs = 3000) is ProxyTestResult.Success)
        assertTrue(ProxyTester.test(settings(httpServer("407 Proxy Authentication Required"), ProxyProtocol.HTTP_CONNECT), timeoutMs = 3000) is ProxyTestResult.Failure)
        assertTrue(ProxyTester.test(settings(httpServer("502 Bad Gateway"), ProxyProtocol.HTTP_CONNECT), timeoutMs = 3000) is ProxyTestResult.Failure)
    }

    @Test fun closedPortFailsAndInvalidSettingsAreRejected() {
        val port = ServerSocket(0).use { it.localPort }
        assertTrue(ProxyTester.test(settings(port, ProxyProtocol.SOCKS5), timeoutMs = 1000) is ProxyTestResult.Failure)
        assertTrue(ProxyTester.test(ProxySettings(true, ProxyProtocol.SOCKS5, "", 0)) is ProxyTestResult.Failure)
    }
}
