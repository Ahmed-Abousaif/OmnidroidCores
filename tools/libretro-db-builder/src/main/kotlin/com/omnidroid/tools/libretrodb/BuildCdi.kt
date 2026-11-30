package com.omnidroid.tools.libretrodb

import com.google.gson.JsonParser
import java.io.File
import java.net.URI

/** Adds the CD-i catalog without rebuilding or dropping verified seeds from existing slices. */
object BuildCdi {
    @JvmStatic
    fun main(args: Array<String>) {
        val cores = File(args[0])
        val cache = File(args[2]).apply { mkdirs() }
        val rdb = File(cache, "Philips_-_CD-i.rdb")
        if (!rdb.isFile) {
            URI("https://raw.githubusercontent.com/libretro/libretro-database/master/rdb/Philips%20-%20CD-i.rdb")
                .toURL()
                .openStream()
                .use { input -> rdb.outputStream().use { input.copyTo(it) } }
        }
        val rows = RdbGames.read(rdb, "cdi")
        check(rows.isNotEmpty()) { "The CD-i catalog is empty" }
        val covered = ThumbnailMatcher.assign(rows, ThumbnailIndex.load(cache, listOf("cdi")))
        Class.forName("org.sqlite.JDBC")
        val database = File(cache, "cdi.sqlite")
        SliceWriter.writeGames(database, covered)
        val gzip = SliceWriter.gzip(database)
        val added =
            SliceFile(SliceLayout.slices.single { it.id == "cdi" }, gzip, SliceWriter.sha256(gzip), covered.size)
        SliceWriter.place(cores, "opencdi", listOf(added))
        SliceWriter.place(cores, "opencdi", listOf(added), bundled = true)

        val bundled = File(cores, "bundled-cores/src/main/assets/libretro-db/bundled")
        val combined = (readSlices(bundled).filterNot { it.spec.id == "cdi" } + added).sortedBy { it.spec.id }
        File(bundled, added.fileName).writeBytes(gzip)
        File(bundled, "cdi.sqlite.gz").delete()
        File(bundled, "manifest.json").writeText(SliceWriter.manifest(combined))

        println("Installed ${added.rows} CD-i metadata rows and preserved existing slices")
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
