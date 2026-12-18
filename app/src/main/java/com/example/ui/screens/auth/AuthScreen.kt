package com.example.ui.screens.auth

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import android.content.pm.PackageManager
import android.os.Build
import androidx.credentials.exceptions.GetCredentialCustomException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.data.repository.SocialFeedRepository
import com.example.ui.components.GlassCard
import com.example.ui.theme.LocalNexoraMotion
import com.example.ui.theme.NexoraCardBackground
import com.example.ui.theme.NexoraErrorRed
import com.example.ui.theme.NexoraMainBackground
import com.example.ui.theme.NexoraNeonPurpleGlow
import com.example.ui.theme.NexoraPurpleHighlight
import com.example.ui.theme.NexoraPurplePrimary
import com.example.ui.theme.NexoraSuccessGreen
import com.example.ui.theme.NexoraTextMuted
import com.example.ui.theme.NexoraTextSecondary
import com.example.ui.theme.NexoraTextWhite
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val TAG = "AuthScreen"

private data class LiveFeatureHighlight(
    val icon: ImageVector,
    val badge: String,
    val headline: String,
    val accent: Color
)

private data class StarParticle(
    val xFraction: Float,
    val yFraction: Float,
    val radius: Float,
    val speed: Float,
    val phase: Float,
    val color: Color
)

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var visible by remember { mutableStateOf(false) }
    var tickerIndex by remember { mutableIntStateOf(0) }

    // Top-level intent: false = Returning User Login, true = New User Register (Phone OTP or Google)
    var isRegisterMode by remember { mutableStateOf(false) }

    // Sub-method: false = Google / Gmail, true = Phone Number / OTP
    var usePhoneOtpMode by remember { mutableStateOf(false) }
    var selectedCountry by remember { mutableStateOf(CountryDialCodes.all.first()) }
    var showCountryPicker by remember { mutableStateOf(false) }
    var phoneLocalInput by remember { mutableStateOf("") }
    var loginEmailInput by remember { mutableStateOf("") }
    var loginPasswordInput by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var otpInput by remember { mutableStateOf("") }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var resendToken by remember { mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null) }
    var resendSecondsRemaining by remember { mutableIntStateOf(0) }

    // Forgot Password dialog state
    var showForgotDialog by remember { mutableStateOf(false) }
    var resetUsePhone by remember { mutableStateOf(true) }
    var resetIdentifier by remember { mutableStateOf("") }
    var resetVerId by remember { mutableStateOf<String?>(null) }
    var resetOtpInput by remember { mutableStateOf("") }
    var resetNewPassword by remember { mutableStateOf("") }
    var resetVerifiedPending by remember { mutableStateOf(false) }
    var resetStatusMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(resendSecondsRemaining) {
        if (resendSecondsRemaining > 0) {
            delay(1000L)
            resendSecondsRemaining -= 1
        }
    }

    val highlights = remember {
        listOf(
            LiveFeatureHighlight(
                Icons.Default.AutoAwesome,
                "RICKY AI • ULTRA FAST",
                "Smart coaching in Discipline, Quotes, Health, Study & Feelings",
                Color(0xFFC084FC)
            ),
            LiveFeatureHighlight(
                Icons.Default.DirectionsRun,
                "24/7 STEP TELEMETRY",
                "Accurate background pedometer & live home-screen widget",
                Color(0xFF34D399)
            ),
            LiveFeatureHighlight(
                Icons.Default.PhotoCamera,
                "FOOD AI CAMERA",
                "Scan any meal with CameraX for calories, vitamins & protein",
                Color(0xFF38BDF8)
            ),
            LiveFeatureHighlight(
                Icons.Default.MusicNote,
                "CUSTOM ALARMS",
                "Wake up to 4 built-in studio chimes or your own local music",
                Color(0xFFFBBF24)
            )
        )
    }

    LaunchedEffect(Unit) {
        visible = true
        while (true) {
            delay(2800L)
            tickerIndex = (tickerIndex + 1) % highlights.size
        }
    }

    val motion = LocalNexoraMotion.current
    val animateOrbs = motion.shouldAnimateContinuousOrbs

    val infiniteTransition = rememberInfiniteTransition(label = "auth_live_bg")
    val cosmicPhase by if (animateOrbs) {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "cosmic_phase"
        )
    } else {
        remember { mutableStateOf(0.5f) }
    }
    val orbitRotation by if (animateOrbs) {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 9000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "orbit_rotation"
        )
    } else {
        remember { mutableStateOf(0f) }
    }
    val emblemFloat by if (animateOrbs && !motion.isLowEndDevice) {
        infiniteTransition.animateFloat(
            initialValue = -6f,
            targetValue = 6f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "emblem_float"
        )
    } else {
        remember { mutableStateOf(0f) }
    }
    val shimmerOffset by if (animateOrbs && !motion.isLowEndDevice) {
        infiniteTransition.animateFloat(
            initialValue = -0.4f,
            targetValue = 1.4f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "button_shimmer"
        )
    } else {
        remember { mutableStateOf(0.5f) }
    }

    val particleLimit = motion.maxParticles
    val particles = remember(particleLimit) {
        val colors = listOf(
            Color(0xFFA855F7),
            Color(0xFF38BDF8),
            Color(0xFFE879F9),
            Color(0xFF818CF8)
        )
        List(particleLimit) { i ->
            StarParticle(
                xFraction = ((i * 41) % 100) / 100f,
                yFraction = ((i * 59 + 17) % 100) / 100f,
                radius = 2f + (i % 3) * 1.3f,
                speed = 0.6f + (i % 4) * 0.25f,
                phase = (i * 0.9f),
                color = colors[i % colors.size]
            )
        }
    }

    // Cached gradient brushes so 60fps frames allocate ZERO Shader/Brush objects on Android 8+ GPUs
    val outerSweepBrush = remember {
        Brush.sweepGradient(
            listOf(Color.Transparent, NexoraNeonPurpleGlow, NexoraPurpleHighlight, Color.Transparent)
        )
    }
    val innerSweepBrush = remember {
        Brush.sweepGradient(
            listOf(Color(0xFF38BDF8), Color.Transparent, NexoraPurplePrimary, Color.Transparent)
        )
    }
    val logoGlowBrush = remember {
        Brush.radialGradient(
            listOf(NexoraNeonPurpleGlow.copy(alpha = 0.5f), Color(0xFF1E103C))
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF070512), Color(0xFF140B2D), Color(0xFF090616))
                )
            )
    ) {
        val isCompactPhone = maxHeight < 680.dp || maxWidth < 360.dp
        val emblemBoxSize = if (isCompactPhone) 104.dp else 132.dp
        val innerRingSize = if (isCompactPhone) 84.dp else 106.dp
        val logoCircleSize = if (isCompactPhone) 70.dp else 88.dp
        val logoImgSize = if (isCompactPhone) 58.dp else 72.dp
        val titleSize = if (isCompactPhone) 28.sp else 36.sp

        // Hardware-layered Aurora Orbs (drawWithCache + graphicsLayer translation = 0 per-frame allocation)
        Box(
            modifier = Modifier
                .size(if (isCompactPhone) 240.dp else 320.dp)
                .graphicsLayer {
                    translationX = size.width * (0.05f + 0.14f * cos(cosmicPhase))
                    translationY = size.height * (0.04f + 0.08f * sin(cosmicPhase))
                }
                .drawWithCache {
                    val orbBrush = Brush.radialGradient(
                        colors = listOf(Color(0x527C3AED), Color.Transparent),
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = size.width / 2f
                    )
                    onDrawBehind {
                        drawCircle(brush = orbBrush)
                    }
                }
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(if (isCompactPhone) 220.dp else 300.dp)
                .graphicsLayer {
                    translationX = size.width * (-0.05f + 0.12f * sin(cosmicPhase * 0.8f))
                    translationY = size.height * (-0.04f + 0.10f * cos(cosmicPhase * 0.9f))
                }
                .drawWithCache {
                    val orbBrush = Brush.radialGradient(
                        colors = listOf(Color(0x400EA5E9), Color.Transparent),
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = size.width / 2f
                    )
                    onDrawBehind {
                        drawCircle(brush = orbBrush)
                    }
                }
        )

        if (particles.isNotEmpty()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                particles.forEach { p ->
                    val yOffset = ((p.yFraction - (cosmicPhase / (2f * PI.toFloat())) * p.speed) % 1f + 1f) % 1f
                    val xWobble = p.xFraction + 0.02f * sin(cosmicPhase * 2f + p.phase)
                    val alpha = 0.25f + 0.42f * (0.5f + 0.5f * sin(cosmicPhase * 3f + p.phase))
                    drawCircle(
                        color = p.color.copy(alpha = alpha),
                        radius = p.radius,
                        center = Offset(xWobble * w, yOffset * h)
                    )
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (isCompactPhone) 16.dp else 24.dp, vertical = if (isCompactPhone) 12.dp else 20.dp)
                .widthIn(max = 520.dp)
                .align(Alignment.Center)
        ) {
            // Live Status Pill
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(if (motion.reduceAnimations) 0 else 450)) +
                    slideInVertically(tween(if (motion.reduceAnimations) 0 else 450)) { -20 }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(NexoraPurplePrimary.copy(alpha = 0.18f))
                        .border(1.dp, NexoraPurpleHighlight.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(NexoraSuccessGreen)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "NEXT-GEN AI LIFE OS",
                        color = NexoraPurpleHighlight,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (isCompactPhone) 10.dp else 18.dp))

            // Levitating Emblem with GPU-Rotated Cached Orbital Rings
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(emblemBoxSize)
                    .graphicsLayer { translationY = emblemFloat }
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { rotationZ = orbitRotation }
                ) {
                    val stroke = 3.dp.toPx()
                    drawArc(
                        brush = outerSweepBrush,
                        startAngle = 0f,
                        sweepAngle = 220f,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(innerRingSize)
                        .graphicsLayer { rotationZ = -orbitRotation * 1.4f }
                        .border(
                            width = 1.5.dp,
                            brush = innerSweepBrush,
                            shape = CircleShape
                        )
                )

                Box(
                    modifier = Modifier
                        .size(logoCircleSize)
                        .clip(CircleShape)
                        .background(logoGlowBrush),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_nexora_logo_pro),
                        contentDescription = "NEXORA Logo",
                        modifier = Modifier
                            .size(logoImgSize)
                            .clip(CircleShape)
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (isCompactPhone) 10.dp else 14.dp))

            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(if (motion.reduceAnimations) 0 else 550)) +
                    slideInVertically(tween(if (motion.reduceAnimations) 0 else 550)) { 24 }
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "NEXORA",
                        color = NexoraTextWhite,
                        fontSize = titleSize,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 3.sp
                    )
                    Text(
                        text = "Habit, Health & Discipline Studio",
                        color = NexoraPurpleHighlight,
                        fontSize = if (isCompactPhone) 13.sp else 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Live Rotating Spotlight Feature Card
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = highlights[tickerIndex].accent.copy(alpha = 0.45f)
            ) {
                AnimatedContent(
                    targetState = highlights[tickerIndex],
                    transitionSpec = {
                        (fadeIn(tween(350)) + slideInVertically { it / 3 }) togetherWith fadeOut(tween(250))
                    },
                    label = "live_feature_ticker"
                ) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(item.accent.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.badge,
                                tint = item.accent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.badge,
                                color = item.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                            Text(
                                text = item.headline,
                                color = NexoraTextWhite,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Value props card
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(800)) + slideInVertically(tween(800)) { 36 }
            ) {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        FeatureRow(text = "24/7 Background Step Counter & Live Home Widget")
                        FeatureRow(text = "Ultra-Fast RICKY AI (Discipline, Study, Health & Feelings)")
                        FeatureRow(text = "CameraX Food Nutrition Analyzer & Calorie Tracking")
                        FeatureRow(text = "Custom Music Alarms, Pomodoro & Cloud Sync")
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Top Account Mode Selector: New User Register vs Returning User Login
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF130E24))
                    .border(1.dp, NexoraPurpleHighlight.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    onClick = {
                        isRegisterMode = false
                        errorMessage = null
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = if (!isRegisterMode) NexoraPurplePrimary else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("auth_returning_login_tab")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Returning Login",
                            color = NexoraTextWhite,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Surface(
                    onClick = {
                        isRegisterMode = true
                        errorMessage = null
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isRegisterMode) NexoraPurplePrimary else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("auth_new_register_tab")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "New User • Register",
                            color = NexoraTextWhite,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Switcher between Gmail / Google and Phone Number / OTP
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF1A1230))
                    .border(1.dp, NexoraPurplePrimary.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    onClick = {
                        usePhoneOtpMode = false
                        errorMessage = null
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = if (!usePhoneOtpMode) NexoraPurplePrimary.copy(alpha = 0.85f) else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("auth_mode_google_tab")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (isRegisterMode) "Google Sign-Up" else "Gmail + Password",
                            color = NexoraTextWhite,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Surface(
                    onClick = {
                        usePhoneOtpMode = true
                        errorMessage = null
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = if (usePhoneOtpMode) NexoraPurplePrimary.copy(alpha = 0.85f) else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("auth_mode_phone_tab")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (isRegisterMode) "Phone OTP (New ID)" else "Number + Password",
                            color = NexoraTextWhite,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (!isRegisterMode && !usePhoneOtpMode) {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = NexoraPurpleHighlight.copy(alpha = 0.4f)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Sign In With Your Registered Gmail",
                            color = NexoraTextWhite,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedTextField(
                            value = loginEmailInput,
                            onValueChange = { loginEmailInput = it },
                            label = { Text("Registered Gmail") },
                            placeholder = { Text("you@gmail.com") },
                            leadingIcon = { Icon(Icons.Default.Email, contentDescription = null, tint = NexoraPurpleHighlight) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("login_email_input"),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NexoraPurplePrimary,
                                unfocusedBorderColor = NexoraPurplePrimary.copy(alpha = 0.4f),
                                focusedTextColor = NexoraTextWhite,
                                unfocusedTextColor = NexoraTextWhite
                            )
                        )
                        OutlinedTextField(
                            value = loginPasswordInput,
                            onValueChange = { loginPasswordInput = it },
                            label = { Text("Password") },
                            leadingIcon = { Icon(Icons.Default.Key, contentDescription = null, tint = NexoraPurpleHighlight) },
                            trailingIcon = {
                                IconButton(onClick = { showPassword = !showPassword }) {
                                    Icon(
                                        imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "Toggle password",
                                        tint = NexoraTextSecondary
                                    )
                                }
                            },
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("login_password_input"),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NexoraPurplePrimary,
                                unfocusedBorderColor = NexoraPurplePrimary.copy(alpha = 0.4f),
                                focusedTextColor = NexoraTextWhite,
                                unfocusedTextColor = NexoraTextWhite
                            )
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = {
                                    resetUsePhone = false
                                    resetIdentifier = loginEmailInput
                                    resetStatusMsg = null
                                    showForgotDialog = true
                                },
                                modifier = Modifier.testTag("forgot_password_button")
                            ) {
                                Text("Forgot Password?", color = NexoraPurpleHighlight, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            if (usePhoneOtpMode) {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = NexoraPurpleHighlight.copy(alpha = 0.45f)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = when {
                                verificationId != null -> "Enter 6-Digit SMS Code"
                                isRegisterMode -> "New User • Register via Phone OTP"
                                else -> "Returning Login • Phone & Password"
                            },
                            color = NexoraTextWhite,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (verificationId == null) {
                                if (isRegisterMode) {
                                    "First-time OTP verification creates your ID. Next, pick username, profile pic & password."
                                } else {
                                    "Enter your registered phone number & password to verify and sign in."
                                }
                            } else {
                                "Code sent to ${PhoneAuthHelper.formatE164(selectedCountry.dialCode, phoneLocalInput)}"
                            },
                            color = NexoraTextSecondary,
                            fontSize = 12.sp
                        )

                        if (verificationId == null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = { showCountryPicker = true },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .height(54.dp)
                                        .testTag("country_code_picker_button")
                                ) {
                                    Text(
                                        text = "${selectedCountry.flag} ${selectedCountry.dialCode}",
                                        color = NexoraTextWhite,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = "Select country",
                                        tint = NexoraPurpleHighlight
                                    )
                                }

                                OutlinedTextField(
                                    value = phoneLocalInput,
                                    onValueChange = { phoneLocalInput = it.filter { ch -> ch.isDigit() } },
                                    label = { Text("Phone Number") },
                                    placeholder = { Text("98XXXXXXXX") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("phone_number_input"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = NexoraPurplePrimary,
                                        unfocusedBorderColor = NexoraPurplePrimary.copy(alpha = 0.4f),
                                        focusedTextColor = NexoraTextWhite,
                                        unfocusedTextColor = NexoraTextWhite,
                                        focusedLabelColor = NexoraPurpleHighlight,
                                        unfocusedLabelColor = NexoraTextSecondary
                                    )
                                )
                            }

                            if (!isRegisterMode) {
                                OutlinedTextField(
                                    value = loginPasswordInput,
                                    onValueChange = { loginPasswordInput = it },
                                    label = { Text("Account Password") },
                                    leadingIcon = { Icon(Icons.Default.Key, contentDescription = null, tint = NexoraPurpleHighlight) },
                                    trailingIcon = {
                                        IconButton(onClick = { showPassword = !showPassword }) {
                                            Icon(
                                                imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                contentDescription = "Toggle password",
                                                tint = NexoraTextSecondary
                                            )
                                        }
                                    },
                                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("login_phone_password_input"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = NexoraPurplePrimary,
                                        unfocusedBorderColor = NexoraPurplePrimary.copy(alpha = 0.4f),
                                        focusedTextColor = NexoraTextWhite,
                                        unfocusedTextColor = NexoraTextWhite
                                    )
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = {
                                            resetUsePhone = true
                                            resetIdentifier = phoneLocalInput
                                            resetStatusMsg = null
                                            showForgotDialog = true
                                        },
                                        modifier = Modifier.testTag("forgot_password_phone_button")
                                    ) {
                                        Text("Forgot Password?", color = NexoraPurpleHighlight, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    val activity = context.findActivity()
                                    if (activity == null) {
                                        errorMessage = "Activity unavailable for OTP verification."
                                        return@Button
                                    }
                                    if (!PhoneAuthHelper.isValidPhoneDigits(phoneLocalInput)) {
                                        errorMessage = "Please enter a valid 7-14 digit phone number."
                                        return@Button
                                    }
                                    val e164 = PhoneAuthHelper.formatE164(selectedCountry.dialCode, phoneLocalInput)
                                    if (!isRegisterMode && loginPasswordInput.isNotBlank()) {
                                        val passCheck = PhoneAuthHelper.verifyStoredPassword(context, e164, loginPasswordInput)
                                        if (passCheck == false) {
                                            errorMessage = "Incorrect password for $e164. Tap 'Forgot Password?' to reset via OTP."
                                            return@Button
                                        }
                                    } else if (!isRegisterMode && loginPasswordInput.isBlank()) {
                                        errorMessage = "Enter your password or tap Forgot Password? to reset via OTP."
                                        return@Button
                                    }
                                    isLoading = true
                                    errorMessage = null
                                    PhoneAuthHelper.sendOtpCode(
                                        activity = activity,
                                        e164PhoneNumber = e164,
                                        resendToken = resendToken,
                                        onAutoVerified = { user ->
                                            if (user != null && loginPasswordInput.isNotBlank()) {
                                                PhoneAuthHelper.saveAccountCredentialsLocally(context, user.uid, user.email.orEmpty(), e164, loginPasswordInput)
                                            }
                                            isLoading = false
                                            onAuthSuccess()
                                        },
                                        onCodeSent = { verId, token ->
                                            isLoading = false
                                            verificationId = verId
                                            resendToken = token
                                            resendSecondsRemaining = 60
                                        },
                                        onError = { err ->
                                            isLoading = false
                                            errorMessage = err
                                        }
                                    )
                                },
                                enabled = !isLoading,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("send_otp_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = NexoraPurplePrimary)
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = NexoraTextWhite, strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        if (isRegisterMode) "Send New-User OTP" else "Verify & Login via SMS",
                                        fontWeight = FontWeight.Bold,
                                        color = NexoraTextWhite
                                    )
                                }
                            }
                        } else {
                            OutlinedTextField(
                                value = otpInput,
                                onValueChange = { if (it.length <= 6) otpInput = it.filter { ch -> ch.isDigit() } },
                                label = { Text("6-Digit OTP Code") },
                                placeholder = { Text("123456") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("otp_code_input"),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = NexoraPurplePrimary,
                                    unfocusedBorderColor = NexoraPurplePrimary.copy(alpha = 0.4f),
                                    focusedTextColor = NexoraTextWhite,
                                    unfocusedTextColor = NexoraTextWhite
                                )
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TextButton(
                                    enabled = !isLoading && resendSecondsRemaining == 0,
                                    onClick = {
                                        val activity = context.findActivity() ?: return@TextButton
                                        isLoading = true
                                        errorMessage = null
                                        val e164 = PhoneAuthHelper.formatE164(selectedCountry.dialCode, phoneLocalInput)
                                        PhoneAuthHelper.sendOtpCode(
                                            activity = activity,
                                            e164PhoneNumber = e164,
                                            resendToken = resendToken,
                                            onAutoVerified = {
                                                isLoading = false
                                                onAuthSuccess()
                                            },
                                            onCodeSent = { verId, token ->
                                                isLoading = false
                                                verificationId = verId
                                                resendToken = token
                                                resendSecondsRemaining = 60
                                            },
                                            onError = { err ->
                                                isLoading = false
                                                errorMessage = err
                                            }
                                        )
                                    },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text(
                                        text = if (resendSecondsRemaining > 0) "Resend (${resendSecondsRemaining}s)" else "Resend OTP",
                                        color = NexoraPurpleHighlight,
                                        fontSize = 12.sp
                                    )
                                }

                                Button(
                                    onClick = {
                                        val verId = verificationId ?: return@Button
                                        if (otpInput.length < 6) {
                                            errorMessage = "Enter the 6-digit SMS code."
                                            return@Button
                                        }
                                        isLoading = true
                                        errorMessage = null
                                        val e164 = PhoneAuthHelper.formatE164(selectedCountry.dialCode, phoneLocalInput)
                                        coroutineScope.launch {
                                            PhoneAuthHelper.verifyOtpCode(verId, otpInput)
                                                .onSuccess { user ->
                                                    if (user != null && loginPasswordInput.isNotBlank()) {
                                                        PhoneAuthHelper.saveAccountCredentialsLocally(
                                                            context,
                                                            user.uid,
                                                            user.email.orEmpty(),
                                                            e164,
                                                            loginPasswordInput
                                                        )
                                                    }
                                                    isLoading = false
                                                    onAuthSuccess()
                                                }
                                                .onFailure { err ->
                                                    isLoading = false
                                                    errorMessage = err.localizedMessage ?: "Invalid verification code."
                                                }
                                        }
                                    },
                                    enabled = !isLoading && otpInput.length == 6,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("verify_otp_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = NexoraPurplePrimary)
                                ) {
                                    Text("Verify & Continue", fontWeight = FontWeight.Bold, color = NexoraTextWhite)
                                }
                            }

                            TextButton(
                                onClick = {
                                    verificationId = null
                                    otpInput = ""
                                    errorMessage = null
                                },
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            ) {
                                Text("Change Phone Number", color = NexoraTextSecondary, fontSize = 12.sp)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
            }

            if (errorMessage != null) {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_error_banner"),
                    borderColor = NexoraErrorRed.copy(alpha = 0.7f)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = errorMessage ?: "",
                            color = NexoraErrorRed,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Start
                        )
                        if (!usePhoneOtpMode) {
                            OutlinedButton(
                                onClick = {
                                    isLoading = true
                                    errorMessage = null
                                    onGoogleIdPickerClicked(
                                        context = context,
                                        credentialManager = credentialManager,
                                        onAuthSuccess = {
                                            isLoading = false
                                            onAuthSuccess()
                                        },
                                        onAuthError = { err ->
                                            isLoading = false
                                            errorMessage = err
                                        },
                                        scope = coroutineScope
                                    )
                                },
                                enabled = !isLoading,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("google_quick_picker_fallback_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = "Try Quick Google Account Picker",
                                    color = NexoraPurpleHighlight,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            // Always keep Google Sign-In accessible (checks entered password in Gmail+Password mode when saved locally)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                NexoraPurplePrimary,
                                NexoraNeonPurpleGlow,
                                NexoraPurplePrimary
                            ),
                            start = Offset(shimmerOffset * 600f - 200f, 0f),
                            end = Offset(shimmerOffset * 600f + 200f, 200f)
                        )
                    )
            ) {
                Button(
                    onClick = {
                        if (!isRegisterMode && !usePhoneOtpMode && loginEmailInput.isNotBlank() && loginPasswordInput.isNotBlank()) {
                            val check = PhoneAuthHelper.verifyStoredPassword(context, loginEmailInput, loginPasswordInput)
                            if (check == false) {
                                errorMessage = "Incorrect password for ${loginEmailInput.trim()}. Tap 'Forgot Password?' to reset."
                                return@Button
                            }
                        }
                        isLoading = true
                        errorMessage = null
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                val u = Firebase.auth.currentUser
                                if (u != null && loginPasswordInput.isNotBlank()) {
                                    PhoneAuthHelper.saveAccountCredentialsLocally(
                                        context = context,
                                        uid = u.uid,
                                        email = u.email ?: loginEmailInput,
                                        phoneE164 = u.phoneNumber.orEmpty(),
                                        rawPassword = loginPasswordInput
                                    )
                                }
                                isLoading = false
                                onAuthSuccess()
                            },
                            onAuthError = { err ->
                                isLoading = false
                                errorMessage = err
                            },
                            scope = coroutineScope,
                            onAuthCancelled = {
                                isLoading = false
                                if (errorMessage == null) {
                                    errorMessage = "Google Sign-In was cancelled or blocked by Play Services. Tap again or use Quick Google Account Picker."
                                }
                            }
                        )
                    },
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("google_sign_in_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent,
                        disabledContainerColor = NexoraCardBackground
                    )
                ) {
                    if (isLoading && !usePhoneOtpMode) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = NexoraTextWhite,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = NexoraTextWhite
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = when {
                                    isRegisterMode -> "Sign Up with Google"
                                    !usePhoneOtpMode -> "Login with Gmail & Google"
                                    else -> "Or Sign in with Google"
                                },
                                color = NexoraTextWhite,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Secured with Firebase Auth, Phone OTP & Credential Manager",
                color = NexoraTextMuted,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
        }
    }

    if (showForgotDialog) {
        val socialRepo = remember(context) { SocialFeedRepository(context) }
        AlertDialog(
            onDismissRequest = {
                showForgotDialog = false
                resetVerId = null
                resetOtpInput = ""
                resetNewPassword = ""
                resetVerifiedPending = false
            },
            title = { Text("Reset NEXORA Password", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (!resetVerifiedPending) {
                            "Verify your identity via Phone SMS OTP or Google Account, then choose a new password."
                        } else {
                            "Identity verified! Set your new NEXORA password below."
                        },
                        fontSize = 12.sp,
                        color = NexoraTextSecondary
                    )

                    if (!resetVerifiedPending) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { resetUsePhone = true; resetStatusMsg = null },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Phone OTP", fontWeight = if (resetUsePhone) FontWeight.Bold else FontWeight.Normal)
                            }
                            OutlinedButton(
                                onClick = { resetUsePhone = false; resetStatusMsg = null },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Gmail Verify", fontWeight = if (!resetUsePhone) FontWeight.Bold else FontWeight.Normal)
                            }
                        }

                        if (resetUsePhone) {
                            OutlinedTextField(
                                value = resetIdentifier,
                                onValueChange = { resetIdentifier = it.filter { ch -> ch.isDigit() } },
                                label = { Text("Phone (${selectedCountry.dialCode})") },
                                placeholder = { Text("98XXXXXXXX") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (resetVerId == null) {
                                Button(
                                    onClick = {
                                        val act = context.findActivity()
                                        if (act == null || !PhoneAuthHelper.isValidPhoneDigits(resetIdentifier)) {
                                            resetStatusMsg = "Enter a valid phone number."
                                            return@Button
                                        }
                                        val e164 = PhoneAuthHelper.formatE164(selectedCountry.dialCode, resetIdentifier)
                                        PhoneAuthHelper.sendOtpCode(
                                            activity = act,
                                            e164PhoneNumber = e164,
                                            onAutoVerified = {
                                                resetVerifiedPending = true
                                                resetStatusMsg = "OTP auto-verified! Enter new password."
                                            },
                                            onCodeSent = { verId, _ ->
                                                resetVerId = verId
                                                resetStatusMsg = "6-digit OTP sent to $e164."
                                            },
                                            onError = { resetStatusMsg = it }
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Send Reset OTP")
                                }
                            } else {
                                OutlinedTextField(
                                    value = resetOtpInput,
                                    onValueChange = { if (it.length <= 6) resetOtpInput = it.filter { ch -> ch.isDigit() } },
                                    label = { Text("6-Digit OTP") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = {
                                        val vid = resetVerId ?: return@Button
                                        coroutineScope.launch {
                                            PhoneAuthHelper.verifyOtpCode(vid, resetOtpInput)
                                                .onSuccess {
                                                    resetVerifiedPending = true
                                                    resetStatusMsg = "Verified! Now set your new password."
                                                }
                                                .onFailure { resetStatusMsg = it.localizedMessage ?: "Invalid OTP" }
                                        }
                                    },
                                    enabled = resetOtpInput.length == 6,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Verify Reset OTP")
                                }
                            }
                        } else {
                            OutlinedTextField(
                                value = resetIdentifier,
                                onValueChange = { resetIdentifier = it },
                                label = { Text("Registered Gmail") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    onGoogleSignInClicked(
                                        context = context,
                                        credentialManager = credentialManager,
                                        onAuthSuccess = {
                                            resetVerifiedPending = true
                                            resetStatusMsg = "Google account verified! Set your new password."
                                        },
                                        onAuthError = { resetStatusMsg = it },
                                        scope = coroutineScope
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Verify via Google Account")
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = resetNewPassword,
                            onValueChange = { resetNewPassword = it },
                            label = { Text("New Password (min 4 chars)") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (!resetStatusMsg.isNullOrBlank()) {
                        Text(resetStatusMsg!!, fontSize = 12.sp, color = NexoraPurplePrimary)
                    }
                }
            },
            confirmButton = {
                if (resetVerifiedPending) {
                    Button(
                        enabled = resetNewPassword.length >= 4,
                        onClick = {
                            val user = Firebase.auth.currentUser
                            if (user != null) {
                                val e164 = if (resetUsePhone && resetIdentifier.isNotBlank()) {
                                    PhoneAuthHelper.formatE164(selectedCountry.dialCode, resetIdentifier)
                                } else user.phoneNumber.orEmpty()
                                val email = if (!resetUsePhone && resetIdentifier.contains("@")) {
                                    resetIdentifier.trim()
                                } else user.email.orEmpty()
                                val hash = PhoneAuthHelper.hashPasscode(resetNewPassword, user.uid)
                                PhoneAuthHelper.saveAccountCredentialsLocally(context, user.uid, email, e164, resetNewPassword)
                                coroutineScope.launch {
                                    socialRepo.updateUserPasscodeHash(hash)
                                    showForgotDialog = false
                                    resetVerId = null
                                    resetOtpInput = ""
                                    resetNewPassword = ""
                                    resetVerifiedPending = false
                                    onAuthSuccess()
                                }
                            }
                        }
                    ) {
                        Text("Save New Password")
                    }
                } else {
                    TextButton(onClick = { showForgotDialog = false }) { Text("Cancel") }
                }
            },
            dismissButton = {
                if (resetVerifiedPending) {
                    TextButton(onClick = { showForgotDialog = false }) { Text("Close") }
                }
            }
        )
    }

    if (showCountryPicker) {
        var searchQuery by remember { mutableStateOf("") }
        val filtered = remember(searchQuery) {
            if (searchQuery.isBlank()) CountryDialCodes.all
            else CountryDialCodes.all.filter {
                it.name.contains(searchQuery, ignoreCase = true) ||
                    it.dialCode.contains(searchQuery) ||
                    it.isoCode.contains(searchQuery, ignoreCase = true)
            }
        }
        AlertDialog(
            onDismissRequest = { showCountryPicker = false },
            title = { Text("Select Country Code", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search country or code (+977)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        items(filtered, key = { "${it.isoCode}_${it.dialCode}" }) { country ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        selectedCountry = country
                                        showCountryPicker = false
                                    }
                                    .padding(horizontal = 10.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${country.flag}  ${country.name}",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = country.dialCode,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NexoraPurplePrimary
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCountryPicker = false }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun FeatureRow(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = NexoraPurpleHighlight,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = text,
            color = NexoraTextWhite,
            fontSize = 13.sp
        )
    }
}

private fun resolveDefaultWebClientId(context: Context): String {
    return try {
        context.getString(R.string.default_web_client_id).trim()
    } catch (_: Exception) {
        ""
    }
}

private fun getAppSigningSha1(context: Context): String {
    return try {
        val pm = context.packageManager
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val pkgInfo = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            pkgInfo.signingInfo?.apkContentsSigners
        } else {
            @Suppress("DEPRECATION")
            val pkgInfo = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
            @Suppress("DEPRECATION")
            pkgInfo.signatures
        }
        val firstCert = signatures?.firstOrNull()?.toByteArray() ?: return ""
        val digest = MessageDigest.getInstance("SHA-1").digest(firstCert)
        digest.joinToString(":") { "%02X".format(it) }
    } catch (_: Throwable) {
        ""
    }
}

private fun formatGoogleAuthFailure(context: Context, error: Throwable): String {
    val raw = error.localizedMessage ?: error.message ?: error::class.java.simpleName
    val lower = raw.lowercase()
    val needsShaHint = lower.contains("developer") ||
        lower.contains("10:") ||
        lower.contains("16:") ||
        lower.contains("reauth") ||
        lower.contains("blocked") ||
        lower.contains("whitelist") ||
        lower.contains("matching credential") ||
        lower.contains("nocredential") ||
        lower.contains("api_key")
    return if (needsShaHint) {
        val sha1 = getAppSigningSha1(context)
        if (sha1.isNotBlank()) {
            "Google Sign-In failed: $raw\n(App SHA-1: $sha1)"
        } else {
            "Google Sign-In failed: $raw"
        }
    } else {
        raw
    }
}

private suspend fun completeFirebaseSignInWithGoogleCredential(
    credential: androidx.credentials.Credential
): Result<Unit> {
    if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
        if (googleIdToken.isBlank()) {
            return Result.failure(IllegalStateException("Google returned an empty ID token."))
        }
        val authCredential = GoogleAuthProvider.getCredential(googleIdToken, null)
        val authResult = Firebase.auth.signInWithCredential(authCredential).await()
        if (authResult.user == null && Firebase.auth.currentUser == null) {
            return Result.failure(IllegalStateException("Firebase sign-in succeeded but active user session is null."))
        }
        return Result.success(Unit)
    }
    return Result.failure(IllegalStateException("Unexpected credential type returned"))
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val clientId = resolveDefaultWebClientId(context)
    if (clientId.isBlank()) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
        return
    }

    val activity = context.findActivity()
    if (activity == null) {
        onAuthError("Unable to resolve host activity for Google Sign-In")
        return
    }

    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()

    scope.launch {
        try {
            val result = credentialManager.getCredential(activity, request)
            completeFirebaseSignInWithGoogleCredential(result.credential)
                .onSuccess { onAuthSuccess() }
                .onFailure { err ->
                    Log.e(TAG, "Firebase Google credential exchange failed", err)
                    onAuthError(formatGoogleAuthFailure(context, err))
                }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In flow cancelled: ${e.message}", e)
            val msg = e.message.orEmpty()
            // Play Services 24.40+ sometimes wraps reauth/SHA-1/block errors as GetCredentialCancellationException
            val looksTechnical = msg.contains("16:") ||
                msg.contains("blocked", ignoreCase = true) ||
                msg.contains("reauth", ignoreCase = true) ||
                msg.contains("sync", ignoreCase = true) ||
                msg.contains("developer", ignoreCase = true) ||
                msg.contains("credential", ignoreCase = true)
            if (looksTechnical) {
                onAuthError(formatGoogleAuthFailure(context, e))
            } else {
                onAuthCancelled()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: NoCredentialException) {
            Log.w(TAG, "GetSignInWithGoogleOption returned NoCredentialException; trying GetGoogleIdOption fallback", e)
            tryGoogleIdPicker(activity, context, credentialManager, clientId, onAuthSuccess, onAuthError, onAuthCancelled)
        } catch (e: GetCredentialUnsupportedException) {
            Log.w(TAG, "GetSignInWithGoogleOption unsupported; trying GetGoogleIdOption fallback", e)
            tryGoogleIdPicker(activity, context, credentialManager, clientId, onAuthSuccess, onAuthError, onAuthCancelled)
        } catch (e: GetCredentialProviderConfigurationException) {
            Log.w(TAG, "Provider config issue on GetSignInWithGoogleOption; trying GetGoogleIdOption fallback", e)
            tryGoogleIdPicker(activity, context, credentialManager, clientId, onAuthSuccess, onAuthError, onAuthCancelled)
        } catch (e: GetCredentialCustomException) {
            Log.w(TAG, "Custom error on GetSignInWithGoogleOption; trying GetGoogleIdOption fallback", e)
            tryGoogleIdPicker(activity, context, credentialManager, clientId, onAuthSuccess, onAuthError, onAuthCancelled)
        } catch (e: GetCredentialInterruptedException) {
            Log.w(TAG, "Interrupted GetSignInWithGoogleOption; trying GetGoogleIdOption fallback", e)
            tryGoogleIdPicker(activity, context, credentialManager, clientId, onAuthSuccess, onAuthError, onAuthCancelled)
        } catch (e: GetCredentialUnknownException) {
            Log.w(TAG, "Unknown Credential Manager error; trying GetGoogleIdOption fallback", e)
            tryGoogleIdPicker(activity, context, credentialManager, clientId, onAuthSuccess, onAuthError, onAuthCancelled)
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed", e)
            onAuthError(formatGoogleAuthFailure(context, e))
        }
    }
}

fun onGoogleIdPickerClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val clientId = resolveDefaultWebClientId(context)
    if (clientId.isBlank()) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
        return
    }
    val activity = context.findActivity()
    if (activity == null) {
        onAuthError("Unable to resolve host activity for Google Sign-In")
        return
    }
    scope.launch {
        tryGoogleIdPicker(activity, context, credentialManager, clientId, onAuthSuccess, onAuthError, onAuthCancelled)
    }
}

private suspend fun tryGoogleIdPicker(
    activity: Activity,
    context: Context,
    credentialManager: CredentialManager,
    clientId: String,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit
) {
    try {
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(false)
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()
        val result = credentialManager.getCredential(activity, request)
        completeFirebaseSignInWithGoogleCredential(result.credential)
            .onSuccess { onAuthSuccess() }
            .onFailure { err ->
                Log.e(TAG, "Google ID Picker Firebase signInWithCredential failed", err)
                onAuthError(formatGoogleAuthFailure(context, err))
            }
    } catch (e: GetCredentialCancellationException) {
        Log.w(TAG, "Google ID Picker cancelled: ${e.message}", e)
        onAuthCancelled()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Google ID Picker failed", e)
        onAuthError(formatGoogleAuthFailure(context, e))
    }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity()
    if (activity == null) {
        onUnauthenticated()
        return
    }
    val clientId = resolveDefaultWebClientId(context)
    if (clientId.isBlank()) {
        onUnauthenticated()
        return
    }

    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()

    val request = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()

    scope.launch {
        try {
            val result = credentialManager.getCredential(activity, request)
            completeFirebaseSignInWithGoogleCredential(result.credential)
                .onSuccess { onAuthSuccess() }
                .onFailure { onUnauthenticated() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            onUnauthenticated()
        }
    }
}

fun performSignOut(
    context: Context,
    credentialManager: CredentialManager,
    onSignOutComplete: () -> Unit,
    scope: CoroutineScope
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state", e)
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
