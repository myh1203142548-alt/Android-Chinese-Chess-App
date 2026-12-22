package com.xiangqi.android.ui.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiangqi.android.game.HistoryBackupUiState
import com.xiangqi.android.history.HistoryImportMode
import com.xiangqi.android.history.HistoryImportPreview
import com.xiangqi.android.ui.theme.XiangqiColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryBackupDialog(
    backupState: HistoryBackupUiState,
    entriesCount: Int,
    onDismiss: () -> Unit,
    onToggleAutoBackup: (Boolean) -> Unit,
    onSyncAutoBackupNow: () -> Unit,
    onExportJson: () -> Unit,
    onShareBackup: () -> Unit,
    onCopyBackupCode: () -> Unit,
    onImportFromFile: () -> Unit,
    onOpenImportCodeDialog: () -> Unit
) {
    val dateFormatter = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }
    val lastBackupText = if (backupState.lastAutoBackupMs > 0L) {
        "上次同步：${dateFormatter.format(Date(backupState.lastAutoBackupMs))}"
    } else {
        "尚未同步（将在下次完成或保存对局后自动写入）"
    }
    val hasEntries = entriesCount > 0

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = XiangqiColors.RosewoodMid,
        titleContentColor = XiangqiColors.Parchment,
        textContentColor = XiangqiColors.MutedCream,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudDone,
                    contentDescription = null,
                    tint = XiangqiColors.GoldBright,
                    modifier = Modifier.size(22.dp)
                )
                Text("备份与恢复历史记录", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Auto backup card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = XiangqiColors.RosewoodDark,
                    border = BorderStroke(1.dp, XiangqiColors.AntiqueGold.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "自动防丢失保护",
                                color = XiangqiColors.GoldBright,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (backupState.autoBackupSupported) {
                                Switch(
                                    checked = backupState.autoBackupEnabled,
                                    onCheckedChange = onToggleAutoBackup,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = XiangqiColors.AntiqueGold,
                                        uncheckedThumbColor = XiangqiColors.MutedCream,
                                        uncheckedTrackColor = XiangqiColors.RosewoodLight
                                    )
                                )
                            }
                        }

                        if (backupState.autoBackupSupported) {
                            Text(
                                text = "卸载重装后不会丢失，自动镜像路径：\n${backupState.autoBackupLocation}",
                                color = XiangqiColors.ParchmentWarm,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp
                            )
                            Text(
                                text = lastBackupText,
                                color = XiangqiColors.MutedCream,
                                fontSize = 11.sp
                            )
                            if (hasEntries) {
                                OutlinedButton(
                                    onClick = onSyncAutoBackupNow,
                                    enabled = !backupState.isWorking,
                                    border = BorderStroke(1.dp, XiangqiColors.AntiqueGold.copy(alpha = 0.7f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (backupState.isWorking) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(15.dp),
                                            strokeWidth = 2.dp,
                                            color = XiangqiColors.GoldBright
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("同步中…", color = XiangqiColors.GoldBright, fontSize = 12.5.sp)
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.Sync,
                                            contentDescription = null,
                                            tint = XiangqiColors.GoldBright,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("立即同步外部备份", color = XiangqiColors.GoldBright, fontSize = 12.5.sp)
                                    }
                                }
                            }
                        } else {
                            Text(
                                text = "当前安卓版本低于 Android 10，不支持免权限自动外部目录备份，请使用下方「导出备份文件」或「分享给新手机」保存。",
                                color = XiangqiColors.ParchmentWarm,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp
                            )
                        }

                        Text(
                            text = "已开启系统级云备份与换机迁移规则（手机品牌换机助手可自动迁移历史记录）。",
                            color = XiangqiColors.MutedCream.copy(alpha = 0.85f),
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        )
                    }
                }

                // Export section
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "导出与换机备份（当前共 $entriesCount 盘）",
                        color = XiangqiColors.Parchment,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    BackupActionRow(
                        icon = Icons.Filled.FileDownload,
                        title = "导出备份文件 (.json)",
                        subtitle = "保存到手机本地或网盘目录",
                        enabled = hasEntries && !backupState.isWorking,
                        onClick = onExportJson
                    )
                    BackupActionRow(
                        icon = Icons.Filled.Share,
                        title = "分享给新手机",
                        subtitle = "发送给微信文件传输助手 / QQ / 蓝牙",
                        enabled = hasEntries && !backupState.isWorking,
                        onClick = onShareBackup
                    )
                    BackupActionRow(
                        icon = Icons.Filled.ContentCopy,
                        title = "复制备份码",
                        subtitle = "生成压缩文本码，跨机粘贴即可恢复",
                        enabled = hasEntries && !backupState.isWorking,
                        onClick = onCopyBackupCode
                    )
                    if (!hasEntries) {
                        Text(
                            text = "暂无可导出的对局记录；你仍可使用下方功能恢复历史。",
                            color = XiangqiColors.MutedCream.copy(alpha = 0.75f),
                            fontSize = 11.sp
                        )
                    }
                }

                HorizontalDivider(color = XiangqiColors.RosewoodLight)

                // Import section
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "恢复历史记录",
                        color = XiangqiColors.Parchment,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    BackupActionRow(
                        icon = Icons.Filled.FolderOpen,
                        title = "从备份文件恢复",
                        subtitle = "重装后可到 Documents/中国象棋 选择自动备份文件",
                        enabled = !backupState.isWorking,
                        onClick = onImportFromFile
                    )
                    BackupActionRow(
                        icon = Icons.Filled.ContentPaste,
                        title = "从备份码恢复",
                        subtitle = "粘贴旧手机复制的 XQBAK1: 备份码",
                        enabled = !backupState.isWorking,
                        onClick = onOpenImportCodeDialog
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭", color = XiangqiColors.GoldBright, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun BackupActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(9.dp),
        color = if (enabled) XiangqiColors.RosewoodDark else XiangqiColors.RosewoodDark.copy(alpha = 0.45f),
        border = BorderStroke(
            width = 1.dp,
            color = if (enabled) XiangqiColors.RosewoodLight else XiangqiColors.RosewoodLight.copy(alpha = 0.4f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) XiangqiColors.GoldBright else XiangqiColors.MutedCream.copy(alpha = 0.4f),
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = if (enabled) XiangqiColors.Parchment else XiangqiColors.MutedCream.copy(alpha = 0.45f),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    color = if (enabled) XiangqiColors.MutedCream else XiangqiColors.MutedCream.copy(alpha = 0.35f),
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
            }
        }
    }
}

