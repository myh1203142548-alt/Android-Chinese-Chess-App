package com.xiangqi.android.game

import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xiangqi.android.audio.SoundEffect
import com.xiangqi.android.audio.SoundManager
import com.xiangqi.android.challenge.ChallengeRepository
import com.xiangqi.android.challenge.ChallengeStage
import com.xiangqi.android.challenge.ChallengeStorage
import com.xiangqi.android.challenge.computeChallengeStars
import com.xiangqi.android.engine.Board
import com.xiangqi.android.engine.Difficulty
import com.xiangqi.android.engine.GameStatus
import com.xiangqi.android.engine.Move
import com.xiangqi.android.engine.MoveGenerator
import com.xiangqi.android.engine.Notation
import com.xiangqi.android.engine.Piece
import com.xiangqi.android.engine.Side
import com.xiangqi.android.engine.XiangqiAI
import com.xiangqi.android.history.GameHistoryBackupCodec
import com.xiangqi.android.history.GameHistoryBackupManager
import com.xiangqi.android.history.GameHistoryEntry
import com.xiangqi.android.history.GameHistoryStorage
import com.xiangqi.android.history.HistoryImportMode
import com.xiangqi.android.history.HistoryImportPreview
import com.xiangqi.android.history.computeOpeningSummary
import com.xiangqi.android.lan.LanConnectionPhase
import com.xiangqi.android.lan.LanDiscovery
import com.xiangqi.android.lan.LanIncomingPrompt
import com.xiangqi.android.lan.LanMessage
import com.xiangqi.android.lan.LanNetworkUtils
import com.xiangqi.android.lan.LanProtocol
import com.xiangqi.android.lan.LanTransport
import com.xiangqi.android.lan.LanUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID

data class MoveRecord(
    val plyIndex: Int,
    val side: Side,
    val notation: String,
    val move: Move,
    val isCapture: Boolean,
    val isCheck: Boolean
)

data class AnimatingMove(
    val id: Long,
    val from: Int,
    val to: Int,
    val piece: Int
)

enum class BannerType {
    CAPTURE,
    CHECK,
    CHECKMATE,
    STALEMATE
}

data class BannerEvent(
    val id: Long,
    val text: String,
    val type: BannerType
)

data class HistoryBackupUiState(
    val autoBackupEnabled: Boolean = true,
    val autoBackupSupported: Boolean = false,
    val lastAutoBackupMs: Long = 0L,
    val autoBackupLocation: String = GameHistoryBackupManager.DEFAULT_DOCUMENTS_LABEL,
    val isWorking: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val pendingImportPreview: HistoryImportPreview? = null
)

