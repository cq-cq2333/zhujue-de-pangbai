# 主角的旁白

> 一款把日常写成小说的智能小助手。记录一天的活动，自动生成以你为主角的章节；七种文体，七套界面。

## 项目简介

《主角的旁白》把「记录」变成「阅读」。你像平时一样说话，它在手机本地完成语音转写、区分说话人、识别值得成章的事件，再把相关片段交给你自己配置的云端模型，生成一篇以你为主角、由「旁白」讲述的章节。玄幻、克苏鲁、都市异能、名人自传、玛丽苏、鼠鼠、视奸七种文体，各有自己的叙事口吻、样章与界面主题，让每个人都能读到属于自己的故事世界。

完整图文介绍见 [docs/PROJECT-INTRO.md](./docs/PROJECT-INTRO.md)。68 秒介绍片（无配音，BGM + 字幕）：[docs/video/app-intro.mp4](./docs/video/app-intro.mp4)；问问单集：[docs/video/ask-day.mp4](./docs/video/ask-day.mp4)。

## 应用截图

| 首页 · 玄幻「A2 纸墨」 | 章节详情 |
| --- | --- |
| ![首页](docs/redesign/day-xuanhuan.png) | ![详情](docs/redesign/day-detail.png) |

| 新手完成后的记录引导 | 玛丽苏「糖霜」 |
| --- | --- |
| ![记录引导](docs/redesign/guide-home.png) | ![玛丽苏](docs/redesign/theme-favorite.png) |

> 截图使用合成章节素材，不含真实记录、人名或 API Key。

## 实现概览

这是一款将个人记录写成小说、并支持按原文查证的 Android 应用。首页是竖排时间轴：最上面是「主角的旁白」，章节名按事件时间从上到下、左右交错排列，点章节名进入独立详情页阅读全文；打开时标题淡入，拖动时间轴时底部记录/问问/设置收起。空库时显示「还没有故事」与「开始记录」「写下刚才发生的事」两个入口。「记录」入口进入记录页：授权、开始/暂停、手记与本地素材列表，转写在本地完成并写入 SQLite；主角声纹绑定后可标注主角/其他人。合成章节素材只进 debug 包，需带 `fixtures` 启动参数才加载。语音转写与声纹在手机本地完成，成章与问答通过用户配置的 OpenAI 兼容云端 API 完成。产品行为见 [PRODUCT.md](./PRODUCT.md)，各阶段的验收结果见 [STAGE.md](./STAGE.md)。

## 下载与安装（朋友版）

- APK：https://github.com/cq-cq2333/zhujue-de-pangbai/releases/latest
- 本包使用独立 release 签名；若之前装过 debug 签名的内测包，需先卸载（会清空本机数据）再安装。
- 首次启动会自动安装内置模型；引导里需要填**你自己的** OpenAI 兼容 API Key（只存本机）。
- 手机需为 arm64；安装时允许「未知来源应用」。
- 源码中的模型与运行时来源见 [THIRD_PARTY_NOTICES.md](./THIRD_PARTY_NOTICES.md)。

## 使用流程

1. **准备**：安装朋友版 APK → 首次启动自动安装内置模型 → 填自己的生成 API Key → 绑定主角声纹。
2. **选文体**：玄幻 / 克苏鲁 / 都市异能 / 名人自传 / 玛丽苏 / 鼠鼠 / 视奸，生成第一章。
3. **日常记录**：首页点「记录」→ 开始说话 → 本地转写、区分说话人；可写手记、标记重要、拆分改标。
4. **自动成章**：出现回复、决定、结果等转折时自动成章，新章节接在时间轴「现在」上方。
5. **阅读与再创作**：点章节名阅读；「换一种写法」重写同一事件；「问问」按日期检索，答案带出处。

## 首版状态（2026-12-07）

