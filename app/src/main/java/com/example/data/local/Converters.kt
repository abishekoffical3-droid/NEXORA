package com.example.data.local

import androidx.room.TypeConverter

/**
 * Room TypeConverters for local SQLite persistence.
 * Converts complex types (such as lists of date strings or goal milestones) to and from flat strings
 * with escaping so arbitrary characters (including '|') round-trip safely.
 */
class Converters {

    @TypeConverter
    fun fromStringList(value: List<String>?): String {
        if (value.isNullOrEmpty()) return ""
        return value.filter { it.isNotBlank() }
            .joinToString(separator = "|") { encodeItem(it) }
    }

    @TypeConverter
    fun toStringList(value: String?): List<String> {
        if (value.isNullOrBlank()) return emptyList()
        return value.split("|")
            .map { decodeItem(it) }
            .filter { it.isNotBlank() }
    }

    private fun encodeItem(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '|' -> sb.append("\\p")
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun decodeItem(encoded: String): String {
        if (!encoded.contains('\\')) return encoded
        val sb = StringBuilder(encoded.length)
        var i = 0
        while (i < encoded.length) {
            val ch = encoded[i]
            if (ch == '\\' && i + 1 < encoded.length) {
                when (val next = encoded[i + 1]) {
                    '\\' -> {
                        sb.append('\\')
                        i += 2
                        continue
                    }
                    'p' -> {
                        sb.append('|')
                        i += 2
                        continue
                    }
                    else -> sb.append(next)
                }
                i += 2
            } else {
                sb.append(ch)
                i++
            }
        }
        return sb.toString()
    }
}
