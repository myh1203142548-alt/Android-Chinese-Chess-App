package com.xiangqi.android.challenge

import com.xiangqi.android.engine.Board
import com.xiangqi.android.engine.Difficulty
import com.xiangqi.android.engine.Side

enum class ChallengeChapter(val title: String, val subtitle: String) {
    CHAPTER_1("第一境 · 初出茅庐", "入门级 · 让子与分先启蒙"),
    CHAPTER_2("第二境 · 渐入佳境", "进阶级 · 残局破阵与前后手实战"),
    CHAPTER_3("第三境 · 弈林高手", "高手级 · 中局强攻与硬仗历练"),
    CHAPTER_4("第四境 · 宗师问鼎", "大师级 · 巅峰对决")
}

data class ChallengeStage(
    val stageNumber: Int,
    val chapter: ChallengeChapter,
    val title: String,
    val opponentName: String,
    val ruleTag: String,
    val description: String,
    val difficulty: Difficulty,
    val playerSide: Side,
    val initialFen: String = Board.INITIAL_FEN
)
