package com.hazia.chatelaine

import com.hazia.chatelaine.ui.FolderClash
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Settings decision 12 on the phone: picked trees compared by provider and tree document id, by whole parts. */
class TreeClashTest {

    private val storage = "com.android.externalstorage.documents"

    @Test
    fun theSameTreeAndOneInsideTheOtherBothWays() {
        assertEquals(FolderClash.Same, treeClash(storage, "primary:Sync", storage, "primary:Sync"))
        assertEquals(FolderClash.Inside, treeClash(storage, "primary:Sync/Backups", storage, "primary:Sync"))
        assertEquals(FolderClash.Contains, treeClash(storage, "primary:Sync", storage, "primary:Sync/Backups"))
        assertEquals(FolderClash.Contains, treeClash(storage, "primary:", storage, "primary:Sync"))
    }

    @Test
    fun siblingsOtherVolumesAndOtherProvidersAreApart() {
        assertNull(treeClash(storage, "primary:Sync2", storage, "primary:Sync"))
        assertNull(treeClash(storage, "1234-ABCD:Sync", storage, "primary:Sync"))
        assertNull(treeClash("com.android.providers.downloads.documents", "primary:Sync", storage, "primary:Sync"))
    }
}
