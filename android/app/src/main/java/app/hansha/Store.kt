package app.hansha

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

enum class Kind(val label: String) {
    BIBLE("Bible"),
    QURAN("Qur'an"),
    QUOTE("Quote"),
    ADAGE("Adage"),
}

/** How the user picks reflections: a single kind, every kind, or a custom mix. */
enum class Mode { ONE, ALL, CUSTOM }

data class Reflection(
    val kind: Kind,
    val text: String,
    val source: String,
    val original: String? = null, // e.g. the Arabic text of an ayah
) {
    fun toJson(): JSONObject = JSONObject()
        .put("kind", kind.name)
        .put("text", text)
        .put("source", source)
        .put("original", original)

    companion object {
        fun fromJson(o: JSONObject) = Reflection(
            kind = Kind.valueOf(o.getString("kind")),
            text = o.getString("text"),
            source = o.getString("source"),
            original = o.optString("original").takeIf { it.isNotBlank() && it != "null" },
        )
    }
}

const val ROTATE_MS = 2 * 60 * 1000L

fun slotIndex(size: Int, now: Long = System.currentTimeMillis()): Int =
    if (size == 0) 0 else ((now / ROTATE_MS) % size).toInt()

/** Milliseconds until the next reflection turns. */
fun msToNextSlot(now: Long = System.currentTimeMillis()): Long = ROTATE_MS - (now % ROTATE_MS)

/** User settings and the cached pool of reflections the widget rotates through. */
class Store(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("reflect", Context.MODE_PRIVATE)

    var mode: Mode
        get() = runCatching { Mode.valueOf(prefs.getString("mode", null)!!) }.getOrDefault(Mode.ALL)
        set(value) = prefs.edit().putString("mode", value.name).apply()

    /** The kinds the widget actually shows, after applying the mode. */
    val kinds: Set<Kind>
        get() = when (mode) {
            Mode.ALL -> Kind.entries.toSet()
            Mode.ONE -> setOf(selected.minBy { it.ordinal })
            Mode.CUSTOM -> selected
        }

    /** The kinds ticked in settings (used by ONE and CUSTOM). */
    var selected: Set<Kind>
        get() = prefs.getStringSet("kinds", null)
            ?.mapNotNull { runCatching { Kind.valueOf(it) }.getOrNull() }?.toSet()
            ?.takeIf { it.isNotEmpty() }
            ?: Kind.entries.toSet()
        set(value) = prefs.edit().putStringSet("kinds", value.map { it.name }.toSet()).apply()

    /** True once the app has offered to put the card on the home screen. */
    var pinOffered: Boolean
        get() = prefs.getBoolean("pinOffered", false)
        set(value) = prefs.edit().putBoolean("pinOffered", value).apply()

    var showArabic: Boolean
        get() = prefs.getBoolean("arabic", true)
        set(value) = prefs.edit().putBoolean("arabic", value).apply()

    var updatedAt: Long
        get() = prefs.getLong("updatedAt", 0L)
        set(value) = prefs.edit().putLong("updatedAt", value).apply()

    /** Pool filtered to the kinds the user picked; falls back to bundled adages so the widget is never empty. */
    fun pool(): List<Reflection> {
        val wanted = kinds
        val all = runCatching {
            val arr = JSONArray(prefs.getString("pool", "[]"))
            (0 until arr.length()).map { Reflection.fromJson(arr.getJSONObject(it)) }
        }.getOrDefault(emptyList())
        val filtered = all.filter { it.kind in wanted }
        return filtered.ifEmpty { Adages.offline(wanted) }
    }

    /** The reflection showing right now. App and home-screen card share one clock: item N runs in the Nth 2-minute slot. */
    fun current(): Pair<Reflection, Int>? {
        val items = pool()
        if (items.isEmpty()) return null
        val i = slotIndex(items.size)
        return items[i] to i
    }

    fun savePool(items: List<Reflection>) {
        val arr = JSONArray()
        items.forEach { arr.put(it.toJson()) }
        prefs.edit().putString("pool", arr.toString()).apply()
        updatedAt = System.currentTimeMillis()
    }
}
