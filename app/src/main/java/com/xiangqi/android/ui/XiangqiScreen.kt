package com.xiangqi.android.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import com.xiangqi.android.challenge.ChallengeRepository
import com.xiangqi.android.engine.Piece
import com.xiangqi.android.engine.Side
import com.xiangqi.android.game.BannerType
import com.xiangqi.android.game.GameMode
import com.xiangqi.android.game.GameUiState
import com.xiangqi.android.game.GameViewModel
import com.xiangqi.android.lan.LanConnectionPhase
import com.xiangqi.android.lan.LanIncomingPrompt
import com.xiangqi.android.lan.LanUiState
import com.xiangqi.android.ui.components.ChallengeResultDialog
import com.xiangqi.android.ui.components.GameOverDialog
import com.xiangqi.android.ui.components.MoveHistoryBottomSheet
import com.xiangqi.android.ui.components.NewGameDialog
import com.xiangqi.android.ui.components.ResignConfirmDialog
import com.xiangqi.android.ui.components.XiangqiBoardCanvas
import com.xiangqi.android.ui.components.formatGameOutcome
import com.xiangqi.android.ui.theme.XiangqiColors
import kotlinx.coroutines.delay

@Composable
fun XiangqiScreen(
    viewModel: GameViewModel,
    onOpenChallenge: () -> Unit = {},
    onOpenLanLobby: () -> Unit = {},
    onOpenManualStudy: () -> Unit = {},
    onOpenGameHistory: () -> Unit = {},
    onReplayGame: (String) -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()
    val lanState by viewModel.lanState.collectAsState()
    var showNewGameDialog by remember { mutableStateOf(false) }
    var showMoveHistory by remember { mutableStateOf(false) }
    var showResignConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(state.bannerEvent?.id) {
        val id = state.bannerEvent?.id ?: return@LaunchedEffect
        delay(900L)
        viewModel.clearBanner(id)
    }

    LaunchedEffect(lanState.noticeMessage) {
        if (lanState.noticeMessage != null) {
            delay(2600L)
            viewModel.clearLanNotice()
        }
    }

    val isLanMode = state.gameMode == GameMode.LAN_PVP
    val isLanConnected = lanState.phase == LanConnectionPhase.CONNECTED

    val topSide = if (state.isBoardFlipped) Side.RED else Side.BLACK
    val bottomSide = if (state.isBoardFlipped) Side.BLACK else Side.RED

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
            // Top bar: Title + badge + sound
            TopHeaderBar(
                state = state,
                onToggleSound = viewModel::toggleSound,
                onReopenResult = viewModel::reopenGameOverDialog
            )

            // Feature navigation row: 闯关 / 联机 / 棋谱 / 历史
            FeatureNavRow(
                isLanConnected = isLanConnected,
                onOpenChallenge = onOpenChallenge,
                onOpenLanLobby = onOpenLanLobby,
                onOpenManualStudy = onOpenManualStudy,
                onOpenGameHistory = onOpenGameHistory
            )

            // Active Challenge HUD strip
            state.activeChallengeStage?.let { stage ->
                ActiveChallengeStrip(
                    stageNumber = stage.stageNumber,
                    stageTitle = stage.title,
                    undosUsed = state.challengeUndosUsed,
                    hintsUsed = state.challengeHintsUsed,
                    onChooseStage = onOpenChallenge
                )
            }

            // Active LAN HUD strip
            if (isLanMode) {
                ActiveLanStrip(
                    lanState = lanState,
                    canOfferDraw = isLanConnected && !state.status.isGameOver,
                    onOfferDraw = viewModel::offerLanDraw,
                    onExitLan = { viewModel.leaveLanSession(switchToOffline = true) }
                )
            }

            // Top player card (Opponent / Black by default)
            PlayerStatusCard(
                side = topSide,
                label = sideDisplayTitle(state, lanState, topSide),
                isCurrentTurn = !state.status.isGameOver && state.sideToMove == topSide,
                isThinking = state.isAiThinking && state.sideToMove == topSide,
                capturedPieces = if (topSide == Side.RED) state.capturedByRed else state.capturedByBlack,
                lastNotation = state.moveRecords.lastOrNull { it.side == topSide }?.notation
            )

            // Center Board
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                XiangqiBoardCanvas(
                    squares = state.squares,
                    flipped = state.isBoardFlipped,
                    selectedSquare = state.selectedSquare,
                    legalDestinations = state.legalDestinations,
                    lastMove = state.lastMove,
                    hintMove = state.hintMove,
                    checkedKingSquare = state.checkedKingSquare,
                    animatingMove = state.animatingMove,
                    showCoordinates = state.showCoordinates,
                    onSquareTap = viewModel::onSquareTapped
                )

                // Floating calligraphic toast for 吃 / 將軍 / 絕殺 / 困斃
                androidx.compose.animation.AnimatedVisibility(
                    visible = state.bannerEvent != null,
                    enter = fadeIn() + scaleIn(initialScale = 0.75f),
                    exit = fadeOut() + scaleOut(targetScale = 0.9f)
                ) {
                    val banner = state.bannerEvent
                    if (banner != null) {
                        val badgeColor = when (banner.type) {
                            BannerType.CHECK, BannerType.CHECKMATE, BannerType.STALEMATE ->
                                XiangqiColors.VermilionRed
                            BannerType.CAPTURE -> Color(0xFF5A3219)
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = badgeColor.copy(alpha = 0.92f),
                            border = BorderStroke(1.5.dp, XiangqiColors.GoldBright),
                            shadowElevation = 10.dp
                        ) {
                            Text(
                                text = banner.text,
                                color = XiangqiColors.Parchment,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 26.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }

            // Bottom player card (Human / Red by default)
            PlayerStatusCard(
                side = bottomSide,
                label = sideDisplayTitle(state, lanState, bottomSide),
                isCurrentTurn = !state.status.isGameOver && state.sideToMove == bottomSide,
                isThinking = state.isAiThinking && state.sideToMove == bottomSide,
                capturedPieces = if (bottomSide == Side.RED) state.capturedByRed else state.capturedByBlack,
                lastNotation = state.moveRecords.lastOrNull { it.side == bottomSide }?.notation
            )

            Spacer(modifier = Modifier.height(6.dp))

            // 5-action bottom toolbar
            BottomActionBar(
                newGameLabel = if (isLanMode) "再来" else "新局",
                canUndo = if (isLanMode) state.canUndo && isLanConnected else state.canUndo,
                canHint = !isLanMode && state.isHumanTurn && !state.isAiThinking && !state.isHintLoading,
                canResign = !state.status.isGameOver && (!isLanMode || isLanConnected),
                isHintLoading = state.isHintLoading,
                onNewGame = {
                    if (isLanMode) {
                        if (isLanConnected) {
                            viewModel.requestLanRematch(swapSides = true)
                        } else {
                            onOpenLanLobby()
                        }
                    } else {
                        showNewGameDialog = true
                    }
                },
                onUndo = {
                    if (isLanMode) viewModel.requestLanUndo() else viewModel.undoMove()
                },
                onHint = viewModel::requestHint,
                onShowHistory = { showMoveHistory = true },
                onResign = { showResignConfirm = true }
            )
        }
    }

    if (showNewGameDialog) {
        NewGameDialog(
            initialMode = if (state.gameMode == GameMode.LAN_PVP) GameMode.VS_AI else state.gameMode,
            initialSide = state.playerSide,
            initialDifficulty = state.difficulty,
            soundEnabled = state.soundEnabled,
            showCoordinates = state.showCoordinates,
            onDismiss = { showNewGameDialog = false },
            onStartGame = { mode, side, diff, sound, coords ->
                showNewGameDialog = false
                viewModel.startNewGame(mode, side, diff, sound, coords)
            }
        )
    }

    // Incoming LAN request dialogs (Undo / Draw / Rematch)
    when (val prompt = lanState.incomingPrompt) {
        is LanIncomingPrompt.UndoOffer -> {
            LanConfirmPromptDialog(
                title = "对手请求悔棋",
                body = "对手希望退回至第 ${prompt.targetPlyCount} 步，是否同意？",
                onAccept = { viewModel.respondLanUndo(true) },
                onDecline = { viewModel.respondLanUndo(false) }
            )
        }
        LanIncomingPrompt.DrawOffer -> {
            LanConfirmPromptDialog(
                title = "对手请求求和",
                body = "双方握手言和并结束本局，是否同意？",
                onAccept = { viewModel.respondLanDraw(true) },
                onDecline = { viewModel.respondLanDraw(false) }
            )
        }
        is LanIncomingPrompt.RematchOffer -> {
            LanConfirmPromptDialog(
                title = "对手邀请再来一局",
                body = if (prompt.swapSides) "将互换红黑先后手并开始新一局，是否接受？" else "将开始新一局联机对战，是否接受？",
                onAccept = { viewModel.respondLanRematch(true) },
                onDecline = { viewModel.respondLanRematch(false) }
            )
        }
        null -> Unit
    }

    if (showMoveHistory) {
        MoveHistoryBottomSheet(
            records = state.moveRecords,
            onDismiss = { showMoveHistory = false }
        )
    }

    if (showResignConfirm) {
        ResignConfirmDialog(
            onDismiss = { showResignConfirm = false },
            onConfirm = {
                showResignConfirm = false
                viewModel.resign()
            }
        )
    }

    if (state.showGameOverDialog && state.status.isGameOver) {
        val replayHandler: (() -> Unit)? = if (state.moveRecords.isNotEmpty()) {
            {
                viewModel.dismissGameOverDialog()
                val id = state.latestArchivedGameId ?: viewModel.saveCurrentGameToHistory()
                if (id != null) {
                    onReplayGame(id)
                }
            }
        } else null

        val stage = state.activeChallengeStage
        if (stage != null) {
            val nextStage = ChallengeRepository.nextStage(stage.stageNumber)
            ChallengeResultDialog(
                stage = stage,
                status = state.status,
                totalPlies = state.moveRecords.size,
                undosUsed = state.challengeUndosUsed,
                hintsUsed = state.challengeHintsUsed,
                starsEarned = state.lastChallengeStarsEarned,
                hasNextStage = nextStage != null,
                onNextStage = {
                    if (nextStage != null) {
                        viewModel.startChallengeStage(nextStage)
                    }
                },
                onRetryStage = { viewModel.startChallengeStage(stage) },
                onReplayGame = replayHandler,
                onBackToStages = {
                    viewModel.dismissGameOverDialog()
                    onOpenChallenge()
                },
                onInspectBoard = viewModel::dismissGameOverDialog
            )
        } else {
            GameOverDialog(
                status = state.status,
                gameMode = state.gameMode,
                playerSide = state.playerSide,
                totalPlies = state.moveRecords.size,
                onNewGame = {
                    viewModel.dismissGameOverDialog()
                    if (isLanMode) {
                        if (isLanConnected) {
                            viewModel.requestLanRematch(swapSides = true)
                        } else {
                            onOpenLanLobby()
                        }
                    } else {
                        showNewGameDialog = true
                    }
                },
                onInspectBoard = viewModel::dismissGameOverDialog,
                onReplayGame = replayHandler
            )
        }
    }
}

@Composable
private fun TopHeaderBar(
    state: GameUiState,
    onToggleSound: () -> Unit,
    onReopenResult: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "中国象棋",
                color = XiangqiColors.Parchment,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
            Spacer(modifier = Modifier.width(8.dp))
            if (state.status.isGameOver) {
                val (outcomeTitle, _) = formatGameOutcome(state.status, state.gameMode, state.playerSide)
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .clickable(onClick = onReopenResult),
                    color = XiangqiColors.VermilionRed,
                    shape = RoundedCornerShape(7.dp)
                ) {
                    Text(
                        text = outcomeTitle,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            } else {
                val badgeText = when {
                    state.activeChallengeStage != null -> "闯关 · 第${state.activeChallengeStage.stageNumber}关"
                    state.gameMode == GameMode.LAN_PVP -> "局域网联机"
                    state.gameMode == GameMode.VS_AI -> "人机 · ${state.difficulty.displayName}"
                    else -> "双人同屏"
                }
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = XiangqiColors.RosewoodLight,
                    border = BorderStroke(1.dp, XiangqiColors.AntiqueGold.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = badgeText,
                        color = XiangqiColors.GoldBright,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }

        IconButton(
            onClick = onToggleSound,
            modifier = Modifier.size(34.dp)
        ) {
            Icon(
                imageVector = if (state.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                contentDescription = "音效开关",
                tint = if (state.soundEnabled) XiangqiColors.GoldBright else XiangqiColors.MutedCream,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun FeatureNavRow(
    isLanConnected: Boolean,
    onOpenChallenge: () -> Unit,
    onOpenLanLobby: () -> Unit,
    onOpenManualStudy: () -> Unit,
    onOpenGameHistory: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        HeaderNavPill(
            icon = Icons.Filled.EmojiEvents,
            label = "闯关",
            showConnectedDot = false,
            onClick = onOpenChallenge,
            modifier = Modifier.weight(1f)
        )
        HeaderNavPill(
            icon = Icons.Filled.Wifi,
            label = "联机",
            showConnectedDot = isLanConnected,
            onClick = onOpenLanLobby,
            modifier = Modifier.weight(1f)
        )
        HeaderNavPill(
            icon = Icons.AutoMirrored.Filled.MenuBook,
            label = "棋谱",
            showConnectedDot = false,
            onClick = onOpenManualStudy,
            modifier = Modifier.weight(1f)
        )
        HeaderNavPill(
            icon = Icons.Filled.History,
            label = "历史",
            showConnectedDot = false,
            onClick = onOpenGameHistory,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun HeaderNavPill(
    icon: ImageVector,
    label: String,
    showConnectedDot: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        color = XiangqiColors.RosewoodLight,
        border = BorderStroke(1.dp, XiangqiColors.AntiqueGold.copy(alpha = 0.65f)),
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = XiangqiColors.GoldBright,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = label,
                color = XiangqiColors.GoldBright,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
            if (showConnectedDot) {
                Spacer(modifier = Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF4ADE80))
                )
            }
        }
    }
}

@Composable
private fun ActiveLanStrip(
    lanState: LanUiState,
    canOfferDraw: Boolean,
    onOfferDraw: () -> Unit,
    onExitLan: () -> Unit
) {
    val statusText = when {
        lanState.pendingOutgoingAction != null -> lanState.pendingOutgoingAction
        lanState.noticeMessage != null -> lanState.noticeMessage
        lanState.phase == LanConnectionPhase.CONNECTED -> "已连接 · 对手：${lanState.opponentName.ifBlank { "棋友" }}"
        lanState.phase == LanConnectionPhase.DISCONNECTED -> "连接已断开"
        else -> "联机模式"
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        shape = RoundedCornerShape(8.dp),
        color = if (lanState.phase == LanConnectionPhase.CONNECTED) {
            Color(0xFF14532D).copy(alpha = 0.65f)
        } else {
            XiangqiColors.VermilionRed.copy(alpha = 0.35f)
        },
        border = BorderStroke(
            1.dp,
            if (lanState.phase == LanConnectionPhase.CONNECTED) Color(0xFF4ADE80).copy(alpha = 0.6f)
            else XiangqiColors.CrimsonBright.copy(alpha = 0.7f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = statusText,
                color = XiangqiColors.Parchment,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (canOfferDraw) {
                    Text(
                        text = "求和",
                        color = XiangqiColors.GoldBright,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(XiangqiColors.RosewoodDark)
                            .clickable(onClick = onOfferDraw)
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = "退出",
                    color = Color(0xFFFCA5A5),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(XiangqiColors.RosewoodDark)
                        .clickable(onClick = onExitLan)
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun LanConfirmPromptDialog(
    title: String,
    body: String,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDecline,
        containerColor = XiangqiColors.RosewoodMid,
        titleContentColor = XiangqiColors.GoldBright,
        textContentColor = XiangqiColors.Parchment,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { Text(body, fontSize = 14.sp) },
        confirmButton = {
            Button(
                onClick = onAccept,
                colors = ButtonDefaults.buttonColors(containerColor = XiangqiColors.VermilionRed)
            ) {
                Text("同意", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDecline) {
                Text("拒绝", color = XiangqiColors.MutedCream)
            }
        }
    )
}

@Composable
private fun ActiveChallengeStrip(
    stageNumber: Int,
    stageTitle: String,
    undosUsed: Int,
    hintsUsed: Int,
    onChooseStage: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        shape = RoundedCornerShape(8.dp),
        color = XiangqiColors.AntiqueGold.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, XiangqiColors.GoldBright.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "闯关第 $stageNumber 关 · $stageTitle  |  悔棋 $undosUsed · 提示 $hintsUsed",
                color = XiangqiColors.GoldBright,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "选关",
                color = XiangqiColors.Parchment,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(XiangqiColors.RosewoodLight)
                    .clickable(onClick = onChooseStage)
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun PlayerStatusCard(
    side: Side,
    label: String,
    isCurrentTurn: Boolean,
    isThinking: Boolean,
    capturedPieces: List<Int>,
    lastNotation: String?
) {
    val accent = if (side == Side.RED) XiangqiColors.VermilionRed else Color(0xFF2D2D2D)
    val borderColor = if (isCurrentTurn) XiangqiColors.GoldBright else XiangqiColors.RosewoodLight

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = XiangqiColors.RosewoodMid.copy(alpha = 0.92f),
        border = BorderStroke(if (isCurrentTurn) 1.5.dp else 1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(accent),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (side == Side.RED) "帥" else "將",
                        color = XiangqiColors.Parchment,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = label,
                            color = XiangqiColors.Parchment,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (isThinking) {
                            Spacer(modifier = Modifier.width(8.dp))
                            CircularProgressIndicator(
                                modifier = Modifier.size(13.dp),
                                strokeWidth = 2.dp,
                                color = XiangqiColors.GoldBright
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "思考中…",
                                color = XiangqiColors.GoldBright,
                                fontSize = 11.sp
                            )
                        } else if (isCurrentTurn) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "行棋中",
                                color = XiangqiColors.GoldBright,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    if (capturedPieces.isNotEmpty()) {
                        val capturedText = "吃子: " + capturedPieces.takeLast(10).joinToString("") {
                            Piece.displayChar(it)
                        }
                        Text(
                            text = capturedText,
                            color = XiangqiColors.MutedCream,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (lastNotation != null) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = XiangqiColors.RosewoodDark
                ) {
                    Text(
                        text = lastNotation,
                        color = XiangqiColors.ParchmentWarm,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomActionBar(
    newGameLabel: String,
    canUndo: Boolean,
    canHint: Boolean,
    canResign: Boolean,
    isHintLoading: Boolean,
    onNewGame: () -> Unit,
    onUndo: () -> Unit,
    onHint: () -> Unit,
    onShowHistory: () -> Unit,
    onResign: () -> Unit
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
                .padding(vertical = 6.dp, horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ActionItem(
                icon = Icons.Filled.AddCircleOutline,
                label = newGameLabel,
                enabled = true,
                onClick = onNewGame
            )
            ActionItem(
                icon = Icons.AutoMirrored.Filled.Undo,
                label = "悔棋",
                enabled = canUndo,
                onClick = onUndo
            )
            ActionItem(
                icon = Icons.Filled.Lightbulb,
                label = if (isHintLoading) "算棋" else "提示",
                enabled = canHint,
                onClick = onHint
            )
            ActionItem(
                icon = Icons.AutoMirrored.Filled.FormatListBulleted,
                label = "棋谱",
                enabled = true,
                onClick = onShowHistory
            )
            ActionItem(
                icon = Icons.Filled.Flag,
                label = "认输",
                enabled = canResign,
                onClick = onResign
            )
        }
    }
}

@Composable
private fun ActionItem(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val tint = if (enabled) XiangqiColors.Parchment else XiangqiColors.MutedCream.copy(alpha = 0.35f)
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = tint,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

private fun sideDisplayTitle(state: GameUiState, lanState: LanUiState, side: Side): String {
    val sideName = if (side == Side.RED) "红方" else "黑方"
    return when (state.gameMode) {
        GameMode.VS_AI -> {
            if (side == state.playerSide) {
                "$sideName（玩家）"
            } else {
                val stage = state.activeChallengeStage
                if (stage != null) {
                    "$sideName（${stage.opponentName} · ${stage.difficulty.displayName}）"
                } else {
                    "$sideName（电脑 · ${state.difficulty.displayName}）"
                }
            }
        }
        GameMode.LAN_PVP -> {
            if (side == state.playerSide) {
                "$sideName（${lanState.localPlayerName.ifBlank { "我" }}）"
            } else {
                "$sideName（${lanState.opponentName.ifBlank { "对手" }}）"
            }
        }
        GameMode.TWO_PLAYER -> "$sideName（玩家）"
    }
}
