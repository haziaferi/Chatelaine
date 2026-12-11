package com.hazia.chatelaine.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import com.hazia.chatelaine.core.sync.Group
import com.hazia.chatelaine.core.sync.Row
import com.hazia.chatelaine.core.sync.Stamp
import com.hazia.chatelaine.data.sync.EntityTable

/** The item-tag link table's name. */
const val ITEM_TAG = "item_tag"

internal const val LINK = "link"
internal const val SUGGESTED = "suggested"

/**
 * One tag on one item: a row of its own, whose id comes from the pair ([linkId]), so that tagging on one device and untagging on another
 * are two writes the merge keeps apart. Untagging purges the row; tagging again makes a new one.
 * The keys are deferred so an import may write a link and its item or tag in either order inside
 * one transaction; deleting an item or tag takes its links with it.
 */
@Entity(
    tableName = ITEM_TAG,
    foreignKeys = [
        ForeignKey(ItemEntity::class, ["id"], ["item_id"], onDelete = ForeignKey.CASCADE, deferred = true),
        ForeignKey(TagEntity::class, ["id"], ["tag_id"], onDelete = ForeignKey.CASCADE, deferred = true),
    ],
    indices = [Index("item_id"), Index("tag_id")],
)
internal data class ItemTagEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "item_id") val itemId: String,
    @ColumnInfo(name = "tag_id") val tagId: String,
    @ColumnInfo(name = "link_hlc") val linkHlc: Long,
    @ColumnInfo(name = "link_device") val linkDevice: String,
    /** The tag was offered for this item and not yet accepted (R39). */
    val suggested: Boolean,
    @ColumnInfo(name = "suggested_hlc") val suggestedHlc: Long,
    @ColumnInfo(name = "suggested_device") val suggestedDevice: String,
)

@Dao
internal interface ItemTagDao {
    @Query("SELECT * FROM item_tag WHERE id IN (:ids)")
    suspend fun links(ids: List<String>): List<ItemTagEntity>

    @Query("SELECT * FROM item_tag ORDER BY id")
    suspend fun allLinks(): List<ItemTagEntity>

    @Query("SELECT * FROM item_tag WHERE item_id = :itemId ORDER BY id")
    suspend fun linksOfItem(itemId: String): List<ItemTagEntity>

    @Query("SELECT * FROM item_tag WHERE tag_id = :tagId ORDER BY id")
    suspend fun linksOfTag(tagId: String): List<ItemTagEntity>

    @Query("SELECT * FROM item_tag WHERE item_id IN (:itemIds) ORDER BY id")
    suspend fun linksOfItems(itemIds: List<String>): List<ItemTagEntity>

    @Query("SELECT * FROM item_tag WHERE tag_id IN (:tagIds) ORDER BY id")
    suspend fun linksOfTags(tagIds: List<String>): List<ItemTagEntity>

    /**
     * The accepted links of [itemIds] (a suggestion left out), only their item and tag ids: a narrow read, measured
     * faster than whole links or links joined with whole tags (Task 18).
     */
    @Query("SELECT item_id, tag_id FROM item_tag WHERE item_id IN (:itemIds) AND suggested = 0")
    suspend fun acceptedPairsOfItems(itemIds: List<String>): List<TagIdOnItem>

    /**
     * For each tag with any, how many items carry it itself (accepted links; a suggestion does not count; an item in
     * the trash does not count). A link's item and tag exist (the foreign keys hold at every commit), so neither table
     * is joined: measured 15 -> 9 ms at 5,000 items on desktop (Task 18). The trashed items are a short list read
     * through their index.
     */
    @Query(
        "SELECT tag_id, COUNT(DISTINCT item_id) AS items FROM item_tag WHERE suggested = 0 " +
            "AND item_id NOT IN (SELECT id FROM item WHERE trashed_at IS NOT NULL) GROUP BY tag_id",
    )
    suspend fun ownItemCounts(): List<TagItemCount>

    /**
     * For each of [tagIds] with any, how many items carry it or a tag below it (accepted links, items not in the
     * trash), each item once. The
     * walk down the tree keeps each (root, tag) pair once, so a parent loop ends it. The items are not joined, as in
     * [ownItemCounts].
     */
    @Query(
        "WITH RECURSIVE sub(root, id) AS (" +
            "SELECT id, id FROM tag WHERE id IN (:tagIds) " +
            "UNION SELECT sub.root, tag.id FROM tag JOIN sub ON tag.parent_id = sub.id) " +
            "SELECT sub.root AS tag_id, COUNT(DISTINCT item_tag.item_id) AS items FROM sub " +
            "JOIN item_tag ON item_tag.tag_id = sub.id AND item_tag.suggested = 0 " +
            "AND item_tag.item_id NOT IN (SELECT id FROM item WHERE trashed_at IS NOT NULL) GROUP BY sub.root",
    )
    suspend fun subTreeItemCounts(tagIds: List<String>): List<TagItemCount>

    @Upsert
    suspend fun putLinks(rows: List<ItemTagEntity>)

    @Query("DELETE FROM item_tag WHERE id IN (:ids)")
    suspend fun deleteLinks(ids: List<String>)
}

/** A tag's id on an item's ([ItemTagDao.acceptedPairsOfItems]). */
internal data class TagIdOnItem(
    @ColumnInfo(name = "item_id") val itemId: String,
    @ColumnInfo(name = "tag_id") val tagId: String,
)

/** How many items a tag counts ([ItemTagDao.ownItemCounts], [ItemTagDao.subTreeItemCounts]). */
internal data class TagItemCount(
    @ColumnInfo(name = "tag_id") val tagId: String,
    val items: Int,
)

internal fun itemTagTable(dao: ItemTagDao) =
    EntityTable(dao::links, dao::allLinks, dao::putLinks, dao::deleteLinks, ItemTagEntity::toRow, Row::toItemTagEntity) {
        listOf(ITEM to it.itemId, TAG to it.tagId)
    }

internal fun ItemTagEntity.toRow() = Row(ITEM_TAG, id, mapOf(
    LINK to Group(Stamp(linkHlc, linkDevice), mapOf("itemId" to itemId, "tagId" to tagId)),
    SUGGESTED to Group(Stamp(suggestedHlc, suggestedDevice), mapOf("suggested" to suggested)),
))

/** Throws when [this] is not a link this version can read. */
internal fun Row.toItemTagEntity(): ItemTagEntity {
    val link = groups.getValue(LINK)
    val suggested = groups.getValue(SUGGESTED)
    return ItemTagEntity(
        id = id,
        itemId = link.values["itemId"] as String,
        tagId = link.values["tagId"] as String,
        linkHlc = link.stamp.hlc,
        linkDevice = link.stamp.device,
        suggested = suggested.values["suggested"] as Boolean,
        suggestedHlc = suggested.stamp.hlc,
        suggestedDevice = suggested.stamp.device,
    )
}
