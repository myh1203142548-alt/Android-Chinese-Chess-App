package com.xiangqi.android.ui.history

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiangqi.android.engine.GameStatus
import com.xiangqi.android.engine.Side
import com.xiangqi.android.game.GameMode
import com.xiangqi.android.game.HistoryBackupUiState
import com.xiangqi.android.history.GameHistoryEntry
import com.xiangqi.android.history.HistoryImportMode
import com.xiangqi.android.ui.components.formatGameOutcome
import com.xiangqi.android.ui.theme.XiangqiColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class HistoryFilter(val label: String) {
    ALL("全部"),
    VS_AI("人机"),
    TWO_PLAYER("双人"),
    WINS("胜局")
}

@Composable
fun GameHistoryScreen(
    entries: List<GameHistoryEntry>,
    activeGameMovesCount: Int,
    backupState: HistoryBackupUiState,
    defaultBackupFileName: () -> String,
    initialDocumentsBackupUri: () -> Uri?,
    onBack: () -> Unit,
    onSelectEntry: (GameHistoryEntry) -> Unit,
    onReplayCurrentGame: () -> Unit,
    onDeleteEntry: (String) -> Unit,
    onClearAll: () -> Unit,
    onToggleAutoBackup: (Boolean) -> Unit,
    onSyncAutoBackupNow: () -> Unit,
    onExportHistoryToUri: (Uri) -> Unit,
    onPrepareShareBackup: ((Uri) -> Unit) -> Unit,
    onBuildBackupCode: () -> String?,
    onPreviewImportFromUri: (Uri, String) -> Unit,
    onPreviewImportFromText: (String, String) -> Unit,
    onConfirmImport: (HistoryImportMode) -> Unit,
    onDismissImportPreview: () -> Unit,
    onClearBackupMessage: () -> Unit,
    onNotifyBackupError: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedFilter by remember { mutableStateOf(HistoryFilter.ALL) }
    var pendingDeleteEntry by remember { mutableStateOf<GameHistoryEntry?>(null) }
    var showClearAllConfirm by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var showImportCodeDialog by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            onExportHistoryToUri(uri)
        }
    }

    val openDocumentContract = remember {
        object : ActivityResultContracts.OpenDocument() {
            override fun createIntent(context: Context, input: Array<String>): Intent {
                return super.createIntent(context, input).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        initialDocumentsBackupUri()?.let { initialUri ->
                            putExtra(DocumentsContract.EXTRA_INITIAL_URI, initialUri)
                        }
                    }
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = openDocumentContract
    ) { uri ->
        if (uri != null) {
            onPreviewImportFromUri(uri, "备份文件")
        }
    }

    val dateFormatter = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }

    val filteredEntries = remember(entries, selectedFilter) {
        when (selectedFilter) {
            HistoryFilter.ALL -> entries
            HistoryFilter.VS_AI -> entries.filter { it.gameMode == GameMode.VS_AI }
            HistoryFilter.TWO_PLAYER -> entries.filter { it.gameMode == GameMode.TWO_PLAYER || it.gameMode == GameMode.LAN_PVP }
            HistoryFilter.WINS -> entries.filter { entry ->
                if (entry.gameMode == GameMode.VS_AI || entry.gameMode == GameMode.LAN_PVP) {
                    entry.status.winner == entry.playerSide
                } else {
                    entry.status.winner != null
                }
            }
        }
    }

    val aiFinished = remember(entries) {
        entries.filter { it.gameMode == GameMode.VS_AI && it.status.isGameOver }
    }
    val aiWins = remember(aiFinished) { aiFinished.count { it.status.winner == it.playerSide } }
    val aiLosses = remember(aiFinished) {
        aiFinished.count { it.status.winner != null && it.status.winner != it.playerSide }
    }
    val aiDraws = remember(aiFinished) { aiFinished.count { it.status.winner == null } }
    val winRateText = if (aiFinished.isEmpty()) "--" else "${(aiWins * 100) / aiFinished.size}%"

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
                        text = "历史对局",
                        color = XiangqiColors.Parchment,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showBackupDialog = true },
                        color = XiangqiColors.AntiqueGold.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, XiangqiColors.GoldBright.copy(alpha = 0.65f)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CloudDone,
                                contentDescription = "备份与恢复",
                                tint = XiangqiColors.GoldBright,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "备份/恢复",
                                color = XiangqiColors.GoldBright,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (entries.isNotEmpty()) {
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showClearAllConfirm = true },
                            color = XiangqiColors.RosewoodMid,
                            border = BorderStroke(1.dp, XiangqiColors.RosewoodLight),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteSweep,
                                    contentDescription = "清空记录",
                                    tint = XiangqiColors.MutedCream,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "清空",
                                    color = XiangqiColors.MutedCream,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            // Backup status or error feedback banner
            val feedbackText = backupState.errorMessage ?: backupState.statusMessage
            if (!feedbackText.isNullOrBlank()) {
                val isError = !backupState.errorMessage.isNullOrBlank()
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = if (isError) XiangqiColors.VermilionRed.copy(alpha = 0.25f) else Color(0xFF14532D).copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, if (isError) XiangqiColors.CrimsonBright else Color(0xFF4ADE80))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = feedbackText,
                            color = if (isError) Color(0xFFFCA5A5) else Color(0xFFDCFCE7),
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onClearBackupMessage, modifier = Modifier.size(26.dp)) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "关闭提示",
                                tint = if (isError) Color(0xFFFCA5A5) else Color(0xFFDCFCE7),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Stats summary card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = XiangqiColors.RosewoodMid,
                border = BorderStroke(1.dp, XiangqiColors.AntiqueGold.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatCell("总对局", "${entries.size}", XiangqiColors.Parchment)
                    StatCell("人机胜", "$aiWins", Color(0xFF4ADE80))
                    StatCell("人机和", "$aiDraws", XiangqiColors.GoldBright)
                    StatCell("人机负", "$aiLosses", Color(0xFFF87171))
                    StatCell("人机胜率", winRateText, XiangqiColors.GoldBright)
                }
            }

            // Quick replay banner for active in-progress game
            if (activeGameMovesCount > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onReplayCurrentGame),
                    color = XiangqiColors.AntiqueGold.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, XiangqiColors.GoldBright.copy(alpha = 0.65f)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "当前对局已走 $activeGameMovesCount 步",
                                color = XiangqiColors.GoldBright,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "点此保存当前进度并立即进入复盘",
                                color = XiangqiColors.ParchmentWarm,
                                fontSize = 11.5.sp
                            )
                        }
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "立即复盘",
                            tint = XiangqiColors.GoldBright,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Filter chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HistoryFilter.entries.forEach { filter ->
                    val selected = selectedFilter == filter
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .clickable { selectedFilter = filter },
                        color = if (selected) XiangqiColors.AntiqueGold.copy(alpha = 0.24f) else XiangqiColors.RosewoodMid,
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) XiangqiColors.GoldBright else XiangqiColors.RosewoodLight
                        ),
                        shape = RoundedCornerShape(9.dp)
                    ) {
                        Text(
                            text = filter.label,
                            color = if (selected) XiangqiColors.GoldBright else XiangqiColors.Parchment,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (filteredEntries.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.History,
                            contentDescription = null,
                            tint = XiangqiColors.MutedCream.copy(alpha = 0.45f),
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = if (entries.isEmpty()) "暂无历史对局记录" else "当前筛选下暂无对局",
                            color = XiangqiColors.MutedCream,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "完成对局或走满 4 步后开新局时会自动保存至此",
                            color = XiangqiColors.MutedCream.copy(alpha = 0.7f),
                            fontSize = 12.sp
                        )
                        if (entries.isEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = { showBackupDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = XiangqiColors.AntiqueGold)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Restore,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "换机 / 重装后恢复历史记录",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "可从 Documents/中国象棋 自动备份文件或备份码找回棋局",
                                color = XiangqiColors.MutedCream.copy(alpha = 0.72f),
                                fontSize = 11.5.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(filteredEntries, key = { it.id }) { entry ->
                        HistoryEntryCard(
                            entry = entry,
                            formattedTime = dateFormatter.format(Date(entry.timestampMs)),
                            onClick = { onSelectEntry(entry) },
                            onDelete = { pendingDeleteEntry = entry }
                        )
                    }
                }
            }
        }
    }

    pendingDeleteEntry?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteEntry = null },
            containerColor = XiangqiColors.RosewoodMid,
            titleContentColor = XiangqiColors.Parchment,
            textContentColor = XiangqiColors.MutedCream,
            title = { Text("删除对局记录？", fontWeight = FontWeight.Bold) },
            text = { Text("删除后该盘历史棋谱将无法恢复。") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteEntry(target.id)
                        pendingDeleteEntry = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = XiangqiColors.VermilionRed)
                ) {
                    Text("确认删除", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteEntry = null }) {
                    Text("取消", color = XiangqiColors.Parchment)
                }
            }
        )
    }

    if (showClearAllConfirm) {
        AlertDialog(
            onDismissRequest = { showClearAllConfirm = false },
            containerColor = XiangqiColors.RosewoodMid,
            titleContentColor = XiangqiColors.Parchment,
            textContentColor = XiangqiColors.MutedCream,
            title = { Text("清空全部历史对局？", fontWeight = FontWeight.Bold) },
            text = { Text("将清除应用内所有已保存的复盘对局记录，确定继续吗？\n（已生成的外部自动备份文件不会立即被清空，以便误删恢复。）") },
            confirmButton = {
                Button(
                    onClick = {
                        showClearAllConfirm = false
                        onClearAll()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = XiangqiColors.VermilionRed)
                ) {
                    Text("确认清空", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllConfirm = false }) {
                    Text("取消", color = XiangqiColors.Parchment)
                }
            }
        )
    }

    if (showBackupDialog) {
        HistoryBackupDialog(
            backupState = backupState,
            entriesCount = entries.size,
            onDismiss = { showBackupDialog = false },
            onToggleAutoBackup = onToggleAutoBackup,
            onSyncAutoBackupNow = onSyncAutoBackupNow,
            onExportJson = {
                showBackupDialog = false
                runCatching {
                    exportLauncher.launch(defaultBackupFileName())
                }.onFailure {
                    onNotifyBackupError("无法打开文件保存器，请稍后重试")
                }
            },
            onShareBackup = {
                showBackupDialog = false
                onPrepareShareBackup { shareUri ->
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/json"
                        putExtra(Intent.EXTRA_STREAM, shareUri)
                        putExtra(Intent.EXTRA_SUBJECT, "中国象棋对局历史备份")
                        clipData = ClipData.newRawUri("中国象棋历史备份", shareUri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(shareIntent, "发送对局历史备份"))
                    }.onFailure {
                        onNotifyBackupError("未找到可用于分享的应用")
                    }
                }
            },
            onCopyBackupCode = {
                val code = onBuildBackupCode()
                if (code != null) {
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(ClipData.newPlainText("中国象棋历史备份码", code))
                    showBackupDialog = false
                }
            },
            onImportFromFile = {
                showBackupDialog = false
                runCatching {
                    importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*"))
                }.onFailure {
                    onNotifyBackupError("无法打开文件选择器，请稍后重试")
                }
            },
            onOpenImportCodeDialog = {
                showBackupDialog = false
                showImportCodeDialog = true
            }
        )
    }

    if (showImportCodeDialog) {
        HistoryImportCodeDialog(
            onDismiss = { showImportCodeDialog = false },
            onPasteFromClipboard = {
                val clipboard = context.getSystemService(ClipboardManager::class.java)
                clipboard?.primaryClip?.takeIf { it.itemCount > 0 }
                    ?.getItemAt(0)
                    ?.coerceToText(context)
                    ?.toString()
            },
            onParseCode = { raw ->
                showImportCodeDialog = false
                onPreviewImportFromText(raw, "备份码")
            }
        )
    }

    backupState.pendingImportPreview?.let { preview ->
        HistoryImportPreviewDialog(
            preview = preview,
            hasExistingEntries = entries.isNotEmpty(),
            onDismiss = onDismissImportPreview,
            onConfirm = onConfirmImport
        )
    }
}

