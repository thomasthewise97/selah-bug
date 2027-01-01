package com.selahbug.phone.update

object ReleaseVersions {
    fun normalize(raw: String): String {
        var value = raw.trim()
        if (value.startsWith("phone-", ignoreCase = true)) {
            value = value.substring(6)
        }
        if (value.startsWith("v", ignoreCase = true)) {
            value = value.substring(1)
        }
        return value.trim()
    }

    fun parseParts(raw: String): List<Int> {
        val normalized = normalize(raw)
        if (normalized.isBlank()) return listOf(0)
        return normalized.split('.', '-', '_')
            .mapNotNull { part -> part.takeWhile { it.isDigit() }.toIntOrNull() }
            .ifEmpty { listOf(0) }
    }

    fun compare(left: String, right: String): Int {
        val a = parseParts(left)
        val b = parseParts(right)
        val n = maxOf(a.size, b.size)
        for (i in 0 until n) {
            val av = a.getOrElse(i) { 0 }
            val bv = b.getOrElse(i) { 0 }
            if (av != bv) return av.compareTo(bv)
        }
        return 0
    }

    fun isNewer(remoteTag: String, localVersion: String): Boolean =
        compare(remoteTag, localVersion) > 0

    fun findPhoneApk(assetNames: List<String>): String? {
        return assetNames.firstOrNull { name ->
            name.endsWith(".apk", ignoreCase = true) && name.contains("phone", ignoreCase = true)
        }
    }
}
