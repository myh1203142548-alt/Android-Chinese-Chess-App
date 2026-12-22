package com.xiangqi.android.challenge

import com.xiangqi.android.engine.Board
import com.xiangqi.android.engine.Difficulty
import com.xiangqi.android.engine.Side

object ChallengeRepository {
    val allStages: List<ChallengeStage> = listOf(
        ChallengeStage(
            stageNumber = 1,
            chapter = ChallengeChapter.CHAPTER_1,
            title = "初试锋芒",
            opponentName = "棋童 · 阿木",
            ruleTag = "让双马 · 执红先手",
            description = "对方让出双马，适合熟悉基本走法、吃子与中炮快速展开攻势。",
            difficulty = Difficulty.NOVICE,
            playerSide = Side.RED,
            initialFen = "r1bakab1r/9/1c5c1/p1p1p1p1p/9/9/P1P1P1P1P/1C5C1/9/RNBAKABNR w - - 0 1"
        ),
        ChallengeStage(
            stageNumber = 2,
            chapter = ChallengeChapter.CHAPTER_1,
            title = "让车启蒙",
            opponentName = "书院棋友",
            ruleTag = "让单车 · 执红先手",
            description = "对方少一门大车，尝试把握多子优势，稳步兑子并借双车成杀。",
            difficulty = Difficulty.NOVICE,
            playerSide = Side.RED,
            initialFen = "rnbakabn1/9/1c5c1/p1p1p1p1p/9/9/P1P1P1P1P/1C5C1/9/RNBAKABNR w - - 0 1"
        ),
        ChallengeStage(
            stageNumber = 3,
            chapter = ChallengeChapter.CHAPTER_1,
            title = "平先入局",
            opponentName = "茶馆老客",
            ruleTag = "分先对弈 · 执红先手",
            description = "首次整盘分先对局！稳固中路并出动双直车，力争拿下入门级收官战。",
            difficulty = Difficulty.NOVICE,
            playerSide = Side.RED,
            initialFen = Board.INITIAL_FEN
        ),
        ChallengeStage(
            stageNumber = 4,
            chapter = ChallengeChapter.CHAPTER_2,
            title = "残局破阵",
            opponentName = "江湖残局客",
            ruleTag = "残局攻杀 · 执红先手",
            description = "黑方底车已蓄势待发，红方须果断以卧槽马结合双车错发动连将绝杀！",
            difficulty = Difficulty.CASUAL,
            playerSide = Side.RED,
            initialFen = "3ak4/4a4/5p3/1N7/9/9/9/8R/r6R1/4K4 w - - 0 1"
        ),
        ChallengeStage(
            stageNumber = 5,
            chapter = ChallengeChapter.CHAPTER_2,
            title = "进军中盘",
            opponentName = "县城棋手",
            ruleTag = "分先对弈 · 执红先手",
            description = "对手棋力进阶，布局均衡不再轻易丢子，考验你的中盘运子与战术嗅觉。",
            difficulty = Difficulty.CASUAL,
            playerSide = Side.RED,
            initialFen = Board.INITIAL_FEN
        ),
        ChallengeStage(
            stageNumber = 6,
            chapter = ChallengeChapter.CHAPTER_2,
            title = "后发制人",
            opponentName = "中炮急先锋",
            ruleTag = "分先对弈 · 执黑后手",
            description = "本关首次执黑后手应战，运用屏风马或反宫马化解先手锐气，伺机反先。",
            difficulty = Difficulty.CASUAL,
            playerSide = Side.BLACK,
            initialFen = Board.INITIAL_FEN
        ),
        ChallengeStage(
            stageNumber = 7,
            chapter = ChallengeChapter.CHAPTER_3,
            title = "车马炮合击",
            opponentName = "省赛名将",
            ruleTag = "中局破防 · 执红先手",
            description = "中盘车马炮对攻战！红方已立过河中兵，看你如何协同车马炮突破对方防线。",
            difficulty = Difficulty.HARD,
            playerSide = Side.RED,
            initialFen = "2bakab2/r8/1c7/p3P3p/9/2N6/P7P/7C1/9/2BAKAB1R w - - 0 1"
        ),
        ChallengeStage(
            stageNumber = 8,
            chapter = ChallengeChapter.CHAPTER_3,
            title = "棋坛宿将",
            opponentName = "棋院教头",
            ruleTag = "分先对弈 · 执红先手",
            description = "高手级整盘硬仗！对方算力加深，每一步都要兼顾子力价值与阵型攻防。",
            difficulty = Difficulty.HARD,
            playerSide = Side.RED,
            initialFen = Board.INITIAL_FEN
        ),
        ChallengeStage(
            stageNumber = 9,
            chapter = ChallengeChapter.CHAPTER_4,
            title = "逆境迎战",
            opponentName = "全国象棋大师",
            ruleTag = "分先对弈 · 执黑后手",
            description = "执黑迎战高手级强敌，通往终极宗师战的最后试炼，须沉着守中求胜。",
            difficulty = Difficulty.HARD,
            playerSide = Side.BLACK,
            initialFen = Board.INITIAL_FEN
        ),
        ChallengeStage(
            stageNumber = 10,
            chapter = ChallengeChapter.CHAPTER_4,
            title = "宗师终极战",
            opponentName = "弈林宗师 · 终极AI",
            ruleTag = "巅峰对决 · 执红先手",
            description = "终极挑战！全盘迎战最高搜索深度的「大师」级引擎，问鼎一代宗师之位。",
            difficulty = Difficulty.MASTER,
            playerSide = Side.RED,
            initialFen = Board.INITIAL_FEN
        )
    )

    fun findByNumber(stageNumber: Int): ChallengeStage? =
        allStages.firstOrNull { it.stageNumber == stageNumber }

    fun nextStage(stageNumber: Int): ChallengeStage? =
        findByNumber(stageNumber + 1)
}
