package io.github.guscoria.metanoiaatril.data.db

import android.util.Log
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import java.io.File
import java.io.IOException

/**
 * Antes de una migración copia la base de datos tal como está (RF-UPD-002, docs/12), en la carpeta [beforeMigration].
 *
 * Android migra dentro de una transacción: si falla, la base vuelve sola a su estado anterior. La copia cubre lo que eso
 * no ve: una migración que termina, pero deja mal los datos.
 */
internal class CopyBeforeMigrating : SupportSQLiteOpenHelper.Factory {
    override fun create(configuration: SupportSQLiteOpenHelper.Configuration): SupportSQLiteOpenHelper =
        FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(configuration.context)
                .name(configuration.name)
                .callback(CopyingCallback(configuration.callback))
                .noBackupDirectory(configuration.useNoBackupDirectory)
                .allowDataLossOnRecovery(configuration.allowDataLossOnRecovery)
                .build(),
        )

    /** Lo mismo que [room], con la copia por delante. */
    private class CopyingCallback(private val room: SupportSQLiteOpenHelper.Callback) : SupportSQLiteOpenHelper.Callback(room.version) {
        override fun onConfigure(db: SupportSQLiteDatabase) = room.onConfigure(db)

        override fun onCreate(db: SupportSQLiteDatabase) = room.onCreate(db)

        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
            db.path?.let { copy(File(it)) }
            room.onUpgrade(db, oldVersion, newVersion)
        }

        override fun onDowngrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = room.onDowngrade(db, oldVersion, newVersion)

        override fun onOpen(db: SupportSQLiteDatabase) {
            room.onOpen(db)
            val folder = db.path?.let { beforeMigration(File(it)) } ?: return
            if (folder.exists() && folder.lastModified() < System.currentTimeMillis() - KEPT_MS) folder.deleteRecursively()
        }

        override fun onCorruption(db: SupportSQLiteDatabase) = room.onCorruption(db)

        private fun copy(database: File) {
            val folder = beforeMigration(database)
            folder.deleteRecursively()
            try {
                copyDatabase(database, File(folder, database.name))
            } catch (e: IOException) {
                // Sin espacio, por ejemplo. Es mejor migrar, con la transacción de por medio, que dejar Atril sin abrir.
                Log.w("CopyBeforeMigrating", "No se pudo copiar la base de datos antes de migrarla", e)
                folder.deleteRecursively()
            }
        }
    }
}

/** Junto a la base de datos: solo guarda la copia de la última migración. */
internal fun beforeMigration(database: File) = File(database.parentFile, "before-migration")

/** Con su diario (-wal), donde puede estar lo último escrito. Hay que llamarla con una transacción abierta: así nadie más escribe. */
internal fun copyDatabase(source: File, target: File) {
    source.copyTo(target)
    File("${source.path}-wal").takeIf(File::exists)?.copyTo(File("${target.path}-wal"))
}
