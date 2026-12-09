package com.khcloudfile.kdrive.ui.messages

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface as AndroidSurface
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.khcloudfile.kdrive.data.telegram.CallSessionState
import com.khcloudfile.kdrive.data.telegram.CallUiPhase
import com.khcloudfile.kdrive.ui.theme.LocalKDriveColors
import kotlinx.coroutines.delay

@Composable
fun CallOverlayScreen(
    callSession: CallSessionState,
    onAccept: () -> Unit,
    onEndCall: () -> Unit,
    onDismiss: () -> Unit,
    onOpenDialer: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val kColors = LocalKDriveColors.current

    var isMuted by remember { mutableStateOf(false) }
    var isSpeakerOn by remember { mutableStateOf(callSession.isVideo) }
    var useFrontCamera by remember { mutableStateOf(true) }
    var elapsedSec by remember { mutableLongStateOf(0L) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        result[Manifest.permission.CAMERA]?.let { hasCameraPermission = it }
        result[Manifest.permission.RECORD_AUDIO]?.let { hasMicPermission = it }
    }

    LaunchedEffect(callSession.isVideo) {
        val needed = buildList {
            if (!hasMicPermission) add(Manifest.permission.RECORD_AUDIO)
            if (callSession.isVideo && !hasCameraPermission) add(Manifest.permission.CAMERA)
        }
        if (needed.isNotEmpty()) {
            permissionsLauncher.launch(needed.toTypedArray())
        }
    }

    val audioManager = remember {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    DisposableEffect(isSpeakerOn, isMuted) {
        runCatching {
            audioManager?.mode = AudioManager.MODE_IN_COMMUNICATION
            @Suppress("DEPRECATION")
            audioManager?.isSpeakerphoneOn = isSpeakerOn
            audioManager?.isMicrophoneMute = isMuted
        }
        onDispose { }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                audioManager?.mode = AudioManager.MODE_NORMAL
                @Suppress("DEPRECATION")
                audioManager?.isSpeakerphoneOn = false
                audioManager?.isMicrophoneMute = false
            }
        }
    }

    LaunchedEffect(callSession.phase, callSession.connectedAtMs) {
        if (callSession.phase == CallUiPhase.CONNECTED && callSession.connectedAtMs > 0L) {
            while (true) {
                elapsedSec = ((System.currentTimeMillis() - callSession.connectedAtMs) / 1000L).coerceAtLeast(0L)
                delay(1_000L)
            }
        }
    }

    BackHandler(onBack = onEndCall)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0A1424), Color(0xFF0F2138), Color(0xFF080D16))
                )
            )
    ) {
        // Video preview background when Video Call + Camera permission granted
        if (callSession.isVideo && hasCameraPermission) {
            CameraPreviewSurface(
                useFrontCamera = useFrontCamera,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f))
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top badge + Emoji SAS
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White.copy(alpha = 0.12f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (callSession.isVideo) Icons.Rounded.Videocam else Icons.Rounded.Call,
                        contentDescription = null,
                        tint = kColors.telegramAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (callSession.isVideo) "Telegram Video Call" else "Telegram Voice Call",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                }
            }

            if (callSession.emojis.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = callSession.emojis.joinToString("  "),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.weight(0.6f))

            // Contact Avatar & Status
            if (!callSession.isVideo || !hasCameraPermission) {
                Box(
                    modifier = Modifier
                        .size(124.dp)
                        .clip(CircleShape)
                        .border(2.dp, kColors.telegramAccent.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    ChatAvatar(
                        title = callSession.peerName,
                        avatarPath = callSession.peerAvatarPath,
                        chatId = callSession.peerUserId,
                        sizeDp = 114
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))
            }

            Text(
                text = callSession.peerName,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            val statusText = if (callSession.phase == CallUiPhase.CONNECTED) {
                val mins = elapsedSec / 60
                val secs = elapsedSec % 60
                "%02d:%02d · ${callSession.statusLabel}".format(mins, secs)
            } else {
                callSession.statusLabel
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.8f),
                textAlign = TextAlign.Center
            )

            callSession.errorMessage?.let { err ->
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFFCA5A5),
                    textAlign = TextAlign.Center
                )
            }

            if (callSession.phase == CallUiPhase.CONNECTED) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White.copy(alpha = 0.1f)
                ) {
                    Text(
                        text = "TDLib call signaling active · End-to-end VoIP audio requires native WebRTC/tgcalls",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            if (callSession.peerPhoneNumber.isNotBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                TextButton(onClick = { onOpenDialer(callSession.peerPhoneNumber) }) {
                    Icon(
                        imageVector = Icons.Rounded.Dialpad,
                        contentDescription = null,
                        tint = kColors.telegramAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Call via Phone Dialer (+${callSession.peerPhoneNumber})",
                        color = kColors.telegramAccent
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Controls Row
            when (callSession.phase) {
                CallUiPhase.INCOMING_RINGING -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CallCircleButton(
                            icon = Icons.Rounded.CallEnd,
                            label = "Decline",
                            bgColor = Color(0xFFDC2626),
                            onClick = onEndCall,
                            testTag = "call_decline_btn"
                        )
                        CallCircleButton(
                            icon = Icons.Rounded.Call,
                            label = "Accept",
                            bgColor = kColors.onlineGreen,
                            onClick = onAccept,
                            testTag = "call_accept_btn"
                        )
                    }
                }
                CallUiPhase.ENDED -> {
                    CallCircleButton(
                        icon = Icons.Rounded.CallEnd,
                        label = "Close",
                        bgColor = Color.White.copy(alpha = 0.18f),
                        onClick = onDismiss,
                        testTag = "call_close_btn"
                    )
                }
                else -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CallCircleButton(
                            icon = if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            label = if (isMuted) "Unmute" else "Mute",
                            bgColor = if (isMuted) Color.White else Color.White.copy(alpha = 0.18f),
                            iconTint = if (isMuted) Color.Black else Color.White,
                            onClick = { isMuted = !isMuted }
                        )
                        CallCircleButton(
                            icon = Icons.Rounded.VolumeUp,
                            label = "Speaker",
                            bgColor = if (isSpeakerOn) Color.White else Color.White.copy(alpha = 0.18f),
                            iconTint = if (isSpeakerOn) Color.Black else Color.White,
                            onClick = { isSpeakerOn = !isSpeakerOn }
                        )
                        if (callSession.isVideo) {
                            CallCircleButton(
                                icon = Icons.Rounded.Cameraswitch,
                                label = "Flip",
                                bgColor = Color.White.copy(alpha = 0.18f),
                                onClick = { useFrontCamera = !useFrontCamera },
                                testTag = "call_switch_camera_btn"
                            )
                        }
                        CallCircleButton(
                            icon = Icons.Rounded.CallEnd,
                            label = "End",
                            bgColor = Color(0xFFDC2626),
                            onClick = onEndCall,
                            testTag = "call_end_btn"
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

@Composable
private fun CallCircleButton(
    icon: ImageVector,
    label: String,
    bgColor: Color,
    iconTint: Color = Color.White,
    onClick: () -> Unit,
    testTag: String? = null
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(bgColor)
                .clickable(onClick = onClick)
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconTint,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.85f)
        )
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun CameraPreviewSurface(
    useFrontCamera: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val textureView = remember { TextureView(context) }

    DisposableEffect(useFrontCamera) {
        val thread = HandlerThread("KDriveCallCamera").apply { start() }
        val handler = Handler(thread.looper)
        var cameraDevice: CameraDevice? = null
        var captureSession: CameraCaptureSession? = null

        fun openCameraIfReady(surfaceTexture: SurfaceTexture) {
            val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
            val targetFacing = if (useFrontCamera) {
                CameraCharacteristics.LENS_FACING_FRONT
            } else {
                CameraCharacteristics.LENS_FACING_BACK
            }
            val camId = manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.LENS_FACING) == targetFacing
            } ?: manager.cameraIdList.firstOrNull() ?: return

            runCatching {
                manager.openCamera(
                    camId,
                    object : CameraDevice.StateCallback() {
                        override fun onOpened(camera: CameraDevice) {
                            cameraDevice = camera
                            val previewSurface = AndroidSurface(surfaceTexture)
                            val request = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                                addTarget(previewSurface)
                            }
                            @Suppress("DEPRECATION")
                            camera.createCaptureSession(
                                listOf(previewSurface),
                                object : CameraCaptureSession.StateCallback() {
                                    override fun onConfigured(session: CameraCaptureSession) {
                                        captureSession = session
                                        runCatching { session.setRepeatingRequest(request.build(), null, handler) }
                                    }

                                    override fun onConfigureFailed(session: CameraCaptureSession) = Unit
                                },
                                handler
                            )
                        }

                        override fun onDisconnected(camera: CameraDevice) {
                            camera.close()
                        }

                        override fun onError(camera: CameraDevice, error: Int) {
                            camera.close()
                        }
                    },
                    handler
                )
            }
        }

        if (textureView.isAvailable && textureView.surfaceTexture != null) {
            openCameraIfReady(textureView.surfaceTexture!!)
        } else {
            textureView.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                    openCameraIfReady(surface)
                }

                override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) = Unit
                override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean = true
                override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
            }
        }

        onDispose {
            runCatching { captureSession?.close() }
            runCatching { cameraDevice?.close() }
            thread.quitSafely()
        }
    }

    AndroidView(
        factory = { textureView },
        modifier = modifier
    )
}
