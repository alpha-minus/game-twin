package com.twinlore.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.nio.file.Files

internal data class NeoFiles(val database: DocumentFile, val wal: DocumentFile?) {
    fun signature() = listOfNotNull(database, wal).joinToString("|") {
        "${it.uri}:${it.length()}:${it.lastModified()}"
    }
}

internal class NeoStationReader(private val context: Context) {
    // SAF descriptors cannot be opened as a SQLite database with adjacent WAL files.
    // Let SQLite rebuild the shared memory index in a disposable private directory.
    fun latest(files: () -> NeoFiles): PlayHistoryCandidate? {
        repeat(2) {
            val source = files()
            val signature = source.signature()
            val dir = Files.createTempDirectory(context.cacheDir.toPath(), "neo-").toFile()
            try {
                val db = File(dir, "data.sqlite")
                copy(source.database, db, 512L shl 20)
                source.wal?.let { copy(it, File(dir, "data.sqlite-wal"), 64L shl 20) }
                if (files().signature() != signature) return@repeat
                return SQLiteDatabase.openDatabase(db.path, null, SQLiteDatabase.OPEN_READONLY).use {
                    it.rawQuery(QUERY, null).use { rows ->
                        if (!rows.moveToFirst()) return null
                        neoLaunch(rows.getString(0), rows.getString(1), rows.getString(2),
                            rows.getString(3), rows.getString(4), rows.getLong(5))
                    }
                }
            } finally {
                dir.deleteRecursively()
            }
        }
        error("NeoStation database changed during both reads")
    }

    private fun copy(source: DocumentFile, target: File, limit: Long) {
        val size = source.length()
        require(size in 0..limit && target.parentFile!!.usableSpace > size + (16L shl 20))
        requireNotNull(context.contentResolver.openInputStream(source.uri)).use { input ->
            target.outputStream().use { output ->
                val buffer = ByteArray(65536)
                var total = 0L
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    require(total <= size)
                    output.write(buffer, 0, count)
                }
                check(total == size)
            }
        }
    }

    private companion object {
        const val QUERY = """
            SELECT r.filename, r.rom_path, r.title_name, s.folder_name, r.last_played, r.play_time
            FROM user_roms r JOIN app_systems s ON s.id = r.app_system_id
            WHERE r.last_played IS NOT NULL AND r.last_played <> ''
              AND r.rom_path <> '' AND r.filename <> ''
            ORDER BY r.last_played DESC LIMIT 1
        """
    }
}
