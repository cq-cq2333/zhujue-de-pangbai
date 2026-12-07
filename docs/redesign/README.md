# 界面改版：方案 A2（对页旁白 + 朱砂/黛青）

设计口径来自 [nextlevelbuilder/ui-ux-pro-max-skill](https://github.com/nextlevelbuilder/ui-ux-pro-max-skill) 的本地检索：

```bash
python scripts/search.py "personal diary storytelling reading app" \
  --design-system -p "主角的旁白" --variance 6 --motion 3 --density 3
```

检索给出 `Scroll-Triggered Storytelling` 叙事模式、暖纸色 + 衬线排版、Spacious 间距档与 Subtle 动效。中文把英文衬线族落成宋体（`FontFamily.Serif`），软阴影不采纳，保持纸墨质感。

## 实施状态（2026-12-07）

- 首页与章节详情已按 A2 落地（`implemented-home.png` / `implemented-detail.png`，小米 10 真机）。
- 记录页、设置页、问问页仍为旧样式，统一 A2 是下一步。
- C / D / E 三版挂起，文件保留作备选。

## 选定方向

**A · 对页旁白**：轴线居中，日期压在轴上；标题与摘句分列两侧，逐行左右交错；保留 PRODUCT R1 的「左右交错」，摘句就是首页片段。方案 B（书脊目录）作为备选保留在 `after-b-home.png`，需要改 R1 口径，暂不采用。

## v2 相对 v1 的改动

1. **朱砂印章编号**：每篇一个 20dp 朱砂描边印章（01–04），替换原来的「第 01 篇」纯文字。
2. **月份分隔**：时间轴开头加「十一月」朱砂小标与两侧细线，作为月份锚点。
3. **彩色未读**：朱砂点 + 淡朱砂胶囊「未读」，替换裸文字。
4. **录音主按钮**：底部栏左侧改为 52dp 朱砂圆形按钮（白色线性麦克风），问问/设置为 24dp 线性图标。
5. **轴心与「现在」**：节点改为墨环 + 朱砂芯；「现在」用朱砂点与朱砂字，轴尾留白后接一行灰字提示。
6. **详情页**：朱砂短标（6×78px）压日期；出处用黛青书图标与「取材自 N 条记录」；正文首行缩进两字；页脚改为淡黛青胶囊「点开核对 N 条原始记录」。
7. **记录页**：状态面板加朱砂左轨与波形；主按钮改朱砂（暂停）；「保留原音」开关；未定稿/最近素材加线性图标与说话人标签。
8. **图标统一**：24dp 线性图标，1.8–2.4dp 描边、圆角端点；使用麦克风、对话气泡、滑杆、书、日历、铅笔、暂停、波形，不用 emoji。

## 对照图

- `compare-current-v2.png`：现状 vs A2。
- `option-a2-screens.png`：A2 的首页 / 详情 / 记录。
- `compare-directions.png` 与 `after-b-home.png`：早期 A/B 方向，保留作历史。

## 花叔 Design 三方向（2026-12-07，备选）

按 [alchaincyf/huashu-design](https://github.com/alchaincyf/huashu-design) 的「三方向门」再做三版。花叔的 SKILL 明确把「暖奶油底 + 高反差衬线 + 陶土色 + 01/02/03 编号」列为 AI 默认审美，A2 正好属于这一家；所以这三版刻意换家族，各自回答同一个问题：**这个 App 管的事，在现实里长什么样？**

| | C · 文丛 | D · 节气 | E · 录音机 |
| --- | --- | --- | --- |
| 定位 | 首页是一本文丛的目录，白纸黑字，钴蓝只标未读和「现在」 | 时间是一条有颜色的节气带，章节落在它们发生的那一天 | 首页是一台磁带机的面板，波形是签名物件，橙色只给正在录的那一段 |
| 参照 | 单读式文丛目录 / Pentagram 编辑设计 | 花叔风格库「中国传统色 · 节气色谱」 | Teenage Engineering / Halide 的硬件界面语言 |
| 结构 | 目录列表：日期、编号、标题、两行摘句、细分隔线 | 左侧节气色带（立冬→小雪），行高按真实日期定位 | 顶部波形，轨道式章节列表，底部硬件键 |
| 色彩 | 纸 `#F5F4EF` / 墨 `#141414` / 钴蓝 `#1F3A8A` / 灰 `#6C6C66` | 纸 `#F2EEE6` / 立冬 `#4A5D5A` / 小雪 `#8C9A9E` / 墨 `#22201C` | 底 `#0C0C0C` / 字 `#EDEDE6` / 信号橙 `#FF5A1F` / 灰 `#8C8C85` |
| 落地 | 最轻：列表 + 规则线，换主题与字号即可 | 中：需日期→节气换算（纯逻辑可测）与色带组件 | 重：深色主题、波形、录音态动效；也最适合夜间使用 |

三张方向板见 `huashu-directions.png`，单张为 `variant-c-editorial.png`、`variant-d-solar.png`、`variant-e-recorder.png`。

- **C** 借的是「目录」这个形态：一屏能看到全部篇目与摘句，时间顺序靠行序与日期。它最像出版物，也最容易在 Compose 里精确还原。
- **D** 把「时间」直接做成颜色与长度：11 月 20–29 日被映射到立冬→小雪的色带上，章节按真实日期落位，日期间隔就是留白。节气换算可以抽成纯逻辑单测。
- **E** 借「一台机器」：波形是签名物件，橙色只表达「正在录」，深色底适合睡前阅读。风险是它把产品气质从「小说」拉向「工具」，需要你判断。

当前状态：A2 保留为选中方向；C/D/E 待选。选定后再决定是否替换 A2 或做成主题切换。

## 设计令牌

颜色（对比度按纸色 `#F7F2E8`）：

| 令牌 | 值 | 用途 | 对比度 |
| --- | --- | --- | --- |
| paper | `#F7F2E8` | 页面底色 | — |
| surface | `#FFFCF6` | 面板/输入框 | — |
| ink | `#201A14` | 标题/正文 | 15.4:1 |
| secondary | `#685C4F` | 摘句/说明 | 5.8:1 |
| muted | `#7A6C5C` | 时间/序号 | 4.6:1 |
| rule | `#DFD2BE` | 分隔线/描边 | — |
| accent（朱砂） | `#963A2C` | 印章、未读、现在、录音 | 6.4:1 |
| accent-soft | `#F3E2DA` | 未读胶囊、录音中标签 | — |
| indigo（黛青） | `#375561` | 出处/次级信息 | 7.1:1 |

字号（sp / 行高）：display 28/38（字距 4）、title 19/27、body 16/28、excerpt 13/21、meta 11/16（字距 1）、label 10/14（字距 2）。
间距：4 / 8 / 12 / 16 / 24 / 32 / 48dp；页边距 24dp；时间轴行距 32–36dp；触控区不小于 48dp。
圆角：印章 10dp；面板 12dp；主按钮 14–18dp；底部栏无圆角、1dp 分隔线。
动效：标题 700ms 淡入+缩放；节点 240ms 淡入；「现在」脉冲 1200ms；遵循系统动画缩放。

## Compose 映射

- 新增 `ui/NarratorTheme.kt`：`Typography`（上表）与颜色语义令牌，替换各页面硬编码的 `TextStyle`/`Color`（对应技能里的「No hardcoded text style」）。
- 图标：`res/drawable/ic_mic.xml`、`ic_ask.xml`、`ic_settings.xml`、`ic_book.xml`、`ic_calendar.xml`、`ic_pencil.xml`、`ic_pause.xml`，24dp、1.8dp 描边；底部记录按钮用 `Box` + `CircleShape` 包 mic。
- 首页：`TimelineRow` 拆成「轴标 + 印章 + 标题块 + 摘句块」；摘句取 `Story.excerpt`，`maxLines = 2`、`TextOverflow.Ellipsis`；月份分隔用 `MonthDivider`。
- 未读：`accent-soft` 胶囊 + 4dp 朱砂点，不只用颜色区分，保留文字「未读」。
- 详情：首行缩进两字用 `TextStyle(textIndent = TextIndent(firstLine = 2.em))`，朱砂短标用 6×78dp 的 `Box`。
- 记录：状态面板左侧 4dp 朱砂轨 + 5 根波形动画柱；主按钮改用 `accent`。

## 待确认

1. 摘要显示 2 行（当前图）还是 3 行。
2. 详情页日期保留「年月日」，还是恢复「年月日 + 时分」。
3. 朱砂主按钮是否也用于「开始记录」，还是只在录音中显示朱砂。


