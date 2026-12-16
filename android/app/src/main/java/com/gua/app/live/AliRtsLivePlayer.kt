package com.gua.app.live

import android.content.Context
import android.view.Surface
import com.aliyun.player.AliPlayer
import com.aliyun.player.AliPlayerFactory
import com.aliyun.player.IPlayer
import com.aliyun.player.source.UrlSource

/**
 * 阿里云 RTS 超低延时播放器封装：
 * - 低缓冲配置支持 artc:// 亚秒级拉流
 * - 不主动申请独占 AUDIOFOCUS_GAIN，与 ARTC 同走 STREAM_MUSIC 通道混音
 * - 独立软件音量 setVolume，互不干扰队友语音音量
 */
class AliRtsLivePlayer(
    context: Context
) : LiveStreamPlayer {

    private val player: AliPlayer = AliPlayerFactory.createAliPlayer(context.applicationContext).apply {
        val config = config
        config.mMaxDelayTime = 1000
        config.mHighBufferDuration = 10
        config.mStartBufferDuration = 10
        this.config = config
        scaleMode = IPlayer.ScaleMode.SCALE_ASPECT_FIT
        isAutoPlay = true
    }

    override fun attachSurface(surface: Surface?) {
        player.setSurface(surface)
    }

    override fun start(url: String, volume: Float, muted: Boolean) {
        player.stop()
        player.volume = volume.coerceIn(0f, 1.5f)
        player.isMute = muted
        val source = UrlSource().apply { uri = url }
        player.setDataSource(source)
        player.prepare()
        player.start()
    }

    override fun stop() {
        player.stop()
    }

    override fun setVolume(volume: Float) {
        player.volume = volume.coerceIn(0f, 1.5f)
    }

    override fun setMuted(muted: Boolean) {
        player.isMute = muted
    }

    override fun release() {
        player.stop()
        player.setSurface(null)
        player.release()
    }
}