- 构建：`versionName 0.1.7` 的 debug / 朋友版 release APK；真机为小米 10（Android 10 / MIUI 11.0.25），语音模型 sherpa-onnx streaming zipformer zh-14M，声纹模型 3dspeaker eres2net（39.6 MB，已内置 assets，首次启动自动安装），生成端点 DeepSeek `deepseek-flash`。
- 已实现：竖排时间轴首页（上过去下现在、章节名左右交错、标题入场动画、拖动收起底部入口、底部「现在/正在生成中」脉冲标记）与独立章节详情页；新手引导（绑定声纹 → 选体裁 → 生成「绑定过程」首章，完成后不再出现）；锁屏录音、本地转写与 SQLite 素材存储；主角声纹绑定与「主角/其他人」标注、手动改标；原音保留开关；事件与成章判定、手动成章、重要标记、拆分/合并；本地生成队列与去重、失败保留；正文自然分段；风格预设与版本切换；素材问答、出处点开、删除级联与在途结果丢弃；生成 API 六家服务商预设，只填 Key；声纹与语音模型已打进 APK，首次启动自动安装，引导里必须先配置 Key 才能继续；引导结束后首页提示点开「记录」，记录页提示点「开始记录」；点击时间轴上的日期/月份可打开 A2 日历，选日跳到对应章节，无章节时落到最近一篇并高亮。应用图标为 D1「声纹成句」自适应图标。首页/详情为 A2 对页旁白（月份分隔、朱砂印章、标题/摘句对页、朱砂录音钮）；玄幻默认 A2 纸墨；其余六套主题（深渊/霓虹/鎏金/糖霜/墙角/窥视）均为日间配色，另保留青玉浅色备选；设置 → 外观可切「日间 / 深夜」，玄幻夜间回到青玉，克苏鲁/都市/视奸沿用原深色，鎏金/糖霜/墙角补深色变体。节点形状随主题变化，记录/问问/设置维持纸墨。
- 验证：干净构建成功，JVM 101 项、设备 15 项（14 通过、1 项按条件跳过）通过；debug APK 113.1 MB、朋友版 release APK 110.7 MB（arm64-v8a + x86_64），已在小米 10 安装并冒烟首页/详情/记录/问问/设置；各阶段记录见 [STAGE.md](./STAGE.md)。
- 已知限制：真实人声从空数据的整段流程未复跑（各环节已单独验证）；耗电按产品决定永久不测；事件级检索、问答自动重试、空事件清理、在途时序注入未做真实注入；题材×口吻自由组合未做；声纹聚类在重叠、远场或音色接近时会错标，可手动改标；探针仍保留明文 Key 与 exported Activity（仅 debug）；视奸/玛丽苏/鼠鼠的文风真实成章未验收（缺云端 Key 与素材）。

## 开发环境

- 使用 JDK 21，将 `JAVA_HOME` 指向 JDK 根目录。本项目以 Java 17 为编译目标。不要用 IDE 注入的 JRE 25 充当 `JAVA_HOME`，Gradle 8.9 会报 `Unsupported class file major version 69`。Gradle 在 Windows 上使用系统代码页传递工作目录，Java 源码按 UTF-8 编译，支持在当前中文目录中运行测试；这依赖 `gradle.properties` 中的 `-Dfile.encoding=COMPAT` 与 `android.overridePathCheck=true`，不要改动。
- 安装 Android SDK Platform 35、Build Tools 34.0.0 和 Platform-Tools。设置 `ANDROID_HOME` 为 SDK 根目录，并将其下的 `platform-tools` 加入 `PATH`。也可在 Android Studio 的 SDK Manager 中安装这些组件。
- 工程自带 Gradle 8.9 Wrapper，使用 Android Gradle Plugin 8.7.3、Kotlin 2.1.10、Jetpack Compose（BOM 2024.12.01）。compileSdk / targetSdk 35，minSdk 26，versionName 0.1.7。首次构建需要联网下载依赖。
- sherpa-onnx AAR 2.0.3 进入全部变体（本地转写），构建前置任务 `verifySherpaRuntime` 在 debug/release 都做 SHA-256 校验，不匹配即失败。
- APK 只打包 `arm64-v8a` 与 `x86_64` 两种 ABI（真机与 x86_64 桌面模拟器）；debug 包约 58 MB，其中约 51 MB 是 sherpa-onnx 原生库。要在 32 位设备或 32 位模拟器镜像上运行，需在 `app/build.gradle.kts` 的 `ndk.abiFilters` 里补回 `armeabi-v7a` / `x86`。
- 运行设备要求 Android 8.0（API 26）或以上。模拟器可在 Android Studio 的 Device Manager 中创建并启动；使用手机时，打开 USB 调试并在手机上授权这台电脑。S1 验收机为小米 14 Pro（Android 16）；S2 起改用小米 10（Android 10 / MIUI 11.0.25）调试与验收。

## 分享给朋友（朋友版）

