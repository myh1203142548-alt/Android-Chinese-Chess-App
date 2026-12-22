# 中国象棋 · XiangqiAndroid

一款原生 Android 中国象棋应用,使用 Kotlin + Jetpack Compose 构建。内置自研象棋 AI 引擎,支持人机对弈、双人对战、残局闯关、古谱学习与对局复盘。

**[下载 Android 安装包（APK，约 17.4 MB）](https://github.com/myh1203142548-alt/Android-Chinese-Chess-App/releases/download/v1.0.0/XiangqiAndroid-1.0.0.apk)**

支持 Android 7.0 及以上设备,无需登录 GitHub 即可下载。

## 功能

### 对弈
- **人机对战**:四档 AI 棋力,可自由选择执红先手或执黑后手
- **双人对战**:同一设备轮流落子
- 悔棋、AI 提示走法、纵线坐标显示、落子音效
- 完整规则判定:将军、绝杀、困毙,以及三次重复局面和双方均无进攻子力的和棋判定

### 残局闯关
10 个递进关卡,从「初试锋芒」「让车启蒙」到「宗师终极战」,按悔棋与提示使用次数评定星级,进度本地保存。

### 棋谱学习
12 部棋谱,涵盖《橘中秘》《梅花谱》《适情雅趣》《韬略元机》《百局象棋谱》《梦入神机》等古谱经典杀法,以及飞相局、仙人指路等现代布局主线。支持逐步演示、标记已掌握,并可从谱中任意局面转入实战练习。

### 对局历史
自动记录对局着法,支持中文纵线记谱法回放、单步前进后退,以及从复盘中的任意局面继续对弈。

## AI 引擎

自研搜索引擎,位于 [`app/src/main/java/com/xiangqi/android/engine/`](https://github.com/myh1203142548-alt/Android-Chinese-Chess-App/tree/main/app/src/main/java/com/xiangqi/android/engine):

- Negamax + Alpha-Beta 剪枝,迭代加深与时间控制
- Zobrist 哈希置换表(65536 项,区分精确/上界/下界)
- 杀手着法与历史启发排序
- 静态搜索(Quiescence Search)与将军延伸
- 开局库

| 棋力 | 最大深度 | 思考时限 | 随机扰动 |
| --- | --- | --- | --- |
| 入门 | 2 | 250 ms | 有(适合新手) |
| 进阶 | 3 | 600 ms | 轻微 |
| 高手 | 5 | 1500 ms | 无 |
| 大师 | 6 | 3000 ms | 无 |

## 技术栈

| 项 | 版本 |
| --- | --- |
| Kotlin | 2.0.21 |
| Jetpack Compose | BOM 2025.03.01(Material 3) |
| Android Gradle Plugin | 8.7.3 |
| Gradle | 8.11.1 |
| JDK | 17 |
| minSdk / targetSdk | 24 (Android 7.0) / 35 (Android 15) |

架构上采用单 Activity + Compose 手写路由,状态集中在 `GameViewModel`,引擎层与 UI 层完全解耦,棋局、闯关进度、学习进度和历史记录分别由独立的 Storage 类持久化。

## 构建

需要 Android SDK(compileSdk 35)与 JDK 17。

```bash
# 指定 SDK 路径:写入 local.properties 的 sdk.dir,或设置 ANDROID_HOME 环境变量
./gradlew assembleDebug      # 产物:app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease    # 未配置签名,产物为未签名包
./gradlew test               # 运行单元测试
```

单元测试覆盖棋盘规则、AI 搜索、闯关逻辑、对局历史编解码与棋谱库。

## 安装

点击 [下载中国象棋.apk](https://github.com/myh1203142548-alt/Android-Chinese-Chess-App/releases/download/v1.0.0/XiangqiAndroid-1.0.0.apk),在 Android 7.0 及以上设备直接安装。下载过程无需登录 GitHub。也可以前往 [v1.0.0 Release 发布页](https://github.com/myh1203142548-alt/Android-Chinese-Chess-App/releases/tag/v1.0.0) 下载。

## 目录结构

```
app/src/main/java/com/xiangqi/android/
├── engine/      棋盘、着法生成、局面评估、AI 搜索、记谱
├── game/        GameViewModel 与棋局持久化
├── challenge/   闯关关卡定义与进度
├── study/       棋谱库与学习进度
├── history/     对局历史存储、编解码与回放
├── audio/       落子音效
└── ui/          Compose 界面与棋盘绘制
```