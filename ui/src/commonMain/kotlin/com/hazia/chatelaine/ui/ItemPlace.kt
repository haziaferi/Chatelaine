package com.hazia.chatelaine.ui

import com.hazia.chatelaine.data.DeviceKind

/**
 * Where an item opens: the phone's Item page is a screen of its own; Windows has none, and shows every item in
 * Search's item pane (item.md W1).
 */
internal expect val itemOpensInPane: Boolean

/** What this device is, as its synced record says (R52's "where from"): a phone, or a Windows PC. */
internal expect val thisDeviceKind: DeviceKind