@Composable
private fun StatCell(label: String, value: String, valueColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            color = valueColor,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            color = XiangqiColors.MutedCream,
            fontSize = 11.sp
        )
    }
}

@Composable
private fun HistoryEntryCard(
    entry: GameHistoryEntry,
    formattedTime: String,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val (badgeText, badgeBg) = outcomeBadge(entry)
    val (_, rawReason) = formatGameOutcome(entry.status, entry.gameMode, entry.playerSide)
    val reasonText = if (entry.status == GameStatus.PLAYING) "未分胜负（中途存档）" else rawReason
    val rounds = (entry.moves.size + 1) / 2
    val modeLabel = when (entry.gameMode) {
        GameMode.VS_AI -> {
            val sideStr = if (entry.playerSide == Side.RED) "执红" else "执黑"
            "人机 · ${entry.difficulty.displayName} · $sideStr"
        }
        GameMode.LAN_PVP -> {
            val sideStr = if (entry.playerSide == Side.RED) "执红" else "执黑"
            "联机对战 · $sideStr"
        }
        GameMode.TWO_PLAYER -> "双人同屏"
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = XiangqiColors.RosewoodMid,
        border = BorderStroke(1.dp, XiangqiColors.RosewoodLight)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Outcome badge circle
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = badgeText,
                    color = Color.White,
                    fontSize = if (badgeText.length > 1) 12.sp else 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = entry.customTitle.ifBlank { modeLabel },
                        color = XiangqiColors.Parchment,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formattedTime,
                        color = XiangqiColors.MutedCream.copy(alpha = 0.78f),
                        fontSize = 11.sp
                    )
                }

                Text(
                    text = "$reasonText · 第 $rounds 回合（${entry.moves.size} 步）",
                    color = XiangqiColors.GoldBright,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )

                if (entry.openingSummary.isNotBlank()) {
                    Text(
                        text = entry.openingSummary,
                        color = XiangqiColors.MutedCream,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "删除记录",
                    tint = XiangqiColors.MutedCream.copy(alpha = 0.75f),
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

private fun outcomeBadge(entry: GameHistoryEntry): Pair<String, Color> {
    val winner = entry.status.winner
    if (entry.status == GameStatus.PLAYING) {
        return "未完" to XiangqiColors.RosewoodLight
    }
    if (winner == null) {
        return "和" to Color(0xFFB45309)
    }
    return if (entry.gameMode == GameMode.VS_AI || entry.gameMode == GameMode.LAN_PVP) {
        if (winner == entry.playerSide) "胜" to Color(0xFF15803D) else "负" to XiangqiColors.VermilionRed
    } else {
        if (winner == Side.RED) "红胜" to XiangqiColors.VermilionRed else "黑胜" to Color(0xFF262626)
    }
}
