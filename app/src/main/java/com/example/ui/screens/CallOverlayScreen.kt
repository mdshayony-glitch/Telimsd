package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.data.calling.WebRtcCallEngine
import com.example.data.media.MediaUtils
import com.example.data.model.BadgeTier
import com.example.data.model.CallSignal
import com.example.data.model.IceCandidateDoc
import com.example.ui.components.BadgeAvatar
import com.example.ui.components.VerifiedBadgeIcon
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusOnline
import com.example.viewmodel.ActiveCallUi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import org.webrtc.PeerConnection
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack

@Composable
fun CallOverlayScreen(
    callUi: ActiveCallUi,
    currentUserId: String,
    observeSignal: (String) -> Flow<CallSignal?>,
    observeIce: (String) -> Flow<List<IceCandidateDoc>>,
    onSendOffer: (String, String) -> Unit,
    onSendAnswer: (String, String) -> Unit,
    onSendIce: (String, String, Int, String) -> Unit,
    onAccept: (CallSignal) -> Unit,
    onReject: (CallSignal) -> Unit,
    onEnd: () -> Unit,
) {
    when (callUi) {
        ActiveCallUi.Idle -> Unit
        is ActiveCallUi.Incoming -> IncomingCallView(callUi, onAccept, onReject)
        is ActiveCallUi.Outgoing, is ActiveCallUi.Connected -> {
            val callId = when (callUi) {
                is ActiveCallUi.Outgoing -> callUi.callId
                is ActiveCallUi.Connected -> callUi.callId
                else -> return
            }
            val peer = when (callUi) {
                is ActiveCallUi.Outgoing -> callUi.peer
                is ActiveCallUi.Connected -> callUi.peer
                else -> return
            }
            val isVideo = when (callUi) {
                is ActiveCallUi.Outgoing -> callUi.isVideo
                is ActiveCallUi.Connected -> callUi.isVideo
                else -> return
            }
            val isCaller = when (callUi) {
                is ActiveCallUi.Outgoing -> true
                is ActiveCallUi.Connected -> callUi.isCaller
                else -> false
            }
            val connectedAtMillis = (callUi as? ActiveCallUi.Connected)?.connectedAtMillis
            val statusLabel = when (callUi) {
                is ActiveCallUi.Outgoing -> callUi.statusText
                is ActiveCallUi.Connected -> "সংযুক্ত"
                else -> ""
            }
            // Key by callId so WebRtcCallEngine stays alive across Outgoing -> Connected
            key(callId) {
                ActiveWebRtcCallView(
                    callId = callId,
                    peerName = peer.displayName.ifBlank { "সদস্য" },
                    peerPhoto = peer.photoUrl,
                    peerBadge = peer.effectiveBadge(),
                    isVideo = isVideo,
                    isCaller = isCaller,
                    connectedAtMillis = connectedAtMillis,
                    statusLabel = statusLabel,
                    currentUserId = currentUserId,
                    observeSignal = observeSignal,
                    observeIce = observeIce,
                    onSendOffer = onSendOffer,
                    onSendAnswer = onSendAnswer,
                    onSendIce = onSendIce,
                    onEnd = onEnd,
                )
            }
        }
    }
}

@Composable
private fun IncomingCallView(
    ui: ActiveCallUi.Incoming,
    onAccept: (CallSignal) -> Unit,
    onReject: (CallSignal) -> Unit,
) {
    val badge = BadgeTier.fromKey(ui.signal.callerBadge)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF04201D), Color(0xFF0B3D37), Color(0xFF08141A)))
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (ui.signal.callType == "video") "ইনকামিং ভিডিও কল" else "ইনকামিং অডিও কল",
                    color = Color.White.copy(alpha = 0.8f),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(28.dp))
                BadgeAvatar(
                    name = ui.signal.callerName,
                    photoUrl = ui.caller?.photoUrl,
                    badge = badge,
                    size = 104.dp,
                )
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = ui.signal.callerName,
                        color = Color.White,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    VerifiedBadgeIcon(badge, size = 22.dp)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                CallCircleAction(
                    icon = Icons.Filled.CallEnd,
                    label = "কাটুন",
                    color = StatusDanger,
                    onClick = { onReject(ui.signal) },
                    testTag = "reject_call_button",
                )
                CallCircleAction(
                    icon = if (ui.signal.callType == "video") Icons.Filled.Videocam else Icons.Filled.Call,
                    label = "রিসিভ করুন",
                    color = StatusOnline,
                    onClick = { onAccept(ui.signal) },
                    testTag = "accept_call_button",
                )
            }
        }
    }
}

