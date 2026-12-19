package io.github.u0axuan.goofishlite.data.update

/** Small SemVer comparator for the project's vMAJOR.MINOR.PATCH[-prerelease] tags. */
object AppVersion {
    private data class Parsed(
        val major: Int,
        val minor: Int,
        val patch: Int,
        val prerelease: List<String>?
    )

    fun isNewer(candidate: String, current: String): Boolean = compare(candidate, current) > 0

    // Stable installs only receive stable updates; existing beta installs may
    // migrate to a stable release without uninstalling or losing local data.
    fun isEligibleUpdate(candidate: String, current: String, prerelease: Boolean): Boolean {
        val installed = parse(current) ?: return false
        val offered = parse(candidate) ?: return false
        if (installed.prerelease == null && (prerelease || offered.prerelease != null)) return false
        return isNewer(candidate, current)
    }

    fun compare(first: String, second: String): Int {
        val a = parse(first) ?: return -1
        val b = parse(second) ?: return 1
        compareValues(a.major, b.major).takeIf { it != 0 }?.let { return it }
        compareValues(a.minor, b.minor).takeIf { it != 0 }?.let { return it }
        compareValues(a.patch, b.patch).takeIf { it != 0 }?.let { return it }

        if (a.prerelease == null && b.prerelease == null) return 0
        if (a.prerelease == null) return 1
        if (b.prerelease == null) return -1

        val count = minOf(a.prerelease.size, b.prerelease.size)
        for (index in 0 until count) {
            val left = a.prerelease[index]
            val right = b.prerelease[index]
            if (left == right) continue
            val identifierComparison = compareIdentifier(left, right)
            if (identifierComparison != 0) return identifierComparison
        }
        return a.prerelease.size.compareTo(b.prerelease.size)
    }

    private fun compareIdentifier(left: String, right: String): Int {
        val tokenPattern = Regex("\\d+|\\D+")
        val leftTokens = tokenPattern.findAll(left).map { it.value }.toList()
        val rightTokens = tokenPattern.findAll(right).map { it.value }.toList()
        val count = minOf(leftTokens.size, rightTokens.size)
        for (index in 0 until count) {
            val a = leftTokens[index]
            val b = rightTokens[index]
            if (a == b) continue
            val aNumber = a.toLongOrNull()
            val bNumber = b.toLongOrNull()
            if (aNumber != null && bNumber != null) return aNumber.compareTo(bNumber)
            if (aNumber != null) return -1
            if (bNumber != null) return 1
            return a.compareTo(b, ignoreCase = true)
        }
        return leftTokens.size.compareTo(rightTokens.size)
    }

    private fun parse(raw: String): Parsed? {
        val normalized = raw.trim().removePrefix("v").removeSuffix("-debug")
        val match = Regex("^(\\d+)\\.(\\d+)\\.(\\d+)(?:-([0-9A-Za-z.-]+))?$")
            .matchEntire(normalized) ?: return null
        return runCatching {
            Parsed(
                major = match.groupValues[1].toInt(),
                minor = match.groupValues[2].toInt(),
                patch = match.groupValues[3].toInt(),
                prerelease = match.groupValues[4].takeIf { it.isNotBlank() }?.split('.')
            )
        }.getOrNull()
    }
}
