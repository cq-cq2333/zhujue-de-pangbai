# Repository Guidelines（仓库指南）

## Development Plan

实现任何功能前，先读 [PRODUCT.md](./PRODUCT.md)（产品行为与 R1–R6 验收口径）与 [STAGE.md](./STAGE.md)（实现顺序、当前进度与验证结果）。从当前阶段第一项未完成的任务继续，逐项执行、验证、勾选；推进阶段前把验证结果写入 STAGE.md 的验收与交接记录。

需求变化时，先同步产品规则及受影响阶段的验收场景；已通过的场景受影响时，重新打开对应验收项（见 STAGE.md「执行方式」第 4 条）。本次「放弃本地 LLM、改用云端生成 API」的需求变更即按此规则处理。

## Project Structure

单模块 Android 工程，包名 `cn.zhujuedepangbai.app`，versionName `0.1.7`。真实目录与各源集职责：

```
app/src/main/java/cn/zhujuedepangbai/app/MainActivity.kt   Compose 首页：标题入场动画、竖排时间轴（上过去下现在、章节名左右交错）、底部记录/问问/设置拖动时收起；点章节名进详情
app/src/main/java/cn/zhujuedepangbai/app/ChapterDetailActivity.kt 章节详情页：正文、出处、更多菜单（换一种写法 → 预设）
app/src/main/java/cn/zhujuedepangbai/app/ui/NarratorType.kt A2 排版令牌：display/title/body/excerpt/meta/label
app/src/main/java/cn/zhujuedepangbai/app/ui/NarratorTheme.kt 应用主题：八套调色板、ProvideNarratorTheme、时间轴节点形状（圆环/菱形/螺旋/闪电/星/闪片/种子/眼睛）
app/src/main/java/cn/zhujuedepangbai/app/ModelInstaller.kt 首次启动把 assets 模型复制到 files/，按字节数跳过已有文件
app/src/main/assets/models/                                 内置声纹与 ASR 模型（约 64 MB），首次启动安装
app/src/main/java/cn/zhujuedepangbai/app/OnboardingActivity.kt 新手引导：配置 API → 绑定声纹 → 后台保活提示 → 选体裁 → 生成首章；「去配置」携带引导来源 extra
app/src/main/java/cn/zhujuedepangbai/app/RecordingGuide.kt 引导完成后的首次「点开记录」提示与消费
app/src/main/java/cn/zhujuedepangbai/app/RecordingActivity.kt 记录页：授权、开始/暂停、手记、未定稿恢复、原音保留开关与素材列表；首进横幅按录音素材判定
app/src/main/java/cn/zhujuedepangbai/app/SettingsActivity.kt 生成 API 设置页：服务商预设、Base URL / Key / 模型名、保存与连接测试；引导来源气泡引导返回
app/src/main/java/cn/zhujuedepangbai/app/ApiProviders.kt 生成 API 服务商预设：Base URL 与默认模型
app/src/main/java/cn/zhujuedepangbai/app/AskActivity.kt 素材问答：按日期检索、回答与出处、可取消
app/src/main/java/cn/zhujuedepangbai/app/EnrollmentActivity.kt 主角声纹绑定：10 秒朗读、只存本机、可删除
app/src/main/java/cn/zhujuedepangbai/app/SpeakerProfile.kt 主角声纹的本地存储与删除
app/src/main/java/cn/zhujuedepangbai/app/SpeakerLabeler.kt 主角判定与他人聚类（纯逻辑，可单测）
app/src/main/java/cn/zhujuedepangbai/app/ApiSettings.kt     API 配置存储：Key 用 Android Keystore AES/GCM 加密
app/src/main/java/cn/zhujuedepangbai/app/inference/ApiGeneration.kt OpenAI 兼容客户端（含模型列表拉取，纯 JVM 无 Android API）
app/src/main/java/cn/zhujuedepangbai/app/RecordingStore.kt  SQLite 会话与素材（sessions / entries：转写、手记、临时 draft；会话可含原音路径）
app/src/main/java/cn/zhujuedepangbai/app/RecordingPolicy.kt 录音策略：存储阈值、「保留原音」偏好键与首进横幅判定（纯逻辑，可单测）
app/src/main/java/cn/zhujuedepangbai/app/ChapterPolicy.kt 成章判定：转折词识别与进展去重键（纯逻辑，可单测）
app/src/main/java/cn/zhujuedepangbai/app/ChapterQueue.kt 本地章节队列：pending/failed → 云端生成 → done，失败保留重试
app/src/main/java/cn/zhujuedepangbai/app/ChapterLibrary.kt 已生成章节的阅读数据源
app/src/main/java/cn/zhujuedepangbai/app/TimelineJump.kt 时间轴日期跳转：范围内优先，否则之后最近一篇
app/src/main/java/cn/zhujuedepangbai/app/StylePreset.kt 七个写作方向：题材、口吻、样章与叙事约束
app/src/main/java/cn/zhujuedepangbai/app/StyleSettings.kt 默认风格预设的存储
app/src/main/java/cn/zhujuedepangbai/app/capture/CaptureService.kt 麦克风前台服务，16kHz 单声道 PCM16，StateFlow 状态与首字/积压指标，定稿写库
app/src/main/java/cn/zhujuedepangbai/app/asr/StreamingChineseRecognizer.kt sherpa-onnx 流式中文识别
app/src/main/java/cn/zhujuedepangbai/app/asr/SpeakerEngine.kt 句子级声纹提取（sherpa-onnx SpeakerEmbeddingExtractor）
app/src/main/java/cn/zhujuedepangbai/app/Story.kt          章节数据模型、JSON 解析与事件日期文案
app/src/main/java/cn/zhujuedepangbai/app/StoryLibrary.kt   阅读数据源，读取 debug assets 的合成素材
app/src/main/java/cn/zhujuedepangbai/app/ReadingSession.kt 初始篇章选择与时间轴文案（纯逻辑，可单测）
app/src/main/java/cn/zhujuedepangbai/app/ReadingProgress.kt 阅读位置与已读集合的 SharedPreferences 持久化
app/src/main/java/cn/zhujuedepangbai/app/Paragraphs.kt 正文自然段补齐（纯逻辑，可单测）
app/src/main/res/                                          values / values-night 配色（含 A2 的朱砂/黛青语义色）、中文文案、主题、两个矢量图（书本图标与翻开插图）
app/src/main/res/mipmap-*/                                  D1「声纹成句」自适应图标与各密度 PNG
app/src/main/res/drawable/ic_*.xml                         A2 的 9 枚 24dp 线性图标（mic/ask/settings/book/calendar/pencil/pause/chevron/more）
app/src/main/AndroidManifest.xml                           录音/前台服务/通知/网络权限，MainActivity、RecordingActivity 与 CaptureService 声明；allowBackup=false 且排除云备份/设备迁移
app/src/debug/java/cn/zhujuedepangbai/app/                 S2 真机探针（仅 debug 变体）
  ProbeActivity.kt                                         经典 View 手工布局的验证界面，含录音区、「生成 API」配置区、模型拉取下拉与引导气泡验收入口
app/src/debug/assets/library.json                          四篇合成章节（补写旧事 / 回信 / 收音机 / 读书会），仅 debug，需 fixtures 启动参数
app/src/debug/AndroidManifest.xml                          仅 ProbeActivity 与 debug 明文网络配置；权限已迁入 main
app/src/debug/res/xml/probe_network_security.xml           仅 debug 放宽 base 明文以支持局域网 http 端点；main 网络策略未动
app/src/test/java/.../SourceFixturesTest.java              JUnit4 素材结构测试（3 项）
app/src/test/resources/scenarios/                          appointment.xml / empty.xml / reply-and-radio.xml 合成素材
app/src/testDebug/java/.../inference/ApiGenerationTest.kt  生成客户端单测（49 项），纯 ServerSocket 手写 SSE 桩
app/src/testDebug/java/.../StoryParserTest.kt              章节解析与日期文案单测（6 项）
app/src/testDebug/java/.../ReadingSessionTest.kt           初始篇章选择与时间轴文案单测（7 项）
app/src/testDebug/java/.../RecordingPolicyTest.kt          存储阈值单测（5 项）
app/src/testDebug/java/.../ChapterPolicyTest.kt            成章判定与去重键单测（5 项）
app/src/testDebug/java/.../StylePresetTest.kt              风格预设单测（9 项）
app/src/testDebug/java/.../TimelineCopyTest.kt             时间轴文案单测（3 项）
app/src/testDebug/java/.../TimelineJumpTest.kt             日期跳转单测（5 项）
app/src/testDebug/java/.../ApiProvidersTest.kt            服务商预设单测（3 项）
app/src/testDebug/java/.../SpeakerLabelerTest.kt          说话人判定与聚类单测（3 项）
app/src/testDebug/java/.../ParagraphsTest.kt              正文分段单测（3 项）
app/src/androidTest/java/.../EmptyLibraryTest.kt           AndroidJUnit4 + UiAutomator，检空页三处文案（真实库有数据时跳过）
app/src/androidTest/java/.../ChapterPipelineTest.kt       事件流水线设备测试：普通讨论不入队、回复入队、同日第二事件、手动成章去重、中断恢复、重试上限
app/src/androidTest/java/.../SpeakerEngineTest.kt          声纹提取设备测试（模型已导入时执行）
app/src/androidTest/java/.../ModelInstallerTest.kt         首次启动模型复制设备测试（临时 filesDir）
scripts/prepare-asr.ps1                                    下载/校验/导入中文 ASR 模型到应用私有 files/asr
scripts/prepare-speaker.ps1                                下载/校验/导入中文声纹模型到应用私有 files/speaker
scripts/s2_api.py                                          云端 API 冒烟与离线降级验收辅助（smoke / offline / device-state；--list-models / --model，版本 1.2.0）
```

