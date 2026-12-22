package com.music.vivi.utils

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferencesFileSerializer
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.sqlite.db.SupportSQLiteDatabase
import com.music.vivi.db.InternalDatabase
import com.music.vivi.db.MusicDatabase
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal object LibraryBackup {
    private const val SETTINGS_FILE = "settings.preferences_pb"
    private const val PRIVATE_FILE = "private.preferences.v1.enc"
    private const val DATABASE_FILE = InternalDatabase.DB_NAME
    private const val MAX_DATABASE_BYTES = 1024L * 1024 * 1024
    private const val MAX_SETTINGS_BYTES = 1024L * 1024
    private val operation = Mutex()

    suspend fun write(
        context: Context,
        database: MusicDatabase,
        output: OutputStream,
        selection: BackupSelection = BackupSelection(),
        password: CharArray? = null,
    ) =
        withStage(context) { stage ->
            require(selection.hasContent)
            require(
                !selection.sensitive ||
                    (password != null && password.size >= BackupProtection.MIN_PASSWORD_LENGTH),
            )
            val snapshot = stage.resolve(DATABASE_FILE)
            if (selection.library) {
                database.runInTransaction {
                    val source = File(requireNotNull(database.openHelper.writableDatabase.path))
                    source.copyTo(snapshot)
                    val wal = File(source.path + "-wal")
                    if (wal.isFile) wal.copyTo(File(snapshot.path + "-wal"))
                }
                SQLiteDatabase.openDatabase(snapshot.path, null, SQLiteDatabase.OPEN_READWRITE)
                    .use { db ->
                        db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use {
                            check(it.moveToFirst() && it.getInt(0) == 0) {
                                "Could not checkpoint backup"
                            }
                        }
                        db.rawQuery("PRAGMA quick_check", null).use {
                            check(it.moveToFirst() && it.getString(0) == "ok") {
                                "Invalid database snapshot"
                            }
                        }
                    }
                check(snapshot.length() in 1..MAX_DATABASE_BYTES)
            }

            val settings = stage.resolve(SETTINGS_FILE)
            if (selection.settings) {
                val portable = BackupPreferences.snapshot(context)
                withSettingsStore(settings) { it.updateData { portable } }
                check(settings.length() in 1..MAX_SETTINGS_BYTES)
            }
            val encrypted = stage.resolve(PRIVATE_FILE)
            if (selection.sensitive) {
                val privateSettings =
                    BackupPreferences.privateSnapshot(context.dataStore.data.first(), selection)
                val buffer = ByteArrayOutputStream()
                PreferencesFileSerializer.writeTo(privateSettings, buffer)
                val bytes = buffer.toByteArray()
                try {
                    check(bytes.size.toLong() in 1..MAX_SETTINGS_BYTES)
                    encrypted.writeBytes(BackupProtection.encrypt(bytes, requireNotNull(password)))
                } finally {
                    bytes.fill(0)
                }
            }
            ZipOutputStream(output.buffered()).use { zip ->
                if (selection.library) zip.add(snapshot)
                if (selection.settings) zip.add(settings)
                if (selection.sensitive) zip.add(encrypted)
            }
        }

    enum class Result {
        RESTORED,
        SETTINGS_FAILED,
    }

    suspend fun restore(
        context: Context,
        database: MusicDatabase,
        input: InputStream,
        password: CharArray? = null,
    ): Result =
        withStage(context) { stage ->
            val archive = stage.resolve("import.zip")
            archive.outputStream().use {
                input.copyBounded(it, MAX_DATABASE_BYTES + 3 * MAX_SETTINGS_BYTES)
            }
            val snapshot = stage.resolve(DATABASE_FILE)
            val settings = stage.resolve(SETTINGS_FILE)
            val encrypted = stage.resolve(PRIVATE_FILE)
            val privateSettings =
                ZipFile(archive).use { zip ->
                    require(zip.size() in 1..3) { "Unexpected backup entries" }
                    val entries = zip.entries().asSequence().toList()
                    require(
                        entries.all {
                            it.name in setOf(DATABASE_FILE, SETTINGS_FILE, PRIVATE_FILE)
                        },
                    )
                    require(entries.map { it.name }.distinct().size == entries.size) {
                        "Duplicate backup entries"
                    }
                    // Authenticate and validate the private entry before extracting the other data.
                    val privatePreferences =
                        if (zip.getEntry(PRIVATE_FILE) != null) {
                            if (password == null) throw BackupProtection.PasswordRequired()
                            zip.extract(
                                PRIVATE_FILE,
                                encrypted,
                                MAX_SETTINGS_BYTES + BackupProtection.OVERHEAD,
                            )
                            val bytes = BackupProtection.decrypt(encrypted.readBytes(), password)
                            try {
                                PreferencesFileSerializer.readFrom(bytes.inputStream()).also {
                                    BackupPreferences.restorePrivate(it, mutablePreferencesOf())
                                }
                            } finally {
                                bytes.fill(0)
                            }
                        } else null
                    if (zip.getEntry(DATABASE_FILE) != null)
                        zip.extract(DATABASE_FILE, snapshot, MAX_DATABASE_BYTES)
                    if (zip.getEntry(SETTINGS_FILE) != null)
                        zip.extract(SETTINGS_FILE, settings, MAX_SETTINGS_BYTES)
                    privatePreferences
                }
            val portable =
                if (settings.isFile) {
                    withSettingsStore(settings) { it.data.first() }
                } else null

            if (snapshot.isFile) restoreDatabase(context, database, snapshot)
            if ((portable == null || portable.asMap().isEmpty()) && privateSettings == null) {
                return@withStage Result.RESTORED
            }
            try {
                withContext(NonCancellable) {
                    BackupPreferences.apply(context, portable, privateSettings)
                }
                Result.RESTORED
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                reportException(e)
                Result.SETTINGS_FAILED
            }
        }

    private suspend fun restoreDatabase(context: Context, database: MusicDatabase, snapshot: File) {
        val job = coroutineContext[Job]
        val incoming = InternalDatabase.openBackup(context, snapshot.absolutePath)
        try {
            val source = incoming.openHelper.writableDatabase
            source.query("PRAGMA integrity_check").use {
                require(it.moveToFirst() && it.getString(0) == "ok") { "Damaged backup database" }
            }
            database.runInTransaction {
                val target = database.openHelper.writableDatabase
                val tables = target.libraryTables()
                require(tables.toSet() == source.libraryTables().toSet()) {
                    "Incompatible backup tables"
                }
                target.execSQL("PRAGMA defer_foreign_keys=ON")
                // Defer constraints and remove children first so cascades cannot remove restored
                // rows.
                val ordered = target.parentsFirst(tables)
                for (table in ordered.asReversed()) target.execSQL("DELETE FROM ${quote(table)}")
                for (table in ordered) {
                    job?.ensureActive()
                    target.copyRowsFrom(source, table, job)
                }
                target.query("PRAGMA foreign_key_check").use {
                    require(!it.moveToFirst()) { "Invalid relationships in backup database" }
                }
                job?.ensureActive()
            }
        } finally {
            incoming.close()
        }
    }

    private suspend fun <T> withStage(context: Context, block: suspend (File) -> T): T =
        withContext(Dispatchers.IO) {
            operation.withLock {
                val stage =
                    kotlin.io.path
                        .createTempDirectory(context.cacheDir.toPath(), "library-")
                        .toFile()
                try {
                    block(stage)
                } finally {
                    stage.deleteRecursively()
                }
            }
        }

    private suspend fun <T> withSettingsStore(
        file: File,
        block: suspend (androidx.datastore.core.DataStore<Preferences>) -> T,
    ): T {
        val job = Job()
        val store =
            PreferenceDataStoreFactory.create(
                scope = CoroutineScope(Dispatchers.IO + job),
                produceFile = { file },
            )
        return try {
            block(store)
        } finally {
            withContext(NonCancellable) { job.cancelAndJoin() }
        }
    }

    private fun ZipOutputStream.add(file: File) {
        putNextEntry(ZipEntry(file.name))
        file.inputStream().use { it.copyTo(this) }
        closeEntry()
    }

    private suspend fun ZipFile.extract(name: String, file: File, limit: Long) {
        val entry = requireNotNull(getEntry(name))
        require(!entry.isDirectory && entry.size in 0..limit)
        val crc = CRC32()
        getInputStream(entry).use { input ->
            file.outputStream().use { output ->
                require(
                    input.copyBounded(output, entry.size, crc) == entry.size &&
                        crc.value == entry.crc,
                ) {
                    "Invalid backup entry"
                }
            }
        }
    }

    private suspend fun InputStream.copyBounded(
        output: OutputStream,
        limit: Long,
        crc: CRC32? = null,
    ): Long {
        var total = 0L
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            coroutineContext.ensureActive()
            val read = read(buffer)
            if (read < 0) return total
            total += read
            require(total <= limit) { "Backup exceeds the supported size" }
            crc?.update(buffer, 0, read)
            output.write(buffer, 0, read)
        }
    }

    private fun SupportSQLiteDatabase.libraryTables(): List<String> =
        query("SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT GLOB 'sqlite_*'")
            .use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        val name = cursor.getString(0)
                        if (name !in setOf("android_metadata", "room_master_table")) add(name)
                    }
                }
            }

    private fun SupportSQLiteDatabase.parentsFirst(tables: List<String>): List<String> {
        val parents = tables.associateWith { table ->
            query("PRAGMA foreign_key_list(${quote(table)})").use { rows ->
                buildSet {
                    val column = rows.getColumnIndexOrThrow("table")
                    while (rows.moveToNext()) add(rows.getString(column))
                }
            }
        }
        val ordered = mutableListOf<String>()
        while (ordered.size < tables.size) {
            val next = tables.filter {
                it !in ordered && parents.getValue(it).all(ordered::contains)
            }
            check(next.isNotEmpty()) { "Unsupported cyclic library schema" }
            ordered += next
        }
        return ordered
    }

    private fun SupportSQLiteDatabase.copyRowsFrom(
        source: SupportSQLiteDatabase,
        table: String,
        job: Job?,
    ) {
        source.query("SELECT * FROM ${quote(table)}").use { rows ->
            compileStatement(insertSql(table, rows.columnNames)).use { statement ->
                while (rows.moveToNext()) {
                    job?.ensureActive()
                    for (column in 0 until rows.columnCount) {
                        val parameter = column + 1
                        when (rows.getType(column)) {
                            Cursor.FIELD_TYPE_NULL -> statement.bindNull(parameter)
                            Cursor.FIELD_TYPE_INTEGER ->
                                statement.bindLong(parameter, rows.getLong(column))
                            Cursor.FIELD_TYPE_FLOAT ->
                                statement.bindDouble(parameter, rows.getDouble(column))
                            Cursor.FIELD_TYPE_STRING ->
                                statement.bindString(parameter, rows.getString(column))
                            Cursor.FIELD_TYPE_BLOB ->
                                statement.bindBlob(parameter, rows.getBlob(column))
                            else -> error("Unexpected SQLite type in $table")
                        }
                    }
                    statement.execute()
                }
            }
        }
    }

    // Android's ContentValues insert leaves identifiers like "index" and "order" unquoted.
    internal fun insertSql(table: String, columns: Array<out String>): String {
        val names = columns.joinToString(transform = ::quote)
        val parameters = columns.joinToString { "?" }
        return "INSERT OR ABORT INTO ${quote(table)} ($names) VALUES ($parameters)"
    }

    private fun quote(name: String): String = "\"${name.replace("\"", "\"\"")}\""
}
