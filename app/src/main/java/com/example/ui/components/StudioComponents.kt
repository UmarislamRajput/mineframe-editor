package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CharcoalCard
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.cos
import kotlin.math.sin

/**
 * Obsidian studio background with subtle emerald geometric hexagonal edge glow matching the design direction.
 */
@Composable
fun ObsidianStudioBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .drawBehind {
                // Subtle ambient emerald side glows (no purple, no neon clutter)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x282EE66B), Color.Transparent),
                        center = Offset(size.width * 0.08f, size.height * 0.28f),
                        radius = size.maxDimension * 0.45f
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x1E22C55E), Color.Transparent),
                        center = Offset(size.width * 0.94f, size.height * 0.55f),
                        radius = size.maxDimension * 0.42f
                    )
                )
                // Subtle geometric hex facets on the edges
                val hexR = 44f
                for (row in 0..8) {
                    val y = row * hexR * 1.6f
                    drawHexFacet(Offset(24f, y), hexR, Color(0x0D2EE66B))
                    drawHexFacet(Offset(size.width - 24f, y + 36f), hexR, Color(0x0A2EE66B))
                }
            },
        content = content
    )
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawHexFacet(
    center: Offset,
    radius: Float,
    color: Color
) {
    val path = Path()
    for (i in 0 until 6) {
        val ang = Math.toRadians(60.0 * i + 30.0)
        val x = center.x + (radius * cos(ang)).toFloat()
        val y = center.y + (radius * sin(ang)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color = color)
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
    cornerRadius: Dp = 20.dp,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.972f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "glassCardScale"
    )
    val borderColor by animateColorAsState(
        targetValue = if (highlighted) EmeraldPrimary else GlassBorder,
        label = "glassCardBorder"
    )
    val bgColor by animateColorAsState(
        targetValue = if (highlighted) Color(0xFF132219) else CharcoalCard.copy(alpha = 0.84f),
        label = "glassCardBg"
    )
    val glassBorderBrush = Brush.verticalGradient(
        colors = listOf(
            if (highlighted) EmeraldPrimary.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.22f),
            borderColor.copy(alpha = 0.45f)
        )
    )
    Surface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(
                if (highlighted) Modifier.shadow(16.dp, shape, ambientColor = EmeraldGlow, spotColor = EmeraldGlow)
                else Modifier.shadow(8.dp, shape, ambientColor = Color.Black.copy(alpha = 0.35f), spotColor = Color.Black.copy(alpha = 0.35f))
            )
            .clip(shape)
            .then(
                if (onClick != null) Modifier.clickable(
                    interactionSource = interactionSource,
                    indication = androidx.compose.foundation.LocalIndication.current,
                    onClick = onClick
                ) else Modifier
            ),
        shape = shape,
        color = bgColor,
        border = BorderStroke(if (highlighted) 1.5.dp else 1.dp, glassBorderBrush),
        content = content
    )
}

@Composable
fun CircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "",
    active: Boolean = false,
    size: Dp = 44.dp
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "circleBtnScale"
    )
    val bgColor by animateColorAsState(
        targetValue = if (active) EmeraldDark else CharcoalElevated.copy(alpha = 0.86f),
        label = "circleBtnBg"
    )
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .size(size)
            .clip(CircleShape)
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.foundation.LocalIndication.current,
                onClick = onClick
            ),
        shape = CircleShape,
        color = bgColor,
        border = BorderStroke(1.dp, if (active) EmeraldPrimary else Color.White.copy(alpha = 0.18f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) EmeraldPrimary else TextPrimary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun BackCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    CircleIconButton(
        icon = Icons.AutoMirrored.Filled.ArrowBack,
        contentDescription = "Back",
        onClick = onClick,
        modifier = modifier,
        testTag = "back_button"
    )
}

@Composable
fun EmeraldGlowButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    testTag: String = ""
) {
    val shape = RoundedCornerShape(16.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.96f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "emeraldBtnScale"
    )
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(
                if (enabled) Modifier.shadow(18.dp, shape, ambientColor = EmeraldPrimary, spotColor = EmeraldPrimary)
                else Modifier
            )
            .clip(shape)
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = androidx.compose.foundation.LocalIndication.current,
                onClick = onClick
            ),
        shape = shape,
        color = if (enabled) EmeraldPrimary else CharcoalElevated,
        border = BorderStroke(1.dp, if (enabled) Color(0xFF8EF7B2) else SubtleBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) Color(0xFF05180B) else TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = if (enabled) Color(0xFF05180B) else TextSecondary
            )
        }
    }
}

