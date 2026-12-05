package com.newtermux.chat

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Watches the network for the chats: messages typed with no connection wait in the chat and are
 * sent when a network comes back (see ChatSession.flushQueue).
 */
object ChatNet {
    /** For the UI; updated from network callbacks. */
    var online by mutableStateOf(true)
        private set

    private var cm: ConnectivityManager? = null
    private val main = Handler(Looper.getMainLooper())

    /** Live check: is there a network that offers internet? */
    fun isOnline(): Boolean {
        val c = cm ?: return true
        return runCatching {
            if (Build.VERSION.SDK_INT >= 23) {
                val n = c.activeNetwork ?: return false
                c.getNetworkCapabilities(n)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            } else {
                @Suppress("DEPRECATION")
                c.activeNetworkInfo?.isConnected == true
            }
        }.getOrDefault(true)
    }

    fun start(ctx: Context) {
        if (cm != null) return
        val c = ctx.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        cm = c
        online = isOnline()
        val update = Runnable {
            val was = online
            online = isOnline()
            if (online && !was) main.postDelayed({ ChatManager.flushQueues() }, 1500)
        }
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = changed()
            override fun onLost(network: Network) = changed()
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) = changed()
            private fun changed() {
                main.removeCallbacks(update)
                main.postDelayed(update, 400)
            }
        }
        runCatching {
            c.registerNetworkCallback(NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build(), cb)
        }
    }
}
