package com.omnidroid.tools.libretrodb

import com.google.gson.JsonParser
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.sql.DriverManager
import java.util.zip.GZIPInputStream

class OpenCdiCatalogTest {
    @Test
    fun cdiCatalogContainsCoversAndIdenticalBundledAssets() {
        val cores = File("../..")
        val core = File(cores, "omnidroid_core_opencdi/src/main/assets/libretro-db/opencdi")
        val manifest = JsonParser.parseString(File(core, "manifest.json").readText()).asJsonObject
        val entries = manifest.getAsJsonArray("slices").map { it.asJsonObject }
        assertEquals(setOf("cdi"), entries.map { it.get("sliceId").asString }.toSet())
        entries.forEach { entry ->
            val file = File(core, entry.get("file").asString)
            assertEquals(entry.get("sha256").asString, SliceWriter.sha256(file.readBytes()))
        }
        val unpacked = File.createTempFile("opencdi-catalog", ".sqlite")
        try {
            GZIPInputStream(File(core, "cdi.sqlite.gzip").inputStream()).use { input ->
                unpacked.outputStream().use { input.copyTo(it) }
            }
            DriverManager.getConnection("jdbc:sqlite:${unpacked.absolutePath}").use { database ->
                val result =
                    database.createStatement().executeQuery(
                        "SELECT count(*),sum(thumbnailPath IS NOT NULL) FROM games WHERE system = 'cdi'",
                    )
                assertTrue(result.next())
                assertTrue(result.getInt(1) > 100)
                assertTrue(result.getInt(2) > 0)
            }
        } finally {
            unpacked.delete()
        }
        val bundled = File(cores, "bundled-cores/src/main/assets/libretro-db/opencdi")
        listOf("manifest.json", "cdi.sqlite.gzip").forEach { name ->
            assertArrayEquals(File(core, name).readBytes(), File(bundled, name).readBytes())
        }
    }
}
