package com.hazia.chatelaine

import java.io.File

/** Names another data folder, for a second app on one PC or a scratch run: `CHATELAINE_DATA_DIR`. */
const val DATA_DIR_VARIABLE = "CHATELAINE_DATA_DIR"

/**
 * The folder that holds the Windows app's data (the database, `identity/`, `photos/`, `local/`): [DATA_DIR_VARIABLE]
 * when set, else `%LOCALAPPDATA%\Chatelaine`, else `<home>/.chatelaine`. A blank variable counts as unset.
 */
fun desktopDataDir(env: Map<String, String>, home: String): File {
    env[DATA_DIR_VARIABLE]?.takeIf { it.isNotBlank() }?.let { return File(it) }
    env["LOCALAPPDATA"]?.takeIf { it.isNotBlank() }?.let { return File(it, "Chatelaine") }
    return File(home, ".chatelaine")
}
