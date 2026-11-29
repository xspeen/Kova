package com.kova.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * One attachment on a note: an image, a drawing or a voice recording.
 * Files live in the app-private attachments directory and never leave the
 * device.
 */
data class NoteAttachment(
    val type: String,
    val path: String,
    val durationMs: Long = 0L
)

/** Serializer and file helpers for the [NoteEntity.attachments] JSON column. */
object NoteAttachments {

    const val TYPE_IMAGE = "image"
    const val TYPE_DRAWING = "drawing"
    const val TYPE_AUDIO = "audio"

    private const val KEY_TYPE = "type"
    private const val KEY_PATH = "path"
    private const val KEY_DURATION = "durationMs"

    fun parse(raw: String): List<NoteAttachment> = runCatching {
        if (raw.isBlank()) return emptyList()
        val array = JSONArray(raw)
        (0 until array.length()).mapNotNull { index ->
            val obj = array.optJSONObject(index) ?: return@mapNotNull null
            val path = obj.optString(KEY_PATH, "")
            if (path.isBlank()) {
                null
            } else {
                NoteAttachment(
                    type = obj.optString(KEY_TYPE, TYPE_IMAGE),
                    path = path,
                    durationMs = obj.optLong(KEY_DURATION, 0L)
                )
            }
        }
    }.getOrDefault(emptyList())

    fun serialize(items: List<NoteAttachment>): String {
        if (items.isEmpty()) return ""
        val array = JSONArray()
        for (item in items) {
            array.put(
                JSONObject().apply {
                    put(KEY_TYPE, item.type)
                    put(KEY_PATH, item.path)
                    put(KEY_DURATION, item.durationMs)
                }
            )
        }
        return array.toString()
    }

    fun withAdded(raw: String, attachment: NoteAttachment): String =
        serialize(parse(raw) + attachment)

    fun withoutPath(raw: String, path: String): String =
        serialize(parse(raw).filterNot { it.path == path })

    /** First visual attachment (image or drawing), for card previews. */
    fun firstImage(raw: String): NoteAttachment? =
        parse(raw).firstOrNull { it.type == TYPE_IMAGE || it.type == TYPE_DRAWING }

    fun audioClips(raw: String): List<NoteAttachment> =
        parse(raw).filter { it.type == TYPE_AUDIO }

    fun dir(context: Context): File =
        File(context.filesDir, "attachments").apply { mkdirs() }

    fun newFile(context: Context, extension: String): File =
        File(
            dir(context),
            "kova_${System.currentTimeMillis()}_${(0..9999).random()}.$extension"
        )
}
