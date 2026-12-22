package com.xiangqi.android.lan

import com.xiangqi.android.engine.Side

enum class LanConnectionPhase {
    IDLE,
    HOSTING_WAITING,
    CONNECTING,
    CONNECTED,
    DISCONNECTED
}

sealed interface LanIncomingPrompt {
    data class UndoOffer(val targetPlyCount: Int) : LanIncomingPrompt
    data object DrawOffer : LanIncomingPrompt
    data class RematchOffer(val swapSides: Boolean) : LanIncomingPrompt
}

data class LanUiState(
    val phase: LanConnectionPhase = LanConnectionPhase.IDLE,
    val isHost: Boolean = false,
    val localPlayerName: String = "棋友",
    val opponentName: String = "",
    val hostSide: Side = Side.RED,
    val localIps: List<String> = emptyList(),
    val inferredGatewayIp: String? = null,
    val listeningPort: Int = LanProtocol.DEFAULT_TCP_PORT,
    val discoveredRooms: List<DiscoveredLanRoom> = emptyList(),
    val isScanning: Boolean = false,
    val errorMessage: String? = null,
    val incomingPrompt: LanIncomingPrompt? = null,
    val pendingOutgoingAction: String? = null,
    val noticeMessage: String? = null
)
