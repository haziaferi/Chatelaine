package com.hazia.chatelaine.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import com.hazia.chatelaine.core.sync.Group
import com.hazia.chatelaine.core.sync.Row
import com.hazia.chatelaine.core.sync.Stamp
import com.hazia.chatelaine.data.sync.EntityTable

/** The item table's name. */
const val ITEM = "item"

/*
 * An item's field groups (R25, R55): one per thing edited apart, so a rename on one device and a
 * new quantity on another both survive the merge.
 */
internal const val NAME = "name"
internal const val NOTES = "notes"
internal const val QUANTITY = "quantity"
internal const val PLACE = "place"
internal const val AWAY = "away"
internal const val PHOTO_OUTDATED = "photoOutdated"
/** When the item went to the trash (its stamp's time), or null: not in it (R152). */
internal const val TRASH = "trash"

/** How long a trashed item can be restored (R152); with no sync folder it goes for good then. */
const val TRASH_DAYS = 30

/** With a sync folder, how much later it goes for good: a restore made in time on another device arrives first (R152). */
const val SYNC_GRACE_DAYS = 7

internal const val DAY_MILLIS = 86_400_000L

/** A thing the household owns (R25). Only [name] is required (R29). */
@Entity(tableName = ITEM, indices = [Index("place_id"), Index("trashed_at")])
internal data class ItemEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(name = "name_hlc") val nameHlc: Long,
    @ColumnInfo(name = "name_device") val nameDevice: String,
    val notes: String,
    @ColumnInfo(name = "notes_hlc") val notesHlc: Long,
    @ColumnInfo(name = "notes_device") val notesDevice: String,
    /** How many, or null when not counted; [quantityApprox] makes it "about N" (R26). */
    @ColumnInfo(name = "quantity_count") val quantityCount: Long?,
    @ColumnInfo(name = "quantity_approx") val quantityApprox: Boolean,
    @ColumnInfo(name = "quantity_hlc") val quantityHlc: Long,
    @ColumnInfo(name = "quantity_device") val quantityDevice: String,
    /** A place id, not a foreign key: a place not here (yet, or any more) reads as none. */
    @ColumnInfo(name = "place_id") val placeId: String?,
    @ColumnInfo(name = "place_hlc") val placeHlc: Long,
    @ColumnInfo(name = "place_device") val placeDevice: String,
    val away: Boolean,
    @ColumnInfo(name = "away_hlc") val awayHlc: Long,
    @ColumnInfo(name = "away_device") val awayDevice: String,
    @ColumnInfo(name = "photo_outdated") val photoOutdated: Boolean,
    @ColumnInfo(name = "photo_outdated_hlc") val photoOutdatedHlc: Long,
    @ColumnInfo(name = "photo_outdated_device") val photoOutdatedDevice: String,
    @ColumnInfo(name = "trashed_at") val trashedAt: Long? = null,
    @ColumnInfo(name = "trash_hlc", defaultValue = "0") val trashHlc: Long = 0,
    @ColumnInfo(name = "trash_device", defaultValue = "") val trashDevice: String = "",
)

@Dao
internal interface ItemDao {
    @Query("SELECT * FROM item WHERE id IN (:ids)")
    suspend fun items(ids: List<String>): List<ItemEntity>

    @Query("SELECT * FROM item ORDER BY id")
    suspend fun allItems(): List<ItemEntity>

    @Query("SELECT * FROM item WHERE id = :id")
    suspend fun item(id: String): ItemEntity?

    @Query("SELECT * FROM item WHERE trashed_at IS NOT NULL ORDER BY id")
    suspend fun trashed(): List<ItemEntity>

    /** How many items in the trash were put there after [since]. */
    @Query("SELECT COUNT(*) FROM item WHERE trashed_at > :since")
    suspend fun trashedSince(since: Long): Int

    /** Of [ids], those in the trash. */
    @Query("SELECT id FROM item WHERE id IN (:ids) AND trashed_at IS NOT NULL")
    suspend fun trashedAmong(ids: List<String>): List<String>

    /** Those of [ids] that are items not in the trash. */
    @Query("SELECT id FROM item WHERE id IN (:ids) AND trashed_at IS NULL")
    suspend fun liveAmong(ids: List<String>): List<String>

    @Upsert
    suspend fun putItems(rows: List<ItemEntity>)

    @Query("DELETE FROM item WHERE id IN (:ids)")
    suspend fun deleteItems(ids: List<String>)
}

internal fun itemTable(dao: ItemDao) =
    EntityTable(
        dao::items, dao::allItems, dao::putItems, dao::deleteItems, ItemEntity::toRow, Row::toItemEntity,
        upgradeRow = ::withTrashGroup,
        refsOf = { listOfNotNull(it.placeId) },
        hasChildren = true, // its tag links, photos and regions
    ) { emptyList() }

