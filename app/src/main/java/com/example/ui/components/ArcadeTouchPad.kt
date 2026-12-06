package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.model.ArcadeCommand
import com.example.data.model.ControlLayoutStyle
import com.example.data.model.TouchButtonArrangement
import com.example.data.model.TouchControlConfig
import com.example.data.model.TouchStickType
import com.example.ui.theme.ArcadeAmber
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.NeonMagenta
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

data class TouchButtonSpec(
    val command: ArcadeCommand,
    val displayLabel: String,
    val accent: Color
)

@Composable
fun ConfigurableTouchOverlay(
    layoutStyle: ControlLayoutStyle,
    touchConfig: TouchControlConfig,
    isRepositionMode: Boolean,
    baseStickSize: Dp = 152.dp,
    onDirectionChanged: (Int) -> Unit,
    onCommandPress: (ArcadeCommand, String) -> Unit,
    onNudgeStickOffset: (Float, Float) -> Unit,
    onNudgeButtonsOffset: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val stickSize = (baseStickSize.value * touchConfig.stickScale).coerceIn(112f, 215f).dp

    val stickWidget: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        with(density) { touchConfig.stickOffsetX.dp.roundToPx() },
                        with(density) { touchConfig.stickOffsetY.dp.roundToPx() }
                    )
                }
                .then(
                    if (isRepositionMode) {
                        Modifier
                            .border(
                                width = 1.5.dp,
                                color = ElectricCyan,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .background(ElectricCyan.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                            .pointerInput(Unit) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    onNudgeStickOffset(
                                        dragAmount.x / density.density,
                                        dragAmount.y / density.density
                                    )
                                }
                            }
                            .padding(4.dp)
                    } else {
                        Modifier
                    }
                )
        ) {
            VirtualArcadeStick(
                stickType = touchConfig.stickType,
                opacity = touchConfig.stickOpacity,
                deadzone = touchConfig.deadzone,
                dynamicOrigin = touchConfig.dynamicStick || touchConfig.stickType == TouchStickType.FLOATING_ANALOG,
                interactive = !isRepositionMode,
                onDirectionChanged = onDirectionChanged,
                padSize = stickSize
            )
            if (isRepositionMode) {
                DragHandleBadge(
                    label = "Arrastar Manche",
                    color = ElectricCyan,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            }
        }
    }

    val buttonsWidget: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        with(density) { touchConfig.buttonsOffsetX.dp.roundToPx() },
                        with(density) { touchConfig.buttonsOffsetY.dp.roundToPx() }
                    )
                }
                .then(
                    if (isRepositionMode) {
                        Modifier
                            .border(
                                width = 1.5.dp,
                                color = ArcadeAmber,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .background(ArcadeAmber.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                            .pointerInput(Unit) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    onNudgeButtonsOffset(
                                        dragAmount.x / density.density,
                                        dragAmount.y / density.density
                                    )
                                }
                            }
                            .padding(6.dp)
                    } else {
                        Modifier
                    }
                )
        ) {
            ArcadeActionButtons(
                layoutStyle = layoutStyle,
                arrangement = touchConfig.buttonArrangement,
                scale = touchConfig.buttonScale,
                spacingDp = touchConfig.buttonSpacingDp.dp,
                opacity = touchConfig.stickOpacity,
                showUtilityButtons = touchConfig.showUtilityButtons,
                interactive = !isRepositionMode,
                onCommandPress = onCommandPress
            )
            if (isRepositionMode) {
                DragHandleBadge(
                    label = "Arrastar Botões",
                    color = ArcadeAmber,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            }
        }
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        if (touchConfig.swapSides) {
            buttonsWidget()
            stickWidget()
        } else {
            stickWidget()
            buttonsWidget()
        }
    }
}