两个入口的区别：`MainActivity` 是 main 源集的 launcher 首页，`RecordingActivity` 由首页入口进入；`ProbeActivity` 仅存在于 debug 变体，**没有 launcher intent-filter，必须用 adb 显式拉起**。sherpa-onnx AAR 2.0.3 进入全部变体（本地转写），构建前置任务 `verifySherpaRuntime` 在 debug/release 都做 SHA-256 门禁校验。

## Development Commands

前置条件：JDK 21（`JAVA_HOME` 指向 JDK 根目录，编译目标 Java 17）、Android SDK Platform 35、Build Tools 34.0.0、Platform-Tools（`ANDROID_HOME` 指向 SDK，`platform-tools` 加入 `PATH`）。**不能用 IDE 注入的 JRE 25 当 `JAVA_HOME`**，Gradle 8.9 会报 `Unsupported class file major version 69`。

以下命令在仓库根目录的 Windows PowerShell 中执行；PowerShell 用 `;` 分隔语句，**不要用 `&&`**。

- 构建 + JVM 测试：`.\gradlew.bat clean :app:assembleDebug :app:testDebugUnitTest`
- 仅 JVM 测试：`.\gradlew.bat :app:testDebugUnitTest`
- 安装调试包：`.\gradlew.bat :app:installDebug`
- 启动首页：`adb shell am start -W -n cn.zhujuedepangbai.app/.MainActivity`
- 启动首页（合成章节素材，仅 debug）：`adb shell am start -W -n cn.zhujuedepangbai.app/.MainActivity --ez fixtures true`
- 启动探针：`adb shell am start -W -n cn.zhujuedepangbai.app/.ProbeActivity`
- 设备界面测试：`.\gradlew.bat :app:connectedDebugAndroidTest`
- 工作区检查：`git status --short`；空白错误检查：`git diff --check`（已暂存用 `git diff --cached --check`）

