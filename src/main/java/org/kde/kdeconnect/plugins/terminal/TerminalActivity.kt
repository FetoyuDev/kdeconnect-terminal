// SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
package org.kde.kdeconnect.plugins.terminal

import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import org.kde.kdeconnect.KdeConnect

class TerminalActivity : AppCompatActivity() {
    private var plugin: TerminalPlugin? = null
    private lateinit var output: TextView
    private lateinit var scroll: ScrollView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        plugin = KdeConnect.getInstance()
            .getDevicePlugin<TerminalPlugin>(intent.getStringExtra("deviceId"))
        val p = plugin ?: return finish()
        title = "Terminal"
        val saved = getSharedPreferences("terminal_commands", MODE_PRIVATE)

        val command = EditText(this).apply { hint = "Comando (pode colar várias linhas)" }
        val input = EditText(this).apply { hint = "stdin" }
        output = TextView(this).apply {
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
        }
        scroll = ScrollView(this).apply { addView(output) }

        fun row(vararg buttons: Pair<String, () -> Unit>) = LinearLayout(this).apply {
            buttons.forEach { (label, action) ->
                addView(Button(context).apply {
                    text = label
                    setOnClickListener { action() }
                }, LinearLayout.LayoutParams(0, -2, 1f))
            }
        }

        val commands = row(
            "Rodar" to {
                p.append("stdin", "\n$ ${command.text}\n")
                p.send("run", command.text.toString())
            },
            "Salvar" to {
                val c = command.text.toString()
                if (c.isNotBlank()) saved.edit().putString(c, c).apply()
            },
            "Salvos" to {
                val list = saved.all.keys.sorted().toTypedArray()
                AlertDialog.Builder(this)
                    .setTitle("Comandos salvos")
                    .setItems(list) { _, i -> command.setText(list[i]) }
                    .setNeutralButton("Apagar o atual") { _, _ ->
                        saved.edit().remove(command.text.toString()).apply()
                    }
                    .show()
            },
        )
        val controls = row(
            "Enviar" to {
                val line = input.text.toString() + "\n"
                p.append("stdin", line)
                p.send("stdin", line)
                input.setText("")
            },
            "EOF" to { p.send("eof") },
            "Parar" to { p.send("kill") },
        )

        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            setPadding(24, 24, 24, 24)
            addView(command)
            addView(commands)
            addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(input)
            addView(controls)
        })
    }

    private fun render() {
        val text = SpannableStringBuilder()
        plugin?.log?.forEach { (stream, data) ->
            val start = text.length
            text.append(data)
            val color = when (stream) {
                "stderr" -> Color.RED
                "stdin" -> Color.rgb(0, 150, 136)
                else -> null
            }
            if (color != null) {
                text.setSpan(ForegroundColorSpan(color), start, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        output.text = text
        scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
    }

    override fun onResume() {
        super.onResume()
        plugin?.listener = ::render
        render()
    }

    override fun onPause() {
        plugin?.listener = null
        super.onPause()
    }
}