@Composable
private fun DragHandleBadge(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color(0xDD070D19),
        border = BorderStroke(1.dp, color),
        shape = RoundedCornerShape(999.dp),
        modifier = modifier.padding(top = 2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun VirtualArcadeStick(
    opacity: Float,
    deadzone: Float,
    dynamicOrigin: Boolean,
    onDirectionChanged: (Int) -> Unit,
    modifier: Modifier = Modifier,
    stickType: TouchStickType = TouchStickType.SANWA_OCTAGONAL,
    interactive: Boolean = true,
    padSize: Dp = 152.dp
) {
    var dynamicCenter by remember { mutableStateOf<Offset?>(null) }
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var activeDir by remember { mutableIntStateOf(5) }
    var isTouching by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .size(padSize)
            .then(
                if (interactive) {
                    Modifier.pointerInput(deadzone, dynamicOrigin, stickType) {
                        val defaultCenter = Offset(size.width / 2f, size.height / 2f)
                        val maxRadius = (size.width / 2f - 22.dp.toPx()).coerceAtLeast(30f)

                        fun updateFromPointer(origin: Offset, pointerPos: Offset) {
                            val delta = pointerPos - origin
                            val dist = hypot(delta.x, delta.y)
                            val clamped = if (dist > maxRadius && dist > 0f) {
                                Offset(delta.x * (maxRadius / dist), delta.y * (maxRadius / dist))
                            } else {
                                delta
                            }
                            knobOffset = clamped
                            val normDist = dist / maxRadius
                            val dir = if (normDist < deadzone) {
                                5
                            } else {
                                val angle = Math.toDegrees(atan2(-clamped.y.toDouble(), clamped.x.toDouble()))
                                when {
                                    angle in -22.5..22.5 -> 6
                                    angle in 22.5..67.5 -> 9
                                    angle in 67.5..112.5 -> 8
                                    angle in 112.5..157.5 -> 7
                                    angle >= 157.5 || angle <= -157.5 -> 4
                                    angle in -157.5..-112.5 -> 1
                                    angle in -112.5..-67.5 -> 2
                                    else -> 3
                                }
                            }
                            if (dir != activeDir) {
                                activeDir = dir
                                onDirectionChanged(dir)
                            }
                        }

                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            isTouching = true
                            val useDynamic = stickType == TouchStickType.FLOATING_ANALOG ||
                                (stickType == TouchStickType.SANWA_OCTAGONAL && dynamicOrigin)
                            val origin = if (useDynamic) {
                                Offset(
                                    x = down.position.x.coerceIn(maxRadius * 0.45f, size.width - maxRadius * 0.45f),
                                    y = down.position.y.coerceIn(maxRadius * 0.45f, size.height - maxRadius * 0.45f)
                                )
                            } else {
                                defaultCenter
                            }
                            dynamicCenter = origin
                            updateFromPointer(origin, down.position)

                            while (true) {
                                val event = awaitPointerEvent()
                                val pointer = event.changes.firstOrNull { it.id == down.id }
                                    ?: event.changes.firstOrNull()
                                if (pointer == null || !pointer.pressed) break
                                pointer.consume()
                                updateFromPointer(origin, pointer.position)
                            }

                            isTouching = false
                            dynamicCenter = null
                            knobOffset = Offset.Zero
                            if (activeDir != 5) {
                                activeDir = 5
                                onDirectionChanged(5)
                            }
                        }
                    }
                } else {
                    Modifier
                }
            )
            .testTag("virtual_arcade_stick_${stickType.code.lowercase()}"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = dynamicCenter ?: Offset(size.width / 2f, size.height / 2f)
            val baseRadius = (size.minDimension / 2f - 10.dp.toPx()).coerceAtLeast(34f)
            when (stickType) {
                TouchStickType.SANWA_OCTAGONAL -> drawSanwaOctagonalStick(
                    center = center,
                    baseRadius = baseRadius,
                    knobOffset = knobOffset,
                    activeDir = activeDir,
                    deadzone = deadzone,
                    opacity = opacity
                )
                TouchStickType.DPAD_CROSS -> drawCrossDPad(
                    center = center,
                    baseRadius = baseRadius,
                    activeDir = activeDir,
                    opacity = opacity
                )
                TouchStickType.FLOATING_ANALOG -> drawFloatingAnalogStick(
                    center = center,
                    baseRadius = baseRadius,
                    knobOffset = knobOffset,
                    activeDir = activeDir,
                    isTouching = isTouching,
                    deadzone = deadzone,
                    opacity = opacity
                )
            }
        }
    }
}

