package com.xiangqi.android.challenge

import com.xiangqi.android.engine.Board
import com.xiangqi.android.engine.GameStatus
import com.xiangqi.android.engine.MoveGenerator
import com.xiangqi.android.engine.Side
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChallengeTest {

    @Test
    fun allTenStagesHaveSequentialIdsValidFensAndPlayableBoards() {
        val stages = ChallengeRepository.allStages
        assertEquals(10, stages.size)

        for ((index, stage) in stages.withIndex()) {
            val expectedNum = index + 1
            assertEquals(expectedNum, stage.stageNumber)
            assertTrue(stage.title.isNotBlank())
            assertTrue(stage.opponentName.isNotBlank())
            assertTrue(stage.ruleTag.isNotBlank())
            assertTrue(stage.description.isNotBlank())
            assertEquals(stage, ChallengeRepository.findByNumber(expectedNum))

            val board = Board.fromFen(stage.initialFen)
            assertTrue("Missing Red king at stage $expectedNum", board.redKingSq >= 0)
            assertTrue("Missing Black king at stage $expectedNum", board.blackKingSq >= 0)
            assertFalse("Red starts in check at stage $expectedNum", board.isInCheck(Side.RED))
            assertFalse("Black starts in check at stage $expectedNum", board.isInCheck(Side.BLACK))
            assertEquals(GameStatus.PLAYING, GameStatus.evaluate(board))
            assertTrue(MoveGenerator.generateLegalMoves(board).isNotEmpty())
        }

        assertNotNull(ChallengeRepository.nextStage(1))
        assertNull(ChallengeRepository.nextStage(10))
    }

    @Test
    fun stageUnlockingAndRankTitlesProgressSequentially() {
        val empty = emptyMap<Int, Int>()
        assertEquals(1, highestUnlockedStage(empty))
        assertTrue(isStageUnlocked(1, empty))
        assertFalse(isStageUnlocked(2, empty))

        val partial = mapOf(1 to 3, 2 to 2, 3 to 1)
        assertEquals(4, highestUnlockedStage(partial))
        assertTrue(isStageUnlocked(4, partial))
        assertFalse(isStageUnlocked(5, partial))

        val allCleared = (1..10).associateWith { 3 }
        assertEquals(10, highestUnlockedStage(allCleared))
        assertTrue(isStageUnlocked(10, allCleared))

        assertEquals("初学棋童", rankTitleForClearedCount(0))
        assertEquals("业余入门", rankTitleForClearedCount(1))
        assertEquals("棋坛新秀", rankTitleForClearedCount(3))
        assertEquals("弈林好手", rankTitleForClearedCount(6))
        assertEquals("地方名手", rankTitleForClearedCount(8))
        assertEquals("象棋大师", rankTitleForClearedCount(9))
        assertEquals("一代宗师", rankTitleForClearedCount(10))
    }

    @Test
    fun starRatingsMatchUndoAndHintThresholds() {
        assertEquals(3, computeChallengeStars(undosUsed = 0, hintsUsed = 0))
        assertEquals(2, computeChallengeStars(undosUsed = 1, hintsUsed = 0))
        assertEquals(2, computeChallengeStars(undosUsed = 0, hintsUsed = 1))
        assertEquals(2, computeChallengeStars(undosUsed = 1, hintsUsed = 1))
        assertEquals(1, computeChallengeStars(undosUsed = 2, hintsUsed = 0))
        assertEquals(1, computeChallengeStars(undosUsed = 0, hintsUsed = 2))
        assertEquals(1, computeChallengeStars(undosUsed = 3, hintsUsed = 2))
    }

    @Test
    fun codecRoundTripsAndIgnoresMalformedTokens() {
        val original = mapOf(1 to 3, 2 to 2, 5 to 1, 10 to 3)
        val encoded = ChallengeProgressCodec.encode(original)
        assertEquals(original, ChallengeProgressCodec.decode(encoded))

        val messy = "1:2;1:3;bad;99:3;0:2;4:5;3:abc;2:1;"
        assertEquals(mapOf(1 to 3, 2 to 1), ChallengeProgressCodec.decode(messy))
    }
}
