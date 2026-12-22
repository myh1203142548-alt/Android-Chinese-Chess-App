package com.xiangqi.android.ui.challenge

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiangqi.android.challenge.ChallengeChapter
import com.xiangqi.android.challenge.ChallengeRepository
import com.xiangqi.android.challenge.ChallengeStage
import com.xiangqi.android.challenge.highestUnlockedStage
import com.xiangqi.android.challenge.isStageUnlocked
import com.xiangqi.android.challenge.rankTitleForClearedCount
import com.xiangqi.android.engine.Difficulty
import com.xiangqi.android.ui.theme.XiangqiColors

@Composable
fun ChallengeScreen(
    starsByStage: Map<Int, Int>,
    onBack: () -> Unit,
    onStartStage: (ChallengeStage) -> Unit
) {
    val allStages = ChallengeRepository.allStages
    val totalStages = allStages.size
    val clearedCount = starsByStage.size
    val totalStars = starsByStage.values.sum()
    val maxStars = totalStages * 3
    val frontierStage = remember(starsByStage) { highestUnlockedStage(starsByStage) }
    val rankTitle = remember(clearedCount) { rankTitleForClearedCount(clearedCount) }

    val groupedByChapter = remember {
        ChallengeChapter.entries.map { chapter ->
            chapter to allStages.filter { it.chapter == chapter }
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
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回对弈",
                            tint = XiangqiColors.Parchment
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "难度闯关",
                        color = XiangqiColors.Parchment,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = XiangqiColors.RosewoodLight,
                    border = BorderStroke(1.dp, XiangqiColors.GoldBright.copy(alpha = 0.7f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = null,
                            tint = XiangqiColors.GoldBright,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = rankTitle,
                            color = XiangqiColors.GoldBright,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Progress summary card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = XiangqiColors.RosewoodMid,
                border = BorderStroke(1.dp, XiangqiColors.AntiqueGold.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "闯关进度：已通关 $clearedCount / $totalStages 关",
                                color = XiangqiColors.Parchment,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "零悔棋且零提示获胜可得三星评价",
                                color = XiangqiColors.MutedCream,
                                fontSize = 11.5.sp
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = null,
                                tint = XiangqiColors.GoldBright,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "$totalStars / $maxStars",
                                color = XiangqiColors.GoldBright,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { clearedCount.toFloat() / totalStages.toFloat() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = XiangqiColors.GoldBright,
                        trackColor = XiangqiColors.RosewoodDark
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Chapters and stages list
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                for ((chapter, stages) in groupedByChapter) {
                    item(key = "header_${chapter.name}") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = 2.dp)
                        ) {
                            Text(
                                text = chapter.title,
                                color = XiangqiColors.GoldBright,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = chapter.subtitle,
                                color = XiangqiColors.MutedCream.copy(alpha = 0.8f),
                                fontSize = 11.5.sp
                            )
                        }
                    }

                    items(stages, key = { it.stageNumber }) { stage ->
                        val unlocked = isStageUnlocked(stage.stageNumber, starsByStage)
                        val earnedStars = starsByStage[stage.stageNumber] ?: 0
                        val isCurrentFrontier = unlocked && earnedStars == 0 && stage.stageNumber == frontierStage
                        ChallengeStageCard(
                            stage = stage,
                            unlocked = unlocked,
                            earnedStars = earnedStars,
                            isCurrentFrontier = isCurrentFrontier,
                            onClick = { onStartStage(stage) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChallengeStageCard(
    stage: ChallengeStage,
    unlocked: Boolean,
    earnedStars: Int,
    isCurrentFrontier: Boolean,
    onClick: () -> Unit
) {
    val borderColor = when {
        isCurrentFrontier -> XiangqiColors.GoldBright
        earnedStars > 0 -> XiangqiColors.JadeHint.copy(alpha = 0.75f)
        else -> XiangqiColors.RosewoodLight
    }
    val diffBadgeColor = when (stage.difficulty) {
        Difficulty.NOVICE -> Color(0xFF15803D)
        Difficulty.CASUAL -> Color(0xFFB45309)
        Difficulty.HARD -> XiangqiColors.VermilionRed
        Difficulty.MASTER -> Color(0xFF7E22CE)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (unlocked) 1f else 0.58f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = unlocked, onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = XiangqiColors.RosewoodMid,
        border = BorderStroke(if (isCurrentFrontier) 1.6.dp else 1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Stage number circle
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            !unlocked -> XiangqiColors.RosewoodDark
                            isCurrentFrontier -> XiangqiColors.VermilionRed
                            earnedStars > 0 -> Color(0xFF14532D)
                            else -> XiangqiColors.RosewoodLight
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (!unlocked) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "未解锁",
                        tint = XiangqiColors.MutedCream,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Text(
                        text = "${stage.stageNumber}",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "第 ${stage.stageNumber} 关 · ${stage.title}",
                        color = XiangqiColors.Parchment,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (earnedStars > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            repeat(3) { idx ->
                                Icon(
                                    imageVector = if (idx < earnedStars) Icons.Filled.Star else Icons.Filled.StarBorder,
                                    contentDescription = null,
                                    tint = if (idx < earnedStars) XiangqiColors.GoldBright else XiangqiColors.MutedCream.copy(alpha = 0.4f),
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = diffBadgeColor
                    ) {
                        Text(
                            text = stage.difficulty.displayName,
                            color = Color.White,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = "${stage.opponentName} · ${stage.ruleTag}",
                        color = XiangqiColors.GoldBright.copy(alpha = 0.9f),
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = if (unlocked) stage.description else "通关第 ${stage.stageNumber - 1} 关后解锁",
                    color = XiangqiColors.MutedCream,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (unlocked) {
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isCurrentFrontier) XiangqiColors.VermilionRed else XiangqiColors.RosewoodDark,
                    border = BorderStroke(1.dp, XiangqiColors.AntiqueGold.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            tint = if (isCurrentFrontier) Color.White else XiangqiColors.GoldBright,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = if (earnedStars > 0) "再战" else "挑战",
                            color = if (isCurrentFrontier) Color.White else XiangqiColors.GoldBright,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
