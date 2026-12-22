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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiangqi.android.engine.Side
import com.xiangqi.android.study.ChessManual
import com.xiangqi.android.study.ManualCategory
import com.xiangqi.android.study.ManualRepository
import com.xiangqi.android.ui.theme.XiangqiColors

private enum class LibraryFilter(val label: String) {
    ALL("全部"),
    CLASSIC("经典古谱"),
    MODERN("近年新招")
}

@Composable
fun ManualLibraryScreen(
    masteredIds: Set<String>,
    onBack: () -> Unit,
    onSelectManual: (ChessManual) -> Unit
) {
    var selectedFilter by remember { mutableStateOf(LibraryFilter.ALL) }
    val allManuals = ManualRepository.allManuals
    val filteredManuals = remember(selectedFilter, allManuals) {
        when (selectedFilter) {
            LibraryFilter.ALL -> allManuals
            LibraryFilter.CLASSIC -> allManuals.filter { it.category == ManualCategory.CLASSIC }
            LibraryFilter.MODERN -> allManuals.filter { it.category == ManualCategory.MODERN }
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
                        text = "棋谱研习",
                        color = XiangqiColors.Parchment,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = XiangqiColors.RosewoodLight,
                    border = BorderStroke(1.dp, XiangqiColors.AntiqueGold.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = "已掌握 ${masteredIds.size}/${allManuals.size}",
                        color = XiangqiColors.GoldBright,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Category Filter Tabs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LibraryFilter.entries.forEach { filter ->
                    val selected = selectedFilter == filter
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { selectedFilter = filter },
                        color = if (selected) XiangqiColors.AntiqueGold.copy(alpha = 0.24f) else XiangqiColors.RosewoodMid,
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) XiangqiColors.GoldBright else XiangqiColors.RosewoodLight
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = filter.label,
                            color = if (selected) XiangqiColors.GoldBright else XiangqiColors.Parchment,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 9.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(filteredManuals, key = { it.id }) { manual ->
                    ManualCard(
                        manual = manual,
                        isMastered = manual.id in masteredIds,
                        onClick = { onSelectManual(manual) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ManualCard(
    manual: ChessManual,
    isMastered: Boolean,
    onClick: () -> Unit
) {
    val isClassic = manual.category == ManualCategory.CLASSIC
    val categoryBg = if (isClassic) XiangqiColors.VermilionRed.copy(alpha = 0.85f) else Color(0xFF14532D)
    val practiceLabel = if (manual.practiceSide == Side.RED) "演练执红" else "演练执黑"

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = XiangqiColors.RosewoodMid,
        border = BorderStroke(
            width = 1.dp,
            color = if (isMastered) XiangqiColors.JadeHint.copy(alpha = 0.7f) else XiangqiColors.RosewoodLight
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = categoryBg
                    ) {
                        Text(
                            text = manual.category.displayName,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = XiangqiColors.RosewoodDark
                    ) {
                        Text(
                            text = practiceLabel,
                            color = XiangqiColors.MutedCream,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = "${manual.steps.size} 步",
                        color = XiangqiColors.MutedCream,
                        fontSize = 11.sp
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isMastered) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "已掌握",
                            tint = Color(0xFF4ADE80),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "已掌握",
                            color = Color(0xFF4ADE80),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        repeat(manual.difficultyStars.coerceIn(1, 5)) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = null,
                                tint = XiangqiColors.GoldBright,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }

            Text(
                text = manual.title,
                color = XiangqiColors.Parchment,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = "${manual.source} · ${manual.era}",
                color = XiangqiColors.GoldBright.copy(alpha = 0.9f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )

            Text(
                text = manual.summary,
                color = XiangqiColors.MutedCream,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
