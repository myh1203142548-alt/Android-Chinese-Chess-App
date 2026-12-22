package com.xiangqi.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xiangqi.android.game.GameViewModel
import com.xiangqi.android.study.ManualRepository
import com.xiangqi.android.study.StudyProgressStorage
import com.xiangqi.android.ui.XiangqiScreen
import com.xiangqi.android.ui.challenge.ChallengeScreen
import com.xiangqi.android.ui.history.GameHistoryScreen
import com.xiangqi.android.ui.history.GameReplayScreen
import com.xiangqi.android.ui.lan.LanLobbyScreen
import com.xiangqi.android.ui.study.ManualLibraryScreen
import com.xiangqi.android.ui.study.ManualStudyScreen
import com.xiangqi.android.ui.theme.XiangqiTheme

private sealed interface AppRoute {
    data object Play : AppRoute
    data object Challenge : AppRoute
    data object LanLobby : AppRoute
    data object ManualLibrary : AppRoute
    data class ManualStudy(val manualId: String) : AppRoute
    data object GameHistory : AppRoute
    data class GameReplay(val entryId: String) : AppRoute
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            XiangqiTheme {
                val vm: GameViewModel = viewModel()
                val gameState by vm.uiState.collectAsState()
                val historyEntries by vm.historyEntries.collectAsState()
                val backupState by vm.backupState.collectAsState()
                val challengeStars by vm.challengeStars.collectAsState()
                val lanState by vm.lanState.collectAsState()
                val studyStorage = remember { StudyProgressStorage(applicationContext) }
                var masteredIds by remember { mutableStateOf(studyStorage.loadMasteredIds()) }
                var route by remember { mutableStateOf<AppRoute>(AppRoute.Play) }

                BackHandler(enabled = route != AppRoute.Play) {
                    route = when (route) {
                        is AppRoute.ManualStudy -> AppRoute.ManualLibrary
                        AppRoute.ManualLibrary -> AppRoute.Play
                        is AppRoute.GameReplay -> AppRoute.GameHistory
                        AppRoute.GameHistory -> AppRoute.Play
                        AppRoute.Challenge -> AppRoute.Play
                        AppRoute.LanLobby -> AppRoute.Play
                        AppRoute.Play -> AppRoute.Play
                    }
                }

                when (val current = route) {
                    AppRoute.Play -> {
                        XiangqiScreen(
                            viewModel = vm,
                            onOpenChallenge = { route = AppRoute.Challenge },
                            onOpenLanLobby = {
                                vm.refreshLanNetworkInfo()
                                route = AppRoute.LanLobby
                            },
                            onOpenManualStudy = { route = AppRoute.ManualLibrary },
                            onOpenGameHistory = { route = AppRoute.GameHistory },
                            onReplayGame = { id -> route = AppRoute.GameReplay(id) }
                        )
                    }

                    AppRoute.Challenge -> {
                        ChallengeScreen(
                            starsByStage = challengeStars,
                            onBack = { route = AppRoute.Play },
                            onStartStage = { stage ->
                                vm.startChallengeStage(stage)
                                route = AppRoute.Play
                            }
                        )
                    }

                    AppRoute.LanLobby -> {
                        LanLobbyScreen(
                            lanState = lanState,
                            onBack = { route = AppRoute.Play },
                            onMatchStarted = { route = AppRoute.Play },
                            onUpdateNickname = vm::updateLanPlayerName,
                            onRefreshNetwork = vm::refreshLanNetworkInfo,
                            onStartHosting = vm::startLanHosting,
                            onCancelHosting = { vm.leaveLanSession(switchToOffline = false) },
                            onStartScanning = vm::startLanScanning,
                            onStopScanning = vm::stopLanScanning,
                            onJoinRoom = vm::joinLanRoom,
                            onDisconnect = { vm.leaveLanSession(switchToOffline = true) },
                            onClearError = vm::clearLanError
                        )
                    }

                    AppRoute.ManualLibrary -> {
                        ManualLibraryScreen(
                            masteredIds = masteredIds,
                            onBack = { route = AppRoute.Play },
                            onSelectManual = { manual ->
                                route = AppRoute.ManualStudy(manual.id)
                            }
                        )
                    }

                    is AppRoute.ManualStudy -> {
                        val manual = ManualRepository.findById(current.manualId)
                        if (manual == null) {
                            route = AppRoute.ManualLibrary
                        } else {
                            ManualStudyScreen(
                                manual = manual,
                                showCoordinates = gameState.showCoordinates,
                                onBack = { route = AppRoute.ManualLibrary },
                                onMarkMastered = { id ->
                                    masteredIds = studyStorage.markMastered(id)
                                },
                                onPracticePosition = { fen, side ->
                                    vm.startFromPosition(fen, side)
                                    route = AppRoute.Play
                                }
                            )
                        }
                    }

                    AppRoute.GameHistory -> {
                        GameHistoryScreen(
                            entries = historyEntries,
                            activeGameMovesCount = if (!gameState.status.isGameOver) gameState.moveRecords.size else 0,
                            backupState = backupState,
                            defaultBackupFileName = vm::defaultHistoryBackupFileName,
                            initialDocumentsBackupUri = vm::initialDocumentsBackupUri,
                            onBack = { route = AppRoute.Play },
                            onSelectEntry = { entry ->
                                route = AppRoute.GameReplay(entry.id)
                            },
                            onReplayCurrentGame = {
                                val id = vm.saveCurrentGameToHistory()
                                if (id != null) {
                                    route = AppRoute.GameReplay(id)
                                }
                            },
                            onDeleteEntry = vm::deleteHistoryEntry,
                            onClearAll = vm::clearAllHistory,
                            onToggleAutoBackup = vm::setAutoHistoryBackupEnabled,
                            onSyncAutoBackupNow = vm::triggerManualAutoBackup,
                            onExportHistoryToUri = vm::exportHistoryToUri,
                            onPrepareShareBackup = vm::prepareShareHistoryBackup,
                            onBuildBackupCode = vm::buildHistoryBackupCode,
                            onPreviewImportFromUri = vm::previewHistoryImportFromUri,
                            onPreviewImportFromText = vm::previewHistoryImportFromText,
                            onConfirmImport = vm::confirmHistoryImport,
                            onDismissImportPreview = vm::dismissHistoryImportPreview,
                            onClearBackupMessage = vm::clearHistoryBackupMessage,
                            onNotifyBackupError = vm::notifyHistoryBackupError
                        )
                    }

                    is AppRoute.GameReplay -> {
                        val entry = historyEntries.firstOrNull { it.id == current.entryId }
                        if (entry == null) {
                            route = AppRoute.GameHistory
                        } else {
                            GameReplayScreen(
                                entry = entry,
                                showCoordinates = gameState.showCoordinates,
                                onBack = { route = AppRoute.GameHistory },
                                onContinueFromPosition = { fen, side ->
                                    vm.startFromPosition(fen, side)
                                    route = AppRoute.Play
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
