package android.kma.myquizzapp.security

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Verifies T08 backup and data-extraction rules so Room cookie DB and DataStore
 * files are excluded from cloud backup, adb backup, and device-to-device transfer.
 */
class BackupPolicyConfigTest {

    private fun readAppFile(relativePath: String): String {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath"),
        )
        val file = candidates.firstOrNull { it.isFile }
            ?: error("Could not locate $relativePath from ${File(".").absolutePath}")
        return file.readText()
    }

    @Test
    fun manifestDisablesAllowBackupAndReferencesRules() {
        val manifest = readAppFile("src/main/AndroidManifest.xml")
        assertTrue(manifest.contains("""android:allowBackup="false""""))
        assertTrue(manifest.contains("""android:fullBackupContent="@xml/backup_rules""""))
        assertTrue(manifest.contains("""android:dataExtractionRules="@xml/data_extraction_rules""""))
    }

    @Test
    fun legacyBackupRulesExcludeRoomDatabaseAndDatastore() {
        val xml = readAppFile("src/main/res/xml/backup_rules.xml")
        assertTrue(xml.contains("""<exclude domain="database" path="myquizz.db""""))
        assertTrue(xml.contains("""<exclude domain="file" path="datastore/""""))
        assertTrue(xml.contains("""<exclude domain="sharedpref" path=".""""))
    }

    @Test
    fun api31DataExtractionRulesExcludeSensitiveDomainsForCloudAndDeviceTransfer() {
        val xml = readAppFile("src/main/res/xml/data_extraction_rules.xml")
        val cloudBlock = xml.substringAfter("<cloud-backup>").substringBefore("</cloud-backup>")
        val transferBlock = xml.substringAfter("<device-transfer>").substringBefore("</device-transfer>")

        for (block in listOf(cloudBlock, transferBlock)) {
            assertTrue(block.contains("""<exclude domain="database" path=".""""))
            assertTrue(block.contains("""<exclude domain="file" path="datastore/""""))
            assertTrue(block.contains("""<exclude domain="sharedpref" path=".""""))
        }
    }
}
