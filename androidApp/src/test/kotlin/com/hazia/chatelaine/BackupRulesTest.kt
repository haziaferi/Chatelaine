package com.hazia.chatelaine

import com.hazia.chatelaine.data.DEVICE_ID_DIR
import com.hazia.chatelaine.data.app.LOCAL_DIR
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * R16: nothing goes to Android's backup to the Google account. R59: the device-id file never reaches a device transfer
 * either, so a transferred phone is not a second copy of this one.
 */
class BackupRulesTest {

    private val android = "http://schemas.android.com/apk/res/android"

    private fun parse(path: String): Element =
        DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }.newDocumentBuilder().parse(File(path)).documentElement

    private fun elements(parent: Element): List<Element> =
        (0 until parent.childNodes.length).map { parent.childNodes.item(it) }.filterIsInstance<Element>()

    private fun section(name: String): Element =
        parse("src/main/res/xml/data_extraction_rules.xml").let { r -> elements(r).first { it.tagName == name } }

    private fun excluded(parent: Element, domain: String): List<String> =
        elements(parent).filter { it.tagName == "exclude" && it.getAttribute("domain") == domain }.map { it.getAttribute("path").trimEnd('/') }

    @Test
    fun cloudBackupIsOff() {
        val application = elements(parse("src/main/AndroidManifest.xml")).first { it.tagName == "application" }
        assertEquals("false", application.getAttributeNS(android, "allowBackup"))
        assertEquals("@xml/data_extraction_rules", application.getAttributeNS(android, "dataExtractionRules"))
        assertFalse(application.hasAttributeNS(android, "fullBackupContent"))
        assertFalse(File("src/main/res/xml/backup_rules.xml").exists())

        val cloud = section("cloud-backup")
        assertTrue("cloud-backup includes nothing", elements(cloud).none { it.tagName == "include" })
        for (domain in listOf("root", "file", "database", "sharedpref", "external", "device_root", "device_file", "device_database", "device_sharedpref")) {
            assertTrue("cloud-backup leaves out all of $domain", "." in excluded(cloud, domain))
        }
    }

    /** R18: Android's settings offer the app's languages only when the manifest names their list. */
    @Test
    fun androidIsToldWhichLanguagesThereAre() {
        val application = elements(parse("src/main/AndroidManifest.xml")).first { it.tagName == "application" }
        assertEquals("@xml/locales_config", application.getAttributeNS(android, "localeConfig"))
    }

    /** No dependency list sealed with Google's key goes into the APK or a bundle. */
    @Test
    fun noGoogleSealedDependencyList() {
        val build = File("build.gradle.kts").readText().substringAfter("dependenciesInfo {").substringBefore("}")
        assertTrue("includeInApk = false" in build)
        assertTrue("includeInBundle = false" in build)
    }

    /** A transfer keeps the data, without the device id and this phone's own settings (folders picked, last backup's time). */
    @Test
    fun deviceTransferLeavesOutTheDeviceIdAndLocalSettings() {
        val paths = excluded(section("device-transfer"), "file")
        assertTrue("device-transfer excludes the device id directory: $paths", DEVICE_ID_DIR in paths)
        assertTrue("device-transfer excludes the local settings directory: $paths", LOCAL_DIR in paths)
        assertFalse("device-transfer keeps the photos: $paths", "photos" in paths)
    }
}
