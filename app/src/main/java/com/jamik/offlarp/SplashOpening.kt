package com.jamik.offlarp

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
fun SplashOpening(visible: Boolean, onFinished: () -> Unit) {
    var started by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        started = true
        delay(1550)
        onFinished()
    }

    val logoScale by animateFloatAsState(
        targetValue = if (started) 1f else 0.65f,
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "logo_scale"
    )
    val logoAlpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "logo_alpha"
    )
    val textAlpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(durationMillis = 700, delayMillis = 250, easing = FastOutSlowInEasing),
        label = "text_alpha"
    )
    val barProgress by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(durationMillis = 1350, delayMillis = 150, easing = FastOutSlowInEasing),
        label = "bar_progress"
    )

    val infinite = rememberInfiniteTransition(label = "ambient")
    val pulse by infinite.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val swirl by infinite.animateFloat(
        initialValue = -8f,
        targetValue = 8f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "swirl"
    )

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(animationSpec = tween(420, easing = FastOutSlowInEasing)) +
            scaleOut(targetScale = 1.06f, animationSpec = tween(420, easing = FastOutSlowInEasing))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF2B050F),
                            Color(0xFF100307),
                            Color(0xFF060204)
                        ),
                        radius = 1200f
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            // Фоновые воздушные ореолы
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = center
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0x55FF2A4B),
                            Color(0x1AE01832),
                            Color.Transparent
                        ),
                        center = c,
                        radius = size.minDimension * 0.45f * pulse
                    ),
                    radius = size.minDimension * 0.45f * pulse,
                    center = c
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0x28FF8FA0),
                            Color.Transparent
                        ),
                        center = Offset(c.x + 80f, c.y - 120f),
                        radius = size.minDimension * 0.28f
                    ),
                    radius = size.minDimension * 0.28f,
                    center = Offset(c.x + 80f, c.y - 120f)
                )
            }

            // Центральная эмблема Offlarp (воздушная волна-капля в стиле иконки)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .scale(logoScale)
                    .alpha(logoAlpha)
            ) {
                Box(
                    modifier = Modifier
                        .size(116.dp)
                        .clip(RoundedCornerShape(34.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF3A0612), Color(0xFF160308))
                            )
                        )
                        .border(
                            width = 1.2.dp,
                            brush = Brush.linearGradient(
                                listOf(
                                    Color(0xFFFF6B81).copy(alpha = 0.65f),
                                    Color(0xFFFF2A4B).copy(alpha = 0.15f)
                                )
                            ),
                            shape = RoundedCornerShape(34.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(84.dp)) {
                        val w = size.width
                        val h = size.height
                        rotate(degrees = swirl) {
                            // Задний воздушный шлейф
                            val ribbon = Path().apply {
                                moveTo(w * 0.14f, h * 0.66f)
                                cubicTo(
                                    w * 0.22f, h * 0.28f,
                                    w * 0.56f, h * 0.14f,
                                    w * 0.84f, h * 0.26f
                                )
                                cubicTo(
                                    w * 0.94f, h * 0.31f,
                                    w * 0.92f, h * 0.46f,
                                    w * 0.80f, h * 0.52f
                                )
                                cubicTo(
                                    w * 0.56f, h * 0.62f,
                                    w * 0.36f, h * 0.82f,
                                    w * 0.18f, h * 0.78f
                                )
                                close()
                            }
                            drawPath(
                                path = ribbon,
                                brush = Brush.linearGradient(
                                    listOf(
                                        Color(0x45FF3352),
                                        Color(0x88FF5C77),
                                        Color(0x22FFFFFF)
                                    )
                                )
                            )

                            // Основная капля-волна
                            val drop = Path().apply {
                                moveTo(w * 0.20f, h * 0.44f)
                                cubicTo(
                                    w * 0.28f, h * 0.22f,
                                    w * 0.58f, h * 0.16f,
                                    w * 0.76f, h * 0.32f
                                )
                                cubicTo(
                                    w * 0.90f, h * 0.44f,
                                    w * 0.85f, h * 0.70f,
                                    w * 0.66f, h * 0.79f
                                )
                                cubicTo(
                                    w * 0.46f, h * 0.88f,
                                    w * 0.22f, h * 0.78f,
                                    w * 0.18f, h * 0.60f
                                )
                                close()
                            }
                            drawPath(
                                path = drop,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xFFB80C24),
                                        Color(0xFFFF2A4B),
                                        Color(0xFFFF96A6)
                                    ),
                                    start = Offset(w * 0.2f, h * 0.8f),
                                    end = Offset(w * 0.8f, h * 0.2f)
                                )
                            )

                            // Стеклянный верхний блик
                            val shine = Path().apply {
                                moveTo(w * 0.27f, h * 0.42f)
                                cubicTo(
                                    w * 0.36f, h * 0.26f,
                                    w * 0.58f, h * 0.24f,
                                    w * 0.71f, h * 0.35f
                                )
                                cubicTo(
                                    w * 0.76f, h * 0.40f,
                                    w * 0.74f, h * 0.48f,
                                    w * 0.67f, h * 0.50f
                                )
                                cubicTo(
                                    w * 0.53f, h * 0.54f,
                                    w * 0.38f, h * 0.54f,
                                    w * 0.29f, h * 0.48f
                                )
                                close()
                            }
                            drawPath(
                                path = shine,
                                brush = Brush.verticalGradient(
                                    listOf(
                                        Color(0x99FFFFFF),
                                        Color(0x0DFFFFFF)
                                    )
                                )
                            )

                            // Парящая капля-спутник
                            drawCircle(
                                brush = Brush.linearGradient(
                                    listOf(Color.White, Color(0x88FF8FA0))
                                ),
                                radius = w * 0.048f,
                                center = Offset(w * 0.78f, h * 0.19f)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.alpha(textAlpha)
                ) {
                    Text(
                        text = "Offlarp",
                        color = Color.White,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "By Jamiks",
                        color = Color(0xFFFF7A8E),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.5.sp
                    )
                    Spacer(Modifier.height(22.dp))
                    // Тонкая воздушная полоска загрузки
                    Box(
                        modifier = Modifier
                            .width(120.dp)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                    ) {
                        Box(
                            modifier = Modifier
                                .width(120.dp * barProgress)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFFB80C24), Color(0xFFFF4D63), Color(0xFFFFA3B1))
                                    )
                                )
                        )
                    }
                }
            }

            // Нижний слоган
            Text(
                text = "ОФЛАЙН-ЛЕНТА",
                color = Color.White.copy(alpha = 0.35f * textAlpha),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 36.dp)
            )
        }
    }
}