测试报告：JVM 在 `app/build/reports/tests/testDebugUnitTest/index.html`，设备在 `app/build/reports/androidTests/connected/debug/index.html`。

中文路径依赖 `gradle.properties` 中的 `-Dfile.encoding=COMPAT` 与 `android.overridePathCheck=true`，**不要改动**。

## Style and Naming

Kotlin 采用官方风格（`gradle.properties` 已设 `kotlin.code.style=official`）。文件与目录使用描述性命名，同类文件保持一致。当前未引入 formatter / linter；若引入，把命令补充到本节。用户可见文案一律中文；注释沿用既有惯例——探针与产品逻辑用中文注释，早期骨架与构建脚本中的英文注释保持原样。

## Testing

测试框架为 JUnit4，命名沿用现有风格：描述性 camelCase 完整句（如 `streamingUpdatesAccumulateFullTextAndDoneTerminatesTheStream`）。

- **JVM 素材测试**在 `app/src/test`：`SourceFixturesTest.java` 核对素材原文、来源 ID 与起止时间（3 项）。
- **生成客户端单测**在 `app/src/testDebug`：`ApiGenerationTest.kt`（49 项；testDebugUnitTest 合计 101 项，含素材 3 项、章节解析 6 项、阅读会话 7 项、存储策略 5 项、成章判定 5 项、风格预设 9 项、服务商预设 3 项、说话人判定 3 项、正文分段 3 项、时间轴文案 3 项与日期跳转 5 项；testReleaseUnitTest 仅素材测试 3 项，`compileReleaseUnitTestKotlin` 为 NO-SOURCE）。放 testDebug 而非 test 是因为被测类在 debug 源集，放 test 会导致 release 变体的单测编译找不到 debug 源集类。SSE 桩用纯 `java.net.ServerSocket` 手写，**零第三方测试依赖（`org.json:json` 除外）、仓库内无任何二进制桩**；新增测试请保持这一约束。覆盖点包括：非 `/v1` 厂商前缀与端口、query 的 URL 规范化，正文含字面 `data:` 不丢字，分块 write 切半行与 UTF-8 多字节边界，完整两级降级链，字符串内花括号与转义引号，有 stop 无 `[DONE]`，库层网络异常翻译；模型发现新增覆盖点：modelsUrl 12 组派生（厂商前缀 / 端口 / 完整 chat 路径 / 空 path / query）、GET 请求行与 Bearer / Accept 头、服务端顺序与去重、非法 id 忽略、空 / 缺 data 的手填兜底文案、404 兜底文案、非 JSON 文案、401 / 403 鉴权文案、连接拒绝 IOException、未知主机库层翻译、假 key 不泄露（含厂商回显脱敏）、取消抛 CancellationException、无模型名也可拉取但需端点与 Key。
- **章节解析单测**在 `app/src/testDebug`：`StoryParserTest.kt`（6 项），覆盖事件结束时间排序、同日稳定 ID 定序、跨天与单日日期文案、空数组、缺省 unread。
- **阅读会话单测**在 `app/src/testDebug`：`ReadingSessionTest.kt`（7 项），覆盖未读优先取最近成章、无未读时恢复上次位置、无进度取末篇、已读不再算未读、空库、同日多篇带时间刻度、跨天日期区间。
- **存储策略单测**在 `app/src/testDebug`：`RecordingPolicyTest.kt`（5 项），覆盖 50 MB 存储阈值边界与首进横幅判定（引导进入且无录音素材才显示）。
- **成章判定单测**在 `app/src/testDebug`：`ChapterPolicyTest.kt`（5 项），覆盖回复/决定/结果触发、普通讨论与跨午夜不触发、进展键取最大素材 ID。
- **风格预设单测**在 `app/src/testDebug`：`StylePresetTest.kt`（9 项），覆盖七个方向唯一 ID 与样章、未知 ID 回退、按 ID 取预设、视奸文学的跟踪视角与专属主题、玛丽苏文学的嗲声宠爱与荒诞讽刺、鼠鼠文学的「鼠鼠我呀」口头禅、七套主题唯一性。
- **服务商预设单测**在 `app/src/testDebug`：`ApiProvidersTest.kt`（3 项），覆盖六家预设 + 自定义的唯一 ID、HTTPS 端点与默认模型、未知 ID 回退。
- **说话人判定单测**在 `app/src/testDebug`：`SpeakerLabelerTest.kt`（3 项），覆盖主角相似度优先、他人聚类与余弦边界。
- **正文分段单测**在 `app/src/testDebug`：`ParagraphsTest.kt`（3 项），覆盖长段落补空行、已有段落保留、短文本与空文本不变。
- **设备测试**在 `app/src/androidTest`：AndroidJUnit4 + UiAutomator 2.3.0，`EmptyLibraryTest` 检空页文案（真实库有数据或全新首装未完成引导时跳过）；`ChapterPipelineTest` 用独立 `test-recording.db` 覆盖普通讨论不入队、转折入队、跨天时间范围、同日第二事件、手动成章去重、重要标记、拆分/合并、版本改写、删除级联、说话人标注持久化，以及 `running` 中断复位、失败任务自动重试上限与单轮排空去重；`SpeakerEngineTest` 在模型已导入时用合成音验证 embedding 维度（合计 15 项，空页 1 项按条件跳过）。

