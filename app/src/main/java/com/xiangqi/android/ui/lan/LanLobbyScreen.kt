package com.xiangqi.android.ui.lan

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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import com.xiangqi.android.lan.LanConnectionPhase
import com.xiangqi.android.lan.LanUiState
import com.xiangqi.android.ui.theme.XiangqiColors

private enum class LobbyTab(val label: String) {
    HOST("创建房间"),
    JOIN("加入房间")
}

@Composable
fun LanLobbyScreen(
    lanState: LanUiState,
    onBack: () -> Unit,
    onMatchStarted: () -> Unit,
    onUpdateNickname: (String) -> Unit,
    onRefreshNetwork: () -> Unit,
    onStartHosting: (Side) -> Unit,
    onCancelHosting: () -> Unit,
    onStartScanning: () -> Unit,
    onStopScanning: () -> Unit,
    onJoinRoom: (hostIp: String, port: Int) -> Unit,
    onDisconnect: () -> Unit,
    onClearError: () -> Unit
) {
    val wasAlreadyConnected = remember { lanState.phase == LanConnectionPhase.CONNECTED }
    var activeTab by remember { mutableStateOf(LobbyTab.HOST) }
    var hostSide by remember { mutableStateOf(lanState.hostSide) }
    var manualIp by remember { mutableStateOf(lanState.inferredGatewayIp ?: "") }

    // Navigate straight to board when a new connection succeeds
    LaunchedEffect(lanState.phase) {
        if (lanState.phase == LanConnectionPhase.CONNECTED && !wasAlreadyConnected) {
            onMatchStarted()
        }
    }

    // Auto-fill inferred hotspot gateway IP when discovered and field is blank
    LaunchedEffect(lanState.inferredGatewayIp) {
        if (manualIp.isBlank() && !lanState.inferredGatewayIp.isNullOrBlank()) {
            manualIp = lanState.inferredGatewayIp
        }
    }

    // Auto-scan UDP rooms only while Join tab is visible and not connected
    DisposableEffect(activeTab, lanState.phase) {
        val shouldScan = activeTab == LobbyTab.JOIN &&
            lanState.phase != LanConnectionPhase.CONNECTED &&
            lanState.phase != LanConnectionPhase.HOSTING_WAITING
        if (shouldScan) {
            onStartScanning()
        } else {
            onStopScanning()
        }
        onDispose {
            onStopScanning()
        }
    }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = XiangqiColors.Parchment,
        unfocusedTextColor = XiangqiColors.Parchment,
        focusedBorderColor = XiangqiColors.GoldBright,
        unfocusedBorderColor = XiangqiColors.RosewoodLight,
        focusedLabelColor = XiangqiColors.GoldBright,
        unfocusedLabelColor = XiangqiColors.MutedCream,
        cursorColor = XiangqiColors.GoldBright
    )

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
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                        text = "局域网联机",
                        color = XiangqiColors.Parchment,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                IconButton(
                    onClick = {
                        onRefreshNetwork()
                        if (activeTab == LobbyTab.JOIN && lanState.phase == LanConnectionPhase.IDLE) {
                            onStartScanning()
                        }
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "刷新网络",
                        tint = XiangqiColors.GoldBright
                    )
                }
            }

            // Network tip & local IP banner
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = XiangqiColors.RosewoodMid,
                border = BorderStroke(1.dp, XiangqiColors.AntiqueGold.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Wifi,
                            contentDescription = null,
                            tint = XiangqiColors.GoldBright,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        val ipText = if (lanState.localIps.isEmpty()) {
                            "未检测到局域网 / 热点 IP（请连接 Wi-Fi 或开启热点）"
                        } else {
                            "本机 IP：${lanState.localIps.joinToString(" / ")}"
                        }
                        Text(
                            text = ipText,
                            color = XiangqiColors.GoldBright,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "两台设备连接同一 Wi-Fi，或一台开启手机热点、另一台连入该热点，即可面对面双机对战。",
                        color = XiangqiColors.MutedCream,
                        fontSize = 11.5.sp,
                        lineHeight = 17.sp
                    )
                }
            }

            // Already connected status banner
            if (lanState.phase == LanConnectionPhase.CONNECTED) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF14532D).copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, Color(0xFF4ADE80))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "当前已与「${lanState.opponentName.ifBlank { "对手" }}」联机对战中",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onMatchStarted,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = XiangqiColors.AntiqueGold)
                            ) {
                                Text("返回对局", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = onDisconnect,
                                modifier = Modifier.weight(1f),
                                border = BorderStroke(1.dp, Color(0xFFFCA5A5))
                            ) {
                                Text("断开联机", color = Color(0xFFFCA5A5))
                            }
                        }
                    }
                }
            }

            // Error banner
            if (!lanState.errorMessage.isNullOrBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = XiangqiColors.VermilionRed.copy(alpha = 0.25f),
                    border = BorderStroke(1.dp, XiangqiColors.CrimsonBright)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = lanState.errorMessage,
                            color = Color(0xFFFCA5A5),
                            fontSize = 12.5.sp,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onClearError, modifier = Modifier.size(28.dp)) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "关闭提示",
                                tint = Color(0xFFFCA5A5),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Nickname input
            OutlinedTextField(
                value = lanState.localPlayerName,
                onValueChange = onUpdateNickname,
                label = { Text("我的昵称") },
                singleLine = true,
                enabled = lanState.phase != LanConnectionPhase.HOSTING_WAITING &&
                    lanState.phase != LanConnectionPhase.CONNECTING,
                colors = textFieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            // Tab selector: 创建房间 vs 加入房间
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LobbyTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(
                                enabled = lanState.phase != LanConnectionPhase.CONNECTING
                            ) { activeTab = tab },
                        color = if (selected) XiangqiColors.AntiqueGold.copy(alpha = 0.24f) else XiangqiColors.RosewoodMid,
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) XiangqiColors.GoldBright else XiangqiColors.RosewoodLight
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = tab.label,
                            color = if (selected) XiangqiColors.GoldBright else XiangqiColors.Parchment,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 10.dp)
                        )
                    }
                }
            }

            // Tab Body
            if (activeTab == LobbyTab.HOST) {
                HostRoomSection(
                    lanState = lanState,
                    hostSide = hostSide,
                    onSelectHostSide = { hostSide = it },
                    onStartHosting = { onStartHosting(hostSide) },
                    onCancelHosting = onCancelHosting
                )
            } else {
                JoinRoomSection(
                    lanState = lanState,
                    manualIp = manualIp,
                    textFieldColors = textFieldColors,
                    onManualIpChange = { manualIp = it },
                    onRefreshScan = {
                        onRefreshNetwork()
                        onStartScanning()
                    },
                    onJoinRoom = onJoinRoom
                )
            }
        }
    }
}

