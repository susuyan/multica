package ai.multica.android

import ai.multica.android.data.update.AppReleaseInfo
import ai.multica.android.data.update.AppUpdater
import ai.multica.android.data.update.GitHubReleaseAssetDto
import ai.multica.android.data.update.GitHubReleaseDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {
    @Test
    fun selectsAndroidReleaseMatchingFlavorAndExtractsVersionCode() {
        val releases = listOf(
            // Non-Android desktop release should be skipped.
            GitHubReleaseDto(
                tagName = "v1.9.0",
                body = "Desktop release",
                assets = listOf(GitHubReleaseAssetDto("multica.dmg", "https://example.com/a.dmg", 100)),
            ),
            // Draft release should be skipped.
            GitHubReleaseDto(
                tagName = "android-v0.2.0",
                draft = true,
                assets = listOf(GitHubReleaseAssetDto("multica-android-prod-0.2.0.apk", "https://example.com/d.apk", 100)),
            ),
            // Valid Android release.
            GitHubReleaseDto(
                tagName = "android-v0.1.5",
                body = "Bug fixes & polish\n<!-- versionCode:105 -->",
                assets = listOf(
                    GitHubReleaseAssetDto("multica-android-staging-0.1.5.apk", "https://example.com/s.apk", 100),
                    GitHubReleaseAssetDto("multica-android-prod-0.1.5.apk", "https://example.com/p.apk", 200),
                ),
            ),
        )

        val selected = AppUpdater.selectLatestAndroidRelease(releases, flavor = "prod")
        assertNotNull(selected)
        assertEquals("0.1.5", selected!!.versionName)
        assertEquals(105, selected.versionCode)
        assertEquals("multica-android-prod-0.1.5.apk", selected.apkName)
        assertEquals("Bug fixes & polish", selected.releaseNotes)
    }

    @Test
    fun returnsNullWhenNoAndroidApkReleaseExists() {
        val releases = listOf(
            GitHubReleaseDto(tagName = "v1.0.0", assets = emptyList()),
            GitHubReleaseDto(tagName = "android-v0.1.0", assets = emptyList()),
        )
        assertNull(AppUpdater.selectLatestAndroidRelease(releases))
    }

    @Test
    fun comparesVersionCodeWhenPresentOtherwiseSemVer() {
        val withCode = AppReleaseInfo(
            tagName = "android-v0.1.2",
            versionName = "0.1.2",
            versionCode = 102,
            apkName = "a.apk",
            downloadUrl = "https://example.com/a.apk",
            sizeBytes = 10,
            releaseNotes = "",
        )
        assertTrue(AppUpdater.isNewerVersion(withCode, currentVersionCode = 101, currentVersionName = "0.1.2"))
        assertFalse(AppUpdater.isNewerVersion(withCode, currentVersionCode = 102, currentVersionName = "0.1.0"))

        val withoutCode = withCode.copy(versionCode = null)
        assertTrue(AppUpdater.isNewerVersion(withoutCode, currentVersionCode = 999, currentVersionName = "0.1.1-dev"))
        assertFalse(AppUpdater.isNewerVersion(withoutCode, currentVersionCode = 1, currentVersionName = "0.1.2"))
    }
}