private fun DrawScope.drawSanwaOctagonalStick(
    center: Offset,
    baseRadius: Float,
    knobOffset: Offset,
    activeDir: Int,
    deadzone: Float,
    opacity: Float
) {
    val octPath = Path()
    for (i in 0 until 8) {
        val angle = (i * 45.0 - 22.5) * PI / 180.0
        val pt = Offset(
            x = center.x + (baseRadius * cos(angle)).toFloat(),
            y = center.y + (baseRadius * sin(angle)).toFloat()
        )
        if (i == 0) octPath.moveTo(pt.x, pt.y) else octPath.lineTo(pt.x, pt.y)
    }
    octPath.close()

    drawPath(path = octPath, color = ElectricCyan.copy(alpha = 0.10f * opacity))
    drawPath(
        path = octPath,
        color = ElectricCyan.copy(alpha = 0.65f * opacity),
        style = Stroke(width = 2.dp.toPx())
    )

    val dirAngles = mapOf(
        6 to 0.0, 9 to -45.0, 8 to -90.0, 7 to -135.0,
        4 to 180.0, 1 to 135.0, 2 to 90.0, 3 to 45.0
    )
    dirAngles.forEach { (dirCode, deg) ->
        val rad = deg * PI / 180.0
        val markerPos = Offset(
            x = center.x + (baseRadius * 0.78f * cos(rad)).toFloat(),
            y = center.y + (baseRadius * 0.78f * sin(rad)).toFloat()
        )
        val isActive = activeDir == dirCode
        drawCircle(
            color = if (isActive) ElectricCyan else ElectricCyan.copy(alpha = 0.28f * opacity),
            radius = if (isActive) 5.dp.toPx() else 2.5.dp.toPx(),
            center = markerPos
        )
    }

    drawCircle(
        color = ElectricCyan.copy(alpha = 0.22f * opacity),
        radius = baseRadius * deadzone,
        center = center,
        style = Stroke(width = 1.dp.toPx())
    )

    val knobPos = center + knobOffset
    drawLine(
        color = Color.White.copy(alpha = 0.4f * opacity),
        start = center,
        end = knobPos,
        strokeWidth = 5.dp.toPx(),
        cap = StrokeCap.Round
    )
    drawCircle(color = NeonMagenta.copy(alpha = 0.28f * opacity), radius = 27.dp.toPx(), center = knobPos)
    drawCircle(color = NeonMagenta.copy(alpha = 0.92f * opacity), radius = 21.dp.toPx(), center = knobPos)
    drawCircle(color = Color.White.copy(alpha = 0.5f * opacity), radius = 7.dp.toPx(), center = knobPos)
}

