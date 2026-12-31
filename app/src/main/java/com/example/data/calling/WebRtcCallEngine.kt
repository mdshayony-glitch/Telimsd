package com.example.data.calling

import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import java.util.concurrent.atomic.AtomicBoolean

class WebRtcCallEngine(
    private val context: Context,
    private val isVideo: Boolean,
    private val onLocalIceCandidate: (IceCandidate) -> Unit,
    private val onLocalVideoTrack: (VideoTrack) -> Unit = {},
    private val onRemoteVideoTrack: (VideoTrack) -> Unit,
    private val onConnectionStateChanged: (PeerConnection.IceConnectionState) -> Unit,
) {
    companion object {
        private val factoryInitialized = AtomicBoolean(false)
    }

    val eglBase: EglBase = EglBase.create()
    private val mainHandler = Handler(Looper.getMainLooper())

    private var factory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var videoCapturer: CameraVideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null
    private var localVideoSource: VideoSource? = null
    private var localAudioSource: AudioSource? = null
    var localVideoTrack: VideoTrack? = null
        private set
    private var localAudioTrack: AudioTrack? = null
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    @Volatile
    private var released = false

    @Volatile
    private var remoteDescriptionSet = false
    private val pendingIceLock = Any()
    private val pendingRemoteIce = mutableListOf<IceCandidate>()

    private val iceServers = listOf(
        PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
        PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
    )

    private fun postMain(block: () -> Unit) {
        if (released) return
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post { if (!released) block() }
        }
    }

    fun initialize(): Boolean {
        return try {
            if (factoryInitialized.compareAndSet(false, true)) {
                PeerConnectionFactory.initialize(
                    PeerConnectionFactory.InitializationOptions.builder(context.applicationContext)
                        .setEnableInternalTracer(false)
                        .createInitializationOptions()
                )
            }
            val encoderFactory = DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, true)
            val decoderFactory = DefaultVideoDecoderFactory(eglBase.eglBaseContext)
            factory = PeerConnectionFactory.builder()
                .setVideoEncoderFactory(encoderFactory)
                .setVideoDecoderFactory(decoderFactory)
                .createPeerConnectionFactory()

            val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
                sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            }

            peerConnection = factory?.createPeerConnection(
                rtcConfig,
                object : PeerConnection.Observer {
                    override fun onIceCandidate(candidate: IceCandidate) {
                        postMain { onLocalIceCandidate(candidate) }
                    }

                    override fun onIceConnectionChange(state: PeerConnection.IceConnectionState) {
                        postMain { onConnectionStateChanged(state) }
                    }

                    override fun onAddTrack(receiver: RtpReceiver, streams: Array<out MediaStream>) {
                        val track = receiver.track()
                        if (track is VideoTrack) {
                            postMain { onRemoteVideoTrack(track) }
                        }
                    }

                    override fun onSignalingChange(s: PeerConnection.SignalingState) {}
                    override fun onIceConnectionReceivingChange(b: Boolean) {}
                    override fun onIceGatheringChange(s: PeerConnection.IceGatheringState) {}
                    override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>) {}
                    override fun onAddStream(stream: MediaStream) {}
                    override fun onRemoveStream(stream: MediaStream) {}
                    override fun onDataChannel(channel: DataChannel) {}
                    override fun onRenegotiationNeeded() {}
                }
            )

            // Attach local audio
            val audioConstraints = MediaConstraints()
            localAudioSource = factory?.createAudioSource(audioConstraints)
            localAudioTrack = factory?.createAudioTrack("alap_audio_0", localAudioSource)
            localAudioTrack?.let { peerConnection?.addTrack(it, listOf("alap_stream")) }

            // Attach local video if requested
            if (isVideo) {
                startCamera()
            }

            try {
                audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
                @Suppress("DEPRECATION")
                audioManager.isSpeakerphoneOn = isVideo
            } catch (e: Exception) {
                Log.w("WebRTC", "Audio routing warning: ${e.message}")
            }
            true
        } catch (e: Exception) {
            Log.w("WebRTC", "Engine init warning: ${e.message}")
            false
        }
    }

    private fun startCamera() {
        val enumerator = Camera2Enumerator(context)
        val deviceName = enumerator.deviceNames.firstOrNull { enumerator.isFrontFacing(it) }
            ?: enumerator.deviceNames.firstOrNull()
            ?: return
        val capturer = enumerator.createCapturer(deviceName, null) ?: return
        videoCapturer = capturer
        surfaceTextureHelper = SurfaceTextureHelper.create("AlapCapture", eglBase.eglBaseContext)
        localVideoSource = factory?.createVideoSource(capturer.isScreencast)
        capturer.initialize(surfaceTextureHelper, context, localVideoSource?.capturerObserver)
        capturer.startCapture(640, 480, 24)
        val track = factory?.createVideoTrack("alap_video_0", localVideoSource)
        track?.setEnabled(true)
        localVideoTrack = track
        track?.let {
            peerConnection?.addTrack(it, listOf("alap_stream"))
            postMain { onLocalVideoTrack(it) }
        }
    }

    fun createOffer(onSdpReady: (String) -> Unit) {
        val pc = peerConnection ?: return
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", isVideo.toString()))
        }
        pc.createOffer(
            object : SimpleSdpObserver() {
                override fun onCreateSuccess(desc: SessionDescription) {
                    if (released) return
                    pc.setLocalDescription(
                        object : SimpleSdpObserver() {
                            override fun onSetSuccess() {
                                postMain { onSdpReady(desc.description) }
                            }
                        },
                        desc,
                    )
                }
            },
            constraints,
        )
    }

    fun handleOfferAndCreateAnswer(offerSdp: String, onAnswerReady: (String) -> Unit) {
        val pc = peerConnection ?: return
        val remoteDesc = SessionDescription(SessionDescription.Type.OFFER, offerSdp)
        pc.setRemoteDescription(
            object : SimpleSdpObserver() {
                override fun onSetSuccess() {
                    remoteDescriptionSet = true
                    flushPendingIceCandidates()
                    if (released) return
                    val constraints = MediaConstraints().apply {
                        mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                        mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", isVideo.toString()))
                    }
                    pc.createAnswer(
                        object : SimpleSdpObserver() {
                            override fun onCreateSuccess(desc: SessionDescription) {
                                if (released) return
                                pc.setLocalDescription(
                                    object : SimpleSdpObserver() {
                                        override fun onSetSuccess() {
                                            postMain { onAnswerReady(desc.description) }
                                        }
                                    },
                                    desc,
                                )
                            }
                        },
                        constraints,
                    )
                }
            },
            remoteDesc,
        )
    }

    fun handleAnswer(answerSdp: String) {
        val pc = peerConnection ?: return
        val remoteDesc = SessionDescription(SessionDescription.Type.ANSWER, answerSdp)
        pc.setRemoteDescription(
            object : SimpleSdpObserver() {
                override fun onSetSuccess() {
                    remoteDescriptionSet = true
                    flushPendingIceCandidates()
                }
            },
            remoteDesc,
        )
    }

    fun addRemoteCandidate(sdpMid: String, sdpMLineIndex: Int, candidate: String) {
        val ice = IceCandidate(sdpMid, sdpMLineIndex, candidate)
        if (!remoteDescriptionSet) {
            synchronized(pendingIceLock) {
                if (!remoteDescriptionSet) {
                    pendingRemoteIce.add(ice)
                    return
                }
            }
        }
        try {
            peerConnection?.addIceCandidate(ice)
        } catch (e: Exception) {
            Log.w("WebRTC", "Candidate add skipped: ${e.message}")
        }
    }

    private fun flushPendingIceCandidates() {
        val queued = synchronized(pendingIceLock) {
            val copy = pendingRemoteIce.toList()
            pendingRemoteIce.clear()
            copy
        }
        val pc = peerConnection ?: return
        for (ice in queued) {
            try {
                pc.addIceCandidate(ice)
            } catch (e: Exception) {
                Log.w("WebRTC", "Buffered candidate add skipped: ${e.message}")
            }
        }
    }

    fun setMuted(muted: Boolean) {
        localAudioTrack?.setEnabled(!muted)
    }

    fun setCameraEnabled(enabled: Boolean) {
        localVideoTrack?.setEnabled(enabled)
    }

    fun setSpeakerOn(enabled: Boolean) {
        try {
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = enabled
        } catch (_: Exception) {
        }
    }

    fun switchCamera() {
        try {
            videoCapturer?.switchCamera(null)
        } catch (_: Exception) {
        }
    }

    fun release() {
        if (released) return
        released = true
        mainHandler.removeCallbacksAndMessages(null)
        synchronized(pendingIceLock) { pendingRemoteIce.clear() }
        try {
            videoCapturer?.stopCapture()
        } catch (_: Exception) {
        }
        try {
            videoCapturer?.dispose()
        } catch (_: Exception) {
        }
        videoCapturer = null
        try {
            surfaceTextureHelper?.dispose()
        } catch (_: Exception) {
        }
        surfaceTextureHelper = null
        try {
            localVideoTrack?.dispose()
            localVideoSource?.dispose()
            localAudioTrack?.dispose()
            localAudioSource?.dispose()
            peerConnection?.close()
            peerConnection?.dispose()
            factory?.dispose()
            eglBase.release()
        } catch (_: Exception) {
        }
        localVideoTrack = null
        localAudioTrack = null
        peerConnection = null
        factory = null
        try {
            audioManager.mode = AudioManager.MODE_NORMAL
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = false
        } catch (_: Exception) {
        }
    }

    private open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(desc: SessionDescription) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(error: String?) {
            Log.w("WebRTC", "SDP create failure: $error")
        }
        override fun onSetFailure(error: String?) {
            Log.w("WebRTC", "SDP set failure: $error")
        }
    }
}

