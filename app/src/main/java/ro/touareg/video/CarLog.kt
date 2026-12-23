package ro.touareg.video

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Jurnal scurt cu ce face ecranul din mașină (pornit, ascuns, acoperit), ca să vedem ce se întâmplă la D → P. */
object CarLog {
    private const val MAX = 80
    private val fmt = SimpleDateFormat("HH:mm:ss", Locale.ROOT)
    private var last = ""

    fun add(context: Context, line: String) {
        if (line == last) return
        last = line
        val prefs = context.getSharedPreferences("carlog", Context.MODE_PRIVATE)
        val lines = prefs.getString("lines", "")!!.split('\n').filter { it.isNotBlank() }.toMutableList()
        lines += "${fmt.format(Date())}  $line"
        while (lines.size > MAX) lines.removeAt(0)
        prefs.edit().putString("lines", lines.joinToString("\n")).apply()
    }

    fun text(context: Context): String =
        context.getSharedPreferences("carlog", Context.MODE_PRIVATE).getString("lines", "")!!.ifBlank { "Jurnalul e gol. Deschide Exelis CarView în mașină și pune în D, apoi în P." }

    fun show(context: Context) {
        val body = text(context)
        AlertDialog.Builder(context)
            .setTitle("Jurnal mașină")
            .setMessage(body)
            .setPositiveButton("Trimite") { _, _ ->
                context.startActivity(Intent.createChooser(
                    Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, body), "Trimite jurnalul"))
            }
            .setNeutralButton("Golește") { _, _ ->
                context.getSharedPreferences("carlog", Context.MODE_PRIVATE).edit().clear().apply(); last = ""
            }
            .setNegativeButton("Închide", null)
            .show()
    }
}
