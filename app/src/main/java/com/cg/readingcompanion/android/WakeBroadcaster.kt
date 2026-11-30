package com.cg.readingcompanion.android

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface

/**
 * Tells the Kindle plugin that the app is active again. The packet is sent on
 * every local network separately, each time with the phone's address on that
 * network, so a phone that is on home Wi-Fi and also shares a hotspot gives
 * each side an address it can reach.
 */
object WakeBroadcaster {
    private const val PORT = 8792
    private const val PREFIX = "READING_COMPANION_WAKE_V1"

    fun send(url: String? = null) {
        val serverPort = url?.let { Regex("""^http://[^/:]+:(\d+)""").find(it)?.groupValues?.get(1) } ?: "8790"
        Thread({
            runCatching {
                DatagramSocket().use { socket ->
                    socket.broadcast = true
                    var sent = false
                    val interfaces = runCatching { NetworkInterface.getNetworkInterfaces().toList() }
                        .getOrDefault(emptyList())
                    for (iface in interfaces) {
                        if (runCatching { !iface.isUp || iface.isLoopback }.getOrDefault(true)) continue
                        for (entry in iface.interfaceAddresses) {
                            val address = entry.address as? Inet4Address ?: continue
                            val broadcast = entry.broadcast ?: continue
                            val message = "$PREFIX|http://${address.hostAddress}:$serverPort/context"
                                .toByteArray(Charsets.UTF_8)
                            runCatching {
                                socket.send(DatagramPacket(message, message.size, broadcast, PORT))
                                sent = true
                            }
                        }
                    }
                    if (!sent) {
                        val message = (PREFIX + (url?.let { "|$it" } ?: "")).toByteArray(Charsets.UTF_8)
                        socket.send(DatagramPacket(message, message.size,
                            InetAddress.getByName("255.255.255.255"), PORT))
                    }
                }
            }
        }, "reading-companion-wake").start()
    }
}
