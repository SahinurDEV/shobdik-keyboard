package io.github.devsahinur.keyboard.ime.panel

import android.graphics.Paint

/**
 * Emoji by category, built from Unicode ranges and kept only when this phone's font can
 * draw them, so older phones never show empty boxes.
 */
object EmojiData {
    class Category(val icon: String, val ranges: List<IntRange>, val extra: List<String> = emptyList())

    private val VS16 = "\uFE0F"

    private val FLAGS = listOf(
        "BD", "IN", "PK", "NP", "LK", "BT", "MV", "AF", "MM", "CN", "JP", "KR", "MY", "SG", "ID", "TH", "VN", "PH",
        "SA", "AE", "QA", "KW", "OM", "BH", "TR", "IR", "IQ", "EG", "PS", "JO", "LB",
        "GB", "US", "CA", "AU", "NZ", "IE", "DE", "FR", "IT", "ES", "PT", "NL", "BE", "SE", "NO", "DK", "FI", "PL", "RU", "UA",
        "BR", "AR", "MX", "CO", "CL", "ZA", "NG", "KE", "MA", "DZ", "TN", "ET", "GH",
    )

    val categories = listOf(
        Category("😀", listOf(0x1F600..0x1F64F, 0x1F910..0x1F92F, 0x1F970..0x1F97A, 0x1F9D0..0x1F9D0, 0x1FAE0..0x1FAE8)),
        Category("👋", listOf(0x1F446..0x1F450, 0x1F466..0x1F487, 0x1F90C..0x1F90F, 0x1F918..0x1F91F, 0x1F930..0x1F93A, 0x1F9D1..0x1F9DF, 0x1FAF0..0x1FAF8)),
        Category("❤", listOf(0x1F493..0x1F49F), listOf("❤", "🧡", "💛", "💚", "💙", "💜", "🤎", "🖤", "🤍", "🩷", "🩵", "🩶", "💔", "❣", "💋", "💯", "💢", "💥", "💫", "💦", "💨", "💬", "💭", "💤")),
        Category("🐶", listOf(0x1F400..0x1F43F, 0x1F980..0x1F9AE, 0x1F330..0x1F344, 0x1F490..0x1F492, 0x1F300..0x1F320)),
        Category("🍔", listOf(0x1F345..0x1F37F, 0x1F950..0x1F96F, 0x1F9C0..0x1F9CB, 0x1FAD0..0x1FADB)),
        Category("⚽", listOf(0x1F380..0x1F3D3, 0x1F93C..0x1F94F, 0x1F3F8..0x1F3FF)),
        Category("🚗", listOf(0x1F680..0x1F6FF, 0x1F3D4..0x1F3F0)),
        Category("💡", listOf(0x1F4A0..0x1F4FF, 0x1F500..0x1F53D, 0x1F550..0x1F567, 0x1F9E0..0x1F9FF, 0x1FA70..0x1FAAF)),
        Category("☀", listOf(0x2600..0x26FF, 0x2700..0x27BF)),
        Category("🇧🇩", emptyList(), FLAGS.map(::flag)),
    )

    private val cache = HashMap<Int, List<String>>()

    fun emoji(index: Int): List<String> = cache.getOrPut(index) {
        val paint = Paint()
        val c = categories[index]
        val fromRanges = c.ranges.flatMap { r ->
            r.mapNotNull { cp ->
                val s = String(Character.toChars(cp))
                // Older symbols need the emoji variation selector to draw in colour.
                val e = if (cp < 0x1F000) s + VS16 else s
                e.takeIf { paint.hasGlyph(it) }
            }
        }
        (c.extra.map { if (it.codePointAt(0) < 0x1F000 && !it.endsWith(VS16)) it + VS16 else it } + fromRanges)
            .distinct().filter { paint.hasGlyph(it) }
    }

    private fun flag(code: String) = code.uppercase().map { String(Character.toChars(0x1F1E6 + (it - 'A'))) }.joinToString("")

}
