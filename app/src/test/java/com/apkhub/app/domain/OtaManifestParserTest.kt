package com.apkhub.app.domain

import com.apkhub.app.domain.logic.OtaManifestParser
import com.apkhub.app.domain.model.OtaSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OtaManifestParserTest {

    @Test
    fun parsesFlatBranchManifest_phantomPdfFormat() {
        val raw = """
            {
              "versionCode": 15,
              "versionName": "3.0.2",
              "apkUrl": "https://raw.githubusercontent.com/o/PhantomPDF/main/releases/Phantom-PDF-3.0.2.apk",
              "sha256": "54d351ed1b1769bd4059ca8a9727f39fb272291253f063e85e817f41f0e9a831",
              "size": 43555917,
              "notes": "PDF Pro update."
            }
        """.trimIndent()

        val manifest = OtaManifestParser.parse(raw)
        assertNotNull(manifest)
        requireNotNull(manifest)
        assertEquals(OtaSource.BRANCH_FILE, manifest.source)
        assertEquals("3.0.2", manifest.versionName)
        assertEquals(15L, manifest.versionCode)
        assertEquals(43555917L, manifest.sizeBytes)
        assertEquals("54d351ed1b1769bd4059ca8a9727f39fb272291253f063e85e817f41f0e9a831", manifest.sha256)
        assertTrue(manifest.hasInstallableApk)
        assertTrue(manifest.apkName!!.endsWith(".apk"))
    }

    @Test
    fun parsesReleaseAssetManifest_phantomVpnFormat_withDigestAndDeltas() {
        val raw = """
            {
              "tag_name": "v0.3.58",
              "draft": false,
              "prerelease": false,
              "body": "# PHANTOM VPN 0.3.58\n- changes",
              "assets": [
                {"name":"phantom-universal-release.apk","state":"uploaded","size":120171500,
                 "digest":"sha256:6ff42c0622059a0633a09035bd64883c6bcf3cdb23588870a955f537afd7523f",
                 "browser_download_url":"https://github.com/o/Phantom/releases/download/v0.3.58/phantom-universal-release.apk"},
                {"name":"phantom-delta-from-v0.3.57.apkdelta","state":"uploaded","size":1958718,
                 "digest":"sha256:a49e3be83a3afa80eb2e76538710135984d9c61207f3930beb9bc46e253cfbdf",
                 "browser_download_url":"https://github.com/o/Phantom/releases/download/v0.3.58/phantom-delta-from-v0.3.57.apkdelta"}
              ]
            }
        """.trimIndent()

        val manifest = OtaManifestParser.parse(raw)
        assertNotNull(manifest)
        requireNotNull(manifest)
        assertEquals(OtaSource.RELEASE_ASSET, manifest.source)
        assertEquals("v0.3.58", manifest.tagName)
        // Picks the universal APK, not the .apkdelta.
        assertEquals("phantom-universal-release.apk", manifest.apkName)
        assertEquals(120171500L, manifest.sizeBytes)
        assertEquals("6ff42c0622059a0633a09035bd64883c6bcf3cdb23588870a955f537afd7523f", manifest.sha256)
        assertEquals(2, manifest.assets.size)
    }

    @Test
    fun returnsNullForNonManifestJsonAndGarbage() {
        assertNull(OtaManifestParser.parse(null))
        assertNull(OtaManifestParser.parse(""))
        assertNull(OtaManifestParser.parse("not json at all"))
        assertNull(OtaManifestParser.parse("""{"unrelated":true}"""))
        assertNull(OtaManifestParser.parse("""[1,2,3]"""))
    }

    @Test
    fun normalizesBareAndPrefixedSha256() {
        val bare = OtaManifestParser.parse(
            """{"versionName":"1.0","apkUrl":"https://x/y.apk","sha256":"ABCDEF0123456789ABCDEF0123456789ABCDEF0123456789ABCDEF0123456789"}"""
        )
        assertEquals(
            "abcdef0123456789abcdef0123456789abcdef0123456789abcdef0123456789",
            bare?.sha256
        )
    }
    @Test
    fun parsesSignedDirectDownloadIdentityAndRejectsWrongPackage() {
        val raw = """[{"package":"io.personal.filemanager","abi":"universal","signature_verified":true,
            "debuggable":false,"version_code":63,"version_name":"0.13.15",
            "file":"personal-file-manager-0.13.15-release-vc63-universal.apk","sha256":"${"a".repeat(64)}"}]"""
        val link = "https://raw.githubusercontent.com/o/android-file-manager/apk-downloads/RELEASE_IDENTITY.json"
        val result = requireNotNull(OtaManifestParser.parse(raw, link, "io.personal.filemanager"))
        assertEquals(63L, result.versionCode)
        assertEquals("https://raw.githubusercontent.com/o/android-file-manager/apk-downloads/personal-file-manager-0.13.15-release-vc63-universal.apk", result.apkUrl)
        assertNull(OtaManifestParser.parse(raw, link, "wrong.package"))
        assertNull(OtaManifestParser.parse(raw.replace("-vc63-", "-vc62-"), link, "io.personal.filemanager"))
    }

}
