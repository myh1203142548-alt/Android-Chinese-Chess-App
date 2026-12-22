package com.xiangqi.android.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiangqi.android.challenge.ChallengeStage
import com.xiangqi.android.engine.Difficulty
import com.xiangqi.android.engine.GameStatus
import com.xiangqi.android.engine.Side
import com.xiangqi.android.game.GameMode
import com.xiangqi.android.game.MoveRecord
import com.xiangqi.android.ui.theme.XiangqiColors

@Composable
fun NewGameDialog(
    initialMode: GameMode,
    initialSide: Side,
    initialDifficulty: Difficulty,
    soundEnabled: Boolean,
    showCoordinates: Boolean,
    onDismiss: () -> Unit,
    onStartGame: (GameMode, Side, Difficulty, Boolean, Boolean) -> Unit
) {
    var mode by remember { mutableStateOf(initialMode) }
    var playerSide by remember { mutableStateOf(initialSide) }
    var difficulty by remember { mutableStateOf(initialDifficulty) }
    var sound by remember { mutableStateOf(soundEnabled) }
    var coords by remember { mutableStateOf(showCoordinates) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = XiangqiColors.RosewoodMid,
        titleContentColor = XiangqiColors.Parchment,
        textContentColor = XiangqiColors.Parchment,
        title = {
            Text("开启新对局", fontWeight = FontWeight.Bold, fontSize = 20.sp)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("对弈模式", fontSize = 13.sp, color = XiangqiColors.MutedCream)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(GameMode.VS_AI, GameMode.TWO_PLAYER).forEach { item ->
                        ChoiceChip(
                            label = item.displayName,
                            selected = mode == item,
                            onClick = { mode = item },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (mode == GameMode.VS_AI) {
                    Text("执棋方", fontSize = 13.sp, color = XiangqiColors.MutedCream)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChoiceChip(
                            label = "执红先手",
                            selected = playerSide == Side.RED,
                            onClick = { playerSide = Side.RED },
                            modifier = Modifier.weight(1f)
                        )
                        ChoiceChip(
                            label = "执黑后手",
                            selected = playerSide == Side.BLACK,
                            onClick = { playerSide = Side.BLACK },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text("AI 棋力", fontSize = 13.sp, color = XiangqiColors.MutedCream)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(Difficulty.NOVICE, Difficulty.CASUAL).forEach { diff ->
                                ChoiceChip(
                                    label = diff.displayName,
                                    selected = difficulty == diff,
                                    onClick = { difficulty = diff },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(Difficulty.HARD, Difficulty.MASTER).forEach { diff ->
                                ChoiceChip(
                                    label = diff.displayName,
                                    selected = difficulty == diff,
                                    onClick = { difficulty = diff },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Text(
                            text = difficulty.description,
                            fontSize = 12.sp,
                            color = XiangqiColors.AntiqueGold
                        )
                    }
                }

                HorizontalDivider(color = XiangqiColors.RosewoodLight)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("落子音效", fontSize = 14.sp)
                    Switch(
                        checked = sound,
                        onCheckedChange = { sound = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = XiangqiColors.AntiqueGold)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("显示纵线坐标", fontSize = 14.sp)
                    Switch(
                        checked = coords,
                        onCheckedChange = { coords = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = XiangqiColors.AntiqueGold)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onStartGame(mode, playerSide, difficulty, sound, coords) },
                colors = ButtonDefaults.buttonColors(containerColor = XiangqiColors.VermilionRed)
            ) {
                Text("开始对弈", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = XiangqiColors.MutedCream)
            }
        }
    )
}

@Composable
private fun ChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        color = if (selected) XiangqiColors.AntiqueGold.copy(alpha = 0.25f) else XiangqiColors.RosewoodDark,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) XiangqiColors.GoldBright else XiangqiColors.RosewoodLight
        ),
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = label,
            color = if (selected) XiangqiColors.GoldBright else XiangqiColors.Parchment,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 9.dp, horizontal = 8.dp)
        )
    }
}

@Composable
fun ResignConfirmDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = XiangqiColors.RosewoodMid,
        titleContentColor = XiangqiColors.Parchment,
        textContentColor = XiangqiColors.MutedCream,
        title = { Text("确认认输？", fontWeight = FontWeight.Bold) },
        text = { Text("认输后本局将立即判负，确定要结束当前对局吗？") },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = XiangqiColors.VermilionRed)
            ) {
                Text("确认认输", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("继续对弈", color = XiangqiColors.Parchment)
            }
        }
    )
}

