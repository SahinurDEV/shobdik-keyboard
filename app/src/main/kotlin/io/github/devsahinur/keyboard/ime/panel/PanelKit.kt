package io.github.devsahinur.keyboard.ime.panel

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.widget.ImageView
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import io.github.devsahinur.keyboard.ime.theme.KeyboardTheme

/** Small view helpers shared by the in-keyboard panels, all coloured from the keyboard theme. */
internal class PanelKit(val context: Context, val theme: KeyboardTheme) {
    val dp = context.resources.displayMetrics.density
    fun px(v: Float) = (v * dp).toInt()

    fun keyBackground(color: Int = theme.key, radius: Float = 12f) = RippleDrawable(
        ColorStateList.valueOf(ColorUtils.setAlphaComponent(theme.keyText, 40)),
        GradientDrawable().apply { cornerRadius = radius * dp; setColor(color) },
        null,
    )

    fun icon(res: Int, desc: String, tint: Int = theme.keyFnText, onClick: () -> Unit) = ImageView(context).apply {
        setImageResource(res)
        imageTintList = ColorStateList.valueOf(tint)
        contentDescription = desc
        scaleType = ImageView.ScaleType.CENTER
        val p = px(10f)
        setPadding(p, p, p, p)
        background = RippleDrawable(ColorStateList.valueOf(ColorUtils.setAlphaComponent(theme.keyText, 40)), null, null)
        setOnClickListener { onClick() }
        minimumWidth = px(44f); minimumHeight = px(44f)
    }

    fun text(s: CharSequence, size: Float = 14f, color: Int = theme.keyText) = TextView(context).apply {
        text = s; textSize = size; setTextColor(color); gravity = Gravity.CENTER_VERTICAL
    }
}
