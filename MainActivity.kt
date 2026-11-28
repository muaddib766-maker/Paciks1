package com.example.fingerprintanim

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

enum class AuthState {
    IDLE,
    SCANNING,
    SUCCESS,
    ERROR
}

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFF0A0F1D)
                ) {
                    FingerprintScannerScreen(activity = this)
                }
            }
        }
    }
}

@Composable
fun FingerprintScannerScreen(activity: FragmentActivity) {
    var authState by remember { mutableStateOf(AuthState.IDLE) }
    var statusText by remember { mutableStateOf("Натиснете Scan за проверка") }
    val context = LocalContext.current

    val infiniteTransition = rememberInfiniteTransition(label = "scanner_anim")

    // Radar sweep rotation
    val radarAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radarAngle"
    )

    // Laser scan line vertical movement (-1f to 1f)
    val laserOffset by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "laserOffset"
    )

    // Outer ripple pulse
    val pulseRadius by infiniteTransition.animateFloat(
        initialValue = 0.65f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulseRadius"
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulseAlpha"
    )

    val activeColor by animateColorAsState(
        targetValue = when (authState) {
            AuthState.IDLE -> Color(0xFF38BDF8)
            AuthState.SCANNING -> Color(0xFF22D3EE)
            AuthState.SUCCESS -> Color(0xFF22C55E)
            AuthState.ERROR -> Color(0xFFEF4444)
        },
        animationSpec = tween(400),
        label = "activeColor"
    )

    fun triggerBiometricPrompt() {
        val biometricManager = BiometricManager.from(context)
        val canAuthenticate = biometricManager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
        )

        if (canAuthenticate != BiometricManager.BIOMETRIC_SUCCESS) {
            authState = AuthState.ERROR
            statusText = "Няма настроен пръстов отпечатък"
            return
        }

        authState = AuthState.SCANNING
        statusText = "Сканиране на отпечатък..."

        val executor = ContextCompat.getMainExecutor(context)
        val biometricPrompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    authState = AuthState.SUCCESS
                    statusText = "Самоличността е потвърдена!"
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    authState = AuthState.ERROR
                    statusText = "Отказано: $errString"
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    authState = AuthState.ERROR
                    statusText = "Неразпознат отпечатък"
                }
            }
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Биометричен скенер")
            .setSubtitle("Докоснете сензора за пръстов отпечатък")
            .setNegativeButtonText("Отказ")
            .build()

        biometricPrompt.authenticate(promptInfo)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "БИОМЕТРИЧЕН ДОСТЪП",
            fontSize = 14.sp,
            letterSpacing = 2.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF94A3B8)
        )

        Spacer(modifier = Modifier.height(48.dp))

        // Central Radar + Fingerprint + Laser Scanner Box
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(260.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { triggerBiometricPrompt() }
        ) {
            // Custom Canvas for Radar Rings, Sweep & Laser Line
            Canvas(modifier = Modifier.fillMaxSize()) {
                val maxRadius = size.minDimension / 2f

                // Concentric static radar rings
                val ringFractions = listOf(0.55f, 0.75f, 0.95f)
                ringFractions.forEach { fraction ->
                    drawCircle(
                        color = activeColor.copy(alpha = 0.18f),
                        radius = maxRadius * fraction,
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }

                // Expanding pulse ring
                if (authState == AuthState.IDLE || authState == AuthState.SCANNING) {
                    drawCircle(
                        color = activeColor.copy(alpha = pulseAlpha),
                        radius = maxRadius * pulseRadius,
                        style = Stroke(width = 2.dp.toPx())
                    )
                }

                // Rotating radar sweep sector during IDLE/SCANNING
                if (authState == AuthState.IDLE || authState == AuthState.SCANNING) {
                    rotate(degrees = radarAngle) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                0.0f to Color.Transparent,
                                0.75f to activeColor.copy(alpha = 0.05f),
                                1.0f to activeColor.copy(alpha = 0.35f)
                            ),
                            startAngle = -60f,
                            sweepAngle = 60f,
                            useCenter = true,
                            size = size
                        )
                    }
                }
            }

            // Glowing center backdrop
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(120.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                activeColor.copy(alpha = 0.25f),
                                Color.Transparent
                            )
                        )
                    )
            ) {
                val icon = when (authState) {
                    AuthState.SUCCESS -> Icons.Rounded.CheckCircle
                    AuthState.ERROR -> Icons.Rounded.Error
                    else -> Icons.Rounded.Fingerprint
                }

                Icon(
                    imageVector = icon,
                    contentDescription = "Fingerprint",
                    tint = activeColor,
                    modifier = Modifier.size(84.dp)
                )
            }

            // Horizontal Laser Scan Line
            if (authState == AuthState.IDLE || authState == AuthState.SCANNING) {
                Canvas(modifier = Modifier.size(140.dp)) {
                    val yPos = (size.height / 2f) + (laserOffset * (size.height * 0.42f))
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                activeColor,
                                Color.White,
                                activeColor,
                                Color.Transparent
                            )
                        ),
                        start = Offset(0f, yPos),
                        end = Offset(size.width, yPos),
                        strokeWidth = 3.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(36.dp))

        // Scan Pill Button
        OutlinedButton(
            onClick = {
                if (authState == AuthState.SUCCESS || authState == AuthState.ERROR) {
                    authState = AuthState.IDLE
                    statusText = "Натиснете Scan за проверка"
                } else {
                    triggerBiometricPrompt()
                }
            },
            shape = RoundedCornerShape(50),
            border = androidx.compose.foundation.BorderStroke(1.5.dp, activeColor.copy(alpha = 0.7f)),
            contentPadding = PaddingValues(horizontal = 36.dp, vertical = 10.dp)
        ) {
            Text(
                text = if (authState == AuthState.SUCCESS || authState == AuthState.ERROR) "Reset" else "Scan",
                color = activeColor,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = statusText,
            fontSize = 14.sp,
            color = Color(0xFFCBD5E1)
        )
    }
}
