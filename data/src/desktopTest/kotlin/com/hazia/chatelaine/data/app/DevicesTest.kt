package com.hazia.chatelaine.data.app

import com.hazia.chatelaine.data.DATABASE_NAME
import com.hazia.chatelaine.data.DeviceKind
import com.hazia.chatelaine.data.openChatelaineDatabase
import com.hazia.chatelaine.data.sync.DirectorySyncFolder
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** The device records (R52's "where from"): each device writes its own once, and they sync like any row. */
class DevicesTest {

    @get:Rule val tmp = TemporaryFolder()

    private fun device(name: String): LocalAppData {
        val dir = tmp.newFolder(name)
        val file = File(dir, DATABASE_NAME)
        return LocalAppData.open(file, dir, open = { openChatelaineDatabase(file) })
    }

    @Test
    fun aDeviceWritesItsRecordOnce() = runBlocking {
        device("phone").use { app ->
            app.devices.register(app.deviceId, DeviceKind.PHONE)
            assertEquals(mapOf(app.deviceId to DeviceKind.PHONE), app.devices.kinds())
            val pending = app.pendingExport()
            app.devices.register(app.deviceId, DeviceKind.PHONE)
            assertEquals(pending, app.pendingExport())
        }
    }

    @Test
    fun recordsSyncBothWays() = runBlocking {
        val folder = DirectorySyncFolder(tmp.newFolder("sync").toPath())
        device("phone").use { phone ->
            device("pc").use { pc ->
                phone.devices.register(phone.deviceId, DeviceKind.PHONE)
                pc.devices.register(pc.deviceId, DeviceKind.PC)
                // Before the other's record arrives, only one's own is known.
                assertEquals(setOf(phone.deviceId), phone.devices.kinds().keys)
                phone.sync(folder)
                pc.sync(folder)
                phone.sync(folder)
                val both = mapOf(phone.deviceId to DeviceKind.PHONE, pc.deviceId to DeviceKind.PC)
                assertEquals(both, phone.devices.kinds())
                assertEquals(both, pc.devices.kinds())
            }
        }
    }
}