internal fun ItemEntity.toRow() = Row(ITEM, id, mapOf(
    NAME to Group(Stamp(nameHlc, nameDevice), mapOf("name" to name)),
    NOTES to Group(Stamp(notesHlc, notesDevice), mapOf("notes" to notes)),
    QUANTITY to Group(Stamp(quantityHlc, quantityDevice), mapOf("count" to quantityCount, "approx" to quantityApprox)),
    PLACE to Group(Stamp(placeHlc, placeDevice), mapOf("placeId" to placeId)),
    AWAY to Group(Stamp(awayHlc, awayDevice), mapOf("away" to away)),
    PHOTO_OUTDATED to Group(Stamp(photoOutdatedHlc, photoOutdatedDevice), mapOf("outdated" to photoOutdated)),
    TRASH to Group(Stamp(trashHlc, trashDevice), mapOf("trashedAt" to trashedAt)),
))

/**
 * An item row written before the trash, in this version's groups: not in the trash, stamped before any edit, so the
 * first trash or restore anywhere wins over it.
 */
internal fun withTrashGroup(row: Row): Row =
    if (TRASH in row.groups) row else row.copy(groups = row.groups + (TRASH to Group(Stamp(0, ""), mapOf("trashedAt" to null))))

/** Throws when [this] is not an item this version can read. */
internal fun Row.toItemEntity(): ItemEntity {
    val name = groups.getValue(NAME)
    val notes = groups.getValue(NOTES)
    val quantity = groups.getValue(QUANTITY)
    val place = groups.getValue(PLACE)
    val away = groups.getValue(AWAY)
    val photo = groups.getValue(PHOTO_OUTDATED)
    val trash = groups.getValue(TRASH)
    return ItemEntity(
        id = id,
        name = name.values["name"] as String,
        nameHlc = name.stamp.hlc,
        nameDevice = name.stamp.device,
        notes = notes.values["notes"] as String,
        notesHlc = notes.stamp.hlc,
        notesDevice = notes.stamp.device,
        quantityCount = quantity.values["count"] as Long?,
        quantityApprox = quantity.values["approx"] as Boolean,
        quantityHlc = quantity.stamp.hlc,
        quantityDevice = quantity.stamp.device,
        placeId = place.values["placeId"] as String?,
        placeHlc = place.stamp.hlc,
        placeDevice = place.stamp.device,
        away = away.values["away"] as Boolean,
        awayHlc = away.stamp.hlc,
        awayDevice = away.stamp.device,
        photoOutdated = photo.values["outdated"] as Boolean,
        photoOutdatedHlc = photo.stamp.hlc,
        photoOutdatedDevice = photo.stamp.device,
        trashedAt = trash.values["trashedAt"] as Long?,
        trashHlc = trash.stamp.hlc,
        trashDevice = trash.stamp.device,
    )
}

/** An item as the app reads it. */
data class Item(
    val id: String,
    val name: String,
    val notes: String,
    val count: Long?,
    val approx: Boolean,
    val placeId: String?,
    val away: Boolean,
    val photoOutdated: Boolean,
)

internal fun ItemEntity.toItem() = Item(id, name, notes, quantityCount, quantityApprox, placeId, away, photoOutdated)

/** Where an item is: its place (null for none), and whether it is in use / away (R30). What an undone move goes back to. */
data class ItemSpot(val placeId: String?, val away: Boolean)

/**
 * An item in the trash (R152): when it went there, and the names of its place's path, or null when it has none.
 * [placeLost]: it has no place because its place was deleted while it was in the trash (trash.md decision 3).
 */
data class TrashedItem(val item: Item, val trashedAt: Long, val placePath: List<String>?, val placeLost: Boolean = false) {
    /** Whether its [TRASH_DAYS] days are over at [now]: no screen lists it, and it only waits to be purged. */
    fun isOver(now: Long): Boolean = trashIsOver(trashedAt, now)
}

internal fun trashIsOver(trashedAt: Long, now: Long, days: Int = TRASH_DAYS): Boolean = now - trashedAt >= days * DAY_MILLIS

/** Emptying the trash was refused: what it holds changed since it was shown ([now] is what it holds now). */
class TrashChanged(val now: Set<String>) : IllegalStateException("the trash changed since it was shown")

/** A restore was refused: the item's days in the trash are over, and it goes for good at the next purge. */
class TrashExpired : IllegalStateException("its days in the trash are over")

/** Where an item stands (R30). "Lent" comes with lending. */
enum class ItemState { UNPLACED, PLACED, AWAY }
