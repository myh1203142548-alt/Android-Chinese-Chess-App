package com.xiangqi.android.ui.study

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.LastPage
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.FirstPage
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiangqi.android.engine.Board
import com.xiangqi.android.engine.Move
import com.xiangqi.android.engine.MoveGenerator
import com.xiangqi.android.engine.Notation
import com.xiangqi.android.engine.Piece
import com.xiangqi.android.engine.Side
import com.xiangqi.android.game.AnimatingMove
import com.xiangqi.android.study.ChessManual
import com.xiangqi.android.ui.components.XiangqiBoardCanvas
import com.xiangqi.android.ui.theme.XiangqiColors
import kotlinx.coroutines.delay

private enum class StudyMode(val displayName: String) {
    WALKTHROUGH("打谱讲解"),
    PRACTICE("互动演练")
}

private data class StudySnapshot(
    val stepIndex: Int,
    val squares: List<Int>,
    val sideToMove: Side,
    val lastMove: Move?,
    val lastMover: Side?,
    val notation: String?,
    val commentary: String,
    val checkedKingSquare: Int?,
    val fen: String,
    val legalMovesFromMap: Map<Int, Set<Int>>
)

private enum class PracticeFeedbackType {
    NEUTRAL,
    CORRECT,
    WRONG,
    COMPLETE
}

private data class PracticeFeedback(
    val type: PracticeFeedbackType,
    val message: String
)