发送 `app/build/outputs/apk/release/app-release-friends.apk`（110.7 MB）即可，模型已内置，首次启动自动安装，不需要电脑或脚本。朋友需要：允许「安装未知来源应用」；首次启动等待模型准备；在引导里填自己的 API Key（只存本机）后才能继续。录音、转写、阅读在本地，生成与问答用各自的 Key。该包与 Release 资产用同一独立 release 签名，可覆盖安装保留数据；debug 内测包与该包签名不同，互相覆盖安装会失败（需先卸载，会清空本机数据）。

## 从仓库根目录运行

以下命令适用于 Windows PowerShell；PowerShell 用 `;` 分隔语句，不要用 `&&`。

```powershell
.\gradlew.bat clean :app:assembleDebug :app:testDebugUnitTest
```

调试包位于 `app/build/outputs/apk/debug/app-debug.apk`。JVM 测试可以在电脑上单独运行，命令为 `.\gradlew.bat :app:testDebugUnitTest`（素材结构测试 3 项 + 生成客户端单测 49 项 + 章节解析 6 项 + 阅读会话 7 项 + 存储策略 5 项 + 成章判定 5 项 + 风格预设 9 项 + 服务商预设 3 项 + 说话人判定 3 项 + 正文分段 3 项 + 时间轴文案 3 项 + 日期跳转 5 项，合计 101 项）。`ApiGenerationTest` 属 testDebug，不进 release：`testReleaseUnitTest` 仅素材测试 3 项，`compileReleaseUnitTestKotlin` 为 NO-SOURCE。

确认 `adb devices -l` 列出一台状态为 `device` 的设备，再安装并打开首页。

```powershell
adb devices -l
.\gradlew.bat :app:installDebug
adb shell am start -W -n cn.zhujuedepangbai.app/.MainActivity
```

首页默认显示「主角的旁白」「还没有故事」「第一章写成后，你可以在这里翻阅。」，以及「开始记录」「写下刚才发生的事」两个入口。

带合成章节素材启动（仅 debug 包，素材在 `app/src/debug/assets/library.json`）：

```powershell
adb shell am start -W -n cn.zhujuedepangbai.app/.MainActivity --ez fixtures true
```

此时显示竖排时间轴：章节名按时间左右交错，点名称进入详情页。

S2 探针页 `ProbeActivity` 仅在 debug 变体中，且没有 launcher intent-filter，必须显式拉起：

```powershell
adb shell am start -W -n cn.zhujuedepangbai.app/.ProbeActivity
```

在同一设备上运行界面测试：

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest
```

JVM 测试报告位于 `app/build/reports/tests/testDebugUnitTest/index.html`，设备测试报告位于 `app/build/reports/androidTests/connected/debug/index.html`。

## 生成 API 配置

正式入口在首页右上「设置」：填 Base URL、API Key、模型名后保存，再点「连接测试」只验端点可达与鉴权，不回显模型正文。API Key 用 Android Keystore 的 AES/GCM 密钥加密后存于应用私有空间，明文不落盘。

以下说明适用于 debug 探针的配置区（探针仍保留自己的明文 `probe-api` 配置，仅限调试）。

成章与问答走用户配置的 OpenAI 兼容 `/chat/completions` 端点，可接 DeepSeek、通义千问、Kimi、智谱、OpenAI、硅基流动，也允许局域网自建服务（如 Ollama）。在探针页的「生成 API」配置区填写三项必填：

- **Base URL**：填到主机根、版本或厂商前缀（如 `/v1`、`/api/paas/v4`、`/compatible-mode/v1`）或完整的 `/chat/completions` 路径均可，客户端会规范化：去掉 path 末尾所有 `/` 后，仅当 path 为空（只有主机 + 可选端口）时补 `/v1/chat/completions`；path 已含前缀时只补 `/chat/completions`，绝不追加 `/v1`；已以 `/chat/completions` 结尾则原样使用。原 query 参数会保留在最终 URL 末尾。
- **API Key**：只存应用私有空间，界面与日志不得回显完整 Key。
- **模型名**：由用户自选，不做厂商预设；输入框保留作手填兜底，也可点「拉取模型」从端点自动发现（见下文「模型发现」）。

常见端点示例：

| 提供商 | Base URL | 模型名示例 |
| --- | --- | --- |
| DeepSeek | `https://api.deepseek.com/v1` | `deepseek-chat` |
| 通义千问 | `https://dashscope.aliyuncs.com/compatible-mode/v1` | `qwen-plus` |
| Kimi | `https://api.moonshot.cn/v1` | `moonshot-v1-8k` |
| 智谱 | `https://open.bigmodel.cn/api/paas/v4` | `glm-4-flash` |

