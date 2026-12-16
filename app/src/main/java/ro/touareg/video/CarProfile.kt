package ro.touareg.video

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView

/** Mașina fiecăruia: număr, proprietar, culoare (culorile Touareg-ului din fabrică). */
object CarProfile {

    data class Paint(val key: String, val name: String, val swatch: Int, val image: Int)

    /** Culoarea „Din poză” e Touareg-ul gri din fotografia originală. */
    val PAINTS = listOf(
        Paint("photo", "Din poză (gri)", Color.rgb(92, 92, 94), R.drawable.touareg_hero),
        Paint("pure_white", "Pure White", Color.rgb(245, 245, 242), R.drawable.touareg_pure_white),
        Paint("oryx", "Oryx White sidefat", Color.rgb(240, 235, 222), R.drawable.touareg_oryx),
        Paint("antimony", "Antimony Silver", Color.rgb(165, 168, 171), R.drawable.touareg_antimony),
        Paint("pure_grey", "Pure Grey", Color.rgb(128, 130, 128), R.drawable.touareg_pure_grey),
        Paint("malachite", "Malachite Grey", Color.rgb(92, 98, 96), R.drawable.touareg_malachite),
        Paint("black", "Deep Black perlat", Color.rgb(28, 28, 32), R.drawable.touareg_black),
        Paint("tamarind", "Tamarind Brown", Color.rgb(96, 70, 54), R.drawable.touareg_tamarind),
        Paint("moonlight", "Moonlight Blue perlat", Color.rgb(36, 46, 72), R.drawable.touareg_moonlight),
        Paint("lapiz", "Lapiz Blue", Color.rgb(32, 70, 155), R.drawable.touareg_lapiz),
        Paint("aquamarine", "Aquamarine Blue", Color.rgb(66, 120, 150), R.drawable.touareg_aquamarine),
    )

    private fun prefs(c: Context) = c.getSharedPreferences("touareg", Context.MODE_PRIVATE)

    fun plate(c: Context) = prefs(c).getString("plate", "") ?: ""
    fun owner(c: Context) = prefs(c).getString("owner", "") ?: ""
    fun paint(c: Context) = PAINTS.firstOrNull { it.key == prefs(c).getString("paint", "photo") } ?: PAINTS[0]

    fun save(c: Context, plate: String? = null, owner: String? = null, paint: String? = null) {
        prefs(c).edit().apply {
            plate?.let { putString("plate", it.trim().uppercase()) }
            owner?.let { putString("owner", it.trim()) }
            paint?.let { putString("paint", it) }
        }.apply()
    }

    /** Editorul: număr, proprietar, culori. onChange se cheamă la fiecare modificare. */
    fun editor(context: Context, ui: ExelisUi, parts: Set<String> = setOf("plate", "owner", "paint"), onChange: () -> Unit): LinearLayout {
        val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

        if ("plate" in parts) {
            col.addView(ui.label("NUMĂR DE ÎNMATRICULARE", 11f, ExelisUi.MUTED, bold = true, mono = true))
            col.addView(field(context, ui, plate(context), "ex. B 123 ABC", caps = true, max = 12) {
                save(context, plate = it); onChange()
            })
            col.addView(ui.space(12))
        }
        if ("owner" in parts) {
            col.addView(ui.label("PROPRIETAR", 11f, ExelisUi.MUTED, bold = true, mono = true))
            col.addView(field(context, ui, owner(context), "Numele tău", caps = false, max = 40) {
                save(context, owner = it); onChange()
            })
            col.addView(ui.space(16))
        }
        if ("paint" !in parts) return col
        col.addView(ui.label("CULOAREA MAȘINII", 11f, ExelisUi.MUTED, bold = true, mono = true))
        val name = ui.label(paint(context).name, 15f, ExelisUi.TEXT, bold = true)
        val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, ui.px(6), 0, ui.px(6)) }
        val dots = mutableListOf<Pair<Paint, TextView>>()
        fun mark() = dots.forEach { (p, v) ->
            val on = p.key == paint(context).key
            (v.background as GradientDrawable).setStroke(ui.px(if (on) 3 else 1), if (on) ExelisUi.ACCENT else ExelisUi.LINE)
            v.animate().scaleX(if (on) 1.15f else 1f).scaleY(if (on) 1.15f else 1f).setDuration(200).start()
        }
        for (p in PAINTS) {
            val dot = TextView(context).apply {
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(p.swatch) }
                contentDescription = p.name
                setOnClickListener { save(context, paint = p.key); name.text = p.name; mark(); onChange() }
            }
            val cell = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setOnClickListener { dot.performClick() }
            }
            cell.addView(dot, LinearLayout.LayoutParams(ui.px(40), ui.px(40)).apply { bottomMargin = ui.px(6) })
            cell.addView(TextView(context).apply {
                text = p.name.replace(" ", "\n")
                textSize = 10f
                gravity = Gravity.CENTER
                setTextColor(ExelisUi.MUTED)
            })
            row.addView(cell, LinearLayout.LayoutParams(ui.px(76), WRAP_CONTENT))
            dots += p to dot
        }
        col.addView(HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            clipToPadding = false
            setPadding(ui.px(4), 0, ui.px(4), 0)
            addView(row)
        })
        col.addView(name)
        mark()
        return col
    }

    private fun field(context: Context, ui: ExelisUi, value: String, hint: String, caps: Boolean, max: Int, onText: (String) -> Unit) =
        EditText(context).apply {
            setText(value)
            this.hint = hint
            setHintTextColor(ExelisUi.MUTED)
            setTextColor(ExelisUi.TEXT)
            textSize = 17f
            setSingleLine()
            inputType = if (caps) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                else InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            filters = if (caps) arrayOf(InputFilter.LengthFilter(max), InputFilter.AllCaps()) else arrayOf(InputFilter.LengthFilter(max))
            background = ui.rounded(ExelisUi.CARD, ui.px(12), ExelisUi.LINE)
            setPadding(ui.px(14), ui.px(12), ui.px(14), ui.px(12))
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
                override fun afterTextChanged(s: android.text.Editable?) = onText(s?.toString() ?: "")
            })
        }
}
