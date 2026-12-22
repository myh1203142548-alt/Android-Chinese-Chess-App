package com.xiangqi.android.study

import com.xiangqi.android.engine.Board
import com.xiangqi.android.engine.GameStatus
import com.xiangqi.android.engine.MoveGenerator
import com.xiangqi.android.engine.Notation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ManualLibraryTest {

    @Test
    fun repositoryContainsTwelveDistinctClassicAndModernManuals() {
        val all = ManualRepository.allManuals
        assertEquals(12, all.size)
        assertEquals(6, all.count { it.category == ManualCategory.CLASSIC })
        assertEquals(6, all.count { it.category == ManualCategory.MODERN })

        val uniqueIds = all.map { it.id }.toSet()
        assertEquals(all.size, uniqueIds.size)

        for (manual in all) {
            assertTrue("Title blank for ${manual.id}", manual.title.isNotBlank())
            assertTrue("Source blank for ${manual.id}", manual.source.isNotBlank())
            assertTrue("Summary blank for ${manual.id}", manual.summary.isNotBlank())
            assertTrue("Steps empty for ${manual.id}", manual.steps.isNotEmpty())
            assertNotNull(ManualRepository.findById(manual.id))
        }
    }

    @Test
    fun everyStepOfEveryManualIsStrictlyLegalAndFormattable() {
        for (manual in ManualRepository.allManuals) {
            val board = Board.fromFen(manual.initialFen)
            for ((index, step) in manual.steps.withIndex()) {
                assertTrue(
                    "Commentary blank at ${manual.id} step $index",
                    step.commentary.isNotBlank()
                )
                val move = step.toMove(board)
                val legalMoves = MoveGenerator.generateLegalMoves(board)
                assertTrue(
                    "Illegal move in ${manual.id} at step ${index + 1}: " +
                        "(${step.fromRow},${step.fromCol})->(${step.toRow},${step.toCol}), " +
                        "FEN=${board.toFen()}",
                    legalMoves.any { it.from == move.from && it.to == move.to }
                )
                val notation = Notation.format(board, move)
                assertTrue("Empty notation at ${manual.id} step ${index + 1}", notation.isNotBlank())
                board.makeMove(move)
            }
        }
    }

    @Test
    fun classicEndgameManualsTerminateInRedCheckmate() {
        val checkmateIds = listOf("classic_baiju_wocao", "classic_mengru_chongpao")
        for (id in checkmateIds) {
            val manual = ManualRepository.findById(id)!!
            val board = Board.fromFen(manual.initialFen)
            for (step in manual.steps) {
                board.makeMove(step.toMove(board))
            }
            assertEquals(
                "Expected RED_WIN_CHECKMATE at end of $id",
                GameStatus.RED_WIN_CHECKMATE,
                GameStatus.evaluate(board)
            )
        }
    }
}
