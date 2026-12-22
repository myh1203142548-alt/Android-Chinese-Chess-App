package com.xiangqi.android.ui.history

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.FirstPage
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiangqi.android.engine.Board
import com.xiangqi.android.engine.Difficulty
import com.xiangqi.android.engine.Evaluator
import com.xiangqi.android.engine.GameStatus
import com.xiangqi.android.engine.Move
import com.xiangqi.android.engine.Notation
import com.xiangqi.android.engine.Side
import com.xiangqi.android.engine.XiangqiAI
import com.xiangqi.android.game.AnimatingMove
import com.xiangqi.android.game.GameMode
import com.xiangqi.android.history.GameHistoryEntry
import com.xiangqi.android.history.ReplayFrame
import com.xiangqi.android.history.buildReplayFrames
import com.xiangqi.android.ui.components.XiangqiBoardCanvas
import com.xiangqi.android.ui.components.formatGameOutcome
import com.xiangqi.android.ui.theme.XiangqiColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
fun GameReplayScreen(
    entry: GameHistoryEntry,
    showCoordinates: Boolean,
    onBack: () -> Unit,
    onContinueFromPosition: (fen: String, playerSide: Side) -> Unit
) {
    val frames = remember(entry.id) { buildReplayFrames(entry) }
    var currentStep by remember(entry.id) { mutableIntStateOf(0) }
    var flipped by remember(entry.id) {
        mutableStateOf(entry.gameMode == GameMode.VS_AI && entry.playerSide == Side.BLACK)
    }
    var isAutoPlaying by remember(entry.id) { mutableStateOf(false) }
    var animatingMove by remember(entry.id) { mutableStateOf<AnimatingMove?>(null) }
    var animCounter by remember(entry.id) { mutableLongStateOf(0L) }

    // AI analysis state for the currently viewed step
    var analyzeRequestId by remember(entry.id) { mutableLongStateOf(0L) }
    var analyzeTargetStep by remember(entry.id) { mutableStateOf<Int?>(null) }
    var isAnalyzing by remember(entry.id) { mutableStateOf(false) }
    var hintMove by remember(entry.id) { mutableStateOf<Move?>(null) }
    var hintNotation by remember(entry.id) { mutableStateOf<String?>(null) }

    val frame = frames[currentStep.coerceIn(0, frames.lastIndex)]
    val maxStep = frames.lastIndex

    fun jumpToStep(targetStep: Int, animateForward: Boolean) {
        val clamped = targetStep.coerceIn(0, maxStep)
        val prev = currentStep
        currentStep = clamped
        analyzeTargetStep = null
        isAnalyzing = false
        hintMove = null
        hintNotation = null
        if (animateForward && clamped == prev + 1) {
            val m = frames[clamped].lastMove
            if (m != null) {
                val movedPiece = frames[clamped].squares[m.to]
                animatingMove = AnimatingMove(++animCounter, m.from, m.to, movedPiece)
            } else {
                animatingMove = null
            }
        } else {
            animatingMove = null
        }
    }

    // Auto-play ticker
    LaunchedEffect(isAutoPlaying, currentStep) {
        if (isAutoPlaying) {
            if (currentStep < maxStep) {
                delay(1100L)
                if (currentStep < maxStep) {
                    jumpToStep(currentStep + 1, animateForward = true)
                }
            } else {
                isAutoPlaying = false
            }
        }
    }

    // Background AI best-move analysis for the current step
    LaunchedEffect(analyzeRequestId, analyzeTargetStep) {
        val target = analyzeTargetStep ?: return@LaunchedEffect
        if (target != currentStep) return@LaunchedEffect
        val targetFrame = frames[target]
        isAnalyzing = true
        hintMove = null
        hintNotation = null
        val result = withContext(Dispatchers.Default) {
            val board = runCatching { Board.fromFen(targetFrame.fen) }.getOrElse { Board.initial() }
            if (GameStatus.evaluate(board).isGameOver) {
                null
            } else {
                val best = XiangqiAI().findBestMove(board, Difficulty.HARD) { !isActive }
                val note = best?.let { Notation.format(board, it) }
                if (best != null && note != null) best to note else null
            }
        }
        if (isActive && analyzeTargetStep == currentStep) {
            isAnalyzing = false
            hintMove = result?.first
            hintNotation = result?.second
        }
    }

    val chipListState = rememberLazyListState()
    LaunchedEffect(currentStep) {
        chipListState.animateScrollToItem(currentStep.coerceIn(0, maxStep))
    }

    val (outcomeTitle, outcomeReason) = formatGameOutcome(entry.status, entry.gameMode, entry.playerSide)
    val headerTitle = when {
        entry.status == GameStatus.PLAYING -> "未完对局复盘"
        entry.gameMode == GameMode.VS_AI -> "人机 · ${entry.difficulty.displayName} · $outcomeTitle"
        entry.gameMode == GameMode.LAN_PVP -> "联机对战 · $outcomeTitle"
        else -> "双人同屏 · $outcomeTitle"
    }
    val dateStr = remember(entry.timestampMs) {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(entry.timestampMs))
    }
    val rounds = (entry.moves.size + 1) / 2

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
                            contentDescription = "返回历史",
                            tint = XiangqiColors.Parchment
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Column {
                        Text(
                            text = headerTitle,
                            color = XiangqiColors.Parchment,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val sub = if (outcomeReason.isNotEmpty()) {
                            "$dateStr · $outcomeReason · 共 $rounds 回合"
                        } else {
                            "$dateStr · 共 ${entry.moves.size} 步"
                        }
                        Text(
                            text = sub,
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

            // Advantage evaluation bar
            AdvantageBar(redAdvantageCp = frame.redAdvantageCp)

            // Center Board
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                XiangqiBoardCanvas(
                    squares = frame.squares,
                    flipped = flipped,
                    selectedSquare = null,
                    legalDestinations = emptySet(),
                    lastMove = frame.lastMove,
                    hintMove = hintMove,
                    checkedKingSquare = frame.checkedKingSquare,
                    animatingMove = animatingMove,
                    showCoordinates = showCoordinates,
                    onSquareTap = {}
                )
            }

            // Move notation chip bar
            LazyRow(
                state = chipListState,
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(horizontal = 2.dp)
            ) {
                itemsIndexed(frames, key = { idx, _ -> idx }) { idx, item ->
                    val isCurrent = idx == currentStep
                    val chipText = if (idx == 0) {
                        "开局"
                    } else {
                        val round = (idx + 1) / 2
                        val prefix = if (item.lastMover == Side.RED) "$round." else ""
                        "$prefix${item.notation ?: ""}"
                    }
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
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

            // Replay step & AI analysis status card
            ReplayStatusCard(
                frame = frame,
                totalSteps = maxStep,
                isAnalyzing = isAnalyzing,
                hintNotation = hintNotation
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Bottom replay controls
            ReplayControlsBar(
                canStepBack = currentStep > 0,
                canStepForward = currentStep < maxStep,
                isAutoPlaying = isAutoPlaying,
                isAnalyzing = isAnalyzing,
                onFirst = {
                    isAutoPlaying = false
                    jumpToStep(0, animateForward = false)
                },
                onPrev = {
                    isAutoPlaying = false
                    jumpToStep(currentStep - 1, animateForward = false)
                },
                onToggleAuto = {
                    if (currentStep >= maxStep) {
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
                    jumpToStep(maxStep, animateForward = false)
                },
                onAnalyze = {
                    isAutoPlaying = false
                    analyzeTargetStep = currentStep
                    analyzeRequestId++
                },
                onContinueHere = {
                    isAutoPlaying = false
                    onContinueFromPosition(frame.fen, entry.playerSide)
                }
            )
        }
    }
}

@Composable
private fun AdvantageBar(redAdvantageCp: Int) {
    val targetRedRatio = when {
        redAdvantageCp >= Evaluator.MATE_THRESHOLD -> 0.96f
        redAdvantageCp <= -Evaluator.MATE_THRESHOLD -> 0.04f
        else -> (0.5f + redAdvantageCp / 1400f).coerceIn(0.08f, 0.92f)
    }
    val redRatio by animateFloatAsState(targetValue = targetRedRatio, label = "eval_ratio")

    val labelText = when {
        redAdvantageCp >= Evaluator.MATE_THRESHOLD -> "红方胜势"
        redAdvantageCp <= -Evaluator.MATE_THRESHOLD -> "黑方胜势"
        abs(redAdvantageCp) < 35 -> "局势均衡"
        redAdvantageCp > 0 -> "红优 +${String.format(Locale.US, "%.1f", redAdvantageCp / 100.0)}"
        else -> "黑优 +${String.format(Locale.US, "%.1f", -redAdvantageCp / 100.0)}"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "红",
            color = Color(0xFFF87171),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .border(1.dp, XiangqiColors.AntiqueGold.copy(alpha = 0.5f), RoundedCornerShape(5.dp))
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(redRatio)
                        .fillMaxHeight()
                        .background(XiangqiColors.VermilionRed)
                )
                Box(
                    modifier = Modifier
                        .weight(1f - redRatio)
                        .fillMaxHeight()
                        .background(Color(0xFF1F1F1F))
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .width(1.5.dp)
                    .fillMaxHeight()
                    .background(XiangqiColors.GoldBright.copy(alpha = 0.85f))
            )
        }

        Text(
            text = "黑",
            color = XiangqiColors.Parchment,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = labelText,
            color = XiangqiColors.GoldBright,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun ReplayStatusCard(
    frame: ReplayFrame,
    totalSteps: Int,
    isAnalyzing: Boolean,
    hintNotation: String?
) {
    val turnSide = if (frame.sideToMove == Side.RED) "轮到红方" else "轮到黑方"
    val stepTitle = if (frame.stepIndex == 0) {
        "初始局面（共 $totalSteps 步）· $turnSide"
    } else {
        val moverName = if (frame.lastMover == Side.RED) "红方" else "黑方"
        val tags = buildList {
            if (frame.isCapture) add("吃子")
            if (frame.isCheck) add("将军")
        }.joinToString(" · ")
        val suffix = if (tags.isNotEmpty()) " [$tags]" else ""
        "第 ${frame.stepIndex}/$totalSteps 步 · $moverName：${frame.notation ?: ""}$suffix"
    }

    val analysisLine = when {
        isAnalyzing -> "AI 正在深度分析当前局面…"
        hintNotation != null -> "AI 支招推荐（$turnSide）：$hintNotation"
        else -> "点击下方「AI 支招」可分析当前最佳着法，或「由此局面续弈」重新挑战。"
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = XiangqiColors.RosewoodMid,
        border = BorderStroke(1.dp, XiangqiColors.RosewoodLight)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = stepTitle,
                color = XiangqiColors.GoldBright,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = analysisLine,
                color = if (hintNotation != null) Color(0xFF4ADE80) else XiangqiColors.ParchmentWarm,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ReplayControlsBar(
    canStepBack: Boolean,
    canStepForward: Boolean,
    isAutoPlaying: Boolean,
    isAnalyzing: Boolean,
    onFirst: () -> Unit,
    onPrev: () -> Unit,
    onToggleAuto: () -> Unit,
    onNext: () -> Unit,
    onLast: () -> Unit,
    onAnalyze: () -> Unit,
    onContinueHere: () -> Unit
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
                ReplayIconButton(Icons.Filled.FirstPage, "开局", canStepBack, onFirst)
                ReplayIconButton(Icons.Filled.ChevronLeft, "上一步", canStepBack, onPrev)
                ReplayIconButton(
                    icon = if (isAutoPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    label = if (isAutoPlaying) "暂停" else "自动",
                    enabled = true,
                    highlight = isAutoPlaying,
                    onClick = onToggleAuto
                )
                ReplayIconButton(Icons.Filled.ChevronRight, "下一步", canStepForward, onNext)
                ReplayIconButton(Icons.AutoMirrored.Filled.LastPage, "终局", canStepForward, onLast)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = !isAnalyzing, onClick = onAnalyze),
                    color = XiangqiColors.RosewoodDark,
                    border = BorderStroke(1.dp, XiangqiColors.AntiqueGold.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lightbulb,
                            contentDescription = null,
                            tint = XiangqiColors.GoldBright,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (isAnalyzing) "分析中…" else "AI 支招",
                            color = XiangqiColors.GoldBright,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .weight(1.2f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onContinueHere),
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
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "由此局面续弈",
                            color = Color.White,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReplayIconButton(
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
