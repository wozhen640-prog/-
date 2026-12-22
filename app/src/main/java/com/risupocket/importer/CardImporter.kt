package com.risupocket.importer

import android.content.ContentResolver
import android.net.Uri
import android.util.Base64
import com.risupocket.model.CharacterCard
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

object CardImporter {
    fun importMany(resolver: ContentResolver, uris: List<Uri>): List<CharacterCard> =
        uris.mapNotNull { uri ->
            runCatching {
                val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return@runCatching null
                parse(bytes)
            }.getOrNull()
        }

    fun parse(bytes: ByteArray): CharacterCard? {
        val text = bytes.toString(Charsets.UTF_8).trimStart('\uFEFF', ' ', '\n', '\r', '\t')
        if (text.startsWith("{")) return runCatching { CharacterCard.fromJson(text) }.getOrNull()
        if (bytes.size >= 8 && bytes.copyOfRange(0, 8).contentEquals(byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10))) {
            val embedded = extractPngText(bytes) ?: return null
            return runCatching { CharacterCard.fromJson(embedded) }.getOrNull()
        }
        if (bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4b.toByte()) {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (!entry.isDirectory && (entry.name.endsWith("card.json", true) || entry.name.endsWith(".json", true))) {
                        val content = zip.readBytes().toString(Charsets.UTF_8)
                        val parsed = runCatching { CharacterCard.fromJson(content) }.getOrNull()
                        if (parsed != null) return parsed
                    }
                }
            }
        }
        return null
    }

    private fun extractPngText(data: ByteArray): String? {
        var offset = 8
        while (offset + 12 <= data.size) {
            val length = readInt(data, offset)
            if (length < 0 || offset + 12L + length > data.size) break
            val type = String(data, offset + 4, 4, Charsets.US_ASCII)
            val chunk = data.copyOfRange(offset + 8, offset + 8 + length)
            if (type == "tEXt") {
                val zero = chunk.indexOf(0)
                if (zero >= 0) {
                    val key = String(chunk, 0, zero, Charsets.ISO_8859_1)
                    if (key == "chara" || key == "ccv3") {
                        val value = String(chunk, zero + 1, chunk.size - zero - 1, Charsets.ISO_8859_1)
                        return runCatching { String(Base64.decode(value, Base64.DEFAULT), Charsets.UTF_8) }.getOrNull()
                    }
                }
            }
            offset += 12 + length
            if (type == "IEND") break
        }
        return null
    }

    private fun readInt(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 255) shl 24) or
        ((bytes[offset + 1].toInt() and 255) shl 16) or
        ((bytes[offset + 2].toInt() and 255) shl 8) or
        (bytes[offset + 3].toInt() and 255)
}