@Composable
private fun HostRoomSection(
    lanState: LanUiState,
    hostSide: Side,
    onSelectHostSide: (Side) -> Unit,
    onStartHosting: () -> Unit,
    onCancelHosting: () -> Unit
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (lanState.phase == LanConnectionPhase.HOSTING_WAITING) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.5.dp,
                        color = XiangqiColors.GoldBright
                    )
                    Text(
                        text = "房间已开启，正在等待对手加入…",
                        color = XiangqiColors.GoldBright,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = XiangqiColors.RosewoodDark,
                    border = BorderStroke(1.dp, XiangqiColors.AntiqueGold.copy(alpha = 0.6f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("房主连接地址（对手可直接输入）", color = XiangqiColors.MutedCream, fontSize = 12.sp)
                        Text(
                            text = lanState.localIps.firstOrNull() ?: "请确认已开启 Wi-Fi / 热点",
                            color = XiangqiColors.GoldBright,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "端口：${lanState.listeningPort} · 你将执${if (lanState.hostSide == Side.RED) "红先手" else "黑后手"}",
                            color = XiangqiColors.ParchmentWarm,
                            fontSize = 12.5.sp
                        )
                    }
                }

                Text(
                    text = "提示：若对手在「加入房间」中未自动看到本房间（部分手机热点会拦截广播），让对手手动输入上方 IP 即可秒连。",
                    color = XiangqiColors.MutedCream,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )

                OutlinedButton(
                    onClick = onCancelHosting,
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, XiangqiColors.AntiqueGold)
                ) {
                    Text("取消房间", color = XiangqiColors.Parchment, fontWeight = FontWeight.Bold)
                }
            } else {
                Text("选择你的执子方", color = XiangqiColors.MutedCream, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SideChoicePill(
                        label = "执红先手",
                        selected = hostSide == Side.RED,
                        onClick = { onSelectHostSide(Side.RED) },
                        modifier = Modifier.weight(1f)
                    )
                    SideChoicePill(
                        label = "执黑后手",
                        selected = hostSide == Side.BLACK,
                        onClick = { onSelectHostSide(Side.BLACK) },
                        modifier = Modifier.weight(1f)
                    )
                }

                Button(
                    onClick = onStartHosting,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = lanState.phase != LanConnectionPhase.CONNECTING,
                    colors = ButtonDefaults.buttonColors(containerColor = XiangqiColors.VermilionRed)
                ) {
                    Text(
                        text = "创建联机房间",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 3.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun JoinRoomSection(
    lanState: LanUiState,
    manualIp: String,
    textFieldColors: androidx.compose.material3.TextFieldColors,
    onManualIpChange: (String) -> Unit,
    onRefreshScan: () -> Unit,
    onJoinRoom: (String, Int) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item(key = "scan_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "附近房间（自动发现）",
                        color = XiangqiColors.Parchment,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (lanState.isScanning) {
                        Spacer(modifier = Modifier.width(8.dp))
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = XiangqiColors.GoldBright
                        )
                    }
                }
                Text(
                    text = "重新扫描",
                    color = XiangqiColors.GoldBright,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onRefreshScan)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        if (lanState.discoveredRooms.isEmpty()) {
            item(key = "empty_rooms") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = XiangqiColors.RosewoodMid,
                    border = BorderStroke(1.dp, XiangqiColors.RosewoodLight)
                ) {
                    Text(
                        text = "暂未发现附近房间，请确认房主已点击「创建联机房间」，或使用下方 IP 直连。",
                        color = XiangqiColors.MutedCream,
                        fontSize = 12.5.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(lanState.discoveredRooms, key = { it.roomId }) { room ->
                val mySideText = if (room.hostSide == Side.RED) "你将执黑后手" else "你将执红先手"
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = lanState.phase != LanConnectionPhase.CONNECTING) {
                            onJoinRoom(room.hostIp, room.tcpPort)
                        },
                    shape = RoundedCornerShape(12.dp),
                    color = XiangqiColors.RosewoodMid,
                    border = BorderStroke(1.dp, XiangqiColors.AntiqueGold.copy(alpha = 0.65f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "房主：${room.hostName}",
                                color = XiangqiColors.Parchment,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${room.hostIp}:${room.tcpPort} · $mySideText",
                                color = XiangqiColors.GoldBright,
                                fontSize = 12.sp
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = XiangqiColors.VermilionRed
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(
                                    text = "加入",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "manual_connect") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Spacer(modifier = Modifier.height(4.dp))
                HorizontalDivider(color = XiangqiColors.RosewoodLight)
                Text(
                    text = "手动输入 IP 直连（推荐手机热点）",
                    color = XiangqiColors.Parchment,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = XiangqiColors.RosewoodMid,
                    border = BorderStroke(1.dp, XiangqiColors.RosewoodLight)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = manualIp,
                            onValueChange = onManualIpChange,
                            label = { Text("房主 IPv4 地址（如 192.168.43.1）") },
                            singleLine = true,
                            colors = textFieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )

                        lanState.inferredGatewayIp?.let { gw ->
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onManualIpChange(gw) },
                                color = XiangqiColors.RosewoodDark,
                                border = BorderStroke(1.dp, XiangqiColors.AntiqueGold.copy(alpha = 0.55f)),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "一键填入热点主机 IP：$gw",
                                    color = XiangqiColors.GoldBright,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        Button(
                            onClick = { onJoinRoom(manualIp, com.xiangqi.android.lan.LanProtocol.DEFAULT_TCP_PORT) },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = manualIp.isNotBlank() && lanState.phase != LanConnectionPhase.CONNECTING,
                            colors = ButtonDefaults.buttonColors(containerColor = XiangqiColors.VermilionRed)
                        ) {
                            if (lanState.phase == LanConnectionPhase.CONNECTING) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("正在连接…", color = Color.White, fontWeight = FontWeight.Bold)
                            } else {
                                Text("直连房间", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SideChoicePill(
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
            modifier = Modifier.padding(vertical = 9.dp)
        )
    }
}
