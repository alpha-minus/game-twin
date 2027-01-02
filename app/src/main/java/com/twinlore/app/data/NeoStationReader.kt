package com.twinlore.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.CancellationException
import java.io.File
import java.nio.file.Files

internal data class NeoFiles(val database: DocumentFile, val wal: DocumentFile?) {
    fun signature() = listOfNotNull(database, wal).joinToString("|") {
        "${it.uri}:${it.length()}:${it.lastModified()}"
    }
}

internal class NeoStationReader(
    private val context: Context,
    private val diagnostic: (stage: String, detail: String) -> Unit = { _, _ -> },
) {
    // SAF descriptors cannot be opened as a SQLite database with adjacent WAL files.
    // Let SQLite rebuild the shared memory index in a disposable private directory.
    fun latest(files: () -> NeoFiles): PlayHistoryCandidate? {
        repeat(2) {
            val source = checked("locate database", files)
            val signature = checked("inspect metadata") { source.signature() }
            val dir = checked("create snapshot directory") {
                Files.createTempDirectory(context.cacheDir.toPath(), "neo-").toFile()
            }
            try {
                val db = File(dir, "data.sqlite")
                checked("copy database") { copy(source.database, db, 512L shl 20) }
                source.wal?.let {
                    checked("copy WAL") { copy(it, File(dir, "data.sqlite-wal"), 64L shl 20) }
                }
                val unchanged = checked("check snapshot metadata") { files().signature() == signature }
                diagnostic("WAL", if (source.wal == null) "Missing from folder listing" else "Present")
                if (!unchanged) {
                    diagnostic("snapshot", "Database or WAL changed during copy; attempt ${it + 1}")
                    return@repeat
                }
                return checked("query SQLite snapshot") {
                    SQLiteDatabase.openDatabase(db.path, null, SQLiteDatabase.OPEN_READONLY).use { snapshot ->
                        val game = snapshot.rawQuery(QUERY, null).use { rows ->
                            if (!rows.moveToFirst()) return@checked null
                            neoLaunch(rows.getString(0), rows.getString(1), rows.getString(2),
                                rows.getString(3), rows.getString(4), rows.getLong(5))
                        }
                        game.copy(raGameId = achievementId(snapshot, requireNotNull(game.romPath)))
                    }
                }
            } finally {
                dir.deleteRecursively()
            }
        }
        error("NeoStation database changed during both reads")
    }

    private inline fun <T> checked(stage: String, block: () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        diagnostic("snapshot error", "$stage · ${e.javaClass.simpleName}")
        throw e
    }

    private fun achievementId(snapshot: SQLiteDatabase, path: String): String? {
        fun uniqueId(query: String): String? = try {
            snapshot.rawQuery(query, arrayOf(path)).use { rows ->
                if (!rows.moveToFirst()) return@use null
                val id = rows.getString(0)?.toIntOrNull()?.takeIf { it > 0 }
                if (rows.moveToNext()) null else id?.toString()
            }
        } catch (_: SQLiteException) {
            // Achievement metadata is optional in older NeoStation databases.
            null
        }
        return uniqueId("SELECT id_ra FROM user_roms WHERE rom_path = ? AND id_ra > 0")
            ?: uniqueId(CATALOG_MATCH)
    }

    private fun copy(source: DocumentFile, target: File, limit: Long) {
        val size = source.length()
        requireCopy(size in 0..limit, "Reported size is outside the snapshot limit")
        requireCopy(target.parentFile!!.usableSpace > size + (16L shl 20), "Insufficient private cache space")
        val stream = context.contentResolver.openInputStream(source.uri)
        requireCopy(stream != null, "Provider returned no input stream")
        checkNotNull(stream).use { input ->
            target.outputStream().use { output ->
                val buffer = ByteArray(65536)
                var total = 0L
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    requireCopy(total <= size, "Read exceeded the provider's reported size")
                    output.write(buffer, 0, count)
                }
                requireCopy(total == size, "Read ended before the provider's reported size")
            }
        }
    }

    private fun requireCopy(condition: Boolean, reason: String) {
        if (condition) return
        diagnostic("copy error", reason)
        error(reason)
    }

    private companion object {
        const val QUERY = """
            SELECT r.filename, r.rom_path, r.title_name, s.folder_name, r.last_played, r.play_time
            FROM user_roms r JOIN app_systems s ON s.id = r.app_system_id
            WHERE r.last_played IS NOT NULL AND r.last_played <> ''
              AND r.rom_path <> '' AND r.filename <> ''
            ORDER BY r.last_played DESC LIMIT 1
        """

        // The catalog has one row per ROM hash, so a game may appear many times.
        // Match a known title on the same console and reject ambiguous game IDs.
        const val CATALOG_MATCH = """
            SELECT DISTINCT games.game_id
            FROM user_roms r JOIN app_systems s ON s.id = r.app_system_id
            LEFT JOIN user_screenscraper_metadata m ON m.app_system_id = r.app_system_id AND m.filename = r.filename
            JOIN app_ra_game_list games ON games.console_id = s.ra_id
              AND games.title = COALESCE(NULLIF(TRIM(r.title_name), ''), NULLIF(TRIM(m.real_name), '')) COLLATE NOCASE
            WHERE r.rom_path = ? AND games.game_id > 0
            LIMIT 2
        """
    }
}
