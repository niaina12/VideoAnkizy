package mg.kidstv.app

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File

data class KidVideo(val id: String, val uri: Uri, val title: String, val deletable: Boolean)

/**
 * Ny video rehetra dia ao amin'ny findaina (offline):
 *  - assets/videos/*.mp4  : atambatra miaraka amin'ny APK
 *  - filesDir/videos/     : nampidirin'ny ray aman-dreny (adika ao anaty application)
 */
object VideoRepository {
    private val EXT = listOf(".mp4", ".webm", ".mkv", ".3gp", ".mov")

    private fun dir(ctx: Context) = File(ctx.filesDir, "videos").apply { mkdirs() }

    fun load(ctx: Context): List<KidVideo> {
        val list = mutableListOf<KidVideo>()
        ctx.assets.list("videos")
            ?.filter { n -> EXT.any { n.endsWith(it, ignoreCase = true) } }
            ?.sorted()
            ?.forEach {
                list += KidVideo("a/$it", Uri.parse("asset:///videos/$it"), it.substringBeforeLast('.'), false)
            }
        dir(ctx).listFiles()
            ?.filter { it.isFile }
            ?.sortedBy { it.name }
            ?.forEach {
                list += KidVideo("f/${it.name}", Uri.fromFile(it), it.name.substringAfter('_').substringBeforeLast('.'), true)
            }
        return list
    }

    fun import(ctx: Context, src: Uri): Boolean = try {
        var name = "video.mp4"
        ctx.contentResolver.query(src, null, null, null, null)?.use { c ->
            val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (i >= 0 && c.moveToFirst()) name = c.getString(i)
        }
        val safe = name.replace(Regex("[^A-Za-z0-9._ -]"), "_")
        val out = File(dir(ctx), "${System.currentTimeMillis()}_$safe")
        ctx.contentResolver.openInputStream(src)?.use { input ->
            out.outputStream().use { input.copyTo(it) }
        }
        true
    } catch (e: Exception) {
        false
    }

    fun delete(ctx: Context, v: KidVideo) {
        if (v.deletable) File(dir(ctx), v.id.removePrefix("f/")).delete()
    }
}
