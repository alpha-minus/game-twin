package com.twinlore.app.data

import android.content.Context
import android.net.Uri
import android.os.storage.StorageManager
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.twinlore.app.data.esde.EsdeFsAccess
import com.twinlore.app.data.retroachievements.RetroAchievementsCredentialsRepository
import com.twinlore.app.data.steam.SteamCredentialsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.util.Locale
import java.nio.file.Files
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

internal val localHistorySources = listOf(LastPlayedSource.ES_DE, LastPlayedSource.COCOON, LastPlayedSource.RETROARCH, LastPlayedSource.NEOSTATION)

data class PlayHistoryFolder(val source: LastPlayedSource, val uri: String)

data class PlayHistoryScan(
    val sources: List<PlayHistorySourceStatus>,
    val lastPlayed: String? = null,
    val conflictingHistory: Boolean = false,
    val limitedStorage: Boolean = false,
    val ready: Boolean = sources.any {
        it.state == PlayHistoryConnection.Connected || it.state == PlayHistoryConnection.Waiting
    },
)

data class PlayHistorySourceStatus(
    val source: LastPlayedSource,
    val state: PlayHistoryConnection,
    val detail: String? = null,
    val folderLabel: String? = null,
)

enum class PlayHistoryConnection(val label: String) {
    Connected("Connected"),
    Waiting("Waiting for first launch"),
    Attention("Needs attention"),
    Unavailable("Unavailable"),
}

internal data class PlayHistoryCandidate(
    val source: LastPlayedSource,
    val record: String,
    val name: String,
    val platform: String?,
    val romPath: String?,
    val romFilename: String?,
    val intent: ESDELogParser.ParsedLaunchIntent?,
    val playedAt: Long? = null,
    val observedAt: Long = System.currentTimeMillis(),
    val raGameId: String? = null,
)

internal fun LastPlayedSource.historyLabel(): String = when (this) {
    LastPlayedSource.ES_DE -> "ES-DE"
    LastPlayedSource.NEOSTATION -> "NeoStation"
    LastPlayedSource.COCOON -> "Cocoon"
    LastPlayedSource.RETROARCH -> "RetroArch"
    LastPlayedSource.ACHIEVEMENTS -> "Achievements"
    LastPlayedSource.NOT_CONFIGURED -> "Play history"
}

/** Shared identity for Android filesystem and document paths. */
internal fun playHistoryRomIdentity(path: String): String {
    val documentPath = if (path.startsWith("content://com.android.externalstorage.documents/")) {
        runCatching {
            val encodedId = java.net.URI(path).rawPath.substringAfter("/document/", "")
            val id = java.net.URLDecoder.decode(encodedId.replace("+", "%2B"), "UTF-8")
            EsdeFsAccess.docIdToFsPath(id)
        }.getOrNull()
    } else null
    val normalized = (documentPath ?: path).replace('\\', '/')
    return when {
        normalized.startsWith("/sdcard/") -> "/storage/emulated/0/" + normalized.removePrefix("/sdcard/")
        normalized.startsWith("/storage/self/primary/") ->
            "/storage/emulated/0/" + normalized.removePrefix("/storage/self/primary/")
        else -> normalized
    }
}

internal object PlayHistoryArbitration {
    fun choose(candidates: List<PlayHistoryCandidate>): PlayHistoryCandidate? {
        val games = candidates.groupBy { candidate ->
            candidate.romPath?.let(::playHistoryRomIdentity)
                ?: Triple(candidate.source, candidate.platform, candidate.name)
        }.values.map { reports ->
            reports.maxWith(compareBy<PlayHistoryCandidate> { it.playedAt ?: Long.MIN_VALUE }
                .thenBy { it.source != LastPlayedSource.RETROARCH })
        }
        if (games.size <= 1) return games.firstOrNull()
        if (games.any { it.playedAt == null }) return null
        val latest = games.maxOf { it.playedAt!! }
        return games.singleOrNull { it.playedAt == latest }
    }

    fun newPlaylistHead(before: List<String>, after: List<String>): Boolean {
        val head = after.firstOrNull() ?: return false
        if (head in before) return false
        if (before.isEmpty()) return true
        val known = before.toHashSet()
        return after.firstOrNull { it in known } == before.first()
    }
}

