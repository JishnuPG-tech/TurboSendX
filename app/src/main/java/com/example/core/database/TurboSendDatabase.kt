package com.example.core.database

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import com.example.core.domain.FileTransferStatus
import com.example.core.domain.HistoryFileRecord
import com.example.core.domain.HistoryRecord
import com.example.core.domain.TransferDirection
import com.example.core.domain.TransferStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Entity(tableName = "transfers")
data class TransferEntity(
    @PrimaryKey val id: String,
    val direction: String,
    val peerName: String,
    val status: String,
    val totalBytes: Long,
    val startedAt: Long,
    val endedAt: Long?
)

@Entity(tableName = "transfer_files", primaryKeys = ["transferId", "index"])
data class TransferFileEntity(
    val transferId: String,
    val index: Int,
    val name: String,
    val uri: String,
    val bytes: Long,
    val doneBytes: Long,
    val sha256: String?,
    val status: String
)

data class TransferWithFiles(
    @Embedded val transfer: TransferEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "transferId"
    )
    val files: List<TransferFileEntity>
)

@Dao
interface TransferDao {
    @Transaction
    @Query("SELECT * FROM transfers ORDER BY startedAt DESC")
    fun observeAllTransfers(): Flow<List<TransferWithFiles>>

    @Transaction
    @Query("SELECT * FROM transfers WHERE id = :id LIMIT 1")
    suspend fun getTransferById(id: String): TransferWithFiles?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransfer(transfer: TransferEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFiles(files: List<TransferFileEntity>)

    @Query("UPDATE transfers SET status = :status, endedAt = :endedAt WHERE id = :id")
    suspend fun updateTransferStatus(id: String, status: String, endedAt: Long?)

    @Query(
        "UPDATE transfer_files SET doneBytes = :doneBytes, status = :status, sha256 = :sha256, uri = :uri " +
            "WHERE transferId = :transferId AND `index` = :index"
    )
    suspend fun updateFileProgress(
        transferId: String,
        index: Int,
        doneBytes: Long,
        status: String,
        sha256: String?,
        uri: String
    )

    @Query("DELETE FROM transfer_files WHERE transferId = :id")
    suspend fun deleteFilesForTransfer(id: String)

    @Query("DELETE FROM transfers WHERE id = :id")
    suspend fun deleteTransfer(id: String)

    @Transaction
    suspend fun deleteTransferCascade(id: String) {
        deleteFilesForTransfer(id)
        deleteTransfer(id)
    }
}

@Database(
    entities = [TransferEntity::class, TransferFileEntity::class],
    version = 1,
    exportSchema = false
)
abstract class TurboSendDatabase : RoomDatabase() {
    abstract fun transferDao(): TransferDao

    companion object {
        @Volatile
        private var instance: TurboSendDatabase? = null

        fun getInstance(context: Context): TurboSendDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    TurboSendDatabase::class.java,
                    "turbosend.db"
                ).build().also { instance = it }
            }
        }
    }
}

class HistoryRepository(private val dao: TransferDao) {
    val records: Flow<List<HistoryRecord>> = dao.observeAllTransfers().map { list ->
        list.map { it.toDomain() }
    }

    suspend fun getById(id: String): HistoryRecord? = dao.getTransferById(id)?.toDomain()

    suspend fun saveSession(
        id: String,
        direction: TransferDirection,
        peerName: String,
        status: TransferStatus,
        totalBytes: Long,
        startedAt: Long,
        endedAt: Long?,
        files: List<TransferFileEntity>
    ) {
        dao.upsertTransfer(
            TransferEntity(
                id = id,
                direction = direction.name,
                peerName = peerName,
                status = status.name,
                totalBytes = totalBytes,
                startedAt = startedAt,
                endedAt = endedAt
            )
        )
        dao.upsertFiles(files)
    }

    suspend fun updateStatus(id: String, status: TransferStatus, endedAt: Long?) {
        dao.updateTransferStatus(id, status.name, endedAt)
    }

    suspend fun updateFile(
        transferId: String,
        index: Int,
        doneBytes: Long,
        status: FileTransferStatus,
        sha256: String?,
        uri: String
    ) {
        dao.updateFileProgress(transferId, index, doneBytes, status.name, sha256, uri)
    }

    suspend fun removeRecord(id: String) {
        dao.deleteTransferCascade(id)
    }
}

private fun TransferWithFiles.toDomain(): HistoryRecord = HistoryRecord(
    id = transfer.id,
    direction = runCatching { TransferDirection.valueOf(transfer.direction) }
        .getOrDefault(TransferDirection.Send),
    peerName = transfer.peerName,
    status = runCatching { TransferStatus.valueOf(transfer.status) }
        .getOrDefault(TransferStatus.Failed),
    totalBytes = transfer.totalBytes,
    startedAt = transfer.startedAt,
    endedAt = transfer.endedAt,
    files = files.sortedBy { it.index }.map { f ->
        HistoryFileRecord(
            index = f.index,
            name = f.name,
            uri = f.uri,
            bytes = f.bytes,
            doneBytes = f.doneBytes,
            sha256 = f.sha256,
            status = runCatching { FileTransferStatus.valueOf(f.status) }
                .getOrDefault(FileTransferStatus.Queued)
        )
    }
)
