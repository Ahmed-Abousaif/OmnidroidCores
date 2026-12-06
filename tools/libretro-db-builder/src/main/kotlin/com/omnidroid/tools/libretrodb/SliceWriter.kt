package com.omnidroid.tools.libretrodb

import java.io.File
import java.security.MessageDigest
import java.sql.DriverManager
import java.util.zip.Deflater
import java.util.zip.GZIPOutputStream

internal data class SliceFile(
    val spec: SliceSpec,
    val gzip: ByteArray,
    val sha256: String,
    val rows: Int,
    val fileName: String = "${spec.id}.sqlite." + if (spec.id in setOf("cdi", "pcecd", "sg1000", "32x", "atari5200", "atari800", "saturn", "3do", "colecovision", "c64", "msx", "msx2", "apple2", "jaguar")) "gzip" else "gz",
)

internal object SliceWriter {
    fun writeGames(
        file: File,
        rows: List<GameRow>,
        catalogSeeds: List<CatalogSeedRow> = emptyList(),
    ) {
        if (file.exists()) file.delete()
        file.parentFile?.mkdirs()
        DriverManager.getConnection("jdbc:sqlite:${file.absolutePath}").use { connection ->
            val statement = connection.createStatement()
            statement.execute("PRAGMA page_size = 4096")
            statement.execute("PRAGMA journal_mode = OFF")
            statement.execute("PRAGMA synchronous = OFF")
            statement.execute("PRAGMA temp_store = MEMORY")
            connection.autoCommit = false
            statement.execute(
                """
                CREATE TABLE games (
                    name TEXT,
                    system TEXT,
                    crc32 TEXT,
                    serial TEXT,
                    code TEXT,
                    size INTEGER,
                    romHash INTEGER,
                    normalizedName TEXT,
                    rawName TEXT,
                    thumbnailPath TEXT
                )
                """.trimIndent(),
            )
            val insert =
                connection.prepareStatement(
                    "INSERT INTO games (name, system, crc32, serial, code, size, romHash, normalizedName, rawName, thumbnailPath) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                )
            rows.sortedWith(compareBy({ it.system }, { it.name }, { it.crc32 }, { it.serial })).forEach { row ->
                val rawName = row.rawName ?: row.name
                val humanized = rawName?.let(Keys::humanize) ?: rawName
                val normalized = humanized?.let(Keys::normalizeTitle)
                val rawToStore = if (rawName != humanized) rawName else null
                insert.setString(1, humanized)
                insert.setString(2, row.system)
                insert.setString(3, row.crc32)
                insert.setString(4, row.serial)
                insert.setString(5, row.code)
                if (row.size == null) insert.setNull(6, java.sql.Types.INTEGER) else insert.setLong(6, row.size)
                val hash = Keys.romHash(row.romBase)
                if (hash == null) insert.setNull(7, java.sql.Types.INTEGER) else insert.setLong(7, hash)
                insert.setString(8, normalized)
                if (rawToStore == null) insert.setNull(9, java.sql.Types.VARCHAR) else insert.setString(9, rawToStore)
                if (row.thumbnailPath == null) insert.setNull(10, java.sql.Types.VARCHAR) else insert.setString(10, row.thumbnailPath)
                insert.addBatch()
            }
            insert.executeBatch()
            statement.execute("CREATE TABLE catalog_seeds (system TEXT NOT NULL, lookupKey TEXT NOT NULL, payload TEXT NOT NULL, PRIMARY KEY(system, lookupKey))")
            connection.prepareStatement("INSERT INTO catalog_seeds (system, lookupKey, payload) VALUES (?, ?, ?)").use { seedInsert ->
                catalogSeeds.distinctBy { it.system to it.lookupKey }.forEach { seed ->
                    seedInsert.setString(1, seed.system)
                    seedInsert.setString(2, seed.lookupKey)
                    seedInsert.setString(3, seed.payload)
                    seedInsert.addBatch()
                }
                seedInsert.executeBatch()
            }
            connection.commit()
            connection.autoCommit = true
            connection.createStatement().execute("VACUUM")
        }
    }

    fun gzip(file: File): ByteArray {
        val buffer = java.io.ByteArrayOutputStream()
        object : GZIPOutputStream(buffer) {
            init {
                def.setLevel(Deflater.BEST_COMPRESSION)
            }
        }.use { gzip ->
            file.inputStream().use { it.copyTo(gzip) }
        }
        return buffer.toByteArray()
    }

    fun sha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun manifest(
        slices: List<SliceFile>,
    ): String {
        val body =
            buildString {
                append("{\"schemaVersion\":")
                append(SliceLayout.SCHEMA_VERSION)
                append(",\"slices\":[")
                slices.forEachIndexed { index, slice ->
                    if (index > 0) append(',')
                    append("{\"sliceId\":\"")
                    append(slice.spec.id)
                    append("\",\"systems\":[")
                    slice.spec.systems.forEachIndexed { systemIndex, system ->
                        if (systemIndex > 0) append(',')
                        append('"')
                        append(system)
                        append('"')
                    }
                    append("],\"file\":\"")
                    append(slice.fileName)
                    append("\",\"sha256\":\"")
                    append(slice.sha256)
                    append("\",\"size\":")
                    append(slice.gzip.size)
                    append(",\"rows\":")
                    append(slice.rows)
                    append('}')
                }
                append("]}")
            }
        val sha = sha256(body.toByteArray(Charsets.UTF_8))
        return body.dropLast(1) + ",\"manifestSha\":\"$sha\"}"
    }

    fun place(
        coresRoot: File,
        coreName: String,
        slices: List<SliceFile>,
        bundled: Boolean = false,
    ) {
        val module = if (bundled) "bundled-cores" else SliceLayout.coreDirectory(coreName)
        val dir = File(coresRoot, "$module/src/main/assets/libretro-db/$coreName")
        dir.mkdirs()
        // Android expands .gz assets and removes the suffix; keep new core assets compressed
        // so their names and bytes continue to match the verified manifest at runtime.
        val packaged =
            slices.map {
                if (coreName in setOf("picodrive", "gearsystem", "opencdi", "geargrafx", "mednafen_pce_fast")) {
                    it.copy(fileName = "${it.spec.id}.sqlite.gzip")
                } else {
                    it
                }
            }
        packaged.forEach { slice ->
            File(dir, slice.fileName).writeBytes(slice.gzip)
            val previous = File(dir, "${slice.spec.id}.sqlite.gz")
            if (previous.name != slice.fileName) previous.delete()
        }
        File(dir, "manifest.json").writeText(manifest(packaged))
    }
}
