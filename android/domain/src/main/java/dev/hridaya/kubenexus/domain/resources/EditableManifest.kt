package dev.hridaya.kubenexus.domain.resources

/**
 * An object as JSON text for editing, without what the server owns (status, uid, timestamps).
 * [resourceVersion] is what it was read at, so a save fails if someone changed it meanwhile.
 */
data class EditableManifest(
    val text: String,
    val resourceVersion: String,
)

/** An [original] manifest and the [editedText] to save in its place. */
data class ManifestEdit(val original: EditableManifest, val editedText: String)
