package com.lunary.app.data.update

import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SemanticVersionTest {

    @Test
    fun normalizeStripsLeadingVAndSuffix() {
        assertEquals("0.9.10", SemanticVersion.normalize("v0.9.10"))
        assertEquals("0.9.10", SemanticVersion.normalize("V0.9.10-beta1"))
        assertEquals("1.0.0", SemanticVersion.normalize(" 1.0.0 "))
    }

    @Test
    fun comparesMultiDigitPatchCorrectly() {
        assertTrue(SemanticVersion.isNewer("v0.9.10", "0.9.9"))
        assertTrue(SemanticVersion.isNewer("1.0.0", "0.9.10"))
        assertFalse(SemanticVersion.isNewer("0.9.9", "0.9.10"))
        assertFalse(SemanticVersion.isNewer("v0.9.10", "0.9.10"))
    }

    @Test
    fun parsesGitHubAtomFeedFallbackCorrectly() {
        val sampleAtom = """
            <?xml version="1.0" encoding="UTF-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom">
              <entry>
                <id>tag:github.com,2008:Repository/1458739935/v0.9.11</id>
                <link rel="alternate" type="text/html" href="https://github.com/jiegun314/lunary/releases/tag/v0.9.11"/>
                <title>Lunary 0.9.11 — Segmented Colored Event Lines &amp; Purple Letter Dots</title>
                <content type="html">&lt;h2&gt;What&#39;s New&lt;/h2&gt;&lt;ul&gt;&lt;li&gt;First item&lt;/li&gt;&lt;li&gt;Second item&lt;/li&gt;&lt;/ul&gt;</content>
              </entry>
            </feed>
        """.trimIndent()

        val info = GitHubUpdateManager.parseAtomFeedRelease(sampleAtom)
        assertNotNull(info)
        assertEquals("0.9.11", info!!.versionName)
        assertEquals("v0.9.11", info.tagName)
        assertEquals("Lunary 0.9.11 — Segmented Colored Event Lines & Purple Letter Dots", info.title)
        assertEquals(
            "https://github.com/jiegun314/lunary/releases/download/v0.9.11/Lunary-0.9.11.apk",
            info.downloadUrl
        )
        assertTrue(info.releaseNotes.contains("- First item"))
        assertTrue(info.releaseNotes.contains("- Second item"))
    }

    @Test
    fun validatesApkZipStructureEvenWithPartExtension() {
        val tempPart = File.createTempFile("Lunary-0.9.12.apk", ".part")
        try {
            ZipOutputStream(FileOutputStream(tempPart)).use { zos ->
                zos.putNextEntry(ZipEntry("AndroidManifest.xml"))
                zos.write(byteArrayOf(1, 2, 3))
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("classes.dex"))
                zos.write(byteArrayOf(4, 5, 6))
                zos.closeEntry()
            }
            assertTrue(GitHubUpdateManager.isValidApkZipStructure(tempPart))
        } finally {
            tempPart.delete()
        }
    }
}
