package com.example.core

/**
 * Handles version names following the scheme H1.0 .. H1.10, then H2.0 .. H2.10, etc.
 * Compares major and minor integers numerically so H1.10 is correctly newer than H1.9 and H1.2.
 */
object VersionUtils {
    private val VERSION_REGEX = Regex("""^[HhVv]?(\d+)\.(\d+)(?:\.(\d+))?""")

    data class ParsedVersion(val major: Int, val minor: Int, val patch: Int = 0) :
        Comparable<ParsedVersion> {
        override fun compareTo(other: ParsedVersion): Int {
            if (major != other.major) return major.compareTo(other.major)
            if (minor != other.minor) return minor.compareTo(other.minor)
            return patch.compareTo(other.patch)
        }
    }

    fun parse(raw: String): ParsedVersion? {
        val match = VERSION_REGEX.find(raw.trim()) ?: return null
        val major = match.groupValues[1].toIntOrNull() ?: return null
        val minor = match.groupValues[2].toIntOrNull() ?: return null
        val patch = match.groupValues.getOrNull(3)?.toIntOrNull() ?: 0
        return ParsedVersion(major, minor, patch)
    }

    fun isNewer(candidate: String, current: String): Boolean {
        val parsedCandidate = parse(candidate) ?: return false
        val parsedCurrent = parse(current) ?: return false
        return parsedCandidate > parsedCurrent
    }

    fun nextVersionName(current: String): String {
        val parsed = parse(current) ?: return "H1.1"
        return if (parsed.minor >= 10) {
            "H${parsed.major + 1}.0"
        } else {
            "H${parsed.major}.${parsed.minor + 1}"
        }
    }
}
