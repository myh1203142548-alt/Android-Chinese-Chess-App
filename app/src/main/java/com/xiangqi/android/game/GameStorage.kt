package com.xiangqi.android.game

import android.content.Context
import com.xiangqi.android.engine.Board
import com.xiangqi.android.engine.Difficulty
import com.xiangqi.android.engine.Move
import com.xiangqi.android.engine.Side

enum class GameMode(val displayName: String) {
    VS_AI("人机对弈"),
    TWO_PLAYER("双人同屏"),
    LAN_PVP("联机对战")
}

data class SavedGameData(
    val gameMode: GameMode,
    val playerSide: Side,
    val difficulty: Difficulty,
    val soundEnabled: Boolean,
    val showCoordinates: Boolean,
    val initialFen: String = Board.INITIAL_FEN,
    val moves: List<Move>,
    val resignedSide: Side?,
    val activeChallengeStageNumber: Int = 0
)

class GameStorage(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun save(data: SavedGameData) {
        val serializedMoves = data.moves.joinToString(";") { "${it.from},${it.to}" }
        prefs.edit()
            .putString(KEY_MODE, data.gameMode.name)
            .putString(KEY_PLAYER_SIDE, data.playerSide.name)
            .putString(KEY_DIFFICULTY, data.difficulty.name)
            .putBoolean(KEY_SOUND, data.soundEnabled)
            .putBoolean(KEY_COORDS, data.showCoordinates)
            .putString(KEY_INITIAL_FEN, data.initialFen)
            .putString(KEY_MOVES, serializedMoves)
            .putString(KEY_RESIGNED, data.resignedSide?.name ?: "")
            .putInt(KEY_CHALLENGE_STAGE, data.activeChallengeStageNumber)
            .apply()
    }

    fun load(): SavedGameData {
        val mode = runCatching {
            GameMode.valueOf(prefs.getString(KEY_MODE, GameMode.VS_AI.name) ?: GameMode.VS_AI.name)
        }.getOrDefault(GameMode.VS_AI)

        val playerSide = runCatching {
            Side.valueOf(prefs.getString(KEY_PLAYER_SIDE, Side.RED.name) ?: Side.RED.name)
        }.getOrDefault(Side.RED)

        val difficulty = runCatching {
            Difficulty.valueOf(
                prefs.getString(KEY_DIFFICULTY, Difficulty.CASUAL.name) ?: Difficulty.CASUAL.name
            )
        }.getOrDefault(Difficulty.CASUAL)

        val soundEnabled = prefs.getBoolean(KEY_SOUND, true)
        val showCoordinates = prefs.getBoolean(KEY_COORDS, true)
        val initialFen = prefs.getString(KEY_INITIAL_FEN, Board.INITIAL_FEN)
            ?.takeIf { it.isNotBlank() } ?: Board.INITIAL_FEN

        val rawMoves = prefs.getString(KEY_MOVES, "") ?: ""
        val moves = if (rawMoves.isBlank()) {
            emptyList()
        } else {
            rawMoves.split(";").mapNotNull { token ->
                val parts = token.split(",")
                if (parts.size == 2) {
                    val f = parts[0].toIntOrNull()
                    val t = parts[1].toIntOrNull()
                    if (f != null && t != null && f in 0 until Move.BOARD_SIZE && t in 0 until Move.BOARD_SIZE) {
                        Move(f, t)
                    } else null
                } else null
            }
        }

        val resignedStr = prefs.getString(KEY_RESIGNED, "") ?: ""
        val resignedSide = if (resignedStr.isBlank()) null else {
            runCatching { Side.valueOf(resignedStr) }.getOrNull()
        }
        val activeChallengeStageNumber = prefs.getInt(KEY_CHALLENGE_STAGE, 0)

        return SavedGameData(
            gameMode = mode,
            playerSide = playerSide,
            difficulty = difficulty,
            soundEnabled = soundEnabled,
            showCoordinates = showCoordinates,
            initialFen = initialFen,
            moves = moves,
            resignedSide = resignedSide,
            activeChallengeStageNumber = activeChallengeStageNumber
        )
    }

    companion object {
        private const val PREFS_NAME = "xiangqi_prefs"
        private const val KEY_MODE = "game_mode"
        private const val KEY_PLAYER_SIDE = "player_side"
        private const val KEY_DIFFICULTY = "difficulty"
        private const val KEY_SOUND = "sound_enabled"
        private const val KEY_COORDS = "show_coordinates"
        private const val KEY_INITIAL_FEN = "initial_fen"
        private const val KEY_MOVES = "moves"
        private const val KEY_RESIGNED = "resigned_side"
        private const val KEY_CHALLENGE_STAGE = "challenge_stage_number"
    }
}