行为要点：

- **结构化输出三态**：`JSON_SCHEMA` / `JSON_OBJECT`（默认）/ `OFF`。遇 400 且响应体提及 `response_format` 时，按 schema → object → off 逐级降级，最多两次重试（有界）。无论哪一态，system prompt 都内嵌 JSON 契约。
- **SSE 解析**：标准一行一事件，行去除首尾空白后以 `data:` 开头才取其后内容为单一事件；容忍 `data:` 后有无空格，忽略空行与 `:` 心跳行。不再兼容「单行多事件」，避免模型正文含字面 `data:` 时被切碎静默丢字。流终止判定以 `[DONE]` 优先：收到 `[DONE]` 即无条件接受终止，不再要求 `finish_reason` 非空；未收到 `[DONE]` 时，`finish_reason` 为 `stop` 也接受（兼容部分局域网自建实现发完即关流）；`length` 仅在结构化字段完整时接受，不完整报「输出被截断，请重试或调高上限。」；其它非空 `finish_reason`（如 `content_filter`）报服务端终止错误并附具体 reason 值；既无 `[DONE]` 也无 `finish_reason` 才报生成中断。接受终止后仍照常执行 JSON 解析与字段/来源校验；「输出被截断」只用于 `length`，JSON 解析失败、字段缺失、sources 校验失败等报生成结果无效，不误报为截断。
- **错误提示**：400 非降级路径的错误消息携带厂商错误体片段（前 200 字符）便于定位；UnknownHost / SSL / 连接超时等网络异常已在库层翻译为中文文案。
- `max_tokens` 默认 4096（0.1.2 起；长素材事件正文超 2048 会被截断）。探针字段上限为 answer 300 / title 24 / excerpt 80 / body 800 字——这是探针验证口径，不是产品规则。
- **连接测试**发一次极小非流式请求（`max_tokens=1`），只验端点可达与鉴权，不展示模型正文。测试结束后按钮恢复可用，支持换端点重测；测试可真正取消（持有客户端实例，取消与 onDestroy 时在独立线程调 `cancel()`）。
- **模型发现**：客户端 `modelsUrl()` 复用 `chatUrl()` 得到 chat 端点后，仅把 path 末尾的 `/chat/completions` 替换为 `/models`，query 原样保留在末尾，绝不追加 `/v1`；`listModels()` 为阻塞式 GET（Bearer 鉴权、`Accept: application/json`，非流式），沿用既有连接/读取超时与 cancel 机制，解析响应 `data` 数组各项的 `id`，保持服务端顺序并去重，忽略缺失或非字符串 id 的项。探针在模型名输入框后新增「拉取模型」按钮与模型下拉 Spinner；**保存配置成功后**，若 Base URL 与 API Key 均非空，自动触发一次拉取。自动选中规则：当前模型名非空且在列表中则保持不变，否则选中列表第一项；选中值写回输入框与 SharedPreferences（`probe-api`），Spinner 手动选择同样写回输入框与 SharedPreferences，值相同则跳过以防回调风暴；输入框手填值不会反向选中 Spinner（无 TextWatcher），保存以输入框为准。拉取进行中按钮禁用并显示「拉取中…」；拉取失败仅在配置状态区显示中文原因，**不清空已有配置**，手填值仍可用。运行中没有手动取消按钮，取消入口只有 `onDestroy` 自动取消（与连接测试模式一致）。两端错误语义一致且均附 HTTP 状态码，仅位置与格式略异（脚本形如「HTTP 401：API Key 无效或无权限」）：401 / 403 → 客户端「API Key 无效或无权限（HTTP …）」；404、缺 `data` 字段、`data` 为空数组、全部项 id 非法 →「该端点未提供可用模型列表，请手动填写模型名。」；响应非 JSON / 解析失败 →「模型列表响应不是有效 JSON，无法解析。」；网络不可达 / 超时 / 连接拒绝 → 以「无法获取模型列表（网络不可达、超时或连接被拒绝」开头，后接具体原因。错误体透出前先经 `scrubKey()` 脱敏，`ModelsMessageException` 区分语义错误与网络故障；所有文案与返回内容均不含 API Key。
- **Key 存储现状**：明文存于应用私有 SharedPreferences（文件 `probe-api`），属探针阶段临时方案；S3 迁入 main 时必须换成 Android Keystore 加密方案。
- **明文风险**：仅 debug 的 `probe_network_security.xml` 放宽 base 明文以支持局域网 http 端点，main 保持禁明文。接局域网 http 端点时素材与 Key 明文传输，请只在可信网络使用。
- 生成耗时含网络往返、依端点而异，不是纯设备基线。

