package com.xiangqi.android.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.xiangqi.android.engine.Move
import com.xiangqi.android.engine.Piece
import com.xiangqi.android.game.AnimatingMove
import com.xiangqi.android.ui.theme.XiangqiColors
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private val RED_COORDS_BOTTOM = arrayOf("九", "八", "七", "六", "五", "四", "三", "二", "一")
private val BLACK_COORDS_TOP = arrayOf("1", "2", "3", "4", "5", "6", "7", "8", "9")

private val CANNON_AND_PAWN_MARKS = listOf(
    // Black cannon sites
    2 to 1, 2 to 7,
    // Black pawn sites
    3 to 0, 3 to 2, 3 to 4, 3 to 6, 3 to 8,
    // Red pawn sites
    6 to 0, 6 to 2, 6 to 4, 6 to 6, 6 to 8,
    // Red cannon sites
    7 to 1, 7 to 7
)

@Composable
fun XiangqiBoardCanvas(
    squares: List<Int>,
    flipped: Boolean,
    selectedSquare: Int?,
    legalDestinations: Set<Int>,
    lastMove: Move?,
    hintMove: Move?,
    checkedKingSquare: Int?,
    animatingMove: AnimatingMove?,
    showCoordinates: Boolean,
    onSquareTap: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val moveProgress = remember { Animatable(1f) }
    LaunchedEffect(animatingMove?.id) {
        if (animatingMove != null) {
            moveProgress.snapTo(0f)
            moveProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 175, easing = FastOutSlowInEasing)
            )
        } else {
            moveProgress.snapTo(1f)
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "check_pulse")
    val checkPulse by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650),
            repeatMode = RepeatMode.Reverse
        ),
        label = "check_alpha"
    )

    val riverPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = XiangqiColors.BoardLine.toArgb()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            alpha = 215
        }
    }

    val coordPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = XiangqiColors.BoardLine.toArgb()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            alpha = 180
        }
    }

    val pieceTextPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
    }

    Box(
        modifier = modifier
            .aspectRatio(9f / 10.2f)
            .shadow(12.dp, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF5D341E), Color(0xFF3E2113))
                )
            )
            .border(1.5.dp, XiangqiColors.AntiqueGold.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .padding(6.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(10.dp))
                .pointerInput(flipped) {
                    detectTapGestures { tap ->
                        val cell = min(size.width / 9.2f, size.height / 10.4f)
                        val gridWidth = cell * 8f
                        val gridHeight = cell * 9f
                        val originX = (size.width - gridWidth) / 2f
                        val originY = (size.height - gridHeight) / 2f

                        val displayCol = ((tap.x - originX) / cell).roundToInt()
                        val displayRow = ((tap.y - originY) / cell).roundToInt()
                        if (displayRow in 0..9 && displayCol in 0..8) {
                            val boardRow = if (flipped) 9 - displayRow else displayRow
                            val boardCol = if (flipped) 8 - displayCol else displayCol
                            onSquareTap(Move.squareOf(boardRow, boardCol))
                        }
                    }
                }
        ) {
            // Sandalwood board surface gradient
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFEDD09E),
                        XiangqiColors.BoardWood,
                        Color(0xFFDFB87C)
                    ),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                )
            )

            // Subtle horizontal wood grain streaks
            for (i in 0..24) {
                val y = size.height * (i / 24f)
                drawLine(
                    color = Color(0x0D6B3D24),
                    start = Offset(0f, y),
                    end = Offset(size.width, y + 6f),
                    strokeWidth = 1.5f
                )
            }

            val cell = min(size.width / 9.2f, size.height / 10.4f)
            val gridWidth = cell * 8f
            val gridHeight = cell * 9f
            val ox = (size.width - gridWidth) / 2f
            val oy = (size.height - gridHeight) / 2f

            fun toDisplay(boardRow: Int, boardCol: Int): Offset {
                val dr = if (flipped) 9 - boardRow else boardRow
                val dc = if (flipped) 8 - boardCol else boardCol
                return Offset(ox + dc * cell, oy + dr * cell)
            }

            val lineColor = XiangqiColors.BoardLine
            val thinStroke = (cell * 0.032f).coerceAtLeast(1.5f)
            val frameStroke = thinStroke * 2.1f

            // Outer decorative frame around the 9x10 grid
            val framePad = cell * 0.14f
            drawRect(
                color = lineColor,
                topLeft = Offset(ox - framePad, oy - framePad),
                size = Size(gridWidth + framePad * 2f, gridHeight + framePad * 2f),
                style = Stroke(width = frameStroke)
            )
            drawRect(
                color = lineColor,
                topLeft = Offset(ox, oy),
                size = Size(gridWidth, gridHeight),
                style = Stroke(width = thinStroke)
            )

            // Horizontal lines (rows 0..9)
            for (r in 1..8) {
                val y = oy + r * cell
                drawLine(lineColor, Offset(ox, y), Offset(ox + gridWidth, y), strokeWidth = thinStroke)
            }

            // Vertical lines (broken across river for inner files 1..7)
            for (c in 1..7) {
                val x = ox + c * cell
                drawLine(lineColor, Offset(x, oy), Offset(x, oy + 4 * cell), strokeWidth = thinStroke)
                drawLine(lineColor, Offset(x, oy + 5 * cell), Offset(x, oy + gridHeight), strokeWidth = thinStroke)
            }

            // Palace diagonals (top and bottom)
            drawLine(lineColor, Offset(ox + 3 * cell, oy), Offset(ox + 5 * cell, oy + 2 * cell), strokeWidth = thinStroke)
            drawLine(lineColor, Offset(ox + 5 * cell, oy), Offset(ox + 3 * cell, oy + 2 * cell), strokeWidth = thinStroke)
            drawLine(lineColor, Offset(ox + 3 * cell, oy + 7 * cell), Offset(ox + 5 * cell, oy + 9 * cell), strokeWidth = thinStroke)
            drawLine(lineColor, Offset(ox + 5 * cell, oy + 7 * cell), Offset(ox + 3 * cell, oy + 9 * cell), strokeWidth = thinStroke)

            // Star / cross markers for cannons & pawns
            for ((r, c) in CANNON_AND_PAWN_MARKS) {
                drawStarMarker(ox + c * cell, oy + r * cell, c, cell, lineColor, thinStroke)
            }

            // River text: 楚 河  漢 界
            val riverCenterY = oy + 4.5f * cell
            riverPaint.textSize = cell * 0.48f
            val riverBaseline = riverCenterY - (riverPaint.descent() + riverPaint.ascent()) / 2f
            drawContext.canvas.nativeCanvas.apply {
                val leftText = if (flipped) "漢 界" else "楚 河"
                val rightText = if (flipped) "楚 河" else "漢 界"
                drawText(leftText, ox + 2f * cell, riverBaseline, riverPaint)
                drawText(rightText, ox + 6f * cell, riverBaseline, riverPaint)
            }

            // Optional file coordinate numbers
            if (showCoordinates) {
                coordPaint.textSize = cell * 0.27f
                val topLabels = if (flipped) RED_COORDS_BOTTOM.reversedArray() else BLACK_COORDS_TOP
                val bottomLabels = if (flipped) BLACK_COORDS_TOP.reversedArray() else RED_COORDS_BOTTOM
                val topY = oy - framePad - cell * 0.10f
                val bottomY = oy + gridHeight + framePad + cell * 0.30f
                drawContext.canvas.nativeCanvas.apply {
                    for (dc in 0..8) {
                        val x = ox + dc * cell
                        drawText(topLabels[dc], x, topY, coordPaint)
                        drawText(bottomLabels[dc], x, bottomY, coordPaint)
                    }
                }
            }

            // Last move corner brackets
            if (lastMove != null) {
                val fromPos = toDisplay(lastMove.fromRow, lastMove.fromCol)
                val toPos = toDisplay(lastMove.toRow, lastMove.toCol)
                drawCornerBrackets(fromPos, cell * 0.44f, XiangqiColors.AntiqueGold, thinStroke * 1.9f)
                drawCornerBrackets(toPos, cell * 0.44f, XiangqiColors.AntiqueGold, thinStroke * 1.9f)
            }

            // Hint move arrow
            if (hintMove != null) {
                val start = toDisplay(hintMove.fromRow, hintMove.fromCol)
                val end = toDisplay(hintMove.toRow, hintMove.toCol)
                drawHintArrow(start, end, cell)
            }

            // Checked king pulsing aura
            if (checkedKingSquare != null) {
                val kp = toDisplay(Move.rowOf(checkedKingSquare), Move.colOf(checkedKingSquare))
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            XiangqiColors.CrimsonBright.copy(alpha = checkPulse),
                            Color.Transparent
                        ),
                        center = kp,
                        radius = cell * 0.68f
                    ),
                    radius = cell * 0.68f,
                    center = kp
                )
            }

            // Draw pieces
            val anim = animatingMove
            val animFraction = moveProgress.value

            val baseRadius = cell * 0.43f
            for (sq in 0 until Move.BOARD_SIZE) {
                val piece = squares[sq]
                if (piece == Piece.EMPTY) continue
                if (anim != null && animFraction < 1f && sq == anim.to) {
                    continue // drawn separately along interpolated path
                }
                val center = toDisplay(Move.rowOf(sq), Move.colOf(sq))
                val isSelected = sq == selectedSquare
                val radius = if (isSelected) baseRadius * 1.09f else baseRadius
                drawXiangqiPiece(center, radius, piece, isSelected, pieceTextPaint)
            }

            // Animated moving piece on top
            if (anim != null && animFraction < 1f) {
                val fromCenter = toDisplay(Move.rowOf(anim.from), Move.colOf(anim.from))
                val toCenter = toDisplay(Move.rowOf(anim.to), Move.colOf(anim.to))
                val curCenter = Offset(
                    x = fromCenter.x + (toCenter.x - fromCenter.x) * animFraction,
                    y = fromCenter.y + (toCenter.y - fromCenter.y) * animFraction
                )
                drawXiangqiPiece(curCenter, baseRadius * 1.07f, anim.piece, isSelected = true, pieceTextPaint)
            }

            // Legal move indicators (drawn on top so capture rings are clearly visible)
            for (destSq in legalDestinations) {
                val center = toDisplay(Move.rowOf(destSq), Move.colOf(destSq))
                if (squares[destSq] == Piece.EMPTY) {
                    drawCircle(
                        color = XiangqiColors.JadeHint.copy(alpha = 0.80f),
                        radius = cell * 0.14f,
                        center = center
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.65f),
                        radius = cell * 0.06f,
                        center = center
                    )
                } else {
                    drawCircle(
                        color = XiangqiColors.CrimsonBright.copy(alpha = 0.88f),
                        radius = baseRadius * 1.06f,
                        center = center,
                        style = Stroke(width = cell * 0.065f)
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawStarMarker(
    cx: Float,
    cy: Float,
    col: Int,
    cell: Float,
    color: Color,
    strokeWidth: Float
) {
    val gap = cell * 0.09f
    val arm = cell * 0.18f

    fun corner(sx: Int, sy: Int) {
        val px = cx + sx * gap
        val py = cy + sy * gap
        drawLine(color, Offset(px, py), Offset(px + sx * arm, py), strokeWidth = strokeWidth)
        drawLine(color, Offset(px, py), Offset(px, py + sy * arm), strokeWidth = strokeWidth)
    }

    if (col > 0) {
        corner(-1, -1)
        corner(-1, 1)
    }
    if (col < 8) {
        corner(1, -1)
        corner(1, 1)
    }
}

private fun DrawScope.drawCornerBrackets(
    center: Offset,
    halfSize: Float,
    color: Color,
    strokeWidth: Float
) {
    val len = halfSize * 0.45f
    val signs = arrayOf(-1f to -1f, 1f to -1f, -1f to 1f, 1f to 1f)
    for ((sx, sy) in signs) {
        val vx = center.x + sx * halfSize
        val vy = center.y + sy * halfSize
        drawLine(color, Offset(vx, vy), Offset(vx - sx * len, vy), strokeWidth = strokeWidth, cap = StrokeCap.Square)
        drawLine(color, Offset(vx, vy), Offset(vx, vy - sy * len), strokeWidth = strokeWidth, cap = StrokeCap.Square)
    }
}

private fun DrawScope.drawHintArrow(start: Offset, end: Offset, cell: Float) {
    val color = XiangqiColors.JadeHint.copy(alpha = 0.88f)
    val stroke = cell * 0.09f
    val angle = atan2((end.y - start.y).toDouble(), (end.x - start.x).toDouble())
    val headLen = cell * 0.28f
    val lineEnd = Offset(
        end.x - (headLen * 0.55f * cos(angle)).toFloat(),
        end.y - (headLen * 0.55f * sin(angle)).toFloat()
    )
    drawLine(color, start, lineEnd, strokeWidth = stroke, cap = StrokeCap.Round)

    val p1 = Offset(
        end.x - (headLen * cos(angle - PI / 6.0)).toFloat(),
        end.y - (headLen * sin(angle - PI / 6.0)).toFloat()
    )
    val p2 = Offset(
        end.x - (headLen * cos(angle + PI / 6.0)).toFloat(),
        end.y - (headLen * sin(angle + PI / 6.0)).toFloat()
    )
    val path = Path().apply {
        moveTo(end.x, end.y)
        lineTo(p1.x, p1.y)
        lineTo(p2.x, p2.y)
        close()
    }
    drawPath(path, color = color)
}

private fun DrawScope.drawXiangqiPiece(
    center: Offset,
    radius: Float,
    piece: Int,
    isSelected: Boolean,
    textPaint: Paint
) {
    val isRed = Piece.isRed(piece)
    val inkColor = if (isRed) XiangqiColors.VermilionRed else XiangqiColors.LacquerInk

    // Soft drop shadow
    drawCircle(
        color = Color.Black.copy(alpha = if (isSelected) 0.45f else 0.32f),
        radius = radius * 1.03f,
        center = center + Offset(radius * 0.08f, radius * 0.12f)
    )

    // Outer wooden rim
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFF6E3BE), Color(0xFFD5A96E)),
            center = center - Offset(radius * 0.25f, radius * 0.25f),
            radius = radius * 1.3f
        ),
        radius = radius,
        center = center
    )

    // Selection glow ring
    if (isSelected) {
        drawCircle(
            color = XiangqiColors.GoldBright,
            radius = radius * 1.06f,
            center = center,
            style = Stroke(width = radius * 0.11f)
        )
    } else {
        drawCircle(
            color = Color(0xFF8C5D32),
            radius = radius,
            center = center,
            style = Stroke(width = radius * 0.055f)
        )
    }

    // Top ivory face
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFF8EA), Color(0xFFF2D9AE)),
            center = center - Offset(radius * 0.2f, radius * 0.2f),
            radius = radius * 1.05f
        ),
        radius = radius * 0.87f,
        center = center
    )

    // Carved inner colored circle
    drawCircle(
        color = inkColor.copy(alpha = 0.88f),
        radius = radius * 0.76f,
        center = center,
        style = Stroke(width = radius * 0.06f)
    )

    // Piece Chinese character
    val ch = Piece.displayChar(piece)
    textPaint.color = inkColor.toArgb()
    textPaint.textSize = radius * 1.06f
    val baseline = center.y - (textPaint.descent() + textPaint.ascent()) / 2f
    drawContext.canvas.nativeCanvas.drawText(ch, center.x, baseline, textPaint)
}