private fun DrawScope.drawCrossDPad(
    center: Offset,
    baseRadius: Float,
    activeDir: Int,
    opacity: Float
) {
    val armThickness = baseRadius * 0.62f
    val halfArm = armThickness / 2f
    val corner = CornerRadius(10.dp.toPx(), 10.dp.toPx())

    drawCircle(
        color = ElectricCyan.copy(alpha = 0.08f * opacity),
        radius = baseRadius,
        center = center
    )
    drawCircle(
        color = ElectricCyan.copy(alpha = 0.28f * opacity),
        radius = baseRadius,
        center = center,
        style = Stroke(width = 1.5.dp.toPx())
    )

    // Vertical & Horizontal arms of the cross
    drawRoundRect(
        color = Color(0xFF1A2540).copy(alpha = 0.92f * opacity),
        topLeft = Offset(center.x - halfArm, center.y - baseRadius * 0.92f),
        size = Size(armThickness, baseRadius * 1.84f),
        cornerRadius = corner
    )
    drawRoundRect(
        color = Color(0xFF1A2540).copy(alpha = 0.92f * opacity),
        topLeft = Offset(center.x - baseRadius * 0.92f, center.y - halfArm),
        size = Size(baseRadius * 1.84f, armThickness),
        cornerRadius = corner
    )

    val upActive = activeDir in listOf(7, 8, 9)
    val downActive = activeDir in listOf(1, 2, 3)
    val leftActive = activeDir in listOf(7, 4, 1)
    val rightActive = activeDir in listOf(9, 6, 3)

    val armLength = baseRadius * 0.62f
    if (upActive) {
        drawRoundRect(
            color = ElectricCyan.copy(alpha = 0.72f * opacity),
            topLeft = Offset(center.x - halfArm * 0.85f, center.y - baseRadius * 0.88f),
            size = Size(armThickness * 0.85f, armLength),
            cornerRadius = corner
        )
    }
    if (downActive) {
        drawRoundRect(
            color = ElectricCyan.copy(alpha = 0.72f * opacity),
            topLeft = Offset(center.x - halfArm * 0.85f, center.y + baseRadius * 0.88f - armLength),
            size = Size(armThickness * 0.85f, armLength),
            cornerRadius = corner
        )
    }
    if (leftActive) {
        drawRoundRect(
            color = ElectricCyan.copy(alpha = 0.72f * opacity),
            topLeft = Offset(center.x - baseRadius * 0.88f, center.y - halfArm * 0.85f),
            size = Size(armLength, armThickness * 0.85f),
            cornerRadius = corner
        )
    }
    if (rightActive) {
        drawRoundRect(
            color = ElectricCyan.copy(alpha = 0.72f * opacity),
            topLeft = Offset(center.x + baseRadius * 0.88f - armLength, center.y - halfArm * 0.85f),
            size = Size(armLength, armThickness * 0.85f),
            cornerRadius = corner
        )
    }

    // Center pivot
    drawCircle(
        color = Color(0xFF0E1629).copy(alpha = opacity),
        radius = halfArm * 0.72f,
        center = center
    )
    drawCircle(
        color = ArcadeAmber.copy(alpha = 0.65f * opacity),
        radius = halfArm * 0.72f,
        center = center,
        style = Stroke(width = 1.5.dp.toPx())
    )
}

