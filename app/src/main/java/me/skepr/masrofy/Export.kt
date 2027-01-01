package me.skepr.masrofy

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File

object Export {

    /**
     * بيكتب الملف في مجلد التنزيلات (Downloads) على الأجهزة الحديثة،
     * ولو مش ممكن بيرجع لمجلد التطبيق. بيرجع المسار أو null.
     */
    fun save(ctx: Context, name: String, contents: String, mime: String): String? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                    put(MediaStore.MediaColumns.MIME_TYPE, mime)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val resolver = ctx.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { it.write(contents.toByteArray(Charsets.UTF_8)) }
                    return "Download/$name"
                }
            } catch (_: Exception) {
            }
        }
        return try {
            val dir = ctx.getExternalFilesDir(null) ?: ctx.filesDir
            val f = File(dir, name)
            f.writeText(contents, Charsets.UTF_8)
            f.absolutePath
        } catch (_: Exception) {
            null
        }
    }
}