覆盖率目标尚未设定。修复改变可测行为时，补充回归测试。运行命令见 Development Commands。

**API 级别兼容性**：应用 minSdk 26，S2 起在 Android 10（API 29）真机验收。debug 源集禁止使用 Java 9+/11+ 才有的 API——`InputStream.transferTo`、`OutputStream.nullOutputStream`、`readAllBytes` 等 Android 直到 API 33 才提供，API 29 上抛 `NoSuchMethodError` 直接闪退（2026-12-07 已在连接测试复现并修复）。新增代码按 API 26 口径检查；`java.time` 等仅限 JVM 测试使用。

## Commits and Pull Requests

当前分支尚无提交历史。提交摘要用短祈使句，如 `Add the initial project setup`。PR 描述改了什么、如何验证；有相关 issue 时链接，可见变更附截图。**API Key 与真实素材不得写入仓库**（包括测试夹具、日志样例与截图）。

## 产品口径摘要

与 PRODUCT.md / STAGE.md 保持一致的当前口径：

- **语音转写保持本地**：sherpa-onnx 流式中文识别；模型已内置 `assets/models`，首次启动自动安装到应用私有 `files/asr`（`scripts/prepare-asr.ps1` 仅用于更新模型）。
- **说话人区分**：主角声纹（3dspeaker 模型已内置，首次启动安装到 `files/speaker`）只存本机、可删除；句子级判定主角与他人聚类，可手动改标；删除声纹后标注清空、转写保留。
- **生成 API 预置服务商**：设置页六家预设自动带出 Base URL 与默认模型，只填 Key；引导里必须先配置 Key 才能继续。
- **成章与问答走云端**：用户配置的 OpenAI 兼容 API（自定义 Base URL / API Key / 模型名），可接 DeepSeek、通义千问、Kimi、智谱、OpenAI、硅基流动，也允许局域网自建服务（如 Ollama）。已放弃本地 LLM，设备上不再部署本地模型服务。
- **离线能力降级**：离线可录音、本地转写、保存素材、阅读已生成章节；成章与问答需已配置 API 且联网，界面明示不可用原因。
- **文体主题**：玄幻默认 A2 纸墨；克苏鲁/都市/名人/玛丽苏/鼠鼠/视奸各有一套日间主题（深渊/霓虹/鎏金/糖霜/墙角/窥视），青玉保留为浅色备选；设置「外观」可切日间/深夜，夜间各主题用深色变体（玄幻回青玉，深渊/霓虹/窥视沿用原深色，鎏金/糖霜/墙角补深色）；时间轴节点形状随主题变化，默认文体切换时首页与章节详情跟随取色，状态栏图标按明暗同步。记录/问问/设置仍为纸墨。
- **引导与记录引导**：引导「去配置」打开的设置页带气泡提示，保存后引导返回继续；引导完成后首页一次性「点记录」卡片，记录页首进（尚无录音素材、未录音）显示横幅，开始录音后隐藏。
- **自动后台外发**：事件达到成章条件即自动上传相关素材原文，不逐次确认。云端在途请求发出后素材被删无法撤回，只能约束「在途结果丢弃不落地」。
- 生成耗时含网络往返、依端点而异，**不是纯设备基线**。

**纪律**：API Key 与真实素材不得写入仓库、命令行历史、日志或聊天记录。日志只记错误类别与耗时，不记 Key、素材原文、模型返回正文。

**迁移待办（S4 更新）**：

1. 录音、前台服务、通知、网络权限已于 2026-12-07 迁入 main，`CaptureService` 声明在 main manifest（`exported=false`）。
2. `ProbeActivity` 仍为 debug-only 且 `exported="true"`（adb 显式拉起需要），迁入 main 或删除探针时收紧。
3. 生成客户端与 Key 存储已迁入 main（`ApiSettings` 用 Android Keystore AES/GCM）；探针仍以明文存于 `probe-api`，删除探针时一并清理。

明文放行仅限 debug 的 network-security base-config，main 保持禁明文；接局域网 http 端点存在明文传输风险，文档与界面须如实说明。
























