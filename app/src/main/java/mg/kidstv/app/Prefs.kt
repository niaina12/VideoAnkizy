package mg.kidstv.app

import android.content.Context

/** Fanamafisana tahiry ao amin'ny findaina (anarana, fetra fotoana, video manaraka). */
class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("kids", Context.MODE_PRIVATE)

    var childName: String
        get() = sp.getString("name", "") ?: ""
        set(v) = sp.edit().putString("name", v.trim()).apply()

    /** Minitra isan'andro; 0 = tsy misy fetra. */
    var limitMinutes: Int
        get() = sp.getInt("limit", 20)
        set(v) = sp.edit().putInt("limit", v).apply()

    var autoNext: Boolean
        get() = sp.getBoolean("auto", true)
        set(v) = sp.edit().putBoolean("auto", v).apply()
}