data class GameUiState(
    val squares: List<Int> = List(Move.BOARD_SIZE) { Piece.EMPTY },
    val sideToMove: Side = Side.RED,
    val gameMode: GameMode = GameMode.VS_AI,
    val playerSide: Side = Side.RED,
    val difficulty: Difficulty = Difficulty.CASUAL,
    val selectedSquare: Int? = null,
    val legalDestinations: Set<Int> = emptySet(),
    val lastMove: Move? = null,
    val hintMove: Move? = null,
    val checkedKingSquare: Int? = null,
    val isAiThinking: Boolean = false,
    val isHintLoading: Boolean = false,
    val status: GameStatus = GameStatus.PLAYING,
    val moveRecords: List<MoveRecord> = emptyList(),
    val capturedByRed: List<Int> = emptyList(),
    val capturedByBlack: List<Int> = emptyList(),
    val animatingMove: AnimatingMove? = null,
    val bannerEvent: BannerEvent? = null,
    val soundEnabled: Boolean = true,
    val showCoordinates: Boolean = true,
    val showGameOverDialog: Boolean = false,
    val latestArchivedGameId: String? = null,
    val activeChallengeStage: ChallengeStage? = null,
    val challengeUndosUsed: Int = 0,
    val challengeHintsUsed: Int = 0,
    val lastChallengeStarsEarned: Int? = null
) {
    val isBoardFlipped: Boolean
        get() = (gameMode == GameMode.VS_AI || gameMode == GameMode.LAN_PVP) && playerSide == Side.BLACK

    val canUndo: Boolean
        get() = when (gameMode) {
            GameMode.VS_AI -> {
                if (isAiThinking) moveRecords.isNotEmpty() else {
                    // Can undo back to human's turn
                    if (sideToMove == playerSide) moveRecords.size >= 2 || (moveRecords.size == 1 && playerSide == Side.RED)
                    else moveRecords.isNotEmpty()
                }
            }
            GameMode.LAN_PVP -> !status.isGameOver && moveRecords.isNotEmpty()
            GameMode.TWO_PLAYER -> moveRecords.isNotEmpty()
        }

    val isHumanTurn: Boolean
        get() = !status.isGameOver && (gameMode == GameMode.TWO_PLAYER || sideToMove == playerSide)
}

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val storage = GameStorage(application.applicationContext)
    private val historyStorage = GameHistoryStorage(application.applicationContext)
    private val historyBackupManager = GameHistoryBackupManager(application.applicationContext)
    private val autoBackupMutex = Mutex()
    private val challengeStorage = ChallengeStorage(application.applicationContext)
    private val lanPrefs = application.applicationContext.getSharedPreferences("xiangqi_lan_prefs", Context.MODE_PRIVATE)
    private val soundManager = SoundManager()
    private val ai = XiangqiAI()
    private val lanTransport = LanTransport()
    private val lanDiscovery = LanDiscovery(application.applicationContext)

    private var initialFen = Board.INITIAL_FEN
    private var board = Board.initial()
    private val records = ArrayList<MoveRecord>()
    private var resignedSide: Side? = null
    private var drawAgreed: Boolean = false
    private var aiJob: Job? = null
    private var hintJob: Job? = null
    private var eventCounter = 0L
    private var currentGameId: String = UUID.randomUUID().toString()
    private var currentGameArchived: Boolean = false
    private var latestArchivedGameId: String? = null
    private var activeChallengeStage: ChallengeStage? = null
    private var challengeUndosUsed: Int = 0
    private var challengeHintsUsed: Int = 0
    private var lastChallengeStarsEarned: Int? = null
    private var currentLanRoomId: String = ""

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private val _historyEntries = MutableStateFlow(historyStorage.loadAll())
    val historyEntries: StateFlow<List<GameHistoryEntry>> = _historyEntries.asStateFlow()

    private val initialBackupMeta = historyBackupManager.loadMetadata()
    private val _backupState = MutableStateFlow(
        HistoryBackupUiState(
            autoBackupEnabled = initialBackupMeta.enabled,
            autoBackupSupported = initialBackupMeta.supported,
            lastAutoBackupMs = initialBackupMeta.lastBackupMs,
            autoBackupLocation = initialBackupMeta.locationLabel
        )
    )
    val backupState: StateFlow<HistoryBackupUiState> = _backupState.asStateFlow()

    private val _challengeStars = MutableStateFlow(challengeStorage.loadStars())
    val challengeStars: StateFlow<Map<Int, Int>> = _challengeStars.asStateFlow()

    private val _lanState = MutableStateFlow(
        LanUiState(
            localPlayerName = lanPrefs.getString("player_name", null)
                ?.takeIf { it.isNotBlank() }
                ?: (Build.MODEL?.take(12)?.ifBlank { "棋友" } ?: "棋友")
        )
    )
    val lanState: StateFlow<LanUiState> = _lanState.asStateFlow()

    init {
        restoreSavedGame()
        refreshLanNetworkInfo()
        if (initialBackupMeta.enabled &&
            initialBackupMeta.supported &&
            _historyEntries.value.isNotEmpty() &&
            initialBackupMeta.lastBackupMs == 0L
        ) {
            scheduleAutoBackup(_historyEntries.value)
        }
    }

    private fun restoreSavedGame() {
        val saved = storage.load()
        soundManager.enabled = saved.soundEnabled

        if (saved.gameMode == GameMode.LAN_PVP) {
            // Do not restore stale dead network match across app restarts
            initialFen = Board.INITIAL_FEN
            board = Board.initial()
            records.clear()
            resignedSide = null
            drawAgreed = false
            activeChallengeStage = null
            publishState(
                gameMode = GameMode.VS_AI,
                playerSide = Side.RED,
                difficulty = saved.difficulty,
                soundEnabled = saved.soundEnabled,
                showCoordinates = saved.showCoordinates,
                status = GameStatus.PLAYING,
                animatingMove = null,
                bannerEvent = null,
                showGameOverDialog = false
            )
            return
        }

        activeChallengeStage = ChallengeRepository.findByNumber(saved.activeChallengeStageNumber)
        challengeUndosUsed = 0
        challengeHintsUsed = 0
        lastChallengeStarsEarned = null
        drawAgreed = false

        initialFen = saved.initialFen
        board = runCatching { Board.fromFen(initialFen) }.getOrElse {
            initialFen = Board.INITIAL_FEN
            Board.initial()
        }
        records.clear()
        resignedSide = null

        var validHistory = true
        for ((idx, m) in saved.moves.withIndex()) {
            val legal = MoveGenerator.generateLegalMoves(board)
            val matched = legal.firstOrNull { it.from == m.from && it.to == m.to }
            if (matched == null) {
                validHistory = false
                break
            }
            val mover = board.sideToMove
            val notation = Notation.format(board, matched)
            board.makeMove(matched)
            val isCheck = board.isInCheck(board.sideToMove)
            records.add(
                MoveRecord(
                    plyIndex = idx + 1,
                    side = mover,
                    notation = notation,
                    move = matched,
                    isCapture = matched.captured != Piece.EMPTY,
                    isCheck = isCheck
                )
            )
        }
        if (!validHistory) {
            initialFen = Board.INITIAL_FEN
            board = Board.initial()
            records.clear()
        } else {
            resignedSide = saved.resignedSide
        }

        val status = computeStatus()
        publishState(
            gameMode = saved.gameMode,
            playerSide = saved.playerSide,
            difficulty = saved.difficulty,
            soundEnabled = saved.soundEnabled,
            showCoordinates = saved.showCoordinates,
            status = status,
            animatingMove = null,
            bannerEvent = null,
            showGameOverDialog = status.isGameOver
        )
        maybeTriggerAiTurn()
    }

    fun onSquareTapped(sq: Int) {
        val state = _uiState.value
        if (state.status.isGameOver) return
        if ((state.gameMode == GameMode.VS_AI || state.gameMode == GameMode.LAN_PVP) &&
            state.sideToMove != state.playerSide
        ) {
            return
        }
        if (state.gameMode == GameMode.LAN_PVP && _lanState.value.phase != LanConnectionPhase.CONNECTED) {
            return
        }
        if (state.isAiThinking) return

        val tappedPiece = board.squares[sq]
        val currentSelected = state.selectedSquare

        // If tapping a legal destination of the currently selected piece, execute the move
        if (currentSelected != null && sq in state.legalDestinations) {
            val legalMoves = MoveGenerator.generateLegalMovesFrom(board, currentSelected)
            val move = legalMoves.firstOrNull { it.to == sq } ?: return
            executeMove(move)
            return
        }

        // If tapping own piece, select it (or deselect if tapping the same piece)
        if (Piece.belongsTo(tappedPiece, board.sideToMove)) {
            if (currentSelected == sq) {
                _uiState.update { it.copy(selectedSquare = null, legalDestinations = emptySet()) }
            } else {
                val dests = MoveGenerator.generateLegalMovesFrom(board, sq).map { it.to }.toSet()
                _uiState.update {
                    it.copy(
                        selectedSquare = sq,
                        legalDestinations = dests,
                        hintMove = null
                    )
                }
            }
            return
        }

        // Otherwise clear selection
        if (currentSelected != null) {
            _uiState.update { it.copy(selectedSquare = null, legalDestinations = emptySet()) }
        }
    }

    private fun executeMove(move: Move, fromRemote: Boolean = false) {
        hintJob?.cancel()
        val mover = board.sideToMove
        val movingPiece = board.squares[move.from]
        val notation = Notation.format(board, move)
        board.makeMove(move)

        val isCapture = move.captured != Piece.EMPTY
        val isCheck = board.isInCheck(board.sideToMove)
        records.add(
            MoveRecord(
                plyIndex = records.size + 1,
                side = mover,
                notation = notation,
                move = move,
                isCapture = isCapture,
                isCheck = isCheck
            )
        )

        val status = computeStatus()
        val anim = AnimatingMove(++eventCounter, move.from, move.to, movingPiece)
        val banner = when (status) {
            GameStatus.RED_WIN_CHECKMATE, GameStatus.BLACK_WIN_CHECKMATE ->
                BannerEvent(++eventCounter, "絕殺", BannerType.CHECKMATE)
            GameStatus.RED_WIN_STALEMATE, GameStatus.BLACK_WIN_STALEMATE ->
                BannerEvent(++eventCounter, "困斃", BannerType.STALEMATE)
            else -> when {
                isCheck -> BannerEvent(++eventCounter, "將軍", BannerType.CHECK)
                isCapture -> BannerEvent(++eventCounter, "吃", BannerType.CAPTURE)
                else -> null
            }
        }

        playSoundForEvent(status, isCheck, isCapture)

        if (status.isGameOver) {
            recordChallengeOutcomeIfApplicable(status)
            latestArchivedGameId = archiveCurrentGame(status)
        }

        val current = _uiState.value
        if (current.gameMode == GameMode.LAN_PVP && !fromRemote) {
            lanTransport.sendAsync(LanMessage.MoveMsg(move.from, move.to, records.size))
        }

        publishState(
            gameMode = current.gameMode,
            playerSide = current.playerSide,
            difficulty = current.difficulty,
            soundEnabled = current.soundEnabled,
            showCoordinates = current.showCoordinates,
            status = status,
            animatingMove = anim,
            bannerEvent = banner,
            showGameOverDialog = status.isGameOver
        )
        persistCurrentGame()
        maybeTriggerAiTurn()
    }

    private fun playSoundForEvent(status: GameStatus, isCheck: Boolean, isCapture: Boolean) {
        val state = _uiState.value
        if (status.isGameOver) {
            val winner = status.winner
            if ((state.gameMode == GameMode.VS_AI || state.gameMode == GameMode.LAN_PVP) &&
                winner != null && winner != state.playerSide
            ) {
                soundManager.play(SoundEffect.LOSS)
            } else {
                soundManager.play(SoundEffect.WIN)
            }
        } else if (isCheck) {
            soundManager.play(SoundEffect.CHECK)
        } else if (isCapture) {
            soundManager.play(SoundEffect.CAPTURE)
        } else {
            soundManager.play(SoundEffect.MOVE)
        }
    }

    private fun maybeTriggerAiTurn() {
        val state = _uiState.value
        if (state.gameMode != GameMode.VS_AI) return
        if (state.status.isGameOver) return
        if (board.sideToMove == state.playerSide) return

        aiJob?.cancel()
        val boardSnapshot = board.copy()
        val difficulty = state.difficulty
        _uiState.update { it.copy(isAiThinking = true, selectedSquare = null, legalDestinations = emptySet()) }

        aiJob = viewModelScope.launch {
            val startTime = System.currentTimeMillis()
            val bestMove = withContext(Dispatchers.Default) {
                ai.findBestMove(boardSnapshot, difficulty) { !isActive }
            }
            val elapsed = System.currentTimeMillis() - startTime
            if (elapsed < 280L) {
                delay(280L - elapsed)
            }
            if (!isActive) return@launch
            _uiState.update { it.copy(isAiThinking = false) }
            if (bestMove != null && !_uiState.value.status.isGameOver) {
                executeMove(bestMove)
            }
        }
    }

    fun startNewGame(
        mode: GameMode,
        playerSide: Side,
        difficulty: Difficulty,
        soundEnabled: Boolean = _uiState.value.soundEnabled,
        showCoordinates: Boolean = _uiState.value.showCoordinates
    ) {
        aiJob?.cancel()
        hintJob?.cancel()
        if (_uiState.value.gameMode == GameMode.LAN_PVP) {
            leaveLanSession(switchToOffline = false)
        }
        if (records.size >= 4 && !currentGameArchived) {
            archiveCurrentGame(GameStatus.PLAYING)
        }
        currentGameId = UUID.randomUUID().toString()
        currentGameArchived = false
        latestArchivedGameId = null
        activeChallengeStage = null
        challengeUndosUsed = 0
        challengeHintsUsed = 0
        lastChallengeStarsEarned = null
        drawAgreed = false

        initialFen = Board.INITIAL_FEN
        board = Board.initial()
        records.clear()
        resignedSide = null
        soundManager.enabled = soundEnabled

        publishState(
            gameMode = mode,
            playerSide = playerSide,
            difficulty = difficulty,
            soundEnabled = soundEnabled,
            showCoordinates = showCoordinates,
            status = GameStatus.PLAYING,
            animatingMove = null,
            bannerEvent = null,
            showGameOverDialog = false
        )
        persistCurrentGame()
        maybeTriggerAiTurn()
    }

    fun startFromPosition(
        fen: String,
        playerSide: Side,
        difficulty: Difficulty = _uiState.value.difficulty
    ) {
        aiJob?.cancel()
        hintJob?.cancel()
        if (_uiState.value.gameMode == GameMode.LAN_PVP) {
            leaveLanSession(switchToOffline = false)
        }
        if (records.size >= 4 && !currentGameArchived) {
            archiveCurrentGame(GameStatus.PLAYING)
        }
        currentGameId = UUID.randomUUID().toString()
        currentGameArchived = false
        latestArchivedGameId = null
        activeChallengeStage = null
        challengeUndosUsed = 0
        challengeHintsUsed = 0
        lastChallengeStarsEarned = null
        drawAgreed = false

        initialFen = fen
        board = runCatching { Board.fromFen(fen) }.getOrElse {
            initialFen = Board.INITIAL_FEN
            Board.initial()
        }
        records.clear()
        resignedSide = null

        val status = computeStatus()
        val current = _uiState.value
        publishState(
            gameMode = GameMode.VS_AI,
            playerSide = playerSide,
            difficulty = difficulty,
            soundEnabled = current.soundEnabled,
            showCoordinates = current.showCoordinates,
            status = status,
            animatingMove = null,
            bannerEvent = null,
            showGameOverDialog = status.isGameOver
        )
        persistCurrentGame()
        maybeTriggerAiTurn()
    }

    fun startChallengeStage(stage: ChallengeStage) {
        aiJob?.cancel()
        hintJob?.cancel()
        if (_uiState.value.gameMode == GameMode.LAN_PVP) {
            leaveLanSession(switchToOffline = false)
        }
        if (records.size >= 4 && !currentGameArchived) {
            archiveCurrentGame(GameStatus.PLAYING)
        }
        currentGameId = UUID.randomUUID().toString()
        currentGameArchived = false
        latestArchivedGameId = null
        activeChallengeStage = stage
        challengeUndosUsed = 0
        challengeHintsUsed = 0
        lastChallengeStarsEarned = null
        drawAgreed = false

        initialFen = stage.initialFen
        board = runCatching { Board.fromFen(stage.initialFen) }.getOrElse {
            initialFen = Board.INITIAL_FEN
            Board.initial()
        }
        records.clear()
        resignedSide = null

        val status = computeStatus()
        val current = _uiState.value
        publishState(
            gameMode = GameMode.VS_AI,
            playerSide = stage.playerSide,
            difficulty = stage.difficulty,
            soundEnabled = current.soundEnabled,
            showCoordinates = current.showCoordinates,
            status = status,
            animatingMove = null,
            bannerEvent = null,
            showGameOverDialog = status.isGameOver
        )
        persistCurrentGame()
        maybeTriggerAiTurn()
    }

    fun undoMove() {
        val state = _uiState.value
        if (state.gameMode == GameMode.LAN_PVP) {
            requestLanUndo()
            return
        }
        if (records.isEmpty()) return

        aiJob?.cancel()
        hintJob?.cancel()
        resignedSide = null
        currentGameArchived = false
        latestArchivedGameId = null
        lastChallengeStarsEarned = null
        if (activeChallengeStage != null) {
            challengeUndosUsed++
        }

        if (state.gameMode == GameMode.VS_AI) {
            if (state.isAiThinking || board.sideToMove != state.playerSide) {
                // Pop the human's last move (1 ply) so it's human's turn again
                if (records.isNotEmpty()) {
                    board.unmakeMove()
                    records.removeAt(records.lastIndex)
                }
            } else {
                // Pop AI reply + human's previous move (2 plies)
                if (records.size >= 2) {
                    board.unmakeMove()
                    records.removeAt(records.lastIndex)
                    board.unmakeMove()
                    records.removeAt(records.lastIndex)
                } else if (records.size == 1 && state.playerSide == Side.RED) {
                    board.unmakeMove()
                    records.removeAt(records.lastIndex)
                }
            }
        } else {
            board.unmakeMove()
            records.removeAt(records.lastIndex)
        }

        val status = computeStatus()
        publishState(
            gameMode = state.gameMode,
            playerSide = state.playerSide,
            difficulty = state.difficulty,
            soundEnabled = state.soundEnabled,
            showCoordinates = state.showCoordinates,
            status = status,
            animatingMove = null,
            bannerEvent = null,
            showGameOverDialog = false
        )
        persistCurrentGame()
    }

    fun requestHint() {
        val state = _uiState.value
        if (state.gameMode == GameMode.LAN_PVP) return
        if (!state.isHumanTurn || state.isAiThinking || state.isHintLoading) return
        hintJob?.cancel()
        if (activeChallengeStage != null) {
            challengeHintsUsed++
        }
        val snapshot = board.copy()
        _uiState.update {
            it.copy(
                isHintLoading = true,
                hintMove = null,
                challengeHintsUsed = challengeHintsUsed
            )
        }
        hintJob = viewModelScope.launch {
            val hint = withContext(Dispatchers.Default) {
                ai.findBestMove(snapshot, Difficulty.HARD) { !isActive }
            }
            if (!isActive) return@launch
            _uiState.update {
                it.copy(
                    isHintLoading = false,
                    hintMove = hint
                )
            }
        }
    }

    fun resign() {
        val state = _uiState.value
        if (state.status.isGameOver) return
        aiJob?.cancel()
        hintJob?.cancel()

        resignedSide = if (state.gameMode == GameMode.VS_AI || state.gameMode == GameMode.LAN_PVP) {
            state.playerSide
        } else {
            board.sideToMove
        }
        if (state.gameMode == GameMode.LAN_PVP) {
            lanTransport.sendAsync(LanMessage.Resign)
            _lanState.update { it.copy(incomingPrompt = null, pendingOutgoingAction = null) }
        }
        val status = computeStatus()
        soundManager.play(SoundEffect.LOSS)
        recordChallengeOutcomeIfApplicable(status)
        latestArchivedGameId = archiveCurrentGame(status)

        publishState(
            gameMode = state.gameMode,
            playerSide = state.playerSide,
            difficulty = state.difficulty,
            soundEnabled = state.soundEnabled,
            showCoordinates = state.showCoordinates,
            status = status,
            animatingMove = null,
            bannerEvent = null,
            showGameOverDialog = true
        )
        persistCurrentGame()
    }

    fun toggleSound() {
        val next = !_uiState.value.soundEnabled
        soundManager.enabled = next
        _uiState.update { it.copy(soundEnabled = next) }
        persistCurrentGame()
    }

    fun toggleCoordinates() {
        val next = !_uiState.value.showCoordinates
        _uiState.update { it.copy(showCoordinates = next) }
        persistCurrentGame()
    }

    fun dismissGameOverDialog() {
        _uiState.update { it.copy(showGameOverDialog = false) }
    }

    fun reopenGameOverDialog() {
        if (_uiState.value.status.isGameOver) {
            _uiState.update { it.copy(showGameOverDialog = true) }
        }
    }

    fun clearBanner(bannerId: Long) {
        _uiState.update { state ->
            if (state.bannerEvent?.id == bannerId) state.copy(bannerEvent = null) else state
        }
    }

    fun saveCurrentGameToHistory(): String? {
        if (records.isEmpty()) return null
        val id = archiveCurrentGame(computeStatus())
        latestArchivedGameId = id
        _uiState.update { it.copy(latestArchivedGameId = id) }
        return id
    }

    fun deleteHistoryEntry(id: String) {
        val updated = historyStorage.delete(id)
        _historyEntries.value = updated
        if (latestArchivedGameId == id) {
            latestArchivedGameId = null
            _uiState.update { it.copy(latestArchivedGameId = null) }
        }
        if (updated.isNotEmpty() && _backupState.value.autoBackupEnabled) {
            scheduleAutoBackup(updated)
        }
    }

    fun clearAllHistory() {
        _historyEntries.value = historyStorage.clearAll()
        latestArchivedGameId = null
        _uiState.update { it.copy(latestArchivedGameId = null) }
        // Intentionally do not overwrite external auto-backup file so cleared history can be recovered.
    }

    fun setAutoHistoryBackupEnabled(enabled: Boolean) {
        val meta = historyBackupManager.setAutoBackupEnabled(enabled)
        _backupState.update {
            it.copy(
                autoBackupEnabled = meta.enabled,
                autoBackupSupported = meta.supported,
                lastAutoBackupMs = meta.lastBackupMs,
                autoBackupLocation = meta.locationLabel,
                statusMessage = if (enabled) "已开启自动防丢失备份" else "已关闭自动防丢失备份",
                errorMessage = null
            )
        }
        if (enabled && meta.supported && _historyEntries.value.isNotEmpty()) {
            scheduleAutoBackup(_historyEntries.value)
        }
    }

    fun triggerManualAutoBackup() {
        val entries = _historyEntries.value
        if (entries.isEmpty()) {
            _backupState.update {
                it.copy(statusMessage = null, errorMessage = "当前暂无可备份的历史对局记录")
            }
            return
        }
        if (!_backupState.value.autoBackupSupported) {
            _backupState.update {
                it.copy(statusMessage = null, errorMessage = "当前安卓版本不支持自动公共目录备份，请使用导出备份文件")
            }
            return
        }
        viewModelScope.launch {
            _backupState.update { it.copy(isWorking = true, statusMessage = null, errorMessage = null) }
            val result = withContext(Dispatchers.IO) {
                autoBackupMutex.withLock {
                    historyBackupManager.syncAutoBackup(entries)
                }
            }
            result.onSuccess { meta ->
                _backupState.update {
                    it.copy(
                        isWorking = false,
                        autoBackupEnabled = meta.enabled,
                        autoBackupSupported = meta.supported,
                        lastAutoBackupMs = meta.lastBackupMs,
                        autoBackupLocation = meta.locationLabel,
                        statusMessage = "已同步 ${entries.size} 盘对局到 ${meta.locationLabel}",
                        errorMessage = null
                    )
                }
            }.onFailure { err ->
                _backupState.update {
                    it.copy(
                        isWorking = false,
                        statusMessage = null,
                        errorMessage = "自动备份失败：${err.message ?: "存储不可用"}"
                    )
                }
            }
        }
    }

    fun exportHistoryToUri(uri: Uri) {
        val entries = _historyEntries.value
        if (entries.isEmpty()) {
            _backupState.update {
                it.copy(statusMessage = null, errorMessage = "当前暂无可导出的历史对局记录")
            }
            return
        }
        viewModelScope.launch {
            _backupState.update { it.copy(isWorking = true, statusMessage = null, errorMessage = null) }
            val result = withContext(Dispatchers.IO) {
                historyBackupManager.exportToUri(uri, entries)
            }
            result.onSuccess { count ->
                _backupState.update {
                    it.copy(
                        isWorking = false,
                        statusMessage = "已导出 $count 盘历史对局备份文件",
                        errorMessage = null
                    )
                }
            }.onFailure { err ->
                _backupState.update {
                    it.copy(
                        isWorking = false,
                        statusMessage = null,
                        errorMessage = "导出失败：${err.message ?: "无法写入所选位置"}"
                    )
                }
            }
        }
    }

    fun prepareShareHistoryBackup(onReady: (Uri) -> Unit) {
        val entries = _historyEntries.value
        if (entries.isEmpty()) {
            _backupState.update {
                it.copy(statusMessage = null, errorMessage = "当前暂无可分享的历史对局记录")
            }
            return
        }
        viewModelScope.launch {
            _backupState.update { it.copy(isWorking = true, statusMessage = null, errorMessage = null) }
            val result = withContext(Dispatchers.IO) {
                historyBackupManager.createShareableBackupUri(entries)
            }
            result.onSuccess { uri ->
                _backupState.update {
                    it.copy(
                        isWorking = false,
                        statusMessage = "已生成备份文件，请选择发送方式",
                        errorMessage = null
                    )
                }
                onReady(uri)
            }.onFailure { err ->
                _backupState.update {
                    it.copy(
                        isWorking = false,
                        statusMessage = null,
                        errorMessage = "生成分享文件失败：${err.message ?: "未知错误"}"
                    )
                }
            }
        }
    }

    fun buildHistoryBackupCode(): String? {
        val entries = _historyEntries.value
        if (entries.isEmpty()) {
            _backupState.update {
                it.copy(statusMessage = null, errorMessage = "当前暂无可复制的历史对局记录")
            }
            return null
        }
        return runCatching {
            GameHistoryBackupCodec.encodeBackupCode(
                entries = entries,
                exportedAtMs = System.currentTimeMillis()
            )
        }.onSuccess {
            _backupState.update {
                it.copy(
                    statusMessage = "已复制 ${entries.size} 盘对局的备份码，可粘贴发送给新手机",
                    errorMessage = null
                )
            }
        }.onFailure { err ->
            _backupState.update {
                it.copy(
                    statusMessage = null,
                    errorMessage = "生成备份码失败：${err.message ?: "未知错误"}"
                )
            }
        }.getOrNull()
    }

    fun previewHistoryImportFromUri(uri: Uri, sourceLabel: String) {
        viewModelScope.launch {
            _backupState.update { it.copy(isWorking = true, statusMessage = null, errorMessage = null) }
            val readResult = withContext(Dispatchers.IO) {
                historyBackupManager.readTextFromUri(uri)
            }
            readResult.onSuccess { text ->
                previewHistoryImportFromText(text, sourceLabel)
            }.onFailure { err ->
                _backupState.update {
                    it.copy(
                        isWorking = false,
                        statusMessage = null,
                        errorMessage = "读取备份文件失败：${err.message ?: "文件不可读取"}"
                    )
                }
            }
        }
    }

    fun previewHistoryImportFromText(rawText: String, sourceLabel: String) {
        viewModelScope.launch {
            _backupState.update { it.copy(isWorking = true, statusMessage = null, errorMessage = null) }
            val existing = _historyEntries.value
            val preview = withContext(Dispatchers.Default) {
                val decoded = GameHistoryBackupCodec.decodeAny(rawText) ?: return@withContext null
                if (decoded.entries.isEmpty()) return@withContext null
                GameHistoryBackupCodec.previewImport(existing, decoded, sourceLabel)
            }
            if (preview == null) {
                _backupState.update {
                    it.copy(
                        isWorking = false,
                        statusMessage = null,
                        errorMessage = "未识别到有效的象棋历史记录备份内容",
                        pendingImportPreview = null
                    )
                }
            } else {
                _backupState.update {
                    it.copy(
                        isWorking = false,
                        pendingImportPreview = preview,
                        errorMessage = null
                    )
                }
            }
        }
    }

    fun confirmHistoryImport(mode: HistoryImportMode) {
        val preview = _backupState.value.pendingImportPreview ?: return
        val existing = _historyEntries.value
        val mergeResult = GameHistoryBackupCodec.mergeEntries(
            existing = existing,
            imported = preview.validEntries,
            mode = mode,
            maxEntries = GameHistoryStorage.MAX_ENTRIES
        )
        val saved = historyStorage.replaceAll(mergeResult.mergedEntries)
        _historyEntries.value = saved
        if (latestArchivedGameId != null && saved.none { it.id == latestArchivedGameId }) {
            latestArchivedGameId = null
            _uiState.update { it.copy(latestArchivedGameId = null) }
        }
        val msg = buildString {
            when (mode) {
                HistoryImportMode.MERGE -> {
                    append("已合并导入：新增 ${mergeResult.addedCount} 盘")
                    if (mergeResult.updatedCount > 0) append("，更新 ${mergeResult.updatedCount} 盘")
                    if (mergeResult.duplicateCount > 0) append("，跳过重复 ${mergeResult.duplicateCount} 盘")
                }
                HistoryImportMode.REPLACE -> {
                    append("已恢复 ${saved.size} 盘历史对局（已覆盖原有记录）")
                }
            }
            if (mergeResult.trimmedCount > 0) {
                append("（超出上限 ${GameHistoryStorage.MAX_ENTRIES} 盘已自动保留最新记录）")
            }
        }
        _backupState.update {
            it.copy(
                pendingImportPreview = null,
                statusMessage = msg,
                errorMessage = null
            )
        }
        if (saved.isNotEmpty() && _backupState.value.autoBackupEnabled) {
            scheduleAutoBackup(saved)
        }
    }

    fun dismissHistoryImportPreview() {
        _backupState.update { it.copy(pendingImportPreview = null) }
    }

    fun clearHistoryBackupMessage() {
        _backupState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    fun notifyHistoryBackupError(message: String) {
        _backupState.update { it.copy(statusMessage = null, errorMessage = message) }
    }

    fun defaultHistoryBackupFileName(): String = historyBackupManager.defaultBackupFileName()

    fun initialDocumentsBackupUri(): Uri? = historyBackupManager.initialDocumentsBackupUri()

    private fun scheduleAutoBackup(entries: List<GameHistoryEntry>) {
        if (entries.isEmpty() || !_backupState.value.autoBackupEnabled || !_backupState.value.autoBackupSupported) {
            return
        }
        val snapshot = entries.toList()
        viewModelScope.launch(Dispatchers.IO) {
            val result = autoBackupMutex.withLock {
                historyBackupManager.syncAutoBackup(snapshot)
            }
            result.onSuccess { meta ->
                _backupState.update {
                    it.copy(
                        autoBackupEnabled = meta.enabled,
                        autoBackupSupported = meta.supported,
                        lastAutoBackupMs = meta.lastBackupMs,
                        autoBackupLocation = meta.locationLabel
                    )
                }
            }
        }
    }

    private fun recordChallengeOutcomeIfApplicable(status: GameStatus) {
        val stage = activeChallengeStage ?: return
        if (status.winner == stage.playerSide) {
            val stars = computeChallengeStars(challengeUndosUsed, challengeHintsUsed)
            _challengeStars.value = challengeStorage.recordClear(stage.stageNumber, stars)
            lastChallengeStarsEarned = stars
        } else {
            lastChallengeStarsEarned = null
        }
    }

    private fun archiveCurrentGame(status: GameStatus): String {
        val state = _uiState.value
        val moves = records.map { it.move }
        val customTitle = when {
            activeChallengeStage != null -> "闯关第${activeChallengeStage!!.stageNumber}关 · ${activeChallengeStage!!.title}"
            state.gameMode == GameMode.LAN_PVP && _lanState.value.opponentName.isNotBlank() ->
                "联机对战 · vs ${_lanState.value.opponentName}"
            else -> ""
        }
        val entry = GameHistoryEntry(
            id = currentGameId,
            timestampMs = System.currentTimeMillis(),
            gameMode = state.gameMode,
            playerSide = state.playerSide,
            difficulty = state.difficulty,
            status = status,
            initialFen = initialFen,
            moves = moves,
            openingSummary = computeOpeningSummary(initialFen, moves),
            customTitle = customTitle
        )
        val updated = historyStorage.upsert(entry)
        _historyEntries.value = updated
        if (updated.isNotEmpty() && _backupState.value.autoBackupEnabled) {
            scheduleAutoBackup(updated)
        }
        currentGameArchived = status.isGameOver
        return entry.id
    }

    private fun computeStatus(): GameStatus {
        if (drawAgreed) return GameStatus.DRAW_AGREED
        return when (resignedSide) {
            Side.RED -> GameStatus.BLACK_WIN_RESIGN
            Side.BLACK -> GameStatus.RED_WIN_RESIGN
            null -> GameStatus.evaluate(board)
        }
    }

    private fun publishState(
        gameMode: GameMode,
        playerSide: Side,
        difficulty: Difficulty,
        soundEnabled: Boolean,
        showCoordinates: Boolean,
        status: GameStatus,
        animatingMove: AnimatingMove?,
        bannerEvent: BannerEvent?,
        showGameOverDialog: Boolean
    ) {
        val capturedByRed = ArrayList<Int>()
        val capturedByBlack = ArrayList<Int>()
        for (rec in records) {
            val cap = rec.move.captured
            if (cap != Piece.EMPTY) {
                if (rec.side == Side.RED) capturedByRed.add(cap)
                else capturedByBlack.add(cap)
            }
        }

        val checkedKingSq = if (!status.isGameOver && board.isInCheck(board.sideToMove)) {
            if (board.sideToMove == Side.RED) board.redKingSq else board.blackKingSq
        } else null

        _uiState.value = GameUiState(
            squares = board.squares.toList(),
            sideToMove = board.sideToMove,
            gameMode = gameMode,
            playerSide = playerSide,
            difficulty = difficulty,
            selectedSquare = null,
            legalDestinations = emptySet(),
            lastMove = records.lastOrNull()?.move,
            hintMove = null,
            checkedKingSquare = checkedKingSq,
            isAiThinking = false,
            isHintLoading = false,
            status = status,
            moveRecords = records.toList(),
            capturedByRed = capturedByRed,
            capturedByBlack = capturedByBlack,
            animatingMove = animatingMove,
            bannerEvent = bannerEvent,
            soundEnabled = soundEnabled,
            showCoordinates = showCoordinates,
            showGameOverDialog = showGameOverDialog,
            latestArchivedGameId = latestArchivedGameId,
            activeChallengeStage = activeChallengeStage,
            challengeUndosUsed = challengeUndosUsed,
            challengeHintsUsed = challengeHintsUsed,
            lastChallengeStarsEarned = lastChallengeStarsEarned
        )
    }

    private fun persistCurrentGame() {
        val state = _uiState.value
        storage.save(
            SavedGameData(
                gameMode = state.gameMode,
                playerSide = state.playerSide,
                difficulty = state.difficulty,
                soundEnabled = state.soundEnabled,
                showCoordinates = state.showCoordinates,
                initialFen = initialFen,
                moves = records.map { it.move },
                resignedSide = resignedSide,
                activeChallengeStageNumber = activeChallengeStage?.stageNumber ?: 0
            )
        )
    }

    // ==================== LAN / Hotspot PvP ====================

    fun updateLanPlayerName(name: String) {
        val sanitized = name.replace("\n", "").replace("\r", "").replace("|", "").take(16)
        lanPrefs.edit().putString("player_name", sanitized).apply()
        _lanState.update { it.copy(localPlayerName = sanitized) }
    }

    fun refreshLanNetworkInfo() {
        viewModelScope.launch(Dispatchers.IO) {
            val ifaces = LanNetworkUtils.findLocalLanInterfaces()
            val ips = ifaces.map { it.ipAddress }
            val gw = ips.firstNotNullOfOrNull { LanNetworkUtils.inferGatewayIp(it) }
            _lanState.update {
                it.copy(
                    localIps = ips,
                    inferredGatewayIp = gw
                )
            }
        }
    }

    fun startLanHosting(hostSide: Side) {
        aiJob?.cancel()
        hintJob?.cancel()
        lanDiscovery.stopAll()
        lanTransport.close()
        refreshLanNetworkInfo()

        val name = _lanState.value.localPlayerName.ifBlank { "房主" }
        currentLanRoomId = UUID.randomUUID().toString()
        _lanState.update {
            it.copy(
                phase = LanConnectionPhase.HOSTING_WAITING,
                isHost = true,
                hostSide = hostSide,
                opponentName = "",
                errorMessage = null,
                incomingPrompt = null,
                pendingOutgoingAction = null,
                noticeMessage = null
            )
        }

        lanTransport.startHost(
            port = LanProtocol.DEFAULT_TCP_PORT,
            onListening = { actualPort ->
                viewModelScope.launch(Dispatchers.Main.immediate) {
                    _lanState.update { it.copy(listeningPort = actualPort) }
                    lanDiscovery.startBroadcasting(
                        roomId = currentLanRoomId,
                        hostName = name,
                        hostSide = hostSide,
                        tcpPort = actualPort
                    )
                }
            },
            onConnected = { _ ->
                // Wait for HELLO handshake message
            },
            onMessage = { msg ->
                viewModelScope.launch(Dispatchers.Main.immediate) {
                    handleLanMessage(msg)
                }
            },
            onDisconnected = { reason ->
                viewModelScope.launch(Dispatchers.Main.immediate) {
                    handleLanDisconnected(reason)
                }
            }
        )
    }

    fun startLanScanning() {
        refreshLanNetworkInfo()
        _lanState.update { it.copy(isScanning = true, discoveredRooms = emptyList()) }
        lanDiscovery.startScanning { rooms ->
            viewModelScope.launch(Dispatchers.Main.immediate) {
                _lanState.update { it.copy(discoveredRooms = rooms) }
            }
        }
    }

    fun stopLanScanning() {
        lanDiscovery.stopScanning()
        _lanState.update { it.copy(isScanning = false) }
    }

    fun joinLanRoom(hostIp: String, port: Int = LanProtocol.DEFAULT_TCP_PORT) {
        val trimmedIp = hostIp.trim()
        if (!LanNetworkUtils.isValidIpv4(trimmedIp)) {
            _lanState.update { it.copy(errorMessage = "请输入有效的 IPv4 地址（例如 192.168.43.1）") }
            return
        }
        aiJob?.cancel()
        hintJob?.cancel()
        stopLanScanning()
        lanDiscovery.stopBroadcasting()
        lanTransport.close()

        val name = _lanState.value.localPlayerName.ifBlank { "棋友" }
        _lanState.update {
            it.copy(
                phase = LanConnectionPhase.CONNECTING,
                isHost = false,
                opponentName = "",
                errorMessage = null,
                incomingPrompt = null,
                pendingOutgoingAction = null,
                noticeMessage = null
            )
        }

        lanTransport.connectToHost(
            hostIp = trimmedIp,
            port = port,
            onConnected = { _ ->
                lanTransport.sendAsync(LanMessage.Hello(name))
            },
            onMessage = { msg ->
                viewModelScope.launch(Dispatchers.Main.immediate) {
                    handleLanMessage(msg)
                }
            },
            onDisconnected = { reason ->
                viewModelScope.launch(Dispatchers.Main.immediate) {
                    handleLanDisconnected(reason)
                }
            }
        )
    }

    fun leaveLanSession(switchToOffline: Boolean = false) {
        val wasConnected = lanTransport.isConnected
        if (wasConnected) {
            lanTransport.sendAsync(LanMessage.Leave)
        }
        lanDiscovery.stopAll()
        lanTransport.close()
        _lanState.update {
            it.copy(
                phase = LanConnectionPhase.IDLE,
                opponentName = "",
                isScanning = false,
                errorMessage = null,
                incomingPrompt = null,
                pendingOutgoingAction = null,
                noticeMessage = null
            )
        }
        if (switchToOffline) {
            startNewGame(
                mode = GameMode.VS_AI,
                playerSide = Side.RED,
                difficulty = _uiState.value.difficulty
            )
        }
    }

    fun requestLanUndo() {
        val state = _uiState.value
        if (state.gameMode != GameMode.LAN_PVP || state.status.isGameOver) return
        if (_lanState.value.phase != LanConnectionPhase.CONNECTED || records.isEmpty()) return

        val targetPly = if (board.sideToMove == state.playerSide) {
            (records.size - 2).coerceAtLeast(0)
        } else {
            (records.size - 1).coerceAtLeast(0)
        }
        _lanState.update { it.copy(pendingOutgoingAction = "等待对手确认悔棋…", noticeMessage = null) }
        lanTransport.sendAsync(LanMessage.UndoRequest(targetPly))
    }

    fun respondLanUndo(accept: Boolean) {
        val prompt = _lanState.value.incomingPrompt as? LanIncomingPrompt.UndoOffer ?: return
        _lanState.update { it.copy(incomingPrompt = null) }
        lanTransport.sendAsync(LanMessage.UndoResponse(accept, prompt.targetPlyCount))
        if (accept) {
            unwindToPly(prompt.targetPlyCount)
            _lanState.update { it.copy(noticeMessage = "已同意对手悔棋") }
        }
    }

    fun offerLanDraw() {
        val state = _uiState.value
        if (state.gameMode != GameMode.LAN_PVP || state.status.isGameOver) return
        if (_lanState.value.phase != LanConnectionPhase.CONNECTED) return
        _lanState.update { it.copy(pendingOutgoingAction = "等待对手回应求和…", noticeMessage = null) }
        lanTransport.sendAsync(LanMessage.DrawOffer)
    }

    fun respondLanDraw(accept: Boolean) {
        if (_lanState.value.incomingPrompt !is LanIncomingPrompt.DrawOffer) return
        _lanState.update { it.copy(incomingPrompt = null) }
        lanTransport.sendAsync(LanMessage.DrawResponse(accept))
        if (accept) {
            applyAgreedDraw()
        }
    }

    fun requestLanRematch(swapSides: Boolean) {
        if (_lanState.value.phase != LanConnectionPhase.CONNECTED) return
        _lanState.update { it.copy(pendingOutgoingAction = "等待对手确认再来一局…", noticeMessage = null) }
        lanTransport.sendAsync(LanMessage.RematchRequest(swapSides))
    }

    fun respondLanRematch(accept: Boolean) {
        val prompt = _lanState.value.incomingPrompt as? LanIncomingPrompt.RematchOffer ?: return
        val cur = _lanState.value
        val newHostSide = if (prompt.swapSides) cur.hostSide.opposite() else cur.hostSide
        _lanState.update { it.copy(incomingPrompt = null) }
        lanTransport.sendAsync(LanMessage.RematchResponse(accept, newHostSide))
        if (accept) {
            _lanState.update { it.copy(hostSide = newHostSide, pendingOutgoingAction = null, noticeMessage = null) }
            val localSide = if (cur.isHost) newHostSide else newHostSide.opposite()
            startLanMatch(localSide = localSide, fen = Board.INITIAL_FEN)
        }
    }

    fun clearLanNotice() {
        _lanState.update { it.copy(noticeMessage = null) }
    }

    fun clearLanError() {
        _lanState.update { it.copy(errorMessage = null) }
    }

    private fun handleLanMessage(msg: LanMessage) {
        val cur = _lanState.value
        when (msg) {
            is LanMessage.Hello -> {
                if (cur.isHost && cur.phase == LanConnectionPhase.HOSTING_WAITING) {
                    lanDiscovery.stopBroadcasting()
                    val oppName = msg.playerName.ifBlank { "棋友" }
                    val localName = cur.localPlayerName.ifBlank { "房主" }
                    lanTransport.sendAsync(LanMessage.Welcome(localName, cur.hostSide, Board.INITIAL_FEN))
                    _lanState.update {
                        it.copy(
                            phase = LanConnectionPhase.CONNECTED,
                            opponentName = oppName,
                            errorMessage = null,
                            noticeMessage = "「$oppName」已加入房间，开始对弈！"
                        )
                    }
                    startLanMatch(localSide = cur.hostSide, fen = Board.INITIAL_FEN)
                }
            }

            is LanMessage.Welcome -> {
                if (!cur.isHost && cur.phase == LanConnectionPhase.CONNECTING) {
                    val hostName = msg.hostName.ifBlank { "房主" }
                    _lanState.update {
                        it.copy(
                            phase = LanConnectionPhase.CONNECTED,
                            opponentName = hostName,
                            hostSide = msg.hostSide,
                            errorMessage = null,
                            noticeMessage = "已连接房主「$hostName」，开始对弈！"
                        )
                    }
                    startLanMatch(localSide = msg.hostSide.opposite(), fen = msg.initialFen)
                }
            }

            is LanMessage.MoveMsg -> {
                val state = _uiState.value
                if (state.gameMode != GameMode.LAN_PVP || state.status.isGameOver) return
                if (board.sideToMove == state.playerSide) return
                val legal = MoveGenerator.generateLegalMoves(board)
                val matched = legal.firstOrNull { it.from == msg.from && it.to == msg.to } ?: return
                executeMove(matched, fromRemote = true)
            }

            is LanMessage.UndoRequest -> {
                if (_uiState.value.gameMode == GameMode.LAN_PVP && !_uiState.value.status.isGameOver) {
                    _lanState.update { it.copy(incomingPrompt = LanIncomingPrompt.UndoOffer(msg.targetPlyCount)) }
                }
            }

            is LanMessage.UndoResponse -> {
                _lanState.update { it.copy(pendingOutgoingAction = null) }
                if (msg.accepted) {
                    unwindToPly(msg.targetPlyCount)
                    _lanState.update { it.copy(noticeMessage = "对手同意了悔棋请求") }
                } else {
                    _lanState.update { it.copy(noticeMessage = "对手婉拒了悔棋请求") }
                }
            }

            LanMessage.DrawOffer -> {
                if (_uiState.value.gameMode == GameMode.LAN_PVP && !_uiState.value.status.isGameOver) {
                    _lanState.update { it.copy(incomingPrompt = LanIncomingPrompt.DrawOffer) }
                }
            }

            is LanMessage.DrawResponse -> {
                _lanState.update { it.copy(pendingOutgoingAction = null) }
                if (msg.accepted) {
                    applyAgreedDraw()
                } else {
                    _lanState.update { it.copy(noticeMessage = "对手婉拒了求和请求") }
                }
            }

            LanMessage.Resign -> {
                val state = _uiState.value
                if (state.gameMode == GameMode.LAN_PVP && !state.status.isGameOver) {
                    resignedSide = state.playerSide.opposite()
                    val status = computeStatus()
                    soundManager.play(SoundEffect.WIN)
                    latestArchivedGameId = archiveCurrentGame(status)
                    _lanState.update {
                        it.copy(
                            incomingPrompt = null,
                            pendingOutgoingAction = null,
                            noticeMessage = "对手已认输"
                        )
                    }
                    publishState(
                        gameMode = state.gameMode,
                        playerSide = state.playerSide,
                        difficulty = state.difficulty,
                        soundEnabled = state.soundEnabled,
                        showCoordinates = state.showCoordinates,
                        status = status,
                        animatingMove = null,
                        bannerEvent = null,
                        showGameOverDialog = true
                    )
                    persistCurrentGame()
                }
            }

            is LanMessage.RematchRequest -> {
                _lanState.update { it.copy(incomingPrompt = LanIncomingPrompt.RematchOffer(msg.swapSides)) }
            }

            is LanMessage.RematchResponse -> {
                _lanState.update { it.copy(pendingOutgoingAction = null) }
                if (msg.accepted) {
                    _lanState.update { it.copy(hostSide = msg.hostSide, noticeMessage = "已开启新一局联机对战") }
                    val localSide = if (cur.isHost) msg.hostSide else msg.hostSide.opposite()
                    startLanMatch(localSide = localSide, fen = Board.INITIAL_FEN)
                } else {
                    _lanState.update { it.copy(noticeMessage = "对手暂不开启新一局") }
                }
            }

            LanMessage.Leave -> {
                handleLanDisconnected("对手已退出联机房间")
            }

            LanMessage.Ping, LanMessage.Pong -> Unit
        }
    }

    private fun handleLanDisconnected(reason: String) {
        lanDiscovery.stopAll()
        lanTransport.close()
        val prevPhase = _lanState.value.phase
        _lanState.update {
            it.copy(
                phase = if (prevPhase == LanConnectionPhase.CONNECTED) {
                    LanConnectionPhase.DISCONNECTED
                } else {
                    LanConnectionPhase.IDLE
                },
                errorMessage = if (prevPhase != LanConnectionPhase.CONNECTED) reason else null,
                noticeMessage = if (prevPhase == LanConnectionPhase.CONNECTED) reason else null,
                incomingPrompt = null,
                pendingOutgoingAction = null
            )
        }
    }

    private fun startLanMatch(localSide: Side, fen: String) {
        aiJob?.cancel()
        hintJob?.cancel()
        if (records.size >= 4 && !currentGameArchived) {
            archiveCurrentGame(GameStatus.PLAYING)
        }
        currentGameId = UUID.randomUUID().toString()
        currentGameArchived = false
        latestArchivedGameId = null
        activeChallengeStage = null
        challengeUndosUsed = 0
        challengeHintsUsed = 0
        lastChallengeStarsEarned = null
        drawAgreed = false

        initialFen = fen
        board = runCatching { Board.fromFen(fen) }.getOrElse {
            initialFen = Board.INITIAL_FEN
            Board.initial()
        }
        records.clear()
        resignedSide = null

        val current = _uiState.value
        publishState(
            gameMode = GameMode.LAN_PVP,
            playerSide = localSide,
            difficulty = current.difficulty,
            soundEnabled = current.soundEnabled,
            showCoordinates = current.showCoordinates,
            status = GameStatus.PLAYING,
            animatingMove = null,
            bannerEvent = null,
            showGameOverDialog = false
        )
        persistCurrentGame()
    }

    private fun unwindToPly(targetPlyCount: Int) {
        val clamped = targetPlyCount.coerceIn(0, records.size)
        while (records.size > clamped) {
            board.unmakeMove()
            records.removeAt(records.lastIndex)
        }
        resignedSide = null
        drawAgreed = false
        currentGameArchived = false
        latestArchivedGameId = null

        val state = _uiState.value
        val status = computeStatus()
        publishState(
            gameMode = state.gameMode,
            playerSide = state.playerSide,
            difficulty = state.difficulty,
            soundEnabled = state.soundEnabled,
            showCoordinates = state.showCoordinates,
            status = status,
            animatingMove = null,
            bannerEvent = null,
            showGameOverDialog = false
        )
        persistCurrentGame()
    }

    private fun applyAgreedDraw() {
        drawAgreed = true
        val state = _uiState.value
        val status = GameStatus.DRAW_AGREED
        soundManager.play(SoundEffect.WIN)
        latestArchivedGameId = archiveCurrentGame(status)
        _lanState.update {
            it.copy(
                incomingPrompt = null,
                pendingOutgoingAction = null,
                noticeMessage = "双方协议和棋"
            )
        }
        publishState(
            gameMode = state.gameMode,
            playerSide = state.playerSide,
            difficulty = state.difficulty,
            soundEnabled = state.soundEnabled,
            showCoordinates = state.showCoordinates,
            status = status,
            animatingMove = null,
            bannerEvent = null,
            showGameOverDialog = true
        )
        persistCurrentGame()
    }

    override fun onCleared() {
        aiJob?.cancel()
        hintJob?.cancel()
        lanDiscovery.release()
        lanTransport.release()
        soundManager.release()
        super.onCleared()
    }
}