@Composable
fun ManualStudyScreen(
    manual: ChessManual,
    showCoordinates: Boolean,
    onBack: () -> Unit,
    onMarkMastered: (String) -> Unit,
    onPracticePosition: (fen: String, side: Side) -> Unit
) {
    val snapshots = remember(manual.id) { buildSnapshots(manual) }

    var studyMode by remember(manual.id) { mutableStateOf(StudyMode.WALKTHROUGH) }
    var currentStep by remember(manual.id) { mutableIntStateOf(0) }
    var flipped by remember(manual.id) { mutableStateOf(manual.practiceSide == Side.BLACK) }
    var isAutoPlaying by remember(manual.id) { mutableStateOf(false) }

    var selectedSquare by remember(manual.id) { mutableStateOf<Int?>(null) }
    var hintMove by remember(manual.id) { mutableStateOf<Move?>(null) }
    var animatingMove by remember(manual.id) { mutableStateOf<AnimatingMove?>(null) }
    var animCounter by remember(manual.id) { mutableLongStateOf(0L) }
    var practiceFeedback by remember(manual.id) {
        mutableStateOf(
            PracticeFeedback(
                type = PracticeFeedbackType.NEUTRAL,
                message = "请按棋谱招法行棋，走错可重试或点击「看提示」。"
            )
        )
    }

    val currentSnapshot = snapshots[currentStep.coerceIn(0, snapshots.lastIndex)]
    val isComplete = currentStep >= manual.steps.size
    val expectedNextMove = remember(manual.id, currentStep) {
        if (currentStep < manual.steps.size) snapshots[currentStep + 1].lastMove else null
    }

    fun jumpToStep(targetStep: Int, animateForward: Boolean) {
        val clamped = targetStep.coerceIn(0, manual.steps.size)
        val prev = currentStep
        currentStep = clamped
        selectedSquare = null
        hintMove = null
        if (animateForward && clamped == prev + 1) {
            val m = snapshots[clamped].lastMove
            if (m != null) {
                val movedPiece = snapshots[clamped].squares[m.to]
                animatingMove = AnimatingMove(++animCounter, m.from, m.to, movedPiece)
            } else {
                animatingMove = null
            }
        } else {
            animatingMove = null
        }
    }

    fun resetPractice() {
        isAutoPlaying = false
        currentStep = 0
        selectedSquare = null
        hintMove = null
        animatingMove = null
        practiceFeedback = PracticeFeedback(
            type = PracticeFeedbackType.NEUTRAL,
            message = "请按棋谱招法行棋，走错可重试或点击「看提示」。"
        )
    }

    // Auto-play ticker in Walkthrough mode
    LaunchedEffect(isAutoPlaying, studyMode, currentStep) {
        if (studyMode == StudyMode.WALKTHROUGH && isAutoPlaying) {
            if (currentStep < manual.steps.size) {
                delay(1200L)
                if (currentStep < manual.steps.size) {
                    jumpToStep(currentStep + 1, animateForward = true)
                }
            } else {
                isAutoPlaying = false
            }
        }
    }

    // Auto-play opponent replies in Practice mode
    LaunchedEffect(studyMode, currentStep, manual.id) {
        if (studyMode == StudyMode.PRACTICE && currentStep < manual.steps.size) {
            val snap = snapshots[currentStep]
            if (snap.sideToMove != manual.practiceSide) {
                delay(450L)
                val nextIndex = currentStep + 1
                jumpToStep(nextIndex, animateForward = true)
                val nextSnap = snapshots[nextIndex]
                if (nextIndex >= manual.steps.size) {
                    onMarkMastered(manual.id)
                    practiceFeedback = PracticeFeedback(
                        type = PracticeFeedbackType.COMPLETE,
                        message = "演练完成！本谱已标记为「已掌握」。${nextSnap.commentary}"
                    )
                } else {
                    practiceFeedback = PracticeFeedback(
                        type = PracticeFeedbackType.NEUTRAL,
                        message = "对手应以「${nextSnap.notation}」：${nextSnap.commentary}"
                    )
                }
            }
        }
    }

    val chipListState = rememberLazyListState()
    LaunchedEffect(currentStep) {
        chipListState.animateScrollToItem(currentStep.coerceIn(0, snapshots.lastIndex))
    }

    val legalDestinationsForSelection = remember(studyMode, currentStep, selectedSquare) {
        if (studyMode == StudyMode.PRACTICE && selectedSquare != null) {
            currentSnapshot.legalMovesFromMap[selectedSquare] ?: emptySet()
        } else {
            emptySet()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(XiangqiColors.RosewoodDark, Color(0xFF1F110B))
                )
            )
            .systemBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回谱库",
                            tint = XiangqiColors.Parchment
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Column {
                        Text(
                            text = manual.title,
                            color = XiangqiColors.Parchment,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = manual.source,
                            color = XiangqiColors.GoldBright.copy(alpha = 0.85f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = { flipped = !flipped },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.SwapVert,
                        contentDescription = "翻转棋盘",
                        tint = XiangqiColors.GoldBright
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Mode switcher: 打谱讲解 vs 互动演练
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StudyMode.entries.forEach { mode ->
                    val selected = studyMode == mode
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                if (studyMode != mode) {
                                    studyMode = mode
                                    isAutoPlaying = false
                                    if (mode == StudyMode.PRACTICE) {
                                        resetPractice()
                                    } else {
                                        selectedSquare = null
                                        hintMove = null
                                    }
                                }
                            },
                        color = if (selected) XiangqiColors.AntiqueGold.copy(alpha = 0.25f) else XiangqiColors.RosewoodMid,
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) XiangqiColors.GoldBright else XiangqiColors.RosewoodLight
                        ),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = mode.displayName,
                            color = if (selected) XiangqiColors.GoldBright else XiangqiColors.Parchment,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 7.dp)
                        )
                    }
                }
            }

            // Board Area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                XiangqiBoardCanvas(
                    squares = currentSnapshot.squares,
                    flipped = flipped,
                    selectedSquare = selectedSquare,
                    legalDestinations = legalDestinationsForSelection,
                    lastMove = currentSnapshot.lastMove,
                    hintMove = hintMove,
                    checkedKingSquare = currentSnapshot.checkedKingSquare,
                    animatingMove = animatingMove,
                    showCoordinates = showCoordinates,
                    onSquareTap = { sq ->
                        if (studyMode != StudyMode.PRACTICE) return@XiangqiBoardCanvas
                        if (isComplete || currentSnapshot.sideToMove != manual.practiceSide) return@XiangqiBoardCanvas

                        val piece = currentSnapshot.squares[sq]
                        val curSel = selectedSquare
                        if (curSel != null && sq in legalDestinationsForSelection) {
                            val expected = expectedNextMove
                            if (expected != null && curSel == expected.from && sq == expected.to) {
                                val nextIdx = currentStep + 1
                                jumpToStep(nextIdx, animateForward = true)
                                val nextSnap = snapshots[nextIdx]
                                if (nextIdx >= manual.steps.size) {
                                    onMarkMastered(manual.id)
                                    practiceFeedback = PracticeFeedback(
                                        type = PracticeFeedbackType.COMPLETE,
                                        message = "演练完成！本谱已标记为「已掌握」。${nextSnap.commentary}"
                                    )
                                } else {
                                    practiceFeedback = PracticeFeedback(
                                        type = PracticeFeedbackType.CORRECT,
                                        message = "招法精准（${nextSnap.notation}）：${nextSnap.commentary}"
                                    )
                                }
                            } else {
                                selectedSquare = null
                                practiceFeedback = PracticeFeedback(
                                    type = PracticeFeedbackType.WRONG,
                                    message = "非本谱招法，请再思考一下或点击「看提示」。"
                                )
                            }
                            return@XiangqiBoardCanvas
                        }

                        if (Piece.belongsTo(piece, currentSnapshot.sideToMove)) {
                            selectedSquare = if (curSel == sq) null else sq
                            hintMove = null
                        } else if (curSel != null) {
                            selectedSquare = null
                        }
                    }
                )
            }

            // Horizontal move notation chip bar
            LazyRow(
                state = chipListState,
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(horizontal = 2.dp)
            ) {
                itemsIndexed(snapshots, key = { idx, _ -> idx }) { idx, snap ->
                    val isCurrent = idx == currentStep
                    val chipText = if (idx == 0) {
                        "开局"
                    } else {
                        val round = (idx + 1) / 2
                        val prefix = if (snap.lastMover == Side.RED) "$round." else ""
                        "$prefix${snap.notation ?: ""}"
                    }
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = studyMode == StudyMode.WALKTHROUGH) {
                                isAutoPlaying = false
                                jumpToStep(idx, animateForward = false)
                            },
                        color = when {
                            isCurrent -> XiangqiColors.AntiqueGold
                            idx < currentStep -> XiangqiColors.RosewoodLight
                            else -> XiangqiColors.RosewoodMid
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isCurrent) XiangqiColors.GoldBright else XiangqiColors.RosewoodLight
                        ),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = chipText,
                            color = if (isCurrent) Color.White else XiangqiColors.Parchment,
                            fontSize = 12.sp,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Commentary / Practice feedback card
            CommentaryCard(
                studyMode = studyMode,
                manual = manual,
                snapshot = currentSnapshot,
                totalSteps = manual.steps.size,
                isComplete = isComplete,
                feedback = practiceFeedback
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Bottom action controls
            if (studyMode == StudyMode.WALKTHROUGH) {
                WalkthroughControlsBar(
                    canStepBack = currentStep > 0,
                    canStepForward = currentStep < manual.steps.size,
                    isAutoPlaying = isAutoPlaying,
                    onFirst = {
                        isAutoPlaying = false
                        jumpToStep(0, animateForward = false)
                    },
                    onPrev = {
                        isAutoPlaying = false
                        jumpToStep(currentStep - 1, animateForward = false)
                    },
                    onToggleAuto = {
                        if (currentStep >= manual.steps.size) {
                            jumpToStep(0, animateForward = false)
                        }
                        isAutoPlaying = !isAutoPlaying
                    },
                    onNext = {
                        isAutoPlaying = false
                        jumpToStep(currentStep + 1, animateForward = true)
                    },
                    onLast = {
                        isAutoPlaying = false
                        jumpToStep(manual.steps.size, animateForward = false)
                    },
                    onPracticeHere = {
                        isAutoPlaying = false
                        onPracticePosition(currentSnapshot.fen, manual.practiceSide)
                    }
                )
            } else {
                PracticeControlsBar(
                    canHint = !isComplete && currentSnapshot.sideToMove == manual.practiceSide,
                    onReset = { resetPractice() },
                    onHint = { hintMove = expectedNextMove },
                    onPracticeHere = {
                        onPracticePosition(currentSnapshot.fen, manual.practiceSide)
                    }
                )
            }
        }
    }
}

