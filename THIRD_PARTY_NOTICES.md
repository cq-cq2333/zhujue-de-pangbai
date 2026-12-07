# 第三方组件与模型说明

本仓库包含以下第三方运行时与模型文件，使用与再分发时请遵守上游许可证。

| 组件 | 来源 | 许可证 |
| --- | --- | --- |
| sherpa-onnx 运行时 `2.0.3` AAR | https://github.com/k2-fsa/sherpa-onnx | Apache-2.0 |
| 中文流式 ASR 模型 `sherpa-onnx-streaming-zipformer-zh-14M-2023-02-23` | https://github.com/k2-fsa/sherpa-onnx/releases/tag/asr-models | Apache-2.0（上游模型页） |
| 中文声纹模型 `3dspeaker_speech_eres2net_base_sv_zh-cn_3dspeaker_16k.onnx` | https://github.com/modelscope/3D-Speaker 、sherpa-onnx speaker-recognition-models 发布页 | Apache-2.0（上游模型页） |

模型文件位于 `app/src/main/assets/models/`，只用于本机语音转写与声纹判定；首次启动由 `ModelInstaller` 复制到应用私有目录。

如上游模型页对特定模型另有许可或使用限制，以模型发布页为准。使用本项目生成的文字内容时，也请遵守你所用生成 API 服务商的条款。

## 字体与图标

界面使用 Android 系统字体；图标为本仓库内 `app/src/main/res/drawable/ic_*.xml` 的原始矢量图。