@Singleton
class AutomaticPlayHistory @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    private val esde: ESDELogParser,
    private val cocoon: CocoonLogParser,
    private val raCredentials: RetroAchievementsCredentialsRepository,
    private val steamCredentials: SteamCredentialsRepository,
) {
    private val mutex = Mutex()
    private val gson = Gson()
    private val diagnostics = PlayHistoryDiagnostics(context)

    internal fun recordDiagnostic(stage: String, detail: String) = diagnostics.record(stage, detail)

    internal suspend fun exportDiagnostics(uri: Uri) {
        val configuration = "Automatic mode ${isEnabled()}, watcher ${settings.automaticPlayHistoryWatch.first()}, " +
            "show on launch ${settings.openLastPlayedOnLaunch.first()}, create vaults ${settings.createVaultIfNotFound.first()}, " +
            "all files access ${EsdeFsAccess.isGranted()}"
        diagnostics.export(uri, configuration)
    }

    private data class Location(
        @SerializedName("source") val source: String = "",
        @SerializedName("root") val root: String = "",
        @SerializedName("relative") val relative: String = "",
        @SerializedName("origin") val origin: String = "storage",
    ) {
        fun kind(): LastPlayedSource = LastPlayedSource.valueOf(source)
        fun key() = "$source:$root/$relative"
    }

    private data class Checkpoint(
        @SerializedName("record") val record: String? = null,
        @SerializedName("history") val history: List<String> = emptyList(),
        @SerializedName("playedAt") val playedAt: Long? = null,
    )

    private data class Saved(
        @SerializedName("locations") val locations: List<Location> = emptyList(),
        @SerializedName("checkpoints") val checkpoints: Map<String, Checkpoint> = emptyMap(),
        @SerializedName("pending") val pending: String? = null,
        @SerializedName("previousRom") val previousRom: String? = null,
        @SerializedName("previousAt") val previousAt: Long? = null,
        @SerializedName("previousPlayedAt") val previousPlayedAt: Long? = null,
        @SerializedName("cloudPlayedAt") val cloudPlayedAt: Long = 0,
    )

    private data class Reading(
        val status: PlayHistorySourceStatus,
        val candidate: PlayHistoryCandidate? = null,
        val playlist: List<String> = emptyList(),
        val lines: List<String> = emptyList(),
        val watchable: Boolean = false,
    ) {
        val usable get() = status.state == PlayHistoryConnection.Connected || status.state == PlayHistoryConnection.Waiting || watchable
        fun checkpoint() = Checkpoint(candidate?.record, playlist, candidate?.playedAt)
    }

    private fun decode(json: String?): Saved = json?.let {
        runCatching { gson.fromJson(it, Saved::class.java) }.getOrNull()
    } ?: Saved()

    private suspend fun saved(): Saved = decode(settings.automaticPlayHistoryState.first())

    suspend fun isEnabled(): Boolean = settings.automaticPlayHistory.first()

    suspend fun stop() = mutex.withLock { settings.useManualPlayHistory() }

    suspend fun scan(folder: PlayHistoryFolder? = null): PlayHistoryScan = mutex.withLock {
        withContext(Dispatchers.IO) {
            val previous = saved()
            val explicit = mapOf(
                LastPlayedSource.ES_DE to settings.esdeFolderUri.first(),
                LastPlayedSource.COCOON to settings.cocoonFolderUri.first(),
                LastPlayedSource.RETROARCH to settings.retroArchHistoryFolder.first(),
            )
            val grants = isolated { context.contentResolver.persistedUriPermissions }?.filter { it.isReadPermission }
                .orEmpty().take(16).map { it.uri.toString() }
            val known = localHistorySources.associateWith { source ->
                if (folder != null && source == folder.source) {
                    // Validate only the chosen tree. A fallback could mask a wrong folder.
                    return@associateWith listOfNotNull(findInSavedTree(source, folder.uri, "picker"))
                }
                val savedLocations = previous.locations.filter { it.kind() == source }
                val manual = explicit[source]?.let { findInSavedTree(source, it, "manual") }
                val existingGrants = grants.filter { it != explicit[source] }.mapNotNull { uri ->
                    findInSavedTree(source, uri, "grant")?.takeIf { openLocation(it) != null }
                }
                val selected = savedLocations.filter { it.origin == "picker" }
                (selected + listOfNotNull(manual) + savedLocations + existingGrants).distinctBy { it.key() }
            }
            val fullAccess = EsdeFsAccess.isGranted()
            val knownReadings = known.mapValues { (_, files) -> files.map { it to read(it) } }
            val unresolved = localHistorySources.filter { source ->
                source != folder?.source && knownReadings.getValue(source).none { it.second.usable }
            }.toSet()
            val discovered = if (fullAccess && unresolved.isNotEmpty()) discover(unresolved) else emptyList()
            val locations = mutableListOf<Location>()
            val origins = mutableListOf<Location>()
            val readings = mutableListOf<Reading>()
            for (source in localHistorySources) {
                val knownForSource = knownReadings.getValue(source)
                val found = discovered.filter { it.kind() == source }
                    .map { it to read(it) }.filter { it.second.usable }
                val connection = knownForSource.firstOrNull { it.second.usable } ?: found.singleOrNull()
                if (connection != null) {
                    locations += connection.first
                    origins += connection.first
                    readings += connection.second.copy(status = connection.second.status.withFolder(connection.first))
                    recordDiagnostic("scan ${source.name}", "Selected ${connection.first.origin} folder")
                } else {
                    locations += if (source == folder?.source) previous.locations.filter { it.kind() == source }
                        else knownForSource.map { it.first }
                    val status = when {
                        source == folder?.source -> PlayHistorySourceStatus(
                            source, PlayHistoryConnection.Attention,
                            "Couldn’t read history in that folder. " + missingHint(source),
                        )
                        found.size > 1 -> PlayHistorySourceStatus(source, PlayHistoryConnection.Attention, "More than one location found. Choose the folder to use.")
                        explicit[source] != null || knownForSource.isNotEmpty() -> knownForSource.firstOrNull()?.second?.status
                            ?: PlayHistorySourceStatus(source, PlayHistoryConnection.Attention, missingHint(source))
                        else -> PlayHistorySourceStatus(source, PlayHistoryConnection.Unavailable, missingHint(source))
                    }
                    val folderLabel = if (folder?.source == source) playHistoryFolderLabel(context, folder.uri)
                        else knownForSource.firstOrNull()?.first?.let { playHistoryFolderLabel(context, it.root) }
                    readings += Reading(status.copy(folderLabel = folderLabel))
                    recordDiagnostic("scan ${source.name}", "${status.state.name}; usable discoveries=${found.size}")
                }
            }

            val candidates = readings.mapNotNull { it.candidate }
            val latest = PlayHistoryArbitration.choose(candidates)
            val cloud = origins.isEmpty() && hasCloudAccount()
            val statuses = readings.map { it.status }.toMutableList()
            if (cloud) statuses += PlayHistorySourceStatus(LastPlayedSource.ACHIEVEMENTS, PlayHistoryConnection.Connected, "Using your saved account.")
            val report = PlayHistoryScan(
                sources = statuses,
                lastPlayed = latest?.name,
                conflictingHistory = latest == null && candidates.size > 1,
                limitedStorage = !fullAccess,
                ready = origins.isNotEmpty() || cloud,
            )
            recordDiagnostic("scan", "full access=$fullAccess, read grants=${grants.size}, " +
                "connected=${origins.size}, history candidates=${candidates.size}, conflict=${report.conflictingHistory}")
            if (report.ready) {
                val baselines = previous.checkpoints.toMutableMap()
                for (location in origins) {
                    val reading = readings.single { it.status.source == location.kind() }
                    // Rescanning an already monitored location must not erase a fresh, unseen update.
                    baselines.putIfAbsent(location.key(), reading.checkpoint())
                }
                val selectedNeoHistory = folder?.source == LastPlayedSource.NEOSTATION &&
                    latest?.source == LastPlayedSource.NEOSTATION && origins.any {
                        it.kind() == LastPlayedSource.NEOSTATION && it.key() !in previous.checkpoints
                    }
                val canUseHistory = previous.checkpoints.isEmpty() || selectedNeoHistory ||
                    previous.pending?.let { latest?.matchesPendingRecord(it) } == true
                currentCoroutineContext().ensureActive()
                settings.saveAutomaticPlayHistory(
                    gson.toJson(previous.copy(
                        locations = locations,
                        checkpoints = baselines.filterKeys { key -> locations.any { it.key() == key } },
                        pending = latest?.record?.takeIf { canUseHistory },
                    )),
                    enable = true,
                )
            }
            report
        }
    }

    suspend fun mediaRoots(): Map<LastPlayedSource, String> = withContext(Dispatchers.IO) {
        saved().locations
            .filter { it.kind() in listOf(LastPlayedSource.ES_DE, LastPlayedSource.COCOON) && read(it).usable }
            .associate { it.kind() to it.root }
    }

    suspend fun status(): List<PlayHistorySourceStatus> = withContext(Dispatchers.IO) {
        val locations = saved().locations
        val readings = locations.map { it to read(it) }
        val statuses = localHistorySources.map { source ->
            val sameSource = readings.filter { it.first.kind() == source }
            val selected = sameSource.firstOrNull { it.second.usable } ?: sameSource.firstOrNull()
            selected?.let { (location, reading) -> reading.status.withFolder(location) }
                ?: PlayHistorySourceStatus(source, PlayHistoryConnection.Unavailable, missingHint(source))
        }
        if (readings.none { it.second.usable } && hasCloudAccount()) {
            statuses + PlayHistorySourceStatus(LastPlayedSource.ACHIEVEMENTS, PlayHistoryConnection.Connected, "Using your saved account.")
        } else statuses
    }

    private fun PlayHistorySourceStatus.withFolder(location: Location) =
        copy(folderLabel = playHistoryFolderLabel(context, location.root))

    internal val watchRoots = settings.automaticPlayHistoryState.map { state ->
        decode(state).locations.map { Uri.parse(it.root) }.distinct()
    }

    internal suspend fun watchSignature(): List<String> = withContext(Dispatchers.IO) {
        saved().locations.map { location ->
            if (location.kind() == LastPlayedSource.NEOSTATION) {
                return@map isolated { neoFiles(location)?.signature() }.orEmpty()
            }
            val file = openLocation(location)
            isolated { file?.let { "${it.uri}:${it.lastModified()}:${it.length()}" } }.orEmpty()
        }
    }

    internal suspend fun <T> resolve(
        explicitRefresh: Boolean,
        consume: Boolean,
        localOnly: Boolean = false,
        local: suspend (PlayHistoryCandidate) -> T?,
        cloud: suspend (shouldUse: suspend (Long) -> Boolean) -> T?,
    ): T? = mutex.withLock {
        if (!isEnabled()) return@withLock null
        val previous = saved()
        val byLocation = withContext(Dispatchers.IO) {
            previous.locations.associateWith { read(it) }
        }
        val fresh = byLocation.mapNotNull { (location, reading) ->
            val candidate = reading.candidate ?: return@mapNotNull null
            val before = previous.checkpoints[location.key()]
            val rejection = if (before == null) "No checkpoint for this folder"
                else freshnessRejection(before, reading, candidate)
            recordDiagnostic("freshness ${candidate.source.name}", rejection ?: "Fresh launch")
            if (rejection != null) return@mapNotNull null
            if (candidate.source == LastPlayedSource.ES_DE) {
                candidate.copy(playedAt = esdeTime(candidate.record, candidate.observedAt))
            } else candidate
        }.filterNot { candidate ->
            val olderThanLast = candidate.playedAt != null && previous.previousPlayedAt != null &&
                candidate.playedAt < previous.previousPlayedAt
            val duplicateHistory = candidate.source == LastPlayedSource.RETROARCH &&
                candidate.romPath != null &&
                playHistoryRomIdentity(candidate.romPath) == previous.previousRom?.let(::playHistoryRomIdentity) &&
                previous.previousAt?.let { candidate.observedAt - it in 0..15_000 } == true
            if (olderThanLast || duplicateHistory) {
                val reason = if (olderThanLast) "Older than the last accepted launch" else "Recent duplicate ROM"
                recordDiagnostic("arbitration ${candidate.source.name}", reason)
            }
            olderThanLast || duplicateHistory
        }
        val all = byLocation.values.mapNotNull { it.candidate }
        val pending = previous.pending?.let { record -> all.firstOrNull { it.matchesPendingRecord(record) } }
        val candidate = when {
            fresh.isNotEmpty() -> PlayHistoryArbitration.choose(fresh)
            pending != null -> pending
            explicitRefresh -> PlayHistoryArbitration.choose(all)
            else -> null
        }
        val selected = candidate?.source?.name ?: "none"
        recordDiagnostic("resolve", "manual refresh=$explicitRefresh, panel=$localOnly, " +
            "sources=${all.map { it.source.name }}, fresh=${fresh.map { it.source.name }}, " +
            "pending=${pending != null}, selected=$selected")
        var cloudPlayedAt = previous.cloudPlayedAt
        val result = when {
            candidate != null -> local(candidate)
            !localOnly && byLocation.values.none { it.usable } && hasCloudAccount() -> cloud { playedAt ->
                val newer = playedAt > maxOf(previous.cloudPlayedAt, previous.previousAt ?: 0L)
                val noLocalSource = newer && isEnabled() && withContext(Dispatchers.IO) {
                    previous.locations.none { read(it).usable }
                }
                if (noLocalSource) cloudPlayedAt = playedAt
                noLocalSource
            }
            else -> null
        }
        recordDiagnostic("result", "source=$selected, vault resolved=${result != null}")
        if (consume) {
            val checkpoints = previous.checkpoints + byLocation.filterValues { it.usable }
                .mapKeys { it.key.key() }.mapValues { (locationKey, reading) ->
                    val before = previous.checkpoints[locationKey]
                    if (reading.candidate == null && before?.record != null) before else reading.checkpoint()
                }
            val updated = previous.copy(
                checkpoints = checkpoints,
                pending = null,
                previousRom = candidate?.romPath ?: previous.previousRom,
                previousAt = candidate?.observedAt ?: previous.previousAt,
                previousPlayedAt = candidate?.playedAt ?: previous.previousPlayedAt,
                cloudPlayedAt = if (result != null) cloudPlayedAt else previous.cloudPlayedAt,
            )
            if (updated != previous && isEnabled()) settings.saveAutomaticPlayHistory(gson.toJson(updated))
        }
        result
    }

    private fun freshnessRejection(
        before: Checkpoint,
        reading: Reading,
        candidate: PlayHistoryCandidate,
    ): String? {
        if (before.record == candidate.record) return "History record unchanged"
        val playedAt = candidate.playedAt
        val age = playedAt?.let { candidate.observedAt - it }
        if (candidate.source == LastPlayedSource.NEOSTATION && !isNeoLaunch(before.record, candidate)) {
            return when {
                age == null -> "NeoStation timestamp unavailable"
                age < -60_000 -> "NeoStation timestamp more than a minute ahead"
                age > 300_000 -> "NeoStation timestamp more than five minutes old"
                else -> "NeoStation playtime update or older checkpoint"
            }
        }
        if (candidate.source == LastPlayedSource.RETROARCH) {
            return if (PlayHistoryArbitration.newPlaylistHead(before.history, reading.playlist)) null
                else "RetroArch playlist head is already known or reordered"
        }
        if (playedAt != null && age != null) {
            if (age < -60_000) return "Timestamp more than a minute ahead"
            if (before.playedAt != null) return if (playedAt > before.playedAt) null else "Timestamp did not advance"
            return if (age <= 300_000) null else "Timestamp more than five minutes old"
        }
        // ES-DE has no year in its log. Prove an append, or match the current
        // device day for the first fresh record after creation/rotation.
        val time = esdeTime(candidate.record, candidate.observedAt) ?: return "Log timestamp unavailable"
        val earlier = before.record?.let { esdeTime(it, candidate.observedAt) }
        if (earlier != null && time <= earlier) return "Log timestamp did not advance"
        return if (before.record?.let { it in reading.lines } == true ||
            candidate.observedAt - time in -5_000..300_000
        ) null else "Log record could not be confirmed as fresh"
    }

    private suspend fun hasCloudAccount() =
        raCredentials.getCredentials() != null || steamCredentials.getCredentials() != null

    private val neoReader = NeoStationReader(context) { stage, detail -> recordDiagnostic("NeoStation $stage", detail) }

    private fun neoFiles(location: Location): NeoFiles? {
        val db = openLocation(location) ?: return null
        val wal = if (db.uri.scheme == "file") {
            val sidecar = File(requireNotNull(db.uri.path) + "-wal")
            require(sidecar.absoluteFile == sidecar.canonicalFile)
            if (sidecar.exists()) DocumentFile.fromFile(sidecar) else null
        } else {
            val siblings = requireNotNull(db.parentFile).listFiles()
            require(siblings.any { it.uri == db.uri })
            siblings.firstOrNull { it.name == "data.sqlite-wal" }
        }
        return NeoFiles(db, wal)
    }

    private suspend fun read(location: Location): Reading {
        val reading = readHistory(location)
        recordDiagnostic("read ${location.source}", "${location.origin} ${reading.status.state.name}, " +
            "watchable=${reading.usable}, ${reading.status.detail.orEmpty()}")
        return reading
    }

    private suspend fun readHistory(location: Location): Reading {
        val source = location.kind()
        fun status(state: PlayHistoryConnection, detail: String? = null) =
            PlayHistorySourceStatus(source, state, detail)
        if (source == LastPlayedSource.NEOSTATION) {
            return isolated {
                val candidate = neoReader.latest { requireNotNull(neoFiles(location)) }
                if (candidate == null) Reading(status(PlayHistoryConnection.Waiting, "Launch a game in NeoStation."))
                else Reading(status(PlayHistoryConnection.Connected), candidate)
            } ?: Reading(status(PlayHistoryConnection.Attention, "Check the NeoStation folder and scan again."))
        }
        val file = openLocation(location)
            ?: return Reading(status(PlayHistoryConnection.Attention, missingHint(source)))
        val text = isolated { readText(file, tail = source != LastPlayedSource.RETROARCH) }
            ?: return Reading(status(PlayHistoryConnection.Attention, "Play history could not be read. Check storage access and scan again."))
        val lines = if (source == LastPlayedSource.RETROARCH) emptyList() else {
            text.lineSequence().map { it.trim() }.toList()
        }
        val retroArch = if (source == LastPlayedSource.RETROARCH) {
            isolated { RetroArchHistoryParser.parseHistory(text) }
        } else null
        if (source == LastPlayedSource.RETROARCH && retroArch == null) {
            return Reading(status(PlayHistoryConnection.Attention, "RetroArch history could not be read. Launch a game and scan again."))
        }
        val candidate = isolated {
            when (source) {
                LastPlayedSource.ES_DE -> esde.findLaunchRecord(lines)?.let { (record, entry) ->
                    PlayHistoryCandidate(source, record, entry.gameName, entry.system, entry.romPath,
                        esde.extractRomFilename(entry.romPath), entry.launchIntent)
                }
                LastPlayedSource.COCOON -> cocoon.findLaunchRecord(lines)?.let { (record, entry) ->
                    PlayHistoryCandidate(source, record, entry.gameName, null, entry.romPath,
                        entry.romFilename, entry.launchIntent, cocoonTime(record))
                }
                LastPlayedSource.RETROARCH -> retroArch?.first?.let { entry ->
                    PlayHistoryCandidate(source, entry.romPath.orEmpty(), entry.gameName, entry.coreName,
                        entry.romPath, entry.romFilename, entry.launchIntent)
                }
                else -> null
            }
        }
        val connection = when {
            candidate != null -> status(PlayHistoryConnection.Connected)
            source == LastPlayedSource.COCOON && lines.any { it.contains("══════ Launch:") || it.contains("══════ Swap:") } ->
                status(PlayHistoryConnection.Attention, "Launch a game successfully in Cocoon.")
            else -> status(PlayHistoryConnection.Waiting, "Launch a game in ${source.historyLabel()}.")
        }
        return Reading(
            connection,
            candidate,
            retroArch?.second.orEmpty(),
            lines = if (source == LastPlayedSource.ES_DE) lines.filter { it.contains("Launching game ") } else emptyList(),
            watchable = true,
        )
    }

    private fun readText(file: DocumentFile, tail: Boolean): String? {
        val uri = file.uri
        val input = if (uri.scheme == "file") {
            FileInputStream(requireNotNull(uri.path))
        } else {
            val descriptor = context.contentResolver.openFileDescriptor(uri, "r") ?: return null
            android.os.ParcelFileDescriptor.AutoCloseInputStream(descriptor)
        }
        return input.use {
            val length = file.length()
            val skip = if (tail) (length - MAX_BYTES).coerceAtLeast(0L) else 0L
            if (skip > 0) it.channel.position(skip)
            val bytes = it.readNBytes(MAX_BYTES + 1)
            check(bytes.size <= MAX_BYTES)
            val text = bytes.toString(Charsets.UTF_8)
            if (skip > 0) text.substringAfter('\n', "") else text
        }
    }

    private fun openLocation(location: Location): DocumentFile? = isolated {
        val uri = Uri.parse(location.root)
        val document = if (uri.scheme == "file") {
            if (!EsdeFsAccess.isGranted()) return@isolated null
            DocumentFile.fromFile(File(requireNotNull(uri.path), location.relative))
        } else {
            val tree = DocumentFile.fromTreeUri(context, uri) ?: return@isolated null
            location.relative.split('/').fold(tree as DocumentFile?) { dir, part -> dir?.findFile(part) }
        }
        document?.takeIf { it.isFile && it.canRead() }
    }

    private suspend fun findInSavedTree(source: LastPlayedSource, uri: String, origin: String): Location? = isolated {
        val tree = DocumentFile.fromTreeUri(context, Uri.parse(uri)) ?: return@isolated null
        val paths = when (source) {
            LastPlayedSource.ES_DE -> listOf("logs/es_log.txt")
            LastPlayedSource.RETROARCH -> listOf("playlists/builtin/content_history.lpl", "playlists/content_history.lpl", "content_history.lpl")
            LastPlayedSource.NEOSTATION -> listOf("data.sqlite", "user-data/data.sqlite")
            LastPlayedSource.COCOON -> listOf("launch_debug.log")
            else -> emptyList()
        }
        val options = paths.map { Location(source.name, uri, it, origin) }
        options.firstOrNull { openLocation(it) != null }?.let { return@isolated it }
        if (source == LastPlayedSource.COCOON && origin in listOf("manual", "picker") && tree.canRead()) {
            val queue = ArrayDeque<Triple<DocumentFile, String, Int>>()
            queue.add(Triple(tree, "", 0))
            var visited = 0
            while (queue.isNotEmpty() && visited++ < 64) {
                currentCoroutineContext().ensureActive()
                val (directory, relative, depth) = queue.removeFirst()
                if (relative.isNotEmpty() && directory.findFile("launch_debug.log")?.canRead() == true) {
                    return@isolated Location(source.name, uri, "${relative}launch_debug.log", origin)
                }
                if (depth >= 4) continue
                directory.listFiles().asSequence().filter { it.isDirectory }
                    .mapNotNull { child -> child.name?.let { child to it } }
                    .filterNot { (_, name) -> skipDirectory(name) }
                    .take(64).forEach { (child, name) ->
                        queue.add(Triple(child, "$relative$name/", depth + 1))
                    }
            }
        }
        options.firstOrNull()
    }

    private suspend fun discover(sources: Set<LastPlayedSource>): List<Location> {
        val volumes = context.getSystemService(StorageManager::class.java)?.storageVolumes.orEmpty()
            .mapNotNull { volume -> isolated { volume.directory?.canonicalFile } }
            .filter { it.isDirectory && it.canRead() }.distinct()
        val found = linkedMapOf<String, Location>()

        fun collect(directory: File) {
            fun add(source: LastPlayedSource, root: File, relative: String) {
                if (source !in sources) return
                val file = File(root, relative)
                if (!file.isFile || !file.canRead()) return
                if (file.canonicalFile != file.absoluteFile) return
                val location = Location(source.name, Uri.fromFile(root).toString(), relative)
                // Keep the frontend root for associated downloaded_media when the log is nested.
                found.putIfAbsent(file.path, location)
            }
            add(LastPlayedSource.NEOSTATION, directory, "data.sqlite")
            add(LastPlayedSource.ES_DE, directory, "logs/es_log.txt")
            val cocoonRoot = generateSequence(directory) { it.parentFile }.take(4)
                .firstOrNull { it.name.equals("Cocoon", ignoreCase = true) || File(it, "downloaded_media").isDirectory }
                ?: directory
            add(LastPlayedSource.COCOON, cocoonRoot, File(directory, "launch_debug.log").relativeTo(cocoonRoot).path)
            val retroPaths = listOf("playlists/builtin/content_history.lpl", "playlists/content_history.lpl")
            retroPaths.firstOrNull { File(directory, it).canRead() }?.let {
                add(LastPlayedSource.RETROARCH, directory, it)
            }
            if (directory.name !in setOf("playlists", "builtin")) {
                add(LastPlayedSource.RETROARCH, directory, "content_history.lpl")
            }
        }

        // Try common shared folders before spending the bounded breadth-first budget.
        val usual = listOf("ES-DE", "Cocoon", "RetroArch", "Emulation", "NeoStation", "NeoStation/user-data")
        for (root in volumes) for (name in usual) {
            val dir = File(root, name)
            isolated { if (dir.canonicalFile == dir.absoluteFile) collect(dir) }
        }
        for (volume in volumes) {
            val queue = ArrayDeque<Pair<File, Int>>()
            queue.add(volume to 0)
            var visited = 0
            var enumerated = 0
            while (queue.isNotEmpty() && visited++ < 250 && enumerated < 2_500) {
                currentCoroutineContext().ensureActive()
                val (dir, depth) = queue.removeFirst()
                isolated { collect(dir) }
                if (depth >= 4) continue
                isolated {
                    Files.newDirectoryStream(dir.toPath()).use { children ->
                        for (child in children) {
                            if (++enumerated > 2_500) break
                            currentCoroutineContext().ensureActive()
                            val file = child.toFile()
                            if (skipDirectory(file.name) || Files.isSymbolicLink(child) || !file.isDirectory) continue
                            queue.add(file to depth + 1)
                        }
                    }
                }
            }
        }
        return found.values.toList()
    }

    private fun skipDirectory(name: String): Boolean {
        val lower = name.lowercase()
        return lower.startsWith('.') || lower in setOf("android", "roms", "downloaded_media", "media",
            "dcim", "pictures", "movies", "music", "saves", "savestates", "bios", "trash") ||
            lower.contains("backup")
    }

    private inline fun <T> isolated(block: () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("AutomaticPlayHistory", "A play history location could not be checked", e)
        null
    }

    private companion object {
        const val MAX_BYTES = 4 * 1024 * 1024
        val cocoonFormat = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss.SSS", Locale.ROOT)

        fun cocoonTime(record: String): Long? = runCatching {
            LocalDateTime.parse(record.substringAfter('[').substringBefore(']'), cocoonFormat)
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        }.getOrNull()

        fun esdeTime(record: String, observedAt: Long): Long? {
            val now = java.time.Instant.ofEpochMilli(observedAt).atZone(ZoneId.systemDefault())
            // Timestamp has no year. Require a near-current wall-clock value for rotation.
            val prefix = record.substringBefore(" Info:").trim()
                .replace(Regex("\\s+"), " ")
                .replace(Regex("^(\\w{3} )0"), "$1")
            val parsed = runCatching {
                val yearFormat = DateTimeFormatter.ofPattern("uuuu MMM d HH:mm:ss", Locale.ENGLISH)
                LocalDateTime.parse("${now.year} $prefix", yearFormat)
            }.getOrNull() ?: return null
            val date = if (parsed.monthValue == 12 && now.monthValue == 1) parsed.minusYears(1) else parsed
            return date.atZone(now.zone).toInstant().toEpochMilli().takeIf { it <= observedAt + 5_000 }
        }

        fun missingHint(source: LastPlayedSource): String = when (source) {
            LastPlayedSource.ES_DE -> "Choose the ES-DE folder containing logs/es_log.txt. Enable Debug Mode and launch a game if the log is missing."
            LastPlayedSource.NEOSTATION -> "Choose NeoStation’s user-data folder containing data.sqlite."
            LastPlayedSource.COCOON -> "Choose the Cocoon folder containing launch_debug.log. Launch a game to create it."
            LastPlayedSource.RETROARCH -> "Choose the folder containing content_history.lpl. Enable History in RetroArch and launch a game if it’s missing."
            else -> ""
        }
    }
}