@Composable
fun HistoryImportCodeDialog(
    onDismiss: () -> Unit,
    onPasteFromClipboard: () -> String?,
    onParseCode: (String) -> Unit
) {
    var inputText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = XiangqiColors.RosewoodMid,
        titleContentColor = XiangqiColors.Parchment,
        textContentColor = XiangqiColors.MutedCream,
        title = { Text("从备份码恢复", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "请粘贴在旧手机复制的备份码（以 XQBAK1: 开头）或备份 JSON 内容：",
                    fontSize = 12.sp,
                    color = XiangqiColors.MutedCream,
                    lineHeight = 17.sp
                )
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("XQBAK1:...", color = XiangqiColors.MutedCream.copy(alpha = 0.45f)) },
                    minLines = 4,
                    maxLines = 7,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = XiangqiColors.Parchment,
                        unfocusedTextColor = XiangqiColors.Parchment,
                        focusedBorderColor = XiangqiColors.GoldBright,
                        unfocusedBorderColor = XiangqiColors.RosewoodLight,
                        cursorColor = XiangqiColors.GoldBright
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        val clip = onPasteFromClipboard()
                        if (!clip.isNullOrBlank()) {
                            inputText = clip
                        }
                    },
                    border = BorderStroke(1.dp, XiangqiColors.AntiqueGold.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentPaste,
                        contentDescription = null,
                        tint = XiangqiColors.GoldBright,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("粘贴剪贴板", color = XiangqiColors.GoldBright, fontSize = 12.5.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onParseCode(inputText) },
                enabled = inputText.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = XiangqiColors.VermilionRed)
            ) {
                Text("解析备份", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = XiangqiColors.Parchment)
            }
        }
    )
}

@Composable
fun HistoryImportPreviewDialog(
    preview: HistoryImportPreview,
    hasExistingEntries: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (HistoryImportMode) -> Unit
) {
    val dateFormatter = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = XiangqiColors.RosewoodMid,
        titleContentColor = XiangqiColors.Parchment,
        textContentColor = XiangqiColors.MutedCream,
        title = { Text("确认恢复历史对局", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "来源：${preview.sourceLabel}",
                    color = XiangqiColors.ParchmentWarm,
                    fontSize = 12.5.sp
                )
                preview.exportedAtMs?.let { ts ->
                    Text(
                        text = "备份时间：${dateFormatter.format(Date(ts))}",
                        color = XiangqiColors.MutedCream,
                        fontSize = 12.sp
                    )
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = XiangqiColors.RosewoodDark,
                    border = BorderStroke(1.dp, XiangqiColors.AntiqueGold.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "共识别有效对局：${preview.validEntries.size} 盘",
                            color = XiangqiColors.GoldBright,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (hasExistingEntries) {
                            Text(
                                text = "· 将新增：${preview.newCount} 盘",
                                color = Color(0xFF4ADE80),
                                fontSize = 12.sp
                            )
                            Text(
                                text = "· 将更新：${preview.updatedCount} 盘（步数更多或已完结）",
                                color = XiangqiColors.ParchmentWarm,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "· 跳过重复：${preview.duplicateCount} 盘",
                                color = XiangqiColors.MutedCream,
                                fontSize = 12.sp
                            )
                        }
                        if (preview.skippedInvalidCount > 0) {
                            Text(
                                text = "· 已跳过损坏记录：${preview.skippedInvalidCount} 条",
                                color = Color(0xFFFCA5A5),
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                if (hasExistingEntries) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Button(
                        onClick = { onConfirm(HistoryImportMode.MERGE) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = XiangqiColors.AntiqueGold)
                    ) {
                        Text("智能合并（推荐）", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { onConfirm(HistoryImportMode.REPLACE) },
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, XiangqiColors.CrimsonBright)
                    ) {
                        Text("覆盖现有记录", color = Color(0xFFFCA5A5), fontWeight = FontWeight.Medium)
                    }
                }
            }
        },
        confirmButton = {
            if (!hasExistingEntries) {
                Button(
                    onClick = { onConfirm(HistoryImportMode.REPLACE) },
                    colors = ButtonDefaults.buttonColors(containerColor = XiangqiColors.VermilionRed)
                ) {
                    Text("确认恢复", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = XiangqiColors.Parchment)
            }
        }
    )
}
