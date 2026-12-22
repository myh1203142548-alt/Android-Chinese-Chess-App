package com.xiangqi.android.study

import com.xiangqi.android.engine.Side

object ManualRepository {
    val allManuals: List<ChessManual> = listOf(
        // ==================== 经典古谱 (6) ====================
        ChessManual(
            id = "classic_juzhongmi_shunpao",
            title = "《橘中秘》顺炮直车破横车",
            subtitle = "中炮对顺炮经典攻杀",
            category = ManualCategory.CLASSIC,
            source = "明 · 朱晋桢《橘中秘》",
            era = "明代古谱",
            difficultyStars = 2,
            summary = "《橘中秘》以中炮攻杀著称。红方出直车抢占肋道过河压马，制约黑横车与七路马，步步紧逼中路与三路弱点。",
            practiceSide = Side.RED,
            steps = listOf(
                ManualStep(7, 7, 7, 4, "红方当头炮起手，直指黑方中卒，是《橘中秘》最核心的先手布局。"),
                ManualStep(2, 7, 2, 4, "黑方同样架起中炮与红方对攻，形成针锋相对的「顺手炮」格局。"),
                ManualStep(9, 7, 7, 6, "红方跳正马保护中兵，同时为右车腾出亮车通道。"),
                ManualStep(0, 7, 2, 6, "黑方跳右正马护住中卒，准备根据红方车路选择横车或直车。"),
                ManualStep(9, 8, 9, 7, "红方选择「直车」占肋道，准备迅速过河牵制黑方马炮。"),
                ManualStep(0, 8, 1, 8, "黑方采取「横车」应对，拟从肋道调车出击，形成经典的直车对横车。"),
                ManualStep(9, 1, 7, 2, "红方稳步跳左正马，完善两翼子力联系并巩固中路。"),
                ManualStep(0, 1, 2, 2, "黑方亦跳左正马成双正马阵型，准备调动横车抢占要道。"),
                ManualStep(6, 2, 5, 2, "红方挺七兵活马，既限制黑马跃出，又为直车过河扫清侧面障碍。"),
                ManualStep(1, 8, 1, 3, "黑方横车占六路肋道，准备高车巡河或直压红方七路马。"),
                ManualStep(9, 7, 3, 7, "红方果断进车过河，直接深入黑方卒林线，先声夺人。"),
                ManualStep(1, 3, 6, 3, "黑方进车捉兵压制红马，试图以攻代守争夺中盘主动权。"),
                ManualStep(3, 7, 3, 6, "红方平车吃卒压马！此着既得实惠又盯死黑三路马，尽显直车威势。"),
                ManualStep(2, 1, 4, 1, "黑方进左炮巡河准备平中或兑车解围，红方已占明显先手。")
            )
        ),
        ChessManual(
            id = "classic_meihuapu_pingfeng",
            title = "《梅花谱》屏风马破当头炮",
            subtitle = "以柔克刚 · 双马护中",
            category = ManualCategory.CLASSIC,
            source = "清 · 王再越《梅花谱》",
            era = "清代古谱",
            difficultyStars = 2,
            summary = "《梅花谱》奠定了现代象棋屏风马防御反击体系的基石。黑方不与红方对架中炮，而是以双正马挺卒成屏风之势，后发制人。",
            practiceSide = Side.BLACK,
            steps = listOf(
                ManualStep(7, 7, 7, 4, "红方架设当头炮，先声夺人控制中路。"),
                ManualStep(0, 7, 2, 6, "黑方跳右正马护中卒，放弃顺炮对拼，开启稳健反击序幕。"),
                ManualStep(9, 7, 7, 6, "红方出右正马护兵亮车，属于标准强攻姿态。"),
                ManualStep(3, 6, 4, 6, "《梅花谱》精髓一着！黑方挺 7 卒制红马，同时为右炮左移或右马盘出开辟空间。"),
                ManualStep(9, 8, 9, 7, "红方亮出右直车，准备进巡河或过河抢攻。"),
                ManualStep(0, 8, 0, 7, "黑方同样出右直车占肋，稳固右侧防线并随时准备兑车。"),
                ManualStep(6, 2, 5, 2, "红方挺七兵活马，不甘被黑 7 卒长期封锁右翼。"),
                ManualStep(0, 1, 2, 2, "黑方跃出左正马，双正马如屏风般护住中卒，正式构成「屏风马」阵形。"),
                ManualStep(9, 1, 7, 2, "红方跳左正马，形成两头均衡发展的经典攻势布局。"),
                ManualStep(2, 7, 2, 8, "《梅花谱》名着「平炮亮车」！黑方炮 8 平 9 让开右车前路，准备车 9 进 1 随时邀兑。"),
                ManualStep(9, 7, 5, 7, "红方进车巡河守护兵线并伺机平肋，避免过河车陷入黑炮反击。"),
                ManualStep(0, 2, 2, 4, "黑方高飞中象巩固中防，双马连环、车路畅通，充分展现屏风马以柔克刚的棋理。")
            )
        ),
        ChessManual(
            id = "classic_shiqing_liepao",
            title = "《适情雅趣》列手炮急攻",
            subtitle = "异向中炮 · 激烈对杀",
            category = ManualCategory.CLASSIC,
            source = "明 · 徐芝《适情雅趣》",
            era = "明代古谱",
            difficultyStars = 3,
            summary = "列手炮（又称大列手炮）是古谱中最具戏剧性的对攻布局，双方中炮方向相反、各自重点攻击对方薄弱一翼。",
            practiceSide = Side.RED,
            steps = listOf(
                ManualStep(7, 7, 7, 4, "红方中炮开局，瞄准中路兵卒。"),
                ManualStep(2, 1, 2, 4, "黑方反方向架中炮，形成「列手炮」，双方即将展开左右互搏式的对攻战。"),
                ManualStep(9, 7, 7, 6, "红方先跳右马护中，抢先出动强子。"),
                ManualStep(0, 1, 2, 2, "黑方跃起左马保中卒并遮挡红方肋道攻势。"),
                ManualStep(9, 8, 9, 7, "红方迅速出直车，意欲直插黑方左翼过河压制。"),
                ManualStep(0, 0, 0, 1, "黑方亦在有炮一侧出直车，彼此争夺先手速度。"),
                ManualStep(9, 7, 3, 7, "红车抢先过河压住黑方空虚的右翼，逼迫黑方补防。"),
                ManualStep(0, 7, 2, 6, "黑方急忙跃出右马护住七路，防止红车平吃暗伏闷杀。"),
                ManualStep(6, 6, 5, 6, "红方挺三兵制黑右马，兼活自身左翼兵路，步法紧凑。"),
                ManualStep(0, 1, 6, 1, "黑方直车也深入红方兵林线互掐，双方重兵均已投入前线。"),
                ManualStep(3, 7, 3, 6, "红方平车吃卒压马，同时看住中路要点，步步紧逼。"),
                ManualStep(6, 1, 6, 2, "黑车同样吃兵压马还以颜色，局面呈现大开大合的古谱激战风貌。")
            )
        ),
        ChessManual(
            id = "classic_taolue_fangong",
            title = "《韬略元机》反宫马稳守反击",
            subtitle = "偏炮护中 · 暗藏杀机",
            category = ManualCategory.CLASSIC,
            source = "清 · 张自槐《韬略元机》",
            era = "清代古谱",
            difficultyStars = 3,
            summary = "《韬略元机》对反宫马有系统精研。黑方以一马护中、士角炮相呼应再出另一马，形似屏风而更具弹性与冷箭威胁。",
            practiceSide = Side.BLACK,
            steps = listOf(
                ManualStep(7, 7, 7, 4, "红方架当头炮，发起中路试探。"),
                ManualStep(0, 1, 2, 2, "黑方先跳左正马，不露声色。"),
                ManualStep(9, 7, 7, 6, "红方正常跳右正马，准备出直车抢攻。"),
                ManualStep(2, 7, 2, 5, "黑方平士角炮（炮 8 平 6）！既护中卒又为左车让路，反宫马阵势初现。"),
                ManualStep(9, 8, 9, 7, "红方出直车占位，准备依惯例挺兵过河。"),
                ManualStep(0, 7, 2, 6, "黑方跳右正马，与士角炮、左正马构成「反宫马」标准阵型。"),
                ManualStep(6, 2, 5, 2, "红方挺七兵，图谋压制黑方 3 路马。"),
                ManualStep(0, 8, 0, 7, "黑方及时出右直车，稳固薄弱的右翼肋道。"),
                ManualStep(9, 1, 7, 2, "红方跳左正马，加强全局防御与联动。"),
                ManualStep(3, 6, 4, 6, "黑方挺 7 卒制马，准备后续以边车或平炮反击红方七路。"),
                ManualStep(7, 1, 7, 0, "红方平边炮准备出左直车，寻求两侧齐发。"),
                ManualStep(0, 0, 0, 1, "黑方迅速出左直车占位，反宫马全军出动，攻守兼备。")
            )
        ),
        ChessManual(
            id = "classic_baiju_wocao",
            title = "《百局象棋谱》卧槽马双车错绝杀",
            subtitle = "古谱经典杀法 · 必学连杀",
            category = ManualCategory.CLASSIC,
            source = "清 · 三乐居士《百局象棋谱》",
            era = "清代杀法名谱",
            difficultyStars = 2,
            summary = "卧槽马配双车错是古今象棋最经典的实战杀法组合：先以卧槽马将黑将逼离中宫，再借双车高低交替将军完成绝杀。",
            practiceSide = Side.RED,
            initialFen = "3ak4/4a4/5p3/1N7/9/9/9/8R/r6R1/4K4 w - - 0 1",
            steps = listOf(
                ManualStep(3, 1, 1, 2, "第一步「卧槽马将军」！红马跃入三路卧槽要位，同时控制中路与士角，迫使黑将只能向右躲避。"),
                ManualStep(0, 4, 0, 5, "黑将无奈平边逃离中宫，此时黑方底线已完全暴露在红方双车火力之下。"),
                ManualStep(7, 8, 0, 8, "红方高车直下沉底将军！黑将既无法平回中路（被卧槽马封死），只能上移二楼。"),
                ManualStep(0, 5, 1, 5, "黑将被迫上移四路二楼，恰恰落入红方另一门直车的交叉射界。"),
                ManualStep(8, 7, 1, 7, "第二门红车精准卡住二楼横线将军！黑将上有底线红车、下有自家卒子阻路、内有士塞宫心，形成经典的「双车错」绝杀！")
            )
        ),
        ChessManual(
            id = "classic_mengru_chongpao",
            title = "《梦入神机》肋车控宫重炮绝杀",
            subtitle = "天地炮 / 重炮借帅经典杀局",
            category = ManualCategory.CLASSIC,
            source = "明 · 佚名《梦入神机》",
            era = "明代古谱",
            difficultyStars = 1,
            summary = "利用红帅在五路助攻、肋车封锁黑将出路，再集结双炮于中路组成「重炮杀」，让黑方即使有双士护宫也无法解救。",
            practiceSide = Side.RED,
            initialFen = "3ak4/4a4/9/9/2C6/3C5/9/5R3/r8/4K4 w - - 0 1",
            steps = listOf(
                ManualStep(4, 2, 4, 4, "前炮平中借黑士为炮架将军！因为红方四路肋车已封死黑将平出路径，黑方只能拆士应将。"),
                ManualStep(1, 4, 2, 3, "黑方落中士试图遮挡中路炮火，殊不知红方后炮已蓄势待发。"),
                ManualStep(5, 3, 5, 4, "后炮平中组成「重炮绝杀」！此时黑将无路可走；若黑方以象/士垫于中路，反而为前炮提供了新的炮架，绝妙无比。")
            )
        ),

        // ==================== 近年新招 (6) ====================
        ChessManual(
            id = "modern_feixiang_panhe",
            title = "现代飞相局 · 过宫炮左马盘河",
            subtitle = "近年象甲与 AI 深度优化主线",
            category = ManualCategory.MODERN,
            source = "近年象甲联赛 · AI 深化主流",
            era = "2020–2026 新流行",
            difficultyStars = 3,
            summary = "现代高水平对局中，飞相局对过宫炮不再保守：红方跳左正马后进马盘河直压黑卒林，既保七兵又强夺中心空间，深受冠军棋手与 AI 推崇。",
            practiceSide = Side.RED,
            steps = listOf(
                ManualStep(9, 6, 7, 4, "红方「飞相局」起手，讲究弹性控局、后发制人，是近年顶级赛事最高频的柔和开局之一。"),
                ManualStep(2, 1, 2, 3, "黑方以「过宫炮」应对，炮从二路跨宫至六路，兼具进攻红三路与掩护左翼之效。"),
                ManualStep(9, 1, 7, 2, "红方先跳左正马，看住七兵并准备亮出左翼直车。"),
                ManualStep(0, 1, 2, 2, "黑方跳左马护中，随时准备配合过宫炮发力。"),
                ManualStep(6, 2, 5, 2, "红方挺七兵活马，为左马跃向河口打通前路。"),
                ManualStep(0, 7, 2, 6, "黑方跃起右正马，快速完成双马布局。"),
                ManualStep(9, 0, 9, 1, "红方先出左肋车占位，准备随时升巡河或配合盘河马出击。"),
                ManualStep(0, 0, 0, 1, "黑方也迅速出左直车抢占要线，双方子力部署极快。"),
                ManualStep(7, 2, 5, 3, "现代新招关键着！红方「左马盘河」（马七进六），抢先控制中腹枢纽并盯住黑卒林，打破传统飞相局的温吞节奏。"),
                ManualStep(3, 2, 4, 2, "黑方挺 3 卒限制红方盘河马并谋求活通右马，这是引擎推荐的最强对抗着法。"),
                ManualStep(9, 7, 7, 6, "红方跃出右正马，全军结构协调，准备中盘对攻。"),
                ManualStep(0, 8, 0, 7, "黑方亮出右直车形成双车巡航，局势进入精妙的现代中盘对抗。")
            )
        ),
        ChessManual(
            id = "modern_xianren_xunhe",
            title = "仙人指路对卒底炮 · 巡河车新变",
            subtitle = "先手兵七进一 · 巡河暗伏中路突破",
            category = ManualCategory.MODERN,
            source = "近年全国象棋大赛 · 顶级引擎新变",
            era = "2022–2026 最新招法",
            difficultyStars = 3,
            summary = "仙人指路对卒底炮是近年赛事出场率最高的开局体系。红方在黑方飞象后不再急于过河压马，而是先以巡河车固守兵线、灵活伺机突破。",
            practiceSide = Side.RED,
            steps = listOf(
                ManualStep(6, 2, 5, 2, "红方「仙人指路」投石问路，试探黑方阵势走向。"),
                ManualStep(2, 1, 2, 2, "黑方「卒底炮」反击！直接瞄准红方三路底相，展开针锋相对的抗衡。"),
                ManualStep(7, 7, 7, 4, "红方顺势「炮二平五」还架中炮，瞄准黑方中卒，转入最热门的中炮攻防。"),
                ManualStep(0, 2, 2, 4, "黑方高飞三路象巩固中防，防止红方中炮结合盘头马强冲中路。"),
                ManualStep(9, 7, 7, 6, "红方跳右正马，加速右翼大子动员。"),
                ManualStep(0, 1, 2, 0, "黑方左马「拐角马」上边（马 2 进 1）！避开中路塞象眼，让出直车通道并准备伺机进边卒。"),
                ManualStep(9, 8, 9, 7, "红方亮右直车抢占四路肋道。"),
                ManualStep(0, 0, 0, 1, "黑方迅速出动左直车盯住红方右翼，保持均衡速度。"),
                ManualStep(9, 1, 7, 2, "红方跳左正马，看紧七路兵并完善阵形。"),
                ManualStep(0, 7, 2, 6, "黑方跃出右正马保护中卒，防线密不透风。"),
                ManualStep(9, 7, 5, 7, "现代流行新变「巡河车」！相比盲目过河遭黑炮驱赶，巡河车进退自如，既护三兵又随时准备平中或点卒。"),
                ManualStep(0, 8, 0, 7, "黑方再出右直车形成双直车对峙，双方在现代引擎精准平衡下展开高阶缠斗。")
            )
        ),
        ChessManual(
            id = "modern_guoheche_pingpao",
            title = "中炮过河车对屏风马 · 平炮兑车主线",
            subtitle = "现代竞技标准定式 · 毫厘必争",
            category = ManualCategory.MODERN,
            source = "现代布局核心定式 · 冠军对局高频",
            era = "现代主流定式",
            difficultyStars = 2,
            summary = "中炮过河车对屏风马平炮兑车是现代象棋体系最深厚的主战线，前七回合每一步都经过几代大师与 AI 的千锤百炼。",
            practiceSide = Side.RED,
            steps = listOf(
                ManualStep(7, 7, 7, 4, "红方当头炮开局，抢占中路核心。"),
                ManualStep(0, 7, 2, 6, "黑方跳右正马护中卒，进入屏风马主线。"),
                ManualStep(9, 7, 7, 6, "红方跃出右正马，快速出动主力。"),
                ManualStep(3, 6, 4, 6, "黑方挺 7 卒制马，是屏风马抗衡中炮的第一要着。"),
                ManualStep(9, 8, 9, 7, "红方出右直车占据肋道。"),
                ManualStep(0, 8, 0, 7, "黑方出右直车准备亮炮兑车。"),
                ManualStep(9, 7, 3, 7, "红方直车过河压向黑方卒林，强硬抢攻。"),
                ManualStep(0, 1, 2, 2, "黑方跃出左正马组成屏风马，不惧红车平吃。"),
                ManualStep(6, 2, 5, 2, "红方挺七兵活马，避免右马受制，同时防黑马盘出。"),
                ManualStep(2, 7, 2, 8, "黑方炮 8 平 9 让车，准备邀兑红方过河车。"),
                ManualStep(3, 7, 3, 6, "红车平七压马吃卒，这是现代最犀利的主变路线！"),
                ManualStep(2, 8, 1, 8, "黑方退炮一格（炮 9 退 1）！准备下一步平炮打车，是近代确立的正宗应对。"),
                ManualStep(9, 1, 7, 2, "红方不急于平车逃离，而是先跳左正马，增强左翼战斗力，静待黑方下一步抉择。"),
                ManualStep(0, 3, 1, 4, "黑方补起士角巩固中宫（也可平炮打车），现代主线节奏分明、张力十足。")
            )
        ),
        ChessManual(
            id = "modern_wuqipao_jin3bing",
            title = "中炮五七炮进三兵 · 边马强攻体系",
            subtitle = "弃空头变体 · 近年赛事爆破利器",
            category = ManualCategory.MODERN,
            source = "2022–2026 大师赛与 AI 热门先手",
            era = "2022–2026 最新招法",
            difficultyStars = 4,
            summary = "针对屏风马挺 3 卒的保守防线，现代棋手常采用五七炮进三兵配左翼边马（马八进九），让左车迅速占肋、形成左中右三路立体攻势。",
            practiceSide = Side.RED,
            steps = listOf(
                ManualStep(7, 7, 7, 4, "红方架设中炮，确立先手基调。"),
                ManualStep(0, 7, 2, 6, "黑方跳右正马，应以稳健防御。"),
                ManualStep(9, 7, 7, 6, "红方跳右正马护兵。"),
                ManualStep(3, 2, 4, 2, "黑方改挺 3 卒（而不是常规 7 卒），意图先活右翼并诱导红方进七兵。"),
                ManualStep(9, 8, 9, 7, "红方亮右直车抢攻。"),
                ManualStep(0, 1, 2, 2, "黑方跳左正马完成屏风马布局。"),
                ManualStep(6, 6, 5, 6, "红方巧妙地改挺「三兵」而非七兵！针对黑 3 卒阵形，直接冲击黑方相对空虚的 7 路防线。"),
                ManualStep(0, 8, 0, 7, "黑方稳健出右直车防守四路肋道。"),
                ManualStep(9, 1, 7, 0, "现代锐利新招「马八进九」（边马）！不走常规马八进七挡住七路炮眼，直接腾空左肋并让开左车通道。"),
                ManualStep(0, 2, 2, 4, "黑方飞起 3 象护中，防范红方中路突袭。"),
                ManualStep(7, 1, 7, 2, "红方平炮七路（炮八平七），组成威力极大的「五七炮」！瞄准黑方三路马底象。"),
                ManualStep(0, 3, 1, 4, "黑方补士加固内防，红方后续可随时出左车占肋，五七炮配边马攻势极其凌厉。")
            )
        ),
        ChessManual(
            id = "modern_qima_zhuanzhongpao",
            title = "新式起马局 · 边炮散手转中炮",
            subtitle = "柔中带刚 · 现代 AI 散手思路",
            category = ManualCategory.MODERN,
            source = "近年象甲名局 · 灵活散手体系",
            era = "2021–2026 新流行",
            difficultyStars = 3,
            summary = "现代 AI 时代打破了「先手必架中炮」的定见。红方起马后先挺七兵再架反方向中炮，打乱黑方熟悉套路，两翼车马炮配合极其细腻。",
            practiceSide = Side.RED,
            steps = listOf(
                ManualStep(9, 7, 7, 6, "红方「起马局」开局，落子柔中带刚，隐藏中炮去向与出车意图。"),
                ManualStep(3, 6, 4, 6, "黑方挺 7 卒制马，这是对抗起马局最针锋相对的现代着法。"),
                ManualStep(6, 2, 5, 2, "红方顺势挺七兵活马，并不急于表露炮的位置。"),
                ManualStep(2, 7, 2, 8, "黑方平炮边路准备出直车，形成反抢先的姿态。"),
                ManualStep(7, 1, 7, 4, "红方突然将左炮平中（炮八平五）！结合已出动的右马，迅速转化为极具弹性的中炮进攻阵型。"),
                ManualStep(0, 7, 2, 6, "黑方赶忙跳右正马护住中卒，同时阻止红方七兵继续下冲。"),
                ManualStep(9, 1, 7, 2, "红方跃出左正马保七兵，阵型瞬间饱满。"),
                ManualStep(0, 8, 0, 7, "黑方出右直车准备巡河或抢占肋道。"),
                ManualStep(9, 0, 9, 1, "红方先出左肋车占位，借助左马已出、左炮已移的优势畅通左翼通道。"),
                ManualStep(0, 1, 2, 2, "黑方跳左正马成型，不落下风。"),
                ManualStep(9, 8, 9, 7, "红方再出右直车，双直车齐发占据两侧咽喉要道。"),
                ManualStep(0, 2, 2, 4, "黑方飞中象稳固中防，双方形成极富现代感的双直车中盘大斗法。")
            )
        ),
        ChessManual(
            id = "modern_guohepaofengche",
            title = "屏风马右炮过河封车 · 隔兵打三兵反击",
            subtitle = "后手积极反先 · 2023–2026 高手高频",
            category = ManualCategory.MODERN,
            source = "2023–2026 高手实战 · AI 强力反先",
            era = "2023–2026 最新招法",
            difficultyStars = 4,
            summary = "当红方先出直车时，黑方不按常规走屏风马平炮，而是直接左炮过河封住红九路车（炮 2 进 4），若红方进七兵则立刻顺势闪击三兵反抢先手！",
            practiceSide = Side.BLACK,
            steps = listOf(
                ManualStep(7, 7, 7, 4, "红方架当头炮，展开常规先手攻势。"),
                ManualStep(0, 7, 2, 6, "黑方跳右正马护中，以静制动。"),
                ManualStep(9, 7, 7, 6, "红方跳右正马，准备出直车。"),
                ManualStep(0, 8, 0, 7, "黑方先出右直车抢占 8 路，不急于挺卒，保留后续左炮过河的凶悍变化。"),
                ManualStep(9, 8, 9, 7, "红方按计划亮出右直车占肋。"),
                ManualStep(2, 1, 6, 1, "现代强力反先着法「炮 2 进 4」（过河封车）！黑方左炮长驱直入红方兵林线，直接封锁红方左车并瞄准三兵。"),
                ManualStep(6, 2, 5, 2, "红方挺七兵活马兼赶炮，这是最自然的应对。"),
                ManualStep(0, 1, 2, 2, "黑方不慌不忙跃出左正马，暗中保护三路并与过河炮遥相呼应。"),
                ManualStep(9, 1, 7, 2, "红方跳左正马，保住七兵并准备升车赶炮。"),
                ManualStep(3, 6, 4, 6, "黑方挺起 7 卒制住红方右马，进一步压缩红方大子腾挪空间。"),
                ManualStep(9, 7, 5, 7, "红方升右车巡河，既保七兵又想借机反击。"),
                ManualStep(6, 1, 6, 6, "黑方果断平炮打掉红方三兵（炮 2 平 7）！趁红方左翼空虚直击下三路，后手反而率先发难夺取主动。")
            )
        )
    )

    fun findById(id: String): ChessManual? = allManuals.firstOrNull { it.id == id }
}
