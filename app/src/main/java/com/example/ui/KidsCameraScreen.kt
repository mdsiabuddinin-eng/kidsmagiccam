package com.example.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.camera.CapturedPhotoResult
import com.example.camera.KidsCameraManager
import com.example.model.FilterType
import com.example.sound.KidsSoundManager
import com.example.ui.theme.SleekCoral
import com.example.ui.theme.SleekCoralDark
import com.example.ui.theme.SleekDarkBg
import com.example.ui.theme.SleekGlass
import com.example.ui.theme.SleekGlassBorder
import com.example.ui.theme.SleekSurface
import com.example.ui.theme.SleekYellow
import com.example.view.CameraOverlayView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun KidsCameraScreen(
    modifier: Modifier = Modifier,
    onPhotoSaved: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val isPreview = LocalInspectionMode.current

    // Permission state
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasCameraPermission = isGranted
        if (!isGranted) {
            Toast.makeText(
                context,
                "Camera permission is needed to play with magic filters!",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // Camera and Filter state
    var selectedFilter by remember { mutableStateOf(FilterType.ASTRONAUT) }
    var isFaceDetected by remember { mutableStateOf(false) }
    var detectedFaceCount by remember { mutableIntStateOf(0) }
    var isCapturing by remember { mutableStateOf(false) }
    var showFlash by remember { mutableStateOf(false) }
    var capturedPhotoResult by remember { mutableStateOf<CapturedPhotoResult?>(null) }
    var latestSavedThumbnail by remember { mutableStateOf<Bitmap?>(null) }
    var cameraManager by remember { mutableStateOf<KidsCameraManager?>(null) }
    var isSoundEnabled by remember { mutableStateOf(true) }

    // Shutter button press animation
    val captureInteractionSource = remember { MutableInteractionSource() }
    val isCapturePressed by captureInteractionSource.collectIsPressedAsState()
    val shutterScale by animateFloatAsState(
        targetValue = if (isCapturePressed || isCapturing) 0.90f else 1.0f,
        animationSpec = spring(dampingRatio = 0.4f, stiffness = 400f),
        label = "shutterScale"
    )

    // Camera switch rotation animation
    var flipRotationTarget by remember { mutableStateOf(0f) }
    val flipRotation by animateFloatAsState(
        targetValue = flipRotationTarget,
        animationSpec = tween(400, easing = FastOutSlowInEasing),
        label = "flipRotation"
    )

    // Pulse animation for Live Feed indicator dot
    val infiniteTransition = rememberInfiniteTransition(label = "pulseTransition")
    val liveDotAlpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "liveDotAlpha"
    )

    val facePillScale by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "facePillScale"
    )

    DisposableEffect(Unit) {
        onDispose {
            cameraManager?.shutdown()
            KidsSoundManager.release()
        }
    }

    if (!hasCameraPermission && !isPreview) {
        // Sleek Permission Request Screen
        PermissionRequestView(
            onRequestPermission = {
                permissionLauncher.launch(Manifest.permission.CAMERA)
            }
        )
    } else {
        // Main Screen layout with Sleek Interface Theme
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(SleekDarkBg)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Sleek Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Logo & Brand Name
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .shadow(8.dp, RoundedCornerShape(10.dp))
                            .background(
                                Brush.linearGradient(listOf(SleekCoral, SleekYellow)),
                                RoundedCornerShape(10.dp)
                            )
                    ) {
                        Text(
                            text = "✨",
                            fontSize = 14.sp
                        )
                    }

                    Row {
                        Text(
                            text = "MagicFace",
                            color = Color.White.copy(alpha = 0.95f),
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            letterSpacing = (-0.5).sp
                        )
                        Text(
                            text = "Cam",
                            color = SleekCoral,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            letterSpacing = (-0.5).sp
                        )
                    }
                }

                // Header Sound/Action Button
                IconButton(
                    onClick = {
                        isSoundEnabled = !isSoundEnabled
                        if (isSoundEnabled) {
                            KidsSoundManager.playFilterSwitch()
                        }
                    },
                    modifier = Modifier
                        .size(42.dp)
                        .background(SleekGlass, CircleShape)
                        .border(1.dp, SleekGlassBorder, CircleShape)
                ) {
                    Icon(
                        imageVector = if (isSoundEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                        contentDescription = "Toggle Sound",
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Central Rounded Viewport (Sleek 40dp rounded camera card)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(40.dp))
                    .background(SleekSurface)
                    .border(3.5.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(40.dp))
            ) {
                // CameraX Preview + ML Kit Overlay
                AndroidView(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(38.dp))
                        .testTag("camera_preview_view"),
                    factory = { ctx ->
                        val frameLayout = FrameLayout(ctx)
                        val previewView = PreviewView(ctx).apply {
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                            implementationMode = PreviewView.ImplementationMode.PERFORMANCE
                        }
                        val overlayView = CameraOverlayView(ctx).apply {
                            setFilter(selectedFilter)
                        }

                        frameLayout.addView(
                            previewView,
                            FrameLayout.LayoutParams(
                                FrameLayout.LayoutParams.MATCH_PARENT,
                                FrameLayout.LayoutParams.MATCH_PARENT
                            )
                        )
                        frameLayout.addView(
                            overlayView,
                            FrameLayout.LayoutParams(
                                FrameLayout.LayoutParams.MATCH_PARENT,
                                FrameLayout.LayoutParams.MATCH_PARENT
                            )
                        )

                        val manager = KidsCameraManager(
                            context = ctx,
                            lifecycleOwner = lifecycleOwner,
                            previewView = previewView,
                            overlayView = overlayView,
                            onFaceDetectedState = { detected, count ->
                                isFaceDetected = detected
                                detectedFaceCount = count
                            }
                        )
                        manager.startCamera()
                        cameraManager = manager
                        frameLayout
                    }
                )

                // Sleek Viewport Top Overlay Gradients
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent)
                            )
                        )
                )

                // Top Left: "● LIVE FEED" pill
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 18.dp, top = 18.dp)
                        .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(
                                    Color(0xFFFF334B).copy(alpha = liveDotAlpha),
                                    CircleShape
                                )
                        )
                        Text(
                            text = "LIVE FEED",
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.2.sp
                        )
                    }
                }

                // Top Right: Real-time Face Tracking Pill
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 18.dp, top = 18.dp)
                        .scale(if (isFaceDetected) facePillScale else 1.0f),
                    shape = RoundedCornerShape(20.dp),
                    color = if (isFaceDetected) Color(0xDD0D9488) else Color(0x9927272A),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (isFaceDetected) "🌟 $detectedFaceCount Face${if (detectedFaceCount > 1) "s" else ""}" else "👀 Find face",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }

                // Non-blocking quick shutter blink (transparent, no white screen freeze)
                androidx.compose.animation.AnimatedVisibility(
                    visible = showFlash,
                    enter = fadeIn(animationSpec = tween(40)),
                    exit = fadeOut(animationSpec = tween(120))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.White.copy(alpha = 0.25f))
                    )
                }
            }

            // Filter Carousel Section
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Horizontal Filter Carousel
                val scrollState = rememberScrollState()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(scrollState)
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterType.values().forEach { filter ->
                        val isSelected = selectedFilter == filter
                        SleekFilterBadge(
                            filter = filter,
                            isSelected = isSelected,
                            onClick = {
                                if (selectedFilter != filter) {
                                    if (isSoundEnabled) KidsSoundManager.playFilterSwitch()
                                    selectedFilter = filter
                                    cameraManager?.setFilter(filter)
                                }
                            }
                        )
                    }
                }

                // Active Filter Title Label
                Text(
                    text = selectedFilter.title.uppercase(),
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.5.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            // Footer Control Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 36.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left Button: Last Saved Photo Thumbnail / Gallery Icon
                IconButton(
                    onClick = {
                        capturedPhotoResult?.let {
                            // Re-open saved photo dialog
                            capturedPhotoResult = it
                        } ?: run {
                            Toast.makeText(context, "Snap a magic photo first! 📸", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .background(SleekGlass, CircleShape)
                        .border(1.dp, SleekGlassBorder, CircleShape)
                        .testTag("gallery_button")
                ) {
                    if (latestSavedThumbnail != null) {
                        Image(
                            bitmap = latestSavedThumbnail!!.asImageBitmap(),
                            contentDescription = "Last captured photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Collections,
                            contentDescription = "Gallery",
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                // Center Jumbo Shutter Button (Sleek layered design)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(86.dp)
                        .background(Color.White.copy(alpha = 0.15f), CircleShape)
                        .clickable(
                            interactionSource = captureInteractionSource,
                            indication = null,
                            enabled = !isCapturing
                        ) {
                            if (!isCapturing) {
                                isCapturing = true
                                showFlash = true
                                if (isSoundEnabled) KidsSoundManager.playShutterPop()

                                // Quick non-blocking shutter flash blink
                                scope.launch {
                                    delay(50)
                                    showFlash = false
                                }

                                scope.launch {
                                    val result = cameraManager?.captureMagicPhoto()
                                    isCapturing = false

                                    result?.onSuccess { photoResult ->
                                        capturedPhotoResult = photoResult
                                        latestSavedThumbnail = photoResult.thumbnail
                                        Toast.makeText(
                                            context,
                                            "✨ Magic Photo saved!",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        onPhotoSaved()
                                    }?.onFailure { error ->
                                        Toast.makeText(
                                            context,
                                            "Failed to capture: ${error.message}",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            }
                        }
                        .testTag("capture_button")
                ) {
                    // White concentric middle ring
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(72.dp)
                            .scale(shutterScale)
                            .background(Color.White, CircleShape)
                            .border(4.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                    ) {
                        // Inner gradient core button
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(56.dp)
                                .shadow(8.dp, CircleShape)
                                .background(
                                    Brush.linearGradient(listOf(SleekCoral, SleekCoralDark)),
                                    CircleShape
                                )
                        ) {
                            if (isCapturing) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    modifier = Modifier.size(26.dp),
                                    strokeWidth = 2.5.dp
                                )
                            }
                        }
                    }
                }

                // Right Button: Camera Flip Switch Button
                IconButton(
                    onClick = {
                        if (isSoundEnabled) KidsSoundManager.playCameraFlip()
                        flipRotationTarget += 180f
                        cameraManager?.switchCamera()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .background(SleekGlass, CircleShape)
                        .border(1.dp, SleekGlassBorder, CircleShape)
                        .testTag("switch_camera_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Cameraswitch,
                        contentDescription = "Switch Camera",
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier
                            .size(24.dp)
                            .rotate(flipRotation)
                    )
                }
            }

            // Photo Saved Popup / Share Dialog
            capturedPhotoResult?.let { result ->
                PhotoResultDialog(
                    result = result,
                    onDismiss = { capturedPhotoResult = null },
                    onShare = {
                        sharePhoto(context, result.uri)
                    }
                )
            }
        }
    }
}

@Composable
private fun SleekFilterBadge(
    filter: FilterType,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val badgeSize by animateFloatAsState(
        targetValue = if (isSelected) 74f else 54f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 300f),
        label = "filterBadgeSize"
    )

    val filterColor = Color(filter.badgeColor)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(badgeSize.dp)
            .clickable(onClick = onClick)
            .testTag("filter_${filter.id}")
            .then(
                if (isSelected) {
                    Modifier
                        .shadow(16.dp, CircleShape, spotColor = filterColor)
                        .background(
                            Brush.linearGradient(
                                listOf(filterColor, filterColor.copy(alpha = 0.8f), SleekYellow)
                            ),
                            CircleShape
                        )
                        .border(3.5.dp, Color.White, CircleShape)
                } else {
                    Modifier
                        .background(filterColor.copy(alpha = 0.18f), CircleShape)
                        .border(1.5.dp, filterColor.copy(alpha = 0.45f), CircleShape)
                }
            )
    ) {
        Text(
            text = filter.emoji,
            fontSize = if (isSelected) 34.sp else 24.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun PermissionRequestView(onRequestPermission: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SleekDarkBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(24.dp, RoundedCornerShape(32.dp)),
            shape = RoundedCornerShape(32.dp),
            colors = CardDefaults.cardColors(containerColor = SleekSurface),
            border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.1f))
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(80.dp)
                        .background(
                            Brush.linearGradient(listOf(SleekCoral, SleekYellow)),
                            RoundedCornerShape(24.dp)
                        )
                        .shadow(12.dp, RoundedCornerShape(24.dp))
                ) {
                    Text(
                        text = "🐰✨",
                        fontSize = 36.sp
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row {
                    Text(
                        text = "MagicFace",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White
                    )
                    Text(
                        text = "Cam",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        color = SleekCoral
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Unlock live interactive bunny ears, king crowns, monkey faces, and magic filters with fast facial tracking!",
                    fontSize = 14.sp,
                    color = Color.White.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp
                )

                Spacer(modifier = Modifier.height(28.dp))

                Button(
                    onClick = onRequestPermission,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SleekCoral
                    ),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .shadow(12.dp, RoundedCornerShape(18.dp), spotColor = SleekCoral)
                        .testTag("grant_permission_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Videocam,
                            contentDescription = null,
                            tint = Color.White
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Enable Magic Camera",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotoResultDialog(
    result: CapturedPhotoResult,
    onDismiss: () -> Unit,
    onShare: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .shadow(32.dp, RoundedCornerShape(32.dp)),
            shape = RoundedCornerShape(32.dp),
            colors = CardDefaults.cardColors(containerColor = SleekSurface),
            border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.15f))
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "✨ Photo Captured",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(32.dp)
                            .background(SleekGlass, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Image Preview Card with Sleek Rounded Frame
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp)
                        .border(2.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(24.dp)),
                    color = Color.Black
                ) {
                    Image(
                        bitmap = result.thumbnail.asImageBitmap(),
                        contentDescription = "Captured Magic Photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FilledTonalButton(
                        onClick = onShare,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = SleekGlass,
                            contentColor = Color.White
                        ),
                        border = BorderStroke(1.dp, SleekGlassBorder)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "Share", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .shadow(8.dp, RoundedCornerShape(18.dp), spotColor = SleekCoral),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SleekCoral
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoCamera,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "Snap More", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private fun sharePhoto(context: Context, uri: Uri) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/jpeg"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share Magic Cam Photo"))
}
