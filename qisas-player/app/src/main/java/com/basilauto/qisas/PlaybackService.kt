package com.basilauto.qisas
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
class PlaybackService : MediaSessionService() {
 private var mediaSession: MediaSession? = null
 private var player: ExoPlayer? = null
 override fun onCreate() {
  super.onCreate()
  val audioAttributes = AudioAttributes.Builder()
   .setUsage(C.USAGE_MEDIA)
   .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
   .build()
  val exoPlayer=ExoPlayer.Builder(this)
   .setAudioAttributes(audioAttributes, true)
   .setHandleAudioBecomingNoisy(true)
   .build()
  player=exoPlayer
  mediaSession=MediaSession.Builder(this,exoPlayer).build()
 }
 override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession
 override fun onDestroy() {
  mediaSession?.release()
  player?.release()
  mediaSession=null; player=null
  super.onDestroy()
 }
}