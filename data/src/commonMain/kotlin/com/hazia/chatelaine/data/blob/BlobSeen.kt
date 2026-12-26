package com.hazia.chatelaine.data.blob

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert

/**
 * When this device last saw a file unreferenced, apart from the folder's copy and its own: what the 30 days of
 * collection count from. Local, never synced.
 */
@Entity(tableName = "blob_seen")
internal data class BlobSeenEntity(
    @PrimaryKey val name: String,
    @ColumnInfo(name = "folder_since") val folderSince: Long?,
    @ColumnInfo(name = "local_since") val localSince: Long?,
)

@Dao
internal interface BlobDao {
    @Query("SELECT * FROM blob_seen") suspend fun seen(): List<BlobSeenEntity>
    @Upsert suspend fun putSeen(rows: List<BlobSeenEntity>)
    @Query("DELETE FROM blob_seen WHERE name IN (:names)") suspend fun clearSeen(names: List<String>)
}
