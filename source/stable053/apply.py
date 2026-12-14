from pathlib import Path
root=Path("app/src/main/java/io/github/u0axuan/goofishlite")
def edit(path, old, new):
    f=Path(path)
    s=f.read_text()
    if s.count(old)!=1: raise RuntimeError(f"Expected exactly one anchor in {f}: {old}")
    f.write_text(s.replace(old,new,1))
edit("app/build.gradle.kts","versionCode = 8","versionCode = 9")
edit("app/build.gradle.kts",'versionName = "0.5.3-beta1"','versionName = "0.5.3"')
edit(root/"data/update/AppVersion.kt",
    "    fun compare(first: String, second: String): Int {",
    """    // Stable installs only receive stable updates; existing beta installs may
    // migrate to a stable release without uninstalling or losing local data.
    fun isEligibleUpdate(candidate: String, current: String, prerelease: Boolean): Boolean {
        val installed = parse(current) ?: return false
        val offered = parse(candidate) ?: return false
        if (installed.prerelease == null && (prerelease || offered.prerelease != null)) return false
        return isNewer(candidate, current)
    }

    fun compare(first: String, second: String): Int {""")
edit(root/"data/update/AppUpdateManager.kt",
    "if (!AppVersion.isNewer(version, BuildConfig.VERSION_NAME)) continue",
    'if (!AppVersion.isEligibleUpdate(version, BuildConfig.VERSION_NAME, release.optBoolean("prerelease", false))) continue')
edit(root/"ui/screens/ProfileScreen.kt","可以手动检查最新公测版本。","可以手动检查最新正式版本。")
f=Path("app/src/test/java/io/github/u0axuan/goofishlite/data/update/AppVersionTest.kt")
s=f.read_text()
i=s.rindex("}")
f.write_text(s[:i]+"""
    @Test
    fun stableChannelAndBetaMigration() {
        assertTrue(AppVersion.isEligibleUpdate("0.5.3", "0.5.3-beta1", false))
        assertTrue(AppVersion.isEligibleUpdate("0.5.4", "0.5.3", false))
        assertFalse(AppVersion.isEligibleUpdate("0.5.4-beta1", "0.5.3", true))
        assertFalse(AppVersion.isEligibleUpdate("0.5.4-beta1", "0.5.3", false))
        assertFalse(AppVersion.isEligibleUpdate("0.5.4", "0.5.3", true))
        assertFalse(AppVersion.isEligibleUpdate("0.5.3", "0.5.3", false))
        assertTrue(AppVersion.isEligibleUpdate("0.5.4-beta1", "0.5.3-beta1", true))
    }
"""+s[i:])
print("Stable version identity and update channel applied")
