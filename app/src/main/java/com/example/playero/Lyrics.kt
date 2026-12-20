package com.example.playero

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

/**
 * Lee la letra incrustada en el archivo de audio:
 * MP3 (ID3v2 USLT), FLAC / OGG / Opus (comentario Vorbis LYRICS) y M4A (átomo ©lyr).
 */
object LyricsReader {

    private val Byte.u: Int get() = toInt() and 0xFF

    fun read(context: Context, uri: Uri): String? = try {
        val pfd = context.contentResolver.openFileDescriptor(uri, "r")
        if (pfd == null) {
            null
        } else {
            ParcelFileDescriptor.AutoCloseInputStream(pfd).use { parse(it.channel) }
                ?.replace("\u0000", "")
                ?.replace("\r\n", "\n")
                ?.replace('\r', '\n')
                ?.trim()
                ?.takeIf { it.isNotBlank() }
        }
    } catch (_: Throwable) {
        null
    }

    private fun parse(ch: FileChannel): String? {
        val head = ch.readAt(0, 12) ?: return null
        val magic = String(head, 0, 4, Charsets.ISO_8859_1)
        return when {
            magic.startsWith("ID3") -> id3(ch, head)
            magic == "fLaC" -> flac(ch)
            magic == "OggS" -> ogg(ch)
            String(head, 4, 4, Charsets.ISO_8859_1) == "ftyp" -> mp4Boxes(ch, 0L, ch.size())
            else -> null
        }
    }

    private fun FileChannel.readAt(pos: Long, n: Int): ByteArray? {
        if (n < 0 || n > 64_000_000 || pos < 0) return null
        val buf = ByteBuffer.allocate(n)
        position(pos)
        while (buf.hasRemaining()) {
            if (read(buf) < 0) return null
        }
        return buf.array()
    }

    private fun synchsafe(b: ByteArray, o: Int) =
        (b[o].u shl 21) or (b[o + 1].u shl 14) or (b[o + 2].u shl 7) or b[o + 3].u

    private fun be32(b: ByteArray, o: Int) =
        (b[o].u shl 24) or (b[o + 1].u shl 16) or (b[o + 2].u shl 8) or b[o + 3].u

    // ---------- MP3 ----------
    private fun id3(ch: FileChannel, head: ByteArray): String? {
        val ver = head[3].u
        val flags = head[5].u
        val end = 10L + synchsafe(head, 6)
        var pos = 10L
        if (ver >= 3 && (flags and 0x40) != 0) {
            val eh = ch.readAt(pos, 4) ?: return null
            pos += if (ver == 4) synchsafe(eh, 0).toLong() else be32(eh, 0).toLong() + 4
        }
        val idLen = if (ver == 2) 3 else 4
        val hdrLen = if (ver == 2) 6 else 10
        while (pos + hdrLen <= end) {
            val h = ch.readAt(pos, hdrLen) ?: return null
            if (h[0].u == 0) break
            val id = String(h, 0, idLen, Charsets.ISO_8859_1)
            val size = when (ver) {
                2 -> (h[3].u shl 16) or (h[4].u shl 8) or h[5].u
                4 -> synchsafe(h, 4)
                else -> be32(h, 4)
            }
            if (size < 0) return null
            val dataPos = pos + hdrLen
            if (id == "USLT" || id == "ULT") {
                val data = ch.readAt(dataPos, minOf(size, 2_000_000)) ?: return null
                decodeUslt(data)?.let { return it }
            }
            pos = dataPos + size
        }
        return null
    }

    private fun decodeUslt(d: ByteArray): String? {
        if (d.size < 5) return null
        val enc = d[0].u
        var i = 4 // codificación (1) + idioma (3)
        if (enc == 1 || enc == 2) {
            while (i + 1 < d.size && !(d[i].u == 0 && d[i + 1].u == 0)) i += 2
            i += 2
        } else {
            while (i < d.size && d[i].u != 0) i++
            i += 1
        }
        if (i >= d.size) return null
        val cs = when (enc) {
            0 -> Charsets.ISO_8859_1
            1 -> Charsets.UTF_16
            2 -> Charsets.UTF_16BE
            else -> Charsets.UTF_8
        }
        return String(d, i, d.size - i, cs)
    }

