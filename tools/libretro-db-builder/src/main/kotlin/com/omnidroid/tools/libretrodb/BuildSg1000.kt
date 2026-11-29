package com.omnidroid.tools.libretrodb

import com.google.gson.JsonParser
import java.io.File
import java.net.URI
import java.sql.DriverManager

/** Adds the SG-1000 catalog without rebuilding or dropping verified seeds from existing slices. */
object BuildSg1000 {
    @JvmStatic
    fun main(args: Array<String>) {
        val cores = File(args[0])
        val app = File(args[1])
        val cache = File(args[2]).apply { mkdirs() }
        val rdb = File(cache, "Sega_-_SG-1000.rdb")
        if (!rdb.isFile) {
            URI("https://raw.githubusercontent.com/libretro/libretro-database/master/rdb/Sega%20-%20SG-1000.rdb")
                .toURL()
                .openStream()
                .use { input -> rdb.outputStream().use { input.copyTo(it) } }
        }
        val rows = RdbGames.read(rdb, "sg1000")
        check(rows.isNotEmpty()) { "The SG-1000 catalog is empty" }
        val covered = ThumbnailMatcher.assign(rows, ThumbnailIndex.load(cache, listOf("sg1000")))
        Class.forName("org.sqlite.JDBC")
        val database = File(cache, "sg1000.sqlite")
        SliceWriter.writeGames(database, covered)
        val gzip = SliceWriter.gzip(database)
        val added =
            SliceFile(SliceLayout.slices.single { it.id == "sg1000" }, gzip, SliceWriter.sha256(gzip), covered.size)
        val genesis = File(cores, "omnidroid_core_genesis_plus_gx/src/main/assets/libretro-db/genesis_plus_gx")
        val shared = readSlices(genesis).filter { it.spec.id in setOf("sms", "gg") }
        check(shared.size == 2)
        SliceWriter.place(cores, "gearsystem", (shared + added).sortedBy { it.spec.id })
        SliceWriter.place(cores, "gearsystem", (shared + added).sortedBy { it.spec.id }, bundled = true)

        val bundled = File(cores, "bundled-cores/src/main/assets/libretro-db/bundled")
        val combined = (readSlices(bundled).filterNot { it.spec.id == "sg1000" } + added).sortedBy { it.spec.id }
        File(bundled, added.fileName).writeBytes(gzip)
        File(bundled, "sg1000.sqlite.gz").delete()
        File(bundled, "manifest.json").writeText(SliceWriter.manifest(combined))

        val detection = File(app, "omnidroid-metadata-libretro-db/src/main/assets/libretro-detect.sqlite")
        DriverManager.getConnection("jdbc:sqlite:${detection.absolutePath}").use { connection ->
            connection.autoCommit = false
            connection.createStatement().execute("DELETE FROM bin_carts WHERE system = 'sg1000'")
            connection.prepareStatement("INSERT INTO bin_carts (crc, system) VALUES (?, 'sg1000')").use { insert ->
                rows.mapNotNull { it.crc32 }.distinct().forEach { crc ->
                    insert.setString(1, crc)
                    insert.addBatch()
                }
                insert.executeBatch()
            }
            connection.createStatement().execute("PRAGMA user_version = 2")
            connection.commit()
        }
        println("Installed ${added.rows} SG-1000 metadata rows and preserved existing slices")
    }

    private fun readSlices(directory: File): List<SliceFile> {
        val manifest = JsonParser.parseString(File(directory, "manifest.json").readText()).asJsonObject
        return manifest.getAsJsonArray("slices").map { value ->
            val entry = value.asJsonObject
            val id = entry.get("sliceId").asString
            val bytes = File(directory, entry.get("file").asString).readBytes()
            check(SliceWriter.sha256(bytes) == entry.get("sha256").asString) { "Invalid existing slice $id" }
            SliceFile(
                SliceSpec(id, entry.getAsJsonArray("systems").map { it.asString }, emptyList()),
                bytes,
                SliceWriter.sha256(bytes),
                entry.get("rows").asInt,
                entry.get("file").asString,
            )
        }
    }
}
