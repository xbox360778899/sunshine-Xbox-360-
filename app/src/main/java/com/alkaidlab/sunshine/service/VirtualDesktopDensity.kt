package com.alkaidlab.sunshine.service

/**
 * Chooses a TV-friendly logical density when the user has not supplied an
 * explicit virtual_screen_density. The pixel canvas remains exactly the
 * Moonlight-requested size; density only controls Android UI layout inside it.
 */
object VirtualDesktopDensity {
    fun defaultFor(width: Int, height: Int): Int {
        val longest = maxOf(width, height)
        return when {
            longest <= 1280 -> 160
            longest <= 1920 -> 200
            else -> 240
        }
    }
}