private fun DrawScope.drawFloatingAnalogStick(
    center: Offset,
    baseRadius: Float,
    knobOffset: Offset,
    activeDir: Int,
    isTouching: Boolean,
    deadzone: Float,
    opacity: Float
) {
    val activeAlpha = if (isTouching) 1f else 0.78f
    drawCircle(
        color = EmeraldPulse.copy(alpha = 0.08f * opacity * activeAlpha),
        radius = baseRadius,
        center = center
    )
    drawCircle(
        color = EmeraldPulse.copy(alpha = 0.60f * opacity * activeAlpha),
        radius = baseRadius,
        center = center,
        style = Stroke(
            width = 2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
        )
    )
    drawCircle(
        color = EmeraldPulse.copy(alpha = 0.24f * opacity),
        radius = baseRadius * deadzone,
        center = center,
        style = Stroke(width = 1.dp.toPx())
    )

    val knobPos = center + knobOffset
    if (activeDir != 5) {
        drawLine(
            color = EmeraldPulse.copy(alpha = 0.85f * opacity),
            start = center,
            end = knobPos,
            strokeWidth = 3.5.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
    drawCircle(
        color = EmeraldPulse.copy(alpha = 0.28f * opacity),
        radius = 25.dp.toPx(),
        center = knobPos
    )
    drawCircle(
        color = EmeraldPulse.copy(alpha = 0.90f * opacity),
        radius = 17.dp.toPx(),
        center = knobPos
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.7f * opacity),
        radius = 5.dp.toPx(),
        center = knobPos
    )
}

@Composable
fun ArcadeActionButtons(
    layoutStyle: ControlLayoutStyle,
    scale: Float,
    opacity: Float,
    onCommandPress: (ArcadeCommand, String) -> Unit,
    showUtilityButtons: Boolean = true,
    arrangement: TouchButtonArrangement = TouchButtonArrangement.CURVED_ARCADE,
    spacingDp: Dp = 10.dp,
    interactive: Boolean = true,
    modifier: Modifier = Modifier
) {
    val btnSize = (52f * scale).coerceIn(48f, 74f).dp
    val specs = remember(layoutStyle) {
        when (layoutStyle) {
            ControlLayoutStyle.NEOGEO_4 -> listOf(
                TouchButtonSpec(ArcadeCommand.LP, "A", ElectricCyan),
                TouchButtonSpec(ArcadeCommand.MP, "B", ArcadeAmber),
                TouchButtonSpec(ArcadeCommand.HP, "C", NeonMagenta),
                TouchButtonSpec(ArcadeCommand.LK, "D", EmeraldPulse)
            )
            ControlLayoutStyle.CPS_6 -> listOf(
                TouchButtonSpec(ArcadeCommand.LP, "LP", ElectricCyan),
                TouchButtonSpec(ArcadeCommand.MP, "MP", ArcadeAmber),
                TouchButtonSpec(ArcadeCommand.HP, "HP", NeonMagenta),
                TouchButtonSpec(ArcadeCommand.LK, "LK", ElectricCyan),
                TouchButtonSpec(ArcadeCommand.MK, "MK", ArcadeAmber),
                TouchButtonSpec(ArcadeCommand.HK, "HK", NeonMagenta)
            )
            ControlLayoutStyle.COMPACT -> listOf(
                TouchButtonSpec(ArcadeCommand.LP, "A", ElectricCyan),
                TouchButtonSpec(ArcadeCommand.MP, "B", ArcadeAmber),
                TouchButtonSpec(ArcadeCommand.HP, "X", NeonMagenta),
                TouchButtonSpec(ArcadeCommand.LK, "Y", EmeraldPulse)
            )
        }
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (showUtilityButtons) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniUtilityTouchButton(
                    label = "FICHA",
                    accent = ArcadeAmber,
                    opacity = opacity,
                    interactive = interactive,
                    onPress = { onCommandPress(ArcadeCommand.COIN, "FICHA") }
                )
                MiniUtilityTouchButton(
                    label = "INICIAR",
                    accent = EmeraldPulse,
                    opacity = opacity,
                    interactive = interactive,
                    onPress = { onCommandPress(ArcadeCommand.START, "INICIAR") }
                )
            }
        }

        if (specs.size == 4) {
            if (arrangement == TouchButtonArrangement.DIAMOND) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy((spacingDp * 0.3f).coerceAtLeast(2.dp))
                ) {
                    SanwaButton(specs[2], btnSize, opacity, interactive) {
                        onCommandPress(specs[2].command, specs[2].displayLabel)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(btnSize * 0.65f + spacingDp)) {
                        SanwaButton(specs[0], btnSize, opacity, interactive) {
                            onCommandPress(specs[0].command, specs[0].displayLabel)
                        }
                        SanwaButton(specs[3], btnSize, opacity, interactive) {
                            onCommandPress(specs[3].command, specs[3].displayLabel)
                        }
                    }
                    SanwaButton(specs[1], btnSize, opacity, interactive) {
                        onCommandPress(specs[1].command, specs[1].displayLabel)
                    }
                }
            } else {
                val arcShift = if (arrangement == TouchButtonArrangement.CURVED_ARCADE) (-10).dp else 0.dp
                Column(verticalArrangement = Arrangement.spacedBy(spacingDp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(spacingDp)) {
                        SanwaButton(specs[0], btnSize, opacity, interactive, Modifier.offset(y = arcShift * -0.5f)) {
                            onCommandPress(specs[0].command, specs[0].displayLabel)
                        }
                        SanwaButton(specs[1], btnSize, opacity, interactive, Modifier.offset(y = arcShift)) {
                            onCommandPress(specs[1].command, specs[1].displayLabel)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(spacingDp)) {
                        SanwaButton(specs[2], btnSize, opacity, interactive, Modifier.offset(y = arcShift * -0.5f)) {
                            onCommandPress(specs[2].command, specs[2].displayLabel)
                        }
                        SanwaButton(specs[3], btnSize, opacity, interactive, Modifier.offset(y = arcShift)) {
                            onCommandPress(specs[3].command, specs[3].displayLabel)
                        }
                    }
                }
            }
        } else {
            val colOffsets = when (arrangement) {
                TouchButtonArrangement.CURVED_ARCADE -> listOf(4.dp, (-6).dp, (-2).dp)
                TouchButtonArrangement.DIAMOND -> listOf(8.dp, (-8).dp, 8.dp)
                TouchButtonArrangement.GRID -> listOf(0.dp, 0.dp, 0.dp)
            }
            Column(verticalArrangement = Arrangement.spacedBy(spacingDp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(spacingDp)) {
                    specs.take(3).forEachIndexed { idx, spec ->
                        SanwaButton(spec, btnSize, opacity, interactive, Modifier.offset(y = colOffsets[idx])) {
                            onCommandPress(spec.command, spec.displayLabel)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(spacingDp)) {
                    specs.drop(3).forEachIndexed { idx, spec ->
                        SanwaButton(spec, btnSize, opacity, interactive, Modifier.offset(y = colOffsets[idx])) {
                            onCommandPress(spec.command, spec.displayLabel)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SanwaButton(
    spec: TouchButtonSpec,
    sizeDp: Dp,
    opacity: Float,
    interactive: Boolean,
    modifier: Modifier = Modifier,
    onPress: () -> Unit
) {
    var isPressed by remember { mutableStateOf(false) }
    val scaleAnim by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1.0f,
        label = "sanwa_scale_${spec.displayLabel}"
    )

    Surface(
        color = if (isPressed) {
            spec.accent.copy(alpha = (0.48f * opacity).coerceIn(0.2f, 0.7f))
        } else {
            spec.accent.copy(alpha = (0.18f * opacity).coerceIn(0.08f, 0.35f))
        },
        border = BorderStroke(
            width = if (isPressed) 3.dp else 2.dp,
            color = spec.accent.copy(alpha = opacity.coerceIn(0.45f, 1f))
        ),
        shape = CircleShape,
        modifier = modifier
            .size(sizeDp)
            .scale(scaleAnim)
            .clip(CircleShape)
            .then(
                if (interactive) {
                    Modifier.pointerInput(spec.command, spec.displayLabel) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            isPressed = true
                            onPress()
                            while (true) {
                                val event = awaitPointerEvent()
                                val pointer = event.changes.firstOrNull { it.id == down.id }
                                if (pointer == null || !pointer.pressed) break
                            }
                            isPressed = false
                        }
                    }
                } else {
                    Modifier
                }
            )
            .testTag("arcade_btn_${spec.displayLabel}")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = spec.displayLabel,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (isPressed) Color.White else spec.accent
            )
        }
    }
}

@Composable
private fun MiniUtilityTouchButton(
    label: String,
    accent: Color,
    opacity: Float,
    interactive: Boolean,
    onPress: () -> Unit
) {
    var isPressed by remember { mutableStateOf(false) }

    Surface(
        color = if (isPressed) accent.copy(alpha = 0.42f) else accent.copy(alpha = 0.15f * opacity),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.75f * opacity)),
        shape = RoundedCornerShape(999.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .then(
                if (interactive) {
                    Modifier.pointerInput(label) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            isPressed = true
                            onPress()
                            while (true) {
                                val event = awaitPointerEvent()
                                val pointer = event.changes.firstOrNull { it.id == down.id }
                                if (pointer == null || !pointer.pressed) break
                            }
                            isPressed = false
                        }
                    }
                } else {
                    Modifier
                }
            )
            .testTag("arcade_btn_${label.lowercase()}")
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (isPressed) Color.White else accent,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}