/**
 * Custom crisp 3D isometric grass block logo drawn via Canvas for the Home header.
 */
@Composable
fun VoxelGrassBlockEmblem(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(68.dp)) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val topY = h * 0.08f
        val midY = h * 0.34f
        val botY = h * 0.92f
        val midLowY = h * 0.66f
        val leftX = w * 0.12f
        val rightX = w * 0.88f

        // Top grass diamond
        val topPath = Path().apply {
            moveTo(cx, topY)
            lineTo(rightX, midY)
            lineTo(cx, midLowY * 0.82f)
            lineTo(leftX, midY)
            close()
        }
        drawPath(topPath, Color(0xFF4ADE80))

        // Left dirt face
        val leftPath = Path().apply {
            moveTo(leftX, midY)
            lineTo(cx, midLowY * 0.82f)
            lineTo(cx, botY)
            lineTo(leftX, midLowY)
            close()
        }
        drawPath(leftPath, Color(0xFF785135))

        // Right dirt face (shaded)
        val rightPath = Path().apply {
            moveTo(cx, midLowY * 0.82f)
            lineTo(rightX, midY)
            lineTo(rightX, midLowY)
            lineTo(cx, botY)
            close()
        }
        drawPath(rightPath, Color(0xFF5A3B24))

        // Grass overhang lip on left & right faces
        val lipLeft = Path().apply {
            moveTo(leftX, midY)
            lineTo(cx, midLowY * 0.82f)
            lineTo(cx, midLowY * 0.82f + h * 0.10f)
            lineTo(leftX, midY + h * 0.10f)
            close()
        }
        drawPath(lipLeft, Color(0xFF33B85B))

        val lipRight = Path().apply {
            moveTo(cx, midLowY * 0.82f)
            lineTo(rightX, midY)
            lineTo(rightX, midY + h * 0.10f)
            lineTo(cx, midLowY * 0.82f + h * 0.10f)
            close()
        }
        drawPath(lipRight, Color(0xFF259247))
    }
}

/**
 * Live XYZ Axis Orientation Indicator drawn in the top-left of the 3D Editor viewport.
 * X = Red, Y = Green, Z = Blue.
 */
@Composable
fun XyzAxisIndicator(
    yawDeg: Float,
    pitchDeg: Float,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.size(64.dp),
        shape = CircleShape,
        color = CharcoalCard.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, GlassBorder)
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension * 0.40f
            val yaw = Math.toRadians(yawDeg.toDouble())
            val pitch = Math.toRadians(pitchDeg.toDouble())
            val cy = cos(yaw).toFloat()
            val sy = sin(yaw).toFloat()
            val cp = cos(pitch).toFloat()
            val sp = sin(pitch).toFloat()

            fun project(x: Float, y: Float, z: Float): Offset {
                val rx = x * cy - z * sy
                val rz = x * sy + z * cy
                val ry = y * cp - rz * sp
                return Offset(c.x + rx * r, c.y - ry * r)
            }

            val xEnd = project(1f, 0f, 0f)
            val yEnd = project(0f, 1f, 0f)
            val zEnd = project(0f, 0f, 1f)

            drawLine(Color(0xFFEF4444), c, xEnd, strokeWidth = 4f)
            drawLine(Color(0xFF22C55E), c, yEnd, strokeWidth = 4f)
            drawLine(Color(0xFF3B82F6), c, zEnd, strokeWidth = 4f)
            drawCircle(Color(0xFFEF4444), 4f, xEnd)
            drawCircle(Color(0xFF22C55E), 4f, yEnd)
            drawCircle(Color(0xFF3B82F6), 4f, zEnd)
        }
    }
}

@Composable
fun ToolPillButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = if (selected) EmeraldDark else CharcoalCard.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, if (selected) EmeraldPrimary else GlassBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) EmeraldPrimary else TextPrimary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) EmeraldPrimary else TextSecondary,
                maxLines = 1
            )
        }
    }
}