@Composable
private fun ActiveWebRtcCallView(
    callId: String,
    peerName: String,
    peerPhoto: String?,
    peerBadge: BadgeTier,
    isVideo: Boolean,
    isCaller: Boolean,
    connectedAtMillis: Long?,
    statusLabel: String,
    currentUserId: String,
    observeSignal: (String) -> Flow<CallSignal?>,
    observeIce: (String) -> Flow<List<IceCandidateDoc>>,
    onSendOffer: (String, String) -> Unit,
    onSendAnswer: (String, String) -> Unit,
    onSendIce: (String, String, Int, String) -> Unit,
    onEnd: () -> Unit,
) {
    val context = LocalContext.current
    val currentSendOffer by rememberUpdatedState(onSendOffer)
    val currentSendAnswer by rememberUpdatedState(onSendAnswer)
    val currentSendIce by rememberUpdatedState(onSendIce)
    val currentObserveSignal by rememberUpdatedState(observeSignal)
    val currentObserveIce by rememberUpdatedState(observeIce)

    var muted by remember { mutableStateOf(false) }
    var speakerOn by remember { mutableStateOf(isVideo) }
    var cameraOn by remember { mutableStateOf(isVideo) }
    var elapsedSec by remember { mutableIntStateOf(0) }
    var localTrack by remember { mutableStateOf<VideoTrack?>(null) }
    var remoteTrack by remember { mutableStateOf<VideoTrack?>(null) }
    var engine by remember { mutableStateOf<WebRtcCallEngine?>(null) }
    var iceState by remember { mutableStateOf<PeerConnection.IceConnectionState?>(null) }
    var offerSent by remember { mutableStateOf(false) }
    var answerSent by remember { mutableStateOf(false) }
    var remoteApplied by remember { mutableStateOf(false) }
    var permissionRequestedOnce by remember { mutableStateOf(false) }
    val appliedIceIds = remember { mutableSetOf<String>() }

    val requiredPerms = remember(isVideo) {
        if (isVideo) arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
        else arrayOf(Manifest.permission.RECORD_AUDIO)
    }

    var permsGranted by remember {
        mutableStateOf(requiredPerms.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        })
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        permissionRequestedOnce = true
        permsGranted = requiredPerms.all { result[it] == true || ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
    }

    LaunchedEffect(Unit) {
        if (!permsGranted) {
            permissionRequestedOnce = true
            permLauncher.launch(requiredPerms)
        }
    }

    LaunchedEffect(connectedAtMillis) {
        if (connectedAtMillis != null) {
            while (true) {
                elapsedSec = ((System.currentTimeMillis() - connectedAtMillis) / 1000L).toInt().coerceAtLeast(0)
                delay(1000)
            }
        }
    }

    DisposableEffect(callId, permsGranted) {
        if (!permsGranted) {
            return@DisposableEffect onDispose { }
        }
        val rtc = WebRtcCallEngine(
            context = context,
            isVideo = isVideo,
            onLocalIceCandidate = { cand ->
                currentSendIce(callId, cand.sdpMid ?: "0", cand.sdpMLineIndex, cand.sdp)
            },
            onLocalVideoTrack = { track -> localTrack = track },
            onRemoteVideoTrack = { track -> remoteTrack = track },
            onConnectionStateChanged = { state -> iceState = state },
        )
        if (rtc.initialize()) {
            engine = rtc
            localTrack = rtc.localVideoTrack
            if (isCaller && !offerSent) {
                offerSent = true
                rtc.createOffer { sdp -> currentSendOffer(callId, sdp) }
            }
        } else {
            rtc.release()
        }
        onDispose {
            remoteTrack = null
            localTrack = null
            engine = null
            rtc.release()
        }
    }

    LaunchedEffect(callId, engine) {
        val rtc = engine ?: return@LaunchedEffect
        currentObserveSignal(callId).collect { sig ->
            if (sig == null) return@collect
            if (isCaller && !remoteApplied && !sig.sdpAnswer.isNullOrBlank()) {
                remoteApplied = true
                rtc.handleAnswer(sig.sdpAnswer)
            } else if (!isCaller && !answerSent && !sig.sdpOffer.isNullOrBlank()) {
                answerSent = true
                rtc.handleOfferAndCreateAnswer(sig.sdpOffer) { ans -> currentSendAnswer(callId, ans) }
            }
        }
    }

    LaunchedEffect(callId, engine) {
        val rtc = engine ?: return@LaunchedEffect
        currentObserveIce(callId).collect { list ->
            for (c in list) {
                if (c.senderId != currentUserId && c.id !in appliedIceIds) {
                    appliedIceIds.add(c.id)
                    rtc.addRemoteCandidate(c.sdpMid, c.sdpMLineIndex.toInt(), c.candidate)
                }
            }
        }
    }

    val effectiveStatusText = when {
        !permsGranted && permissionRequestedOnce -> if (isVideo) "মাইক্রোফোন ও ক্যামেরা অনুমতি প্রয়োজন" else "মাইক্রোফোন অনুমতি প্রয়োজন"
        iceState == PeerConnection.IceConnectionState.CONNECTED || iceState == PeerConnection.IceConnectionState.COMPLETED ->
            if (connectedAtMillis != null) MediaUtils.formatDurationBn(elapsedSec) else "সংযুক্ত"
        iceState == PeerConnection.IceConnectionState.CHECKING -> "সংযোগ স্থাপন হচ্ছে..."
        iceState == PeerConnection.IceConnectionState.FAILED -> "নেটওয়ার্ক সংযোগ ব্যর্থ"
        iceState == PeerConnection.IceConnectionState.DISCONNECTED -> "সংযোগ দুর্বল / বিচ্ছিন্ন"
        connectedAtMillis != null -> "সংযুক্ত হচ্ছে... • ${MediaUtils.formatDurationBn(elapsedSec)}"
        else -> statusLabel
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF04201D), Color(0xFF0B141A)))),
    ) {
        // Remote full-screen video track
        val rtcEngine = engine
        if (isVideo && rtcEngine != null && remoteTrack != null) {
            WebRtcVideoRenderer(
                eglBaseContext = rtcEngine.eglBase.eglBaseContext,
                videoTrack = remoteTrack,
                mirror = false,
                isOverlay = false,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(24.dp))
                if (!isVideo || remoteTrack == null) {
                    BadgeAvatar(name = peerName, photoUrl = peerPhoto, badge = peerBadge, size = 104.dp)
                    Spacer(Modifier.height(16.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(peerName, color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    VerifiedBadgeIcon(peerBadge, size = 20.dp)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = effectiveStatusText,
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                )
                if (!permsGranted && permissionRequestedOnce) {
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = { permLauncher.launch(requiredPerms) },
                        colors = ButtonDefaults.buttonColors(containerColor = StatusOnline, contentColor = Color.White),
                    ) {
                        Text("অনুমতি দিন")
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CallCircleAction(
                    icon = if (muted) Icons.Filled.MicOff else Icons.Filled.Mic,
                    label = if (muted) "আনমিউট" else "মিউট",
                    color = if (muted) Color.White else Color.White.copy(alpha = 0.2f),
                    iconTint = if (muted) Color.Black else Color.White,
                    onClick = { muted = !muted; engine?.setMuted(muted) },
                )
                CallCircleAction(
                    icon = Icons.AutoMirrored.Filled.VolumeUp,
                    label = "স্পিকার",
                    color = if (speakerOn) Color.White else Color.White.copy(alpha = 0.2f),
                    iconTint = if (speakerOn) Color.Black else Color.White,
                    onClick = { speakerOn = !speakerOn; engine?.setSpeakerOn(speakerOn) },
                )
                if (isVideo) {
                    CallCircleAction(
                        icon = if (cameraOn) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                        label = "ক্যামেরা",
                        color = if (!cameraOn) Color.White else Color.White.copy(alpha = 0.2f),
                        iconTint = if (!cameraOn) Color.Black else Color.White,
                        onClick = { cameraOn = !cameraOn; engine?.setCameraEnabled(cameraOn) },
                    )
                    CallCircleAction(
                        icon = Icons.Filled.Cameraswitch,
                        label = "বদল",
                        color = Color.White.copy(alpha = 0.2f),
                        onClick = { engine?.switchCamera() },
                    )
                }
                CallCircleAction(
                    icon = Icons.Filled.CallEnd,
                    label = "শেষ",
                    color = StatusDanger,
                    onClick = onEnd,
                    testTag = "end_call_button",
                )
            }
        }

        // Local camera Picture-in-Picture (PiP) preview for video calls
        if (isVideo && cameraOn && rtcEngine != null && localTrack != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 16.dp, end = 16.dp)
                    .width(108.dp)
                    .height(152.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(2.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                    .background(Color.Black),
            ) {
                WebRtcVideoRenderer(
                    eglBaseContext = rtcEngine.eglBase.eglBaseContext,
                    videoTrack = localTrack,
                    mirror = true,
                    isOverlay = true,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun WebRtcVideoRenderer(
    eglBaseContext: org.webrtc.EglBase.Context,
    videoTrack: VideoTrack?,
    mirror: Boolean,
    isOverlay: Boolean,
    modifier: Modifier = Modifier,
) {
    AndroidView(
        factory = { ctx ->
            SurfaceViewRenderer(ctx).apply {
                init(eglBaseContext, null)
                setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                setEnableHardwareScaler(true)
                setMirror(mirror)
                if (isOverlay) setZOrderMediaOverlay(true)
                if (videoTrack != null) {
                    videoTrack.addSink(this)
                    tag = videoTrack
                }
            }
        },
        update = { view ->
            view.setMirror(mirror)
            val prevTrack = view.tag as? VideoTrack
            if (prevTrack !== videoTrack) {
                try {
                    prevTrack?.removeSink(view)
                } catch (_: Exception) {
                }
                if (videoTrack != null) {
                    videoTrack.addSink(view)
                }
                view.tag = videoTrack
            }
        },
        onRelease = { view ->
            val prevTrack = view.tag as? VideoTrack
            try {
                prevTrack?.removeSink(view)
            } catch (_: Exception) {
            }
            view.tag = null
            try {
                view.release()
            } catch (_: Exception) {
            }
        },
        modifier = modifier,
    )
}

@Composable
private fun CallCircleAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    color: Color,
    iconTint: Color = Color.White,
    onClick: () -> Unit,
    testTag: String = "",
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = color,
            modifier = Modifier.size(56.dp).then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = label, tint = iconTint, modifier = Modifier.size(26.dp))
            }
        }
        Text(label, color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.labelSmall)
    }
}
