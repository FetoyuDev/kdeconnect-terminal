// SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
package org.kde.kdeconnect.plugins.terminal

import android.content.Intent
import android.os.Handler
import android.os.Looper
import org.kde.kdeconnect.NetworkPacket
import org.kde.kdeconnect.plugins.Plugin
import org.kde.kdeconnect.plugins.PluginFactory.LoadablePlugin

@LoadablePlugin
class TerminalPlugin : Plugin() {
    override val displayName: String get() = "Terminal"
    override val description: String get() = "Comandos com stdin, stdout e stderr ao vivo"

    val log = mutableListOf<Pair<String, String>>()
    var listener: (() -> Unit)? = null
    private val main = Handler(Looper.getMainLooper())

    fun append(stream: String, text: String) {
        main.post {
            log.add(stream to text)
            while (log.size > 300) log.removeAt(0)
            listener?.invoke()
        }
    }

    fun send(action: String, data: String = "") {
        val np = NetworkPacket(REQUEST)
        np["action"] = action
        np["data"] = data
        device.sendPacket(np)
    }

    override fun onPacketReceived(np: NetworkPacket): Boolean {
        val stream = np.getString("stream")
        val data = np.getString("data")
        append(stream, if (stream == "exit") "\n[fim: $data]\n" else data)
        return true
    }

    override fun getUiMenuEntries() = listOf(
        PluginUiMenuEntry("Terminal") { activity ->
            activity.startActivity(
                Intent(activity, TerminalActivity::class.java).putExtra("deviceId", device.deviceId)
            )
        }
    )

    override val supportedPacketTypes = arrayOf("kdeconnect.terminal")
    override val outgoingPacketTypes = arrayOf(REQUEST)

    companion object {
        private const val REQUEST = "kdeconnect.terminal.request"
    }
}