@Composable
fun GameOverDialog(
    status: GameStatus,
    gameMode: GameMode,
    playerSide: Side,
    totalPlies: Int,
    onNewGame: () -> Unit,
    onInspectBoard: () -> Unit,
    onReplayGame: (() -> Unit)? = null
) {
    val (title, reason) = formatGameOutcome(status, gameMode, playerSide)
    val rounds = (totalPlies + 1) / 2

    AlertDialog(
        onDismissRequest = onInspectBoard,
        containerColor = XiangqiColors.RosewoodMid,
        titleContentColor = XiangqiColors.GoldBright,
        textContentColor = XiangqiColors.Parchment,
        title = {
            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("结局：$reason", fontSize = 16.sp, color = XiangqiColors.Parchment)
                Text("总回合数：第 $rounds 回合（共 $totalPlies 步）", fontSize = 14.sp, color = XiangqiColors.MutedCream)
                if (onReplayGame != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = onReplayGame,
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, XiangqiColors.AntiqueGold)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.History,
                            contentDescription = null,
                            tint = XiangqiColors.GoldBright,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("复盘本局", color = XiangqiColors.GoldBright, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onNewGame,
                colors = ButtonDefaults.buttonColors(containerColor = XiangqiColors.VermilionRed)
            ) {
                Text("再来一局", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onInspectBoard,
                border = BorderStroke(1.dp, XiangqiColors.AntiqueGold)
            ) {
                Text("查看棋盘", color = XiangqiColors.GoldBright)
            }
        }
    )
}

@Composable
fun ChallengeResultDialog(
    stage: ChallengeStage,
    status: GameStatus,
    totalPlies: Int,
    undosUsed: Int,
    hintsUsed: Int,
    starsEarned: Int?,
    hasNextStage: Boolean,
    onNextStage: () -> Unit,
    onRetryStage: () -> Unit,
    onReplayGame: (() -> Unit)?,
    onBackToStages: () -> Unit,
    onInspectBoard: () -> Unit
) {
    val cleared = starsEarned != null
    val (_, reason) = formatGameOutcome(status, GameMode.VS_AI, stage.playerSide)
    val rounds = (totalPlies + 1) / 2

    AlertDialog(
        onDismissRequest = onInspectBoard,
        containerColor = XiangqiColors.RosewoodMid,
        titleContentColor = XiangqiColors.GoldBright,
        textContentColor = XiangqiColors.Parchment,
        title = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (cleared) "第 ${stage.stageNumber} 关通关！" else "挑战未通关",
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    color = if (cleared) XiangqiColors.GoldBright else Color(0xFFF87171)
                )
                if (cleared) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(3) { idx ->
                            Icon(
                                imageVector = if (idx < (starsEarned ?: 0)) Icons.Filled.Star else Icons.Filled.StarBorder,
                                contentDescription = null,
                                tint = if (idx < (starsEarned ?: 0)) XiangqiColors.GoldBright else XiangqiColors.MutedCream.copy(alpha = 0.4f),
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "关卡：第 ${stage.stageNumber} 关 · ${stage.title}（${stage.opponentName}）",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = XiangqiColors.Parchment
                )
                Text("结局：$reason", fontSize = 14.sp, color = XiangqiColors.ParchmentWarm)
                Text(
                    text = "第 $rounds 回合（$totalPlies 步） · 悔棋 $undosUsed 次 · 提示 $hintsUsed 次",
                    fontSize = 13.sp,
                    color = XiangqiColors.MutedCream
                )
                if (cleared && (starsEarned ?: 0) < 3) {
                    Text(
                        text = "提示：零悔棋、零提示获胜可得三星评价！",
                        fontSize = 12.sp,
                        color = XiangqiColors.GoldBright
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onReplayGame != null) {
                        OutlinedButton(
                            onClick = onReplayGame,
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, XiangqiColors.AntiqueGold)
                        ) {
                            Text("复盘本局", color = XiangqiColors.GoldBright, fontSize = 12.5.sp)
                        }
                    }
                    OutlinedButton(
                        onClick = onBackToStages,
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, XiangqiColors.RosewoodLight)
                    ) {
                        Text("返回关卡", color = XiangqiColors.Parchment, fontSize = 12.5.sp)
                    }
                }
            }
        },
        confirmButton = {
            if (cleared && hasNextStage) {
                Button(
                    onClick = onNextStage,
                    colors = ButtonDefaults.buttonColors(containerColor = XiangqiColors.VermilionRed)
                ) {
                    Text("挑战下一关", color = Color.White, fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = onRetryStage,
                    colors = ButtonDefaults.buttonColors(containerColor = XiangqiColors.VermilionRed)
                ) {
                    Text("再战本关", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            if (cleared && hasNextStage) {
                OutlinedButton(
                    onClick = onRetryStage,
                    border = BorderStroke(1.dp, XiangqiColors.AntiqueGold)
                ) {
                    Text("再战冲星", color = XiangqiColors.GoldBright)
                }
            } else {
                OutlinedButton(
                    onClick = onInspectBoard,
                    border = BorderStroke(1.dp, XiangqiColors.AntiqueGold)
                ) {
                    Text("查看棋盘", color = XiangqiColors.GoldBright)
                }
            }
        }
    )
}

fun formatGameOutcome(
    status: GameStatus,
    gameMode: GameMode,
    playerSide: Side
): Pair<String, String> {
    val winner = status.winner
    val title = when {
        winner == null -> "和棋"
        gameMode == GameMode.VS_AI || gameMode == GameMode.LAN_PVP ->
            if (winner == playerSide) "恭喜获胜！" else "惜败一局"
        winner == Side.RED -> "红方胜！"
        else -> "黑方胜！"
    }
    val reason = when (status) {
        GameStatus.RED_WIN_CHECKMATE -> "红方绝杀黑方"
        GameStatus.BLACK_WIN_CHECKMATE -> "黑方绝杀红方"
        GameStatus.RED_WIN_STALEMATE -> "黑方无子可动（困毙）"
        GameStatus.BLACK_WIN_STALEMATE -> "红方无子可动（困毙）"
        GameStatus.RED_WIN_RESIGN -> "黑方认输"
        GameStatus.BLACK_WIN_RESIGN -> "红方认输"
        GameStatus.DRAW_REPETITION -> "三次重复局面和棋"
        GameStatus.DRAW_FIFTY_MOVE -> "六十回合无吃子和棋"
        GameStatus.DRAW_INSUFFICIENT_MATERIAL -> "双方均无进攻子力"
        GameStatus.DRAW_AGREED -> "双方协议和棋"
        GameStatus.PLAYING -> ""
    }
    return title to reason
}

private data class RoundRow(
    val roundNumber: Int,
    val red: MoveRecord?,
    val black: MoveRecord?
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoveHistoryBottomSheet(
    records: List<MoveRecord>,
    onDismiss: () -> Unit
) {
    val rounds = remember(records) {
        val list = ArrayList<RoundRow>((records.size + 1) / 2)
        var i = 0
        var round = 1
        while (i < records.size) {
            val first = records[i]
            val second = if (i + 1 < records.size) records[i + 1] else null
            list.add(RoundRow(round++, first, second))
            i += 2
        }
        list
    }

    val listState = rememberLazyListState()
    LaunchedEffect(rounds.size) {
        if (rounds.isNotEmpty()) {
            listState.animateScrollToItem(rounds.lastIndex)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = XiangqiColors.RosewoodMid,
        contentColor = XiangqiColors.Parchment
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "对局棋谱（共 ${records.size} 步）",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = XiangqiColors.GoldBright
            )
            Spacer(modifier = Modifier.height(12.dp))

            if (rounds.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("尚未落子", color = XiangqiColors.MutedCream)
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(XiangqiColors.RosewoodDark, RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text("回合", modifier = Modifier.width(52.dp), color = XiangqiColors.MutedCream, fontSize = 13.sp)
                    Text("红方", modifier = Modifier.weight(1f), color = Color(0xFFF87171), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text("黑方", modifier = Modifier.weight(1f), color = XiangqiColors.Parchment, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(6.dp))

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(rounds, key = { it.roundNumber }) { row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${row.roundNumber}.",
                                modifier = Modifier.width(52.dp),
                                color = XiangqiColors.MutedCream,
                                fontSize = 14.sp
                            )
                            Text(
                                text = row.red?.let { it.notation + if (it.isCheck) " 将" else "" } ?: "",
                                modifier = Modifier.weight(1f),
                                color = Color(0xFFFCA5A5),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = row.black?.let { it.notation + if (it.isCheck) " 将" else "" } ?: "",
                                modifier = Modifier.weight(1f),
                                color = XiangqiColors.Parchment,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        HorizontalDivider(color = XiangqiColors.RosewoodLight.copy(alpha = 0.4f))
                    }
                }
            }
        }
    }
}
