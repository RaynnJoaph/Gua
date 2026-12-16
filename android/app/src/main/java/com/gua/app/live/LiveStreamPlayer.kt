package com.gua.app.live

import android.view.Surface

interface LiveStreamPlayer {
    fun attachSurface(surface: Surface?)
    fun start(url: String, volume: Float, muted: Boolean)
    fun stop()
    fun setVolume(volume: Float)
    fun setMuted(muted: Boolean)
    fun release()
}