**纪律**：API Key 与真实素材不得写入仓库、命令行历史、日志或聊天记录。日志只记错误类别与耗时，不记 Key、素材原文、模型返回正文。成章与问答会在达到条件时自动后台发送相关素材原文，不逐次确认；云端在途请求发出后素材被删无法撤回，只能约束在途结果丢弃不落地。

## 脚本

### scripts/prepare-asr.ps1 — 导入本地语音模型

下载、校验并导入 sherpa-onnx 流式中文模型到应用私有 `files/asr`。前置条件：PowerShell、Python 3、adb，以及已安装的本应用 debuggable 调试包。模型包做 SHA-256 校验；文件经 `adb push` 到 `/data/local/tmp` 中转，再用 `run-as dd` 搬入应用沙箱——Windows 下 adb shell 的 stdin 传二进制会被文本模式截断（0x1A 截断、CRLF 扩展），不要改回 stdin 直传。

支持参数 `-Serial` / `-Adb` / `-Archive` / `-IncludeTestAudio` / `-PrepareOnly`。默认在 `%TEMP%` 查找模型包，没有则联网下载；离线包放在别处时必须显式传 `-Archive`。

```powershell
.\scripts\prepare-asr.ps1 -Archive D:\downloads\sherpa-onnx-streaming-zipformer-zh-14M-2023-02-23-mobile.tar.bz2
```

### scripts/s2_api.py — 云端 API 冒烟与离线降级验收辅助

仅依赖 Python 3 标准库与 adb，三个子命令：

- `smoke`：对云端端点做协议冒烟（问答 / 成章 / 取消 / 错误分支），支持 `--max-tokens` 与 `--structured-mode`。
- `offline`：离线降级验收辅助，强校验设备处于飞行模式且 Wi-Fi 关闭，但**不会自行切换设备网络**；输出人工核对清单。
- `device-state`：只读采集设备型号 / 系统 / ABI / 网络 / 应用与 ASR 模型状态。

`--list-models` 与 `--model` 均在顶层与 smoke / offline / device-state 三个子解析器注册（`default=argparse.SUPPRESS` 防覆盖）：`--list-models` 只打印可用模型 ID 后退出，不打印 Key、不打印模型正文；模型名优先级为 `--model` > 环境变量 `NARRATOR_API_MODEL` > 交互输入，**三者皆空时自动拉取模型列表并选第一项**，显式提供的模型名不会被自动改写；拉取失败抛出含契约文案（见上文「模型发现」）与「可改用 --model 手动指定模型名后重试」的中文错误，不静默失败。Windows 下 NUL 设备 `isatty()` 误报 True，已加 `EOFError` 守护，交互提示遇 EOF 时落入自动发现。

凭据从环境变量 `NARRATOR_API_BASE` / `NARRATOR_API_KEY` / `NARRATOR_API_MODEL` 或隐藏输入读取，**Key 绝不进入 argv、文件、日志或报告**。报告区分「主机侧实测」与「设备侧待人工核对」；`--out` 默认不落仓库，请勿指向仓库内路径。

脚本（版本 1.2.0）与设备侧在以下四方面口径一致：端点规范化与探针 `chatUrl()` 同规则（见上文 Base URL），发请求时保留 query 参数；模型列表端点派生同源——`models_endpoint()` 复用 `endpoint()` 后仅替换 path 末尾的 `/chat/completions` 为 `/models`，与客户端 `modelsUrl()` 同规则，query 原样保留、绝不追加 `/v1`，不存在第二套规范化逻辑；字段上限与探针统一为 answer 300 / title 24 / excerpt 80 / body 800，`max_tokens` 默认 2048，prompt 与 JSON Schema 同源；流终止判定口径与客户端一致——`[DONE]` 优先无条件终止，无 `[DONE]` 时 `stop` 接受、`length` 字段完整才接受、其它非空 `finish_reason` 报服务端终止（附 reason）、两者皆无才报生成中断，识别 `data:` 前缀前同样先去除行首尾空白（详见上文「SSE 解析」）。**报告已脱敏，不含模型返回正文**：`api` 段新增 `model_discovered`（bool）与 `model_used`（最终模型 ID），其余字段与脱敏口径未变；生成项只记 `ok`、`mode_requested` / `mode_used`、`downgrade_attempts`、`finish_reason`、首字与总耗时、`chunks`、`streamed_in_multiple_chunks`、`malformed_packets_skipped`、`fields_present`、`field_lengths`（各字段字符数）、`sources_valid`；取消项只记 `observed_content`、`connection_closed` 与两个耗时；错误分支只记 `http` 与 `recognized_as`。畸形 SSE packet 会被跳过并计入 `malformed_packets_skipped`，不会击穿整轮冒烟；响应头读取归入 120s 读超时阶段。

