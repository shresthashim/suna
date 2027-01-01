package com.suna.player.data

/** The portable identity in a version 1 backup. The old URI is a hint, never an access grant. */
internal data class BackupPath(val folder: String, val file: String, val bytes: Long)

/**
 * An exact URI still needs matching file metadata. For a moved file both sides of a
 * path match must be unique. Otherwise two old recordings could overwrite one another.
 */
internal fun matchBackupFiles(
    incoming: Map<String, BackupPath>,
    accessible: List<Media>,
): Map<String, Media> {
    val counts = incoming.values.groupingBy { it }.eachCount()
    val byPath = hashMapOf<BackupPath, Media?>()
    val matches = hashMapOf<String, Media>()
    for (file in accessible) {
        val path = BackupPath(file.folder, file.file, file.size)
        if (incoming[file.uri] == path) matches[file.uri] = file
        if (counts[path] == 1) {
            byPath[path] = if (path in byPath) null else file
        }
    }
    for ((source, path) in incoming) {
        if (source !in matches) byPath[path]?.let { matches[source] = it }
    }
    return matches
}