@Composable
private fun CommentaryCard(
    studyMode: StudyMode,
    manual: ChessManual,
    snapshot: StudySnapshot,
    totalSteps: Int,
    isComplete: Boolean,
    feedback: PracticeFeedback
) {
    val headerText: String
    val headerColor: Color
    val bodyText: String

    if (studyMode == StudyMode.WALKTHROUGH) {
        headerColor = XiangqiColors.GoldBright
        if (snapshot.stepIndex == 0) {
            headerText = "开局局面（共 $totalSteps 步）"
            bodyText = snapshot.commentary
        } else {
            val sideName = if (snapshot.lastMover == Side.RED) "红方" else "黑方"
            headerText = "第 ${snapshot.stepIndex}/$totalSteps 步 · $sideName：${snapshot.notation ?: ""}"
            bodyText = snapshot.commentary
        }
    } else {
        val practiceSideText = if (manual.practiceSide == Side.RED) "红方" else "黑方"
        headerColor = when (feedback.type) {
            PracticeFeedbackType.CORRECT, PracticeFeedbackType.COMPLETE -> Color(0xFF4ADE80)
            PracticeFeedbackType.WRONG -> Color(0xFFF87171)
            PracticeFeedbackType.NEUTRAL -> XiangqiColors.GoldBright
        }
        headerText = when {
            isComplete -> "演练通关（第 $totalSteps/$totalSteps 步）"
            snapshot.sideToMove == manual.practiceSide -> "轮到你走${practiceSideText}棋谱招法（第 ${snapshot.stepIndex + 1}/$totalSteps 步）"
            else -> "对手思考应招中…"
        }
        bodyText = feedback.message
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = XiangqiColors.RosewoodMid,
        border = BorderStroke(
            width = 1.dp,
            color = if (isComplete && studyMode == StudyMode.PRACTICE) Color(0xFF4ADE80) else XiangqiColors.RosewoodLight
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isComplete && studyMode == StudyMode.PRACTICE) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = Color(0xFF4ADE80),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                }
                Text(
                    text = headerText,
                    color = headerColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = bodyText,
                color = XiangqiColors.Parchment,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WalkthroughControlsBar(
    canStepBack: Boolean,
    canStepForward: Boolean,
    isAutoPlaying: Boolean,
    onFirst: () -> Unit,
    onPrev: () -> Unit,
    onToggleAuto: () -> Unit,
    onNext: () -> Unit,
    onLast: () -> Unit,
    onPracticeHere: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = XiangqiColors.RosewoodMid,
        border = BorderStroke(1.dp, XiangqiColors.RosewoodLight)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StudyIconButton(Icons.Filled.FirstPage, "开局", canStepBack, onFirst)
                StudyIconButton(Icons.Filled.ChevronLeft, "上一步", canStepBack, onPrev)
                StudyIconButton(
                    icon = if (isAutoPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    label = if (isAutoPlaying) "暂停" else "自动",
                    enabled = true,
                    highlight = isAutoPlaying,
                    onClick = onToggleAuto
                )
                StudyIconButton(Icons.Filled.ChevronRight, "下一步", canStepForward, onNext)
                StudyIconButton(Icons.AutoMirrored.Filled.LastPage, "终局", canStepForward, onLast)
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onPracticeHere),
                color = XiangqiColors.VermilionRed,
                shape = RoundedCornerShape(8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.SportsEsports,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "由此局面人机实战",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun PracticeControlsBar(
    canHint: Boolean,
    onReset: () -> Unit,
    onHint: () -> Unit,
    onPracticeHere: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = XiangqiColors.RosewoodMid,
        border = BorderStroke(1.dp, XiangqiColors.RosewoodLight)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StudyPillButton(
                icon = Icons.Filled.Replay,
                label = "重新演练",
                enabled = true,
                containerColor = XiangqiColors.RosewoodDark,
                contentColor = XiangqiColors.Parchment,
                onClick = onReset,
                modifier = Modifier.weight(1f)
            )
            StudyPillButton(
                icon = Icons.Filled.Lightbulb,
                label = "看提示",
                enabled = canHint,
                containerColor = XiangqiColors.RosewoodDark,
                contentColor = XiangqiColors.GoldBright,
                onClick = onHint,
                modifier = Modifier.weight(0.9f)
            )
            StudyPillButton(
                icon = Icons.Filled.SportsEsports,
                label = "人机实战",
                enabled = true,
                containerColor = XiangqiColors.VermilionRed,
                contentColor = Color.White,
                onClick = onPracticeHere,
                modifier = Modifier.weight(1.1f)
            )
        }
    }
}

@Composable
private fun StudyIconButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    highlight: Boolean = false
) {
    val tint = when {
        highlight -> XiangqiColors.GoldBright
        enabled -> XiangqiColors.Parchment
        else -> XiangqiColors.MutedCream.copy(alpha = 0.35f)
    }
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        Text(text = label, color = tint, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun StudyPillButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val alpha = if (enabled) 1f else 0.4f
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick),
        color = containerColor.copy(alpha = alpha),
        border = BorderStroke(1.dp, XiangqiColors.RosewoodLight),
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(vertical = 9.dp, horizontal = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor.copy(alpha = alpha),
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                color = contentColor.copy(alpha = alpha),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

private fun buildSnapshots(manual: ChessManual): List<StudySnapshot> {
    val board = Board.fromFen(manual.initialFen)
    val result = ArrayList<StudySnapshot>(manual.steps.size + 1)

    fun legalMapFor(b: Board): Map<Int, Set<Int>> =
        MoveGenerator.generateLegalMoves(b).groupBy({ it.from }, { it.to })
            .mapValues { (_, list) -> list.toSet() }

    fun checkedKingSq(b: Board): Int? =
        if (b.isInCheck(b.sideToMove)) {
            if (b.sideToMove == Side.RED) b.redKingSq else b.blackKingSq
        } else null

    result.add(
        StudySnapshot(
            stepIndex = 0,
            squares = board.squares.toList(),
            sideToMove = board.sideToMove,
            lastMove = null,
            lastMover = null,
            notation = null,
            commentary = manual.summary,
            checkedKingSquare = checkedKingSq(board),
            fen = board.toFen(),
            legalMovesFromMap = legalMapFor(board)
        )
    )

    for ((idx, step) in manual.steps.withIndex()) {
        val mover = board.sideToMove
        val move = step.toMove(board)
        val notation = Notation.format(board, move)
        board.makeMove(move)
        result.add(
            StudySnapshot(
                stepIndex = idx + 1,
                squares = board.squares.toList(),
                sideToMove = board.sideToMove,
                lastMove = move,
                lastMover = mover,
                notation = notation,
                commentary = step.commentary,
                checkedKingSquare = checkedKingSq(board),
                fen = board.toFen(),
                legalMovesFromMap = legalMapFor(board)
            )
        )
    }
    return result
}
