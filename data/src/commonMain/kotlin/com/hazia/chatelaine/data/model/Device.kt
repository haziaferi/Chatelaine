package com.hazia.chatelaine.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import com.hazia.chatelaine.core.sync.Group
import com.hazia.chatelaine.core.sync.Row
import com.hazia.chatelaine.core.sync.Stamp
import com.hazia.chatelaine.data.sync.EntityTable

/** The device table's name. */
const val DEVICE = "device"

/** A device's person (R108): none until households come. */
internal const val PERSON = "person"

/** What kind of device wrote a value (R52's "where from"): the Item page names it so. */
enum class DeviceKind(val key: String) {
    PHONE("phone"),
    PC("pc"),
    ;

    companion object {
        fun of(key: String?): DeviceKind? = entries.firstOrNull { it.key == key }
    }
}

/**
 * One device that writes to this inventory (R52): its id is the device id its stamps carry, its kind says what it is,
 * and its person is left empty for when households come (R108). Each device writes its own row once.
 */
@Entity(tableName = DEVICE)
internal data class DeviceEntity(
    @PrimaryKey val id: String,
    val kind: String,
    @ColumnInfo(name = "kind_hlc") val kindHlc: Long,
    @ColumnInfo(name = "kind_device") val kindDevice: String,
    val person: String?,
    @ColumnInfo(name = "person_hlc") val personHlc: Long,
    @ColumnInfo(name = "person_device") val personDevice: String,
)

@Dao
internal interface DeviceDao {
    @Query("SELECT * FROM device WHERE id IN (:ids)")
    suspend fun devices(ids: List<String>): List<DeviceEntity>

    @Query("SELECT * FROM device ORDER BY id")
    suspend fun allDevices(): List<DeviceEntity>

    @Upsert
    suspend fun putDevices(rows: List<DeviceEntity>)

    @Query("DELETE FROM device WHERE id IN (:ids)")
    suspend fun deleteDevices(ids: List<String>)
}

internal fun deviceTable(dao: DeviceDao) =
    EntityTable(dao::devices, dao::allDevices, dao::putDevices, dao::deleteDevices, DeviceEntity::toRow, Row::toDeviceEntity) { emptyList() }

internal fun DeviceEntity.toRow() = Row(DEVICE, id, mapOf(
    KIND to Group(Stamp(kindHlc, kindDevice), mapOf("kind" to kind)),
    PERSON to Group(Stamp(personHlc, personDevice), mapOf("personId" to person)),
))

/** Throws when [this] is not a device this version can read. */
internal fun Row.toDeviceEntity(): DeviceEntity {
    val kind = groups.getValue(KIND)
    val person = groups.getValue(PERSON)
    return DeviceEntity(
        id = id,
        kind = kind.values["kind"] as String,
        kindHlc = kind.stamp.hlc,
        kindDevice = kind.stamp.device,
        person = person.values["personId"] as String?,
        personHlc = person.stamp.hlc,
        personDevice = person.stamp.device,
    )
}

/** The devices that write to this inventory, by the id their stamps carry (R52). */
class Devices internal constructor(private val db: ChatelaineDatabase, private val writes: LocalWrites) {

    /**
     * Writes this device's row ([deviceId], [kind]) when it is missing or names another kind; a start that finds it
     * as it is writes nothing.
     */
    suspend fun register(deviceId: String, kind: DeviceKind) {
        if (db.deviceDao().devices(listOf(deviceId)).singleOrNull()?.kind == kind.key) return
        writes.write(mapOf(DEVICE to listOf(deviceId))) { store ->
            val s = writes.clock.tick()
            val row = store.row(deviceId)
            if (row == null) {
                writes.merger.created(store, Row(DEVICE, deviceId, mapOf(
                    KIND to Group(s, mapOf("kind" to kind.key)),
                    PERSON to Group(s, mapOf("personId" to null)),
                )))
            } else {
                store.put(row.edit(KIND, s, mapOf("kind" to kind.key)))
            }
        }
    }

    /** Every device's kind that has arrived, by device id; a kind this version does not know is left out. */
    suspend fun kinds(): Map<String, DeviceKind> =
        db.deviceDao().allDevices().mapNotNull { e -> DeviceKind.of(e.kind)?.let { e.id to it } }.toMap()
}
