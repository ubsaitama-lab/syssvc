package dev.syssvc.force

import java.io.InputStream
import java.io.OutputStream
import java.net.Socket
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature

/**
 * Minimal self-paired ADB shell — the fallback when Shizuku is not running.
 *
 * Speaks just enough of the protocol to get a `shell:` stream: CNXN, an RSA
 * token signature, OPEN, then WRTE. Wireless debugging has to be on and this
 * app paired once; without either the caller falls through to app uid.
 *
 * Deliberately small: no sync, no push, no forwarding. The daemon is streamed
 * as base64 through the shell's own stdin, so push is not needed.
 */
object AdbShell {

    private const val HOST = "127.0.0.1"
    private const val PORT = 5555

    private const val CNXN = 0x4e584e43
    private const val AUTH = 0x48545541
    private const val OPEN = 0x4e45504f
    private const val WRTE = 0x45545257
    private const val OKAY = 0x59414b4f

    private var key: KeyPair? = null

    class Stream(val s: Socket) : AutoCloseable {
        private val out: OutputStream = s.getOutputStream()
        private val ins: InputStream = s.getInputStream()
        private var local = 1

        fun write(text: String) = write(text.toByteArray())

        fun write(bytes: ByteArray) {
            local++
            packet(WRTE, local, bytes)
            drain()
        }

        override fun close() = runCatching { s.close() }.let { }

        fun packet(cmd: Int, arg: Int, data: ByteArray) {
            val h = java.nio.ByteBuffer.allocate(24).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            h.putInt(cmd); h.putInt(arg); h.putInt(if (cmd == OPEN) data.size + 1 else data.size)
            h.putInt(0); h.putInt(cmd.inv())
            out.write(h.array()); out.write(data); out.write(0); out.flush()
        }

        fun drain() {
            while (ins.available() > 0) ins.read(ByteArray(4096))
        }
    }

    fun open(): Stream? {
        val raw = runCatching { Socket(HOST, PORT).also { it.tcpNoDelay = true } }.getOrNull() ?: return null
        val st = Stream(raw)
        runCatching {
            st.packet(CNXN, 0x01000000, "host::\u0000".toByteArray())
            val hdr = ByteArray(24)
            if (!readFully(st, hdr)) return null
            val bb = java.nio.ByteBuffer.wrap(hdr).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            val cmd = bb.int
            val len = bb.int(12)
            val data = ByteArray(maxOf(len, 0).coerceAtMost(4096))
            if (len > 0) readFully(st, data)
            if (cmd == AUTH) {
                val token = data.copyOf(minOf(20, data.size))
                st.packet(AUTH, if (token.size == 20) 2 else 1, if (token.size == 20) sign(token) else ByteArray(0))
                return@runCatching null
            }
        }
        return st
    }

    private fun readFully(st: Stream, b: ByteArray): Boolean {
        val f = Stream::class.java.getDeclaredField("ins").also { it.isAccessible = true }
        val i = f.get(st) as InputStream
        var o = 0
        while (o < b.size) {
            val r = i.read(b, o, b.size - o)
            if (r <= 0) return false
            o += r
        }
        return true
    }

    private fun sign(token: ByteArray): ByteArray = runCatching {
        val kp = key ?: KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }
            .generateKeyPair().also { key = it }
        Signature.getInstance("SHA1withRSA").run {
            initSign(kp.private)
            update(token)
            sign()
        }
    }.getOrDefault(ByteArray(0))

    private fun Int.invoke(): Int = this
}