```powershell
$env:NARRATOR_API_BASE = "https://api.deepseek.com/v1"
$env:NARRATOR_API_MODEL = "deepseek-chat"
python .\scripts\s2_api.py smoke
python .\scripts\s2_api.py offline
python .\scripts\s2_api.py device-state
```

`--adb` 与 `--serial` 两种语序均可：推荐子命令在前的直观写法 `python .\scripts\s2_api.py device-state --serial 3bb52480`，也兼容旧语序 `python .\scripts\s2_api.py --serial 3bb52480 device-state`。

## 源码与测试素材

| 位置 | 内容 |
| --- | --- |
| [MainActivity.kt](./app/src/main/java/cn/zhujuedepangbai/app/MainActivity.kt) | 首页：标题入场动画、竖排时间轴（上过去下现在）、章节名左右交错、拖动时收起底部入口 |
| [ChapterDetailActivity.kt](./app/src/main/java/cn/zhujuedepangbai/app/ChapterDetailActivity.kt) | 章节详情页：正文、出处、「更多」里的换一种写法 |
| [ui/NarratorType.kt](./app/src/main/java/cn/zhujuedepangbai/app/ui/NarratorType.kt) | A2 排版令牌：宋体标题/正文与系统无衬线时间标签 |
| [OnboardingActivity.kt](./app/src/main/java/cn/zhujuedepangbai/app/OnboardingActivity.kt) | 新手引导：绑声纹 → 后台保活提示 → 选体裁 → 生成「绑定过程」首章 |
| [Paragraphs.kt](./app/src/main/java/cn/zhujuedepangbai/app/Paragraphs.kt) | 正文自然段补齐 |
| [RecordingActivity.kt](./app/src/main/java/cn/zhujuedepangbai/app/RecordingActivity.kt) | 记录页：授权、开始/暂停、手记、未定稿恢复、原音保留开关与素材列表 |
| [SettingsActivity.kt](./app/src/main/java/cn/zhujuedepangbai/app/SettingsActivity.kt) | 生成 API 设置：服务商预设、Base URL / Key / 模型名、保存与连接测试；引导来源气泡引导返回 |
| [ApiProviders.kt](./app/src/main/java/cn/zhujuedepangbai/app/ApiProviders.kt) | 六家生成 API 服务商预设与自定义端点 |
| [AskActivity.kt](./app/src/main/java/cn/zhujuedepangbai/app/AskActivity.kt) | 素材问答：按日期检索、回答与出处、可取消 |
| [ApiSettings.kt](./app/src/main/java/cn/zhujuedepangbai/app/ApiSettings.kt) | API 配置存储，Key 使用 Android Keystore AES/GCM 加密 |
| [app/src/main/java/.../inference](./app/src/main/java/cn/zhujuedepangbai/app/inference) | OpenAI 兼容客户端（SSE、结构化降级、模型列表，纯 JVM） |
| [RecordingStore.kt](./app/src/main/java/cn/zhujuedepangbai/app/RecordingStore.kt) | SQLite 存储：录音会话（可含原音路径）、转写定稿、临时 draft 与手记 |
| [RecordingPolicy.kt](./app/src/main/java/cn/zhujuedepangbai/app/RecordingPolicy.kt) | 录音策略：50 MB 存储阈值与「保留原音」偏好键 |
| [ChapterPolicy.kt](./app/src/main/java/cn/zhujuedepangbai/app/ChapterPolicy.kt) | 成章判定：转折词识别与进展去重键 |
| [ChapterQueue.kt](./app/src/main/java/cn/zhujuedepangbai/app/ChapterQueue.kt) | 本地章节队列：pending/failed → 云端生成 → done，失败保留重试 |
| [ChapterLibrary.kt](./app/src/main/java/cn/zhujuedepangbai/app/ChapterLibrary.kt) | 已生成章节的阅读数据源 |
| [StylePreset.kt](./app/src/main/java/cn/zhujuedepangbai/app/StylePreset.kt) | 七个写作方向：题材、口吻、样章与叙事约束 |
| [StyleSettings.kt](./app/src/main/java/cn/zhujuedepangbai/app/StyleSettings.kt) | 默认风格预设的存储 |
| [Story.kt](./app/src/main/java/cn/zhujuedepangbai/app/Story.kt) | 章节数据模型、JSON 解析与事件日期文案 |
| [StoryLibrary.kt](./app/src/main/java/cn/zhujuedepangbai/app/StoryLibrary.kt) | 阅读数据源，读取 debug assets 的合成素材 |
| [ReadingSession.kt](./app/src/main/java/cn/zhujuedepangbai/app/ReadingSession.kt) | 初始篇章选择（未读优先 / 恢复上次位置）与时间轴文案 |
| [ReadingProgress.kt](./app/src/main/java/cn/zhujuedepangbai/app/ReadingProgress.kt) | 阅读位置与已读集合的 SharedPreferences 持久化 |
| [app/src/main/res](./app/src/main/res) | 中文文案、图标、明暗配色和主题 |
| [app/src/debug/assets/library.json](./app/src/debug/assets/library.json) | 四篇合成章节（补写旧事 / 回信 / 收音机 / 读书会），仅 debug，需 `fixtures` 启动参数 |
| [app/src/debug/java](./app/src/debug/java) | S2 真机探针：仅 `ProbeActivity.kt`；录音服务、识别与生成客户端均已迁入 main |
| [app/src/debug/AndroidManifest.xml](./app/src/debug/AndroidManifest.xml) | 仅声明 ProbeActivity 与 debug 明文网络配置；录音/网络等权限已迁入 main |
| [app/src/main/java/.../capture](./app/src/main/java/cn/zhujuedepangbai/app/capture) | 麦克风前台服务（16kHz 单声道 PCM16），定稿与临时结果写库 |
| [app/src/main/java/.../asr](./app/src/main/java/cn/zhujuedepangbai/app/asr) | sherpa-onnx 流式中文识别（全部变体） |
| [app/src/debug/res/xml/probe_network_security.xml](./app/src/debug/res/xml/probe_network_security.xml) | 仅 debug 放宽 base 明文，支持局域网 http 端点 |
| [app/src/test/java](./app/src/test/java) | JUnit 4 本机测试，核对素材原文、来源 ID 和起止时间（3 项） |
| [app/src/test/resources/scenarios](./app/src/test/resources/scenarios) | 合成的《回信》三日记录、同日收音机事件、读书会明确约定及空记录。仅供测试，使用带时区的事件时间 |
| [app/src/testDebug/java](./app/src/testDebug/java) | 生成客户端单测（49 项，纯 `java.net.ServerSocket` 手写 SSE 桩，零第三方测试依赖）、章节解析（6 项）、阅读会话（7 项）与存储策略（2 项）单测；仓库内无任何二进制桩 |
| [androidTest](./app/src/androidTest/java) | AndroidJUnit4 + UiAutomator 2.3.0：空页文案检查，以及事件流水线设备测试（普通讨论不入队、回复入队、跨天范围、同日第二篇、手动去重、重要标记、拆分/合并、版本改写、删除级联、说话人标注；中断恢复、自动重试上限与单轮排空；独立测试库） |
| [scripts](./scripts) | `prepare-asr.ps1` 模型导入、`s2_api.py` 云端冒烟与离线验收辅助 |

## 迁移待办（S4 更新）

- 录音、前台服务、通知、网络权限已迁入 main，`CaptureService` 声明在 main manifest（`exported=false`）。
- `ProbeActivity` 仍为 debug-only 且 `exported=true`（adb 显式拉起需要），迁入 main 或删除探针时收紧。
- 探针的 API Key 仍明文存于 debug 应用的 SharedPreferences（`probe-api`）；生成能力迁入 main 时须换成 Android Keystore 加密存储，并同步收紧网络明文配置。

## 许可证

本仓库未附 LICENSE，默认保留所有权利。欢迎交流、提 issue 与反馈；如需复用、修改或再分发，请先联系作者。















