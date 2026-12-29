/*
 * Adapted from meshcore-open (https://github.com/zjs81/meshcore-open)
 * Copyright (c) meshcore-open contributors
 * Licensed under the MIT License.
 */
package com.cairn.meshcore.protocol

import java.io.ByteArrayOutputStream

/**
 * Returns the largest prefix length of [bytes] that is at most [maxBytes]
 * and does not end in the middle of a multi-byte UTF-8 character.
 */
fun utf8BoundaryLength(bytes: ByteArray, maxBytes: Int): Int {
    if (bytes.size <= maxBytes) return bytes.size
    if (maxBytes <= 0) return 0
    var len = maxBytes
    while (len > 0 && (bytes[len].toInt() and 0xC0) == 0x80) {
        len--
    }
    return len
}

fun ByteArray.toHex(): String {
    val hexChars = "0123456789abcdef"
    val out = CharArray(size * 2)
    for (i in indices) {
        val v = this[i].toInt() and 0xFF
        out[i * 2] = hexChars[v ushr 4]
        out[i * 2 + 1] = hexChars[v and 0x0F]
    }
    return String(out)
}

fun String.hexToBytes(): ByteArray {
    require(isNotEmpty() && length % 2 == 0) { "Invalid hex string length: $length" }
    return ByteArray(length / 2) { i ->
        substring(i * 2, i * 2 + 2).toInt(16).toByte()
    }
}

class BufferReader(data: ByteArray) {
    private val buffer = data.copyOf()
    private var pointer = 0
    private var lastPointer = 0

    val remaining: Int get() = buffer.size - pointer

    fun readByte(): Int = readBytes(1)[0].toInt() and 0xFF

    fun readInt8(): Int = readBytes(1)[0].toInt()

    fun readBytes(count: Int): ByteArray {
        lastPointer = pointer
        if (count < 0 || pointer + count > buffer.size) {
            throw IndexOutOfBoundsException(
                "Attempted to read $count bytes at offset $pointer, remaining=$remaining"
            )
        }
        val slice = buffer.copyOfRange(pointer, pointer + count)
        pointer += count
        return slice
    }

    fun skipBytes(count: Int) {
        lastPointer = pointer
        if (count < 0 || pointer + count > buffer.size) {
            throw IndexOutOfBoundsException(
                "Attempted to skip $count bytes at offset $pointer, remaining=$remaining"
            )
        }
        pointer += count
    }

    fun readRemainingBytes(): ByteArray = readBytes(remaining)

    fun readUInt16LE(): Int {
        val b = readBytes(2)
        return (b[0].toInt() and 0xFF) or ((b[1].toInt() and 0xFF) shl 8)
    }

    fun readInt16LE(): Int {
        val u = readUInt16LE()
        return if (u >= 0x8000) u - 0x10000 else u
    }

    fun readUInt32LE(): Long {
        val b = readBytes(4)
        return (b[0].toLong() and 0xFFL) or
            ((b[1].toLong() and 0xFFL) shl 8) or
            ((b[2].toLong() and 0xFFL) shl 16) or
            ((b[3].toLong() and 0xFFL) shl 24)
    }

    fun readInt32LE(): Int {
        val b = readBytes(4)
        return (b[0].toInt() and 0xFF) or
            ((b[1].toInt() and 0xFF) shl 8) or
            ((b[2].toInt() and 0xFF) shl 16) or
            ((b[3].toInt() and 0xFF) shl 24)
    }

    fun readCString(maxLength: Int = -1): String {
        val out = ByteArrayOutputStream()
        val limit = if (maxLength >= 0) maxLength else remaining
        var count = 0
        while (count < limit && remaining > 0) {
            val byte = readByte()
            if (byte == 0) break
            out.write(byte)
            count++
        }
        return out.toByteArray().toString(Charsets.UTF_8)
    }

    fun readCStringGreedy(maxLength: Int): String {
        val bytes = readBytes(maxLength)
        val end = bytes.indexOf(0.toByte()).let { if (it < 0) bytes.size else it }
        return bytes.copyOfRange(0, end).toString(Charsets.UTF_8)
    }

    fun rewind() {
        pointer = lastPointer
    }
}

class BufferWriter {
    private val out = ByteArrayOutputStream()

    fun toBytes(): ByteArray = out.toByteArray()

    fun writeByte(value: Int) {
        out.write(value and 0xFF)
    }

    fun writeBytes(bytes: ByteArray) {
        out.write(bytes)
    }

    fun writeUInt16LE(value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
    }

    fun writeInt16LE(value: Int) {
        writeUInt16LE(value and 0xFFFF)
    }

    fun writeUInt32LE(value: Long) {
        out.write((value and 0xFFL).toInt())
        out.write(((value ushr 8) and 0xFFL).toInt())
        out.write(((value ushr 16) and 0xFFL).toInt())
        out.write(((value ushr 24) and 0xFFL).toInt())
    }

    fun writeInt32LE(value: Int) {
        writeUInt32LE(value.toLong() and 0xFFFFFFFFL)
    }

    fun writeString(value: String) {
        out.write(value.toByteArray(Charsets.UTF_8))
    }

    fun writeCString(value: String, totalLength: Int) {
        val buf = ByteArray(totalLength)
        val encoded = value.toByteArray(Charsets.UTF_8)
        val len = utf8BoundaryLength(encoded, totalLength - 1)
        System.arraycopy(encoded, 0, buf, 0, len)
        out.write(buf)
    }

    fun writeBytesPadded(bytes: ByteArray, totalLength: Int) {
        val buf = ByteArray(totalLength)
        val copyLen = minOf(bytes.size, totalLength)
        System.arraycopy(bytes, 0, buf, 0, copyLen)
        out.write(buf)
    }
}