    // ---------- FLAC ----------
    private fun flac(ch: FileChannel): String? {
        var pos = 4L
        while (true) {
            val h = ch.readAt(pos, 4) ?: return null
            val last = (h[0].u and 0x80) != 0
            val type = h[0].u and 0x7F
            val len = (h[1].u shl 16) or (h[2].u shl 8) or h[3].u
            if (type == 4) {
                val d = ch.readAt(pos + 4, len) ?: return null
                return vorbisLyrics(d, 0)
            }
            if (last) return null
            pos += 4L + len
        }
    }

    // ---------- OGG / Opus ----------
    private fun ogg(ch: FileChannel): String? {
        val n = minOf(ch.size(), 600_000L).toInt()
        val d = ch.readAt(0, n) ?: return null
        val markers = listOf("OpusTags" to 8, "\u0003vorbis" to 7)
        for ((marker, skip) in markers) {
            val idx = indexOf(d, marker.toByteArray(Charsets.ISO_8859_1))
            if (idx >= 0) return vorbisLyrics(d, idx + skip)
        }
        return null
    }

    private fun indexOf(d: ByteArray, p: ByteArray): Int {
        outer@ for (i in 0..(d.size - p.size)) {
            for (j in p.indices) {
                if (d[i + j] != p[j]) continue@outer
            }
            return i
        }
        return -1
    }

    private fun vorbisLyrics(d: ByteArray, start: Int): String? {
        var i = start
        fun le32(): Int {
            if (i < 0 || i + 4 > d.size) return -1
            val v = d[i].u or (d[i + 1].u shl 8) or (d[i + 2].u shl 16) or (d[i + 3].u shl 24)
            i += 4
            return v
        }
        val vlen = le32()
        if (vlen < 0 || i + vlen > d.size) return null
        i += vlen
        val count = le32()
        var k = 0
        while (k < count) {
            val l = le32()
            if (l < 0 || i + l > d.size) return null
            val s = String(d, i, l, Charsets.UTF_8)
            i += l
            val eq = s.indexOf('=')
            if (eq > 0) {
                val key = s.substring(0, eq).uppercase().replace(" ", "")
                if (key == "LYRICS" || key == "UNSYNCEDLYRICS") return s.substring(eq + 1)
            }
            k++
        }
        return null
    }

    // ---------- M4A / MP4 ----------
    private fun mp4Boxes(ch: FileChannel, start: Long, end: Long): String? {
        var pos = start
        while (pos + 8 <= end) {
            val h = ch.readAt(pos, 8) ?: return null
            var size = be32(h, 0).toLong() and 0xFFFFFFFFL
            val type = String(h, 4, 4, Charsets.ISO_8859_1)
            var hdr = 8L
            if (size == 1L) {
                val e = ch.readAt(pos + 8, 8) ?: return null
                size = (be32(e, 0).toLong() shl 32) or (be32(e, 4).toLong() and 0xFFFFFFFFL)
                hdr = 16L
            } else if (size == 0L) {
                size = end - pos
            }
            if (size < hdr) return null
            val bodyStart = pos + hdr
            val bodyEnd = pos + size
            when (type) {
                "moov", "udta", "ilst" -> mp4Boxes(ch, bodyStart, bodyEnd)?.let { return it }
                "meta" -> mp4Boxes(ch, bodyStart + 4, bodyEnd)?.let { return it }
                "\u00A9lyr" -> {
                    val len = minOf(bodyEnd - bodyStart, 2_000_000L).toInt()
                    val d = ch.readAt(bodyStart, len) ?: return null
                    // caja "data": tamaño(4) 'data'(4) tipo(4) idioma(4) texto
                    if (d.size > 16) return String(d, 16, d.size - 16, Charsets.UTF_8)
                }
            }
            pos = bodyEnd
        }
        return null
    }
}
