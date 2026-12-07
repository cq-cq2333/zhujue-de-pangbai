"""Smoke-test the narrator cloud OpenAI-compatible API and assist offline acceptance.

Replaces the retired local-generation smoke script. Credentials come from
environment variables or an interactive hidden prompt, never from argv defaults,
repository files, logs, or reports. Only the Python standard library is used.

Since 1.2.0 the script also discovers models from the endpoint's /models URL
(derived from the same normalization as the chat endpoint): --list-models only
prints the available model IDs and exits; when no model name is given explicitly
(neither --model, NARRATOR_API_MODEL nor the interactive prompt), the first
server-ordered model is selected automatically. Reports record model_discovered
and model_used while staying sanitized (no API key, no model-generated text).
"""

import argparse
from contextlib import contextmanager
from dataclasses import dataclass, field, replace
from datetime import datetime, timezone
import getpass
import http.client
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import time
from urllib.parse import urlsplit, urlunsplit


VERSION = "1.3.0"
APP = "cn.zhujuedepangbai.app"
ASR_FILES = [
    "encoder-epoch-99-avg-1.int8.onnx",
    "decoder-epoch-99-avg-1.onnx",
    "joiner-epoch-99-avg-1.int8.onnx",
    "tokens.txt",
]
CONNECT_TIMEOUT = 10
READ_TIMEOUT = 120
DEFAULT_MAX_TOKENS = 4096
MODES = ("json_schema", "json_object", "off")
WRONG_KEY = "sk-invalid-smoke-probe-not-a-real-key"

# Synthetic acceptance material copied from the public fixture
# app/src/test/resources/scenarios/reply-and-radio.xml (fictional, no privacy).
SYNTHETIC_SOURCES = [
    {"id": "src-001", "text": "我想投那份工作。"},
    {"id": "src-002", "text": "晚饭时又聊起那份工作，我还在琢磨简历里的项目怎么写。"},
    {"id": "src-003", "text": "对方回信了，原话是「想约你下周聊聊」。"},
    {"id": "src-004", "text": "旧收音机终于修好了。旋钮一转，晚间新闻就响了。"},
]
# Shared with the probe-side ApiGeneration.request() contract: answer 300 /
# title 24 / excerpt 80 / body 800 characters.
FIELD_LIMITS = {
    "answer": {"answer": 300},
    "chapter": {"title": 24, "excerpt": 80, "body": 800},
}


@dataclass
class Config:
    base_url: str
    model: str
    api_key: str = field(repr=False)


def load_config(model_override: str | None = None) -> Config:
    base = (os.environ.get("NARRATOR_API_BASE") or "").strip()
    model = ((model_override or "").strip()
             or (os.environ.get("NARRATOR_API_MODEL") or "").strip())
    key = os.environ.get("NARRATOR_API_KEY") or ""
    if not base:
        raise RuntimeError("请先设置环境变量 NARRATOR_API_BASE（OpenAI 兼容端点），再运行 smoke。")
    if not model and sys.stdin.isatty():
        # 直接回车留空则进入自动发现；显式输入的模型名不会被改写。
        # Windows 下 NUL 设备的 isatty() 会误报 True，EOF 时同样落入自动发现。
        try:
            model = input("请输入模型名（直接回车则自动选择端点首个可用模型）: ").strip()
        except EOFError:
            model = ""
    if not key:
        # The key travels over a hidden prompt / stdin, never in argv or a file.
        key = getpass.getpass("请输入 API Key（输入不回显）: ").strip()
    if not key:
        raise RuntimeError("API Key 为空，已中止。")
    return Config(base, model, key)


def endpoint(base: str) -> str:
    """Normalize the base URL exactly like the probe-side ApiGeneration.chatUrl().

    1. Strip every trailing '/' from the path.
    2. Path already ends with /chat/completions -> use it as is.
    3. Empty path (host and port only) -> append /v1/chat/completions.
    4. Any other path (version or vendor prefix) -> append only /chat/completions.
    The original query string is preserved at the end of the final URL.
    """
    parts = urlsplit(base.strip())
    path = parts.path.rstrip("/")
    suffix = "/chat/completions"
    if path.endswith(suffix):
        pass
    elif not path:
        path = "/v1" + suffix
    else:
        path += suffix
    return urlunsplit((parts.scheme, parts.netloc, path, parts.query, ""))


def models_endpoint(base: str) -> str:
    """Derive the model-list URL from endpoint() so both sides share one normalization.

    Take the chat endpoint, replace the trailing /chat/completions of the path
    with /models, and keep the original query at the end. Never appends /v1.
    """
    parts = urlsplit(endpoint(base))
    suffix = "/chat/completions"
    path = parts.path[: -len(suffix)] + "/models"
    return urlunsplit((parts.scheme, parts.netloc, path, parts.query, ""))


def adb_program() -> str:
    if shutil.which("adb"):
        return shutil.which("adb")
    sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    if not sdk and os.name == "nt":
        sdk = Path(os.environ["LOCALAPPDATA"]) / "Android" / "Sdk"
    if sdk:
        return str(Path(sdk) / "platform-tools" / ("adb.exe" if os.name == "nt" else "adb"))
    return "adb"


class Device:
    def __init__(self, executable: str, serial: str | None):
        self.command = [executable] + (["-s", serial] if serial else [])

    def adb(self, *args, data=None) -> str:
        return subprocess.run(self.command + list(args), input=data, stdout=subprocess.PIPE,
                              check=True).stdout.decode("utf-8", "replace").strip()

    def shell(self, command: str, data=None) -> str:
        return self.adb("shell", "-T", command, data=data)


def network_state(device: Device) -> dict:
    # Keep identifiers such as SSIDs, carrier names, and IP addresses out of reports.
    return {
        "airplane_mode": device.shell("settings get global airplane_mode_on"),
        "wifi": device.shell("cmd wifi status | head -n 1"),
        "active_default_network": device.shell(
            "dumpsys connectivity | grep -i -m 1 'Active default network:' || true"),
    }


def require_offline(state: dict) -> None:
    if state["airplane_mode"] != "1" or "disabled" not in state["wifi"].lower():
        raise RuntimeError("离线验收要求设备处于飞行模式且 Wi-Fi 已关闭；"
                           "请人工在设备上设置后重试（本脚本不会切换设备网络）。")
    active = state["active_default_network"].lower()
    if active and "none" not in active and "null" not in active:
        raise RuntimeError("设备仍存在活动的默认网络，无法进行离线验收。")


def collect_device(device: Device) -> dict:
    info = {
        "model": device.shell("getprop ro.product.model"),
        "android": device.shell("getprop ro.build.version.release"),
        "api_level": device.shell("getprop ro.build.version.sdk"),
        "abi": device.shell("getprop ro.product.cpu.abi"),
        "network": network_state(device),
    }
    packages = device.shell(f"pm list packages {APP}")
    info["app_installed"] = f"package:{APP}" in packages.splitlines()
    info["asr_files"] = asr_files(device) if info["app_installed"] else {
        "error": "应用未安装，无法通过 run-as 检查 files/asr。"}
    return info


def asr_files(device: Device) -> dict:
    listing = " ".join(ASR_FILES)
    try:
        output = device.shell(
            f"run-as {APP} sh -c 'cd files/asr 2>/dev/null || exit 3; "
            f"for f in {listing}; do "
            "if [ -f \"$f\" ]; then wc -c <\"$f\"; else echo missing; fi; done'")
    except subprocess.CalledProcessError as error:
        return {"error": f"run-as 失败（应用需为 debuggable 且已安装）：退出码 {error.returncode}"}
    values = output.split()
    if len(values) != len(ASR_FILES):
        return {"error": "files/asr 检查输出不完整，请人工核对。", "raw_lines": len(values)}
    result = {}
    for name, value in zip(ASR_FILES, values):
        result[name] = {"exists": value != "missing",
                        "bytes": int(value) if value.isdigit() else None}
    return result


class ApiError(RuntimeError):
    def __init__(self, code: int, category: str, body: str = ""):
        super().__init__(f"HTTP {code}：{category}")
        self.code = code
        self.category = category
        # Kept for the response_format downgrade decision only; never logged or reported.
        self.body = body


class InvalidSources(RuntimeError):
    """来源校验失败：与 finish_reason 无关，永远属于「生成结果无效」，不得归为截断（口径 6）。"""


def classify(code: int, body: str) -> ApiError:
    if code in (401, 403):
        return ApiError(code, "API Key 无效或无权限", body)
    if code == 429:
        return ApiError(code, "触发限流，请稍后重试", body)
    return ApiError(code, "服务端返回错误", body)


@contextmanager
def open_chat(config: Config, payload: dict):
    """Yield (connection, response). Connect timeout 10s, read timeout 120s.

    Uses the default opener so corporate proxies from the environment apply;
    the retired local script deliberately bypassed proxies, the cloud must not.
    """
    url = urlsplit(endpoint(config.base_url))
    if url.scheme not in ("http", "https") or not url.hostname:
        raise RuntimeError("NARRATOR_API_BASE 必须是 http(s) URL。")
    connection_cls = http.client.HTTPSConnection if url.scheme == "https" else http.client.HTTPConnection
    conn = connection_cls(url.hostname, url.port, timeout=CONNECT_TIMEOUT)
    body = json.dumps(payload, ensure_ascii=False).encode("utf-8")
    try:
        conn.connect()
        # The status line and headers belong to the read phase, not the 10s
        # connect phase; switch before getresponse() to honor the docstring.
        if conn.sock is not None:
            conn.sock.settimeout(READ_TIMEOUT)
        conn.request("POST", url.path + (("?" + url.query) if url.query else ""),
                     body=body, headers={
            "Authorization": "Bearer " + config.api_key,
            "Content-Type": "application/json",
            "Accept": "text/event-stream",
        })
        response = conn.getresponse()
        if response.status != 200:
            detail = response.read(2048).decode("utf-8", "replace")
            raise classify(response.status, detail)
        yield conn, response
    finally:
        conn.close()


def fetch_models(config: Config) -> list[str]:
    """GET 模型列表：保持服务端顺序、去重，忽略缺失或非字符串 id 的项。

    错误映射与客户端一致（中文文案，绝不含 Key）：401/403 鉴权失败；
    404、缺 data 或 data 为空 → 提示手动填写模型名；非 JSON 与网络异常各有明确文案。
    """
    url = urlsplit(models_endpoint(config.base_url))
    if url.scheme not in ("http", "https") or not url.hostname:
        raise RuntimeError("NARRATOR_API_BASE 必须是 http(s) URL。")
    connection_cls = http.client.HTTPSConnection if url.scheme == "https" else http.client.HTTPConnection
    conn = connection_cls(url.hostname, url.port, timeout=CONNECT_TIMEOUT)
    try:
        conn.connect()
        if conn.sock is not None:
            conn.sock.settimeout(READ_TIMEOUT)
        conn.request("GET", url.path + (("?" + url.query) if url.query else ""), headers={
            "Authorization": "Bearer " + config.api_key,
            "Accept": "application/json",
        })
        response = conn.getresponse()
        status = response.status
        raw = response.read()
    except (OSError, http.client.HTTPException) as error:
        # 只记错误类别，不记响应正文，更不记 Key。
        raise RuntimeError("无法获取模型列表（网络不可达、超时或连接被拒绝，"
                           f"{type(error).__name__}），请检查网络与 Base URL。") from None
    finally:
        conn.close()
    if status in (401, 403):
        raise RuntimeError(f"HTTP {status}：API Key 无效或无权限")
    if status == 404:
        raise RuntimeError("该端点未提供可用模型列表，请手动填写模型名。")
    if status != 200:
        raise classify(status, "")
    try:
        payload = json.loads(raw.decode("utf-8"))
    except (ValueError, UnicodeDecodeError):
        raise RuntimeError("模型列表响应不是有效 JSON，无法解析。") from None
    empty_message = "该端点未提供可用模型列表，请手动填写模型名。"
    data = payload.get("data") if isinstance(payload, dict) else None
    if not isinstance(data, list) or not data:
        raise RuntimeError(empty_message)
    models: list[str] = []
    seen: set[str] = set()
    for item in data:
        model_id = item.get("id") if isinstance(item, dict) else None
        if isinstance(model_id, str) and model_id and model_id not in seen:
            seen.add(model_id)
            models.append(model_id)
    if not models:
        raise RuntimeError(empty_message)
    return models


def resolve_model(config: Config) -> tuple[Config, bool]:
    """未显式提供模型名时自动发现并选服务端顺序第一项；显式模型名保持不变。"""
    if config.model:
        return config, False
    try:
        models = fetch_models(config)
    except RuntimeError as error:
        raise RuntimeError(f"{error}可改用 --model 手动指定模型名后重试。") from None
    return replace(config, model=models[0]), True


def deltas(response, stats: dict | None = None):
    """Parse SSE: tolerate 'data:' with/without space and leading/trailing whitespace,
    ignore blanks and ':' heartbeats.

    Malformed packets are skipped and counted in stats['malformed'] so one bad
    line cannot abort the whole smoke round with KeyError/IndexError.

    收到 [DONE] 只置 stats['done'] 标志并 break，不在此处判定终止；
    统一终止口径由上层 stream_generate 处理（口径 1/7）。
    """
    for raw in response:
        line = raw.strip()
        if not line or line.startswith(b":"):
            continue
        if not line.startswith(b"data:"):
            continue
        packet = line[5:].strip()
        if packet == b"[DONE]":
            if stats is not None:
                stats["done"] = True
            break
        try:
            choice = json.loads(packet)["choices"][0]
        except (ValueError, KeyError, IndexError, TypeError):
            if stats is not None:
                stats["malformed"] = stats.get("malformed", 0) + 1
            continue
        finish = choice.get("finish_reason")
        yield choice.get("delta", {}).get("content") or "", finish


def extract_json(text: str) -> dict:
    """Strip Markdown fences and surrounding noise, take the first balanced object."""
    cleaned = text.strip()
    if cleaned.startswith("```"):
        cleaned = cleaned.split("\n", 1)[-1]
        if cleaned.rstrip().endswith("```"):
            cleaned = cleaned.rstrip()[:-3]
    start = cleaned.find("{")
    if start < 0:
        raise ValueError("生成结果无效：未找到 JSON 对象。")
    depth = 0
    in_string = False
    escaped = False
    for index in range(start, len(cleaned)):
        char = cleaned[index]
        if in_string:
            if escaped:
                escaped = False
            elif char == "\\":
                escaped = True
            elif char == '"':
                in_string = False
            continue
        if char == '"':
            in_string = True
        elif char == "{":
            depth += 1
        elif char == "}":
            depth -= 1
            if depth == 0:
                try:
                    return json.loads(cleaned[start : index + 1])
                except ValueError:
                    raise ValueError("生成结果无效：JSON 解析失败。") from None
    raise ValueError("生成结果无效：JSON 不完整（花括号未闭合）。")


def system_prompt(kind: str, ids: list[str]) -> str:
    fields = FIELD_LIMITS[kind]
    shape = "、".join(f"{name}（字符串，非空，不超过 {limit} 字）"
                     for name, limit in fields.items())
    return (
        "你是中文写作助手。只输出一个 JSON 对象，不要输出任何其他文字或 Markdown 围栏。"
        f"字段：{shape}、sources（字符串数组，非空、不重复）。"
        f"sources 只能取自输入素材的 id：{json.dumps(ids, ensure_ascii=False)}。"
        "answer 用一句中文直接回答问题；title 是有画面感的短标题，excerpt 是一句摘录，"
        "body 是简短正文。所有字段使用中文。"
    )


def build_payload(config: Config, kind: str, task: str, mode: str, max_tokens: int) -> dict:
    ids = [item["id"] for item in SYNTHETIC_SOURCES]
    user = {"sources": SYNTHETIC_SOURCES, ("question" if kind == "answer" else "instruction"): task}
    payload = {
        "model": config.model,
        "messages": [
            {"role": "system", "content": system_prompt(kind, ids)},
            {"role": "user", "content": json.dumps(user, ensure_ascii=False)},
        ],
        "stream": True,
        "temperature": 0.2,
        "max_tokens": max_tokens,
    }
    if mode == "json_object":
        payload["response_format"] = {"type": "json_object"}
    elif mode == "json_schema":
        properties = {name: {"type": "string", "minLength": 1, "maxLength": limit}
                      for name, limit in FIELD_LIMITS[kind].items()}
        properties["sources"] = {"type": "array", "minItems": 1, "uniqueItems": True,
                                 "items": {"type": "string", "enum": ids}}
        payload["response_format"] = {"type": "json_schema", "json_schema": {
            "name": "result", "strict": True,
            "schema": {"type": "object", "properties": properties,
                       "required": list(properties), "additionalProperties": False}}}
    return payload


def validate_result(result: dict, kind: str) -> None:
    ids = {item["id"] for item in SYNTHETIC_SOURCES}
    for name in FIELD_LIMITS[kind]:
        value = result.get(name)
        if not isinstance(value, str) or not value.strip():
            raise RuntimeError(f"生成结果无效：字段 {name} 缺失或为空。")
    sources = result.get("sources")
    if (not isinstance(sources, list) or not sources
            or any(not isinstance(item, str) for item in sources)
            or len(set(sources)) != len(sources) or not set(sources) <= ids):
        raise InvalidSources("生成结果无效：来源校验未通过。")


def stream_generate(config: Config, kind: str, task: str, mode: str, max_tokens: int) -> dict:
    """One streaming generation with response_format downgrade on 400."""
    chain = MODES[MODES.index(mode):]
    attempts = []
    last_error: ApiError | None = None
    for current in chain:
        payload = build_payload(config, kind, task, current, max_tokens)
        start = time.perf_counter()
        chunks: list[str] = []
        first = None
        reason = None
        stats: dict = {}
        try:
            with open_chat(config, payload) as (_conn, response):
                for text, finish in deltas(response, stats):
                    if text:
                        if first is None:
                            first = time.perf_counter() - start
                        chunks.append(text)
                    if finish:
                        reason = finish
        except ApiError as error:
            if error.code == 400 and current != "off" and "response_format" in error.body:
                attempts.append({"mode": current, "http": 400, "downgraded": True})
                last_error = error
                continue
            raise
        elapsed = time.perf_counter() - start
        done = stats.get("done", False)
        # 统一流终止判定（与探针侧 ApiGeneration.readStream() 完全一致）。
        # 未收到 [DONE] 时才依据 finish_reason 判定中断或服务端终止（口径 2/4/5）。
        if reason != "length" and not done:
            if reason is None:
                raise RuntimeError("生成中断，请重试。")
            if reason != "stop":
                raise RuntimeError(f"服务端终止了生成（finish_reason={reason}），请重试。")
        # 接受终止后仍照常解析与校验（口径 8）。
        # length 仅当结构化字段完整时接受，否则截断；来源校验失败属结果无效而非截断（口径 3/6）。
        if reason == "length":
            try:
                if not chunks:
                    raise ValueError("empty")
                result = extract_json("".join(chunks))
                validate_result(result, kind)
            except InvalidSources:
                raise
            except (ValueError, RuntimeError):
                raise RuntimeError("输出被截断，请重试或调高上限。") from None
        else:
            if not chunks:
                raise RuntimeError("生成结果无效：未返回任何内容。")
            result = extract_json("".join(chunks))
            validate_result(result, kind)
        # Log discipline: keep the pass/fail verdict and sanitized metrics only,
        # never the model-generated body text in stdout, --out files, or errors.
        return {
            "ok": True,
            "mode_requested": mode,
            "mode_used": current,
            "downgrade_attempts": attempts,
            "finish_reason": reason,
            "first_content_s": round(first, 3) if first is not None else None,
            "total_s": round(elapsed, 3),
            "chunks": len(chunks),
            "streamed_in_multiple_chunks": len(chunks) >= 2,
            "malformed_packets_skipped": stats.get("malformed", 0),
            "fields_present": sorted(name for name in FIELD_LIMITS[kind]
                                     if isinstance(result.get(name), str) and result[name].strip()),
            "field_lengths": {name: len(result[name]) for name in FIELD_LIMITS[kind]},
            "sources_valid": True,
        }
    raise RuntimeError(f"response_format 降级链耗尽仍失败：{last_error}")


def smoke_cancel(config: Config, max_tokens: int) -> dict:
    payload = build_payload(config, "chapter", "请写一篇不少于八百字的中文长文，细节尽量丰富。",
                            "json_object", max_tokens)
    start = time.perf_counter()
    saw_content = False
    close_seconds = None
    with open_chat(config, payload) as (conn, response):
        for text, _finish in deltas(response):
            if text:
                saw_content = True
                break
        close_start = time.perf_counter()
        # conn.close() alone leaves an unfinished response open; close both explicitly.
        response.close()
        conn.close()
        close_seconds = time.perf_counter() - close_start
        closed = response.isclosed() and conn.sock is None
    if not saw_content:
        raise RuntimeError("取消探针未观察到任何生成内容。")
    if not closed:
        raise RuntimeError("取消后连接未确认关闭。")
    return {"ok": True, "observed_content": True, "connection_closed": closed,
            "cancel_to_close_s": round(close_seconds, 3),
            "request_to_cancel_s": round(time.perf_counter() - start, 3)}


def smoke_wrong_key(config: Config) -> dict:
    bad = replace(config, api_key=WRONG_KEY)
    payload = {"model": config.model, "stream": False, "max_tokens": 1,
               "messages": [{"role": "user", "content": "ping"}]}
    try:
        with open_chat(bad, payload):
            raise RuntimeError("错误分支失败：故意错误的 Key 竟被接受（返回 200）。")
    except ApiError as error:
        if error.code not in (401, 403):
            raise RuntimeError(f"错误分支失败：期望 401/403，实际 HTTP {error.code}。") from None
        return {"ok": True, "http": error.code, "recognized_as": error.category}


def device_best_effort(device: Device) -> dict | None:
    try:
        return collect_device(device)
    except (OSError, subprocess.CalledProcessError) as error:
        return {"unavailable": True, "reason": f"adb 查询失败：{error}"}


def manual_followups() -> list[str]:
    return [
        "设备侧离线降级（录音/转写/阅读可用、成章问答明示不可用原因）需在探针界面人工核对。",
        "设备侧真实云端成章与问答体验（首字延迟、引用展示）需在探针界面人工核对。",
    ]


def base_report(command: str, config: Config | None = None,
                model_discovered: bool = False) -> dict:
    report = {
        "script": "s2_api.py",
        "version": VERSION,
        "command": command,
        "timestamp": datetime.now(timezone.utc).astimezone().isoformat(timespec="seconds"),
        "data_boundary": "主机侧实测与设备侧待人工核对严格分开；主机网络与设备网络相互独立。",
    }
    if config is not None:
        report["api"] = {
            "provider_host": urlsplit(endpoint(config.base_url)).hostname,
            "model": config.model,
            "model_discovered": model_discovered,
            "model_used": config.model,
            "api_key_configured": True,
            "endpoint_path": urlsplit(endpoint(config.base_url)).path,
        }
    return report


def emit(report: dict, out: str | None) -> None:
    text = json.dumps(report, ensure_ascii=False, indent=2)
    if out:
        Path(out).write_text(text + "\n", encoding="utf-8")
        print(f"报告已写入 {out}")
    else:
        print(text)


def run_smoke(args) -> dict:
    config = load_config(getattr(args, "model", None))
    config, discovered = resolve_model(config)
    device = Device(args.adb, args.serial)
    report = base_report("smoke", config, discovered)
    report["device"] = device_best_effort(device)
    items: dict[str, dict] = {}
    failures: list[str] = []

    def record(name: str, action) -> None:
        try:
            items[name] = action()
        except (RuntimeError, OSError, ValueError) as error:
            items[name] = {"ok": False, "error": str(error)}
            failures.append(name)

    record("answer", lambda: stream_generate(
        config, "answer", "根据素材，旧收音机那边发生了什么？answer 用一句中文作答，sources 写素材编号。",
        args.structured_mode, args.max_tokens))
    record("chapter", lambda: stream_generate(
        config, "chapter", "根据这些素材写一个中文短篇：有画面感的短标题、一句摘录、简短正文，引用素材编号。",
        args.structured_mode, args.max_tokens))
    record("cancel", lambda: smoke_cancel(config, args.max_tokens))
    record("wrong_key", lambda: smoke_wrong_key(config))
    report["host_side_measured"] = items
    report["device_side_pending_manual"] = {
        "note": "本冒烟只证明主机侧协议可用，不代表设备侧体验；以下项目需在探针界面人工核对。",
        "items": manual_followups(),
    }
    report["passed"] = not failures
    emit(report, args.out)
    if failures:
        sys.exit("冒烟失败项：" + "、".join(failures))
    return report


def run_offline(args) -> dict:
    device = Device(args.adb, args.serial)
    state = network_state(device)
    require_offline(state)
    report = base_report("offline")
    report["device"] = collect_device(device)
    report["host_side_measured"] = {
        "network_snapshot": state,
        "offline_precondition_met": True,
        "boundary_note": "本脚本运行在主机侧，主机网络与设备网络独立，"
                         "因此不能证明设备侧生成被拒绝；此处仅证明设备离线前提成立。",
    }
    report["device_side_pending_manual"] = {
        "note": "设备侧离线降级（录音/转写/阅读可用、成章问答明示不可用原因）需在探针界面人工核对。",
        "checklist": [
            {"item": "离线仍可录音", "status": "pending_manual_verification"},
            {"item": "离线仍可本地转写（sherpa-onnx）", "status": "pending_manual_verification"},
            {"item": "离线仍可保存素材", "status": "pending_manual_verification"},
            {"item": "离线仍可阅读已生成章节", "status": "pending_manual_verification"},
            {"item": "离线时成章/问答被拒绝并明示不可用原因", "status": "pending_manual_verification"},
        ],
    }
    emit(report, args.out)
    return report


def run_device_state(args) -> dict:
    device = Device(args.adb, args.serial)
    report = base_report("device-state")
    report["device"] = collect_device(device)
    report["device_side_pending_manual"] = {"items": manual_followups()}
    emit(report, args.out)
    return report


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--adb", default=adb_program(), help="adb 可执行文件绝对路径。")
    parser.add_argument("--serial", help="多设备时指定 adb 序列号。")
    parser.add_argument("--model", default=argparse.SUPPRESS,
                        help="显式指定模型名（优先于 NARRATOR_API_MODEL；皆空时自动选择端点首个可用模型）。")
    parser.add_argument("--list-models", action="store_true", default=argparse.SUPPRESS,
                        help="只列出端点可用模型 ID 后退出（不打印 Key、不打印任何模型正文）。")
    sub = parser.add_subparsers(dest="command", required=True)

    smoke = sub.add_parser("smoke", help="对云端 OpenAI 兼容端点做协议冒烟（问答/成章/取消/错误分支）。")
    smoke.add_argument("--max-tokens", type=int, default=DEFAULT_MAX_TOKENS)
    smoke.add_argument("--structured-mode", choices=MODES, default="json_object",
                       help="response_format 起始模式，遇 400 提及 response_format 时逐级降级。")
    smoke.add_argument("--out", help="报告输出文件路径（默认打印到 stdout；请勿指向仓库内）。")
    smoke.set_defaults(handler=run_smoke)

    offline = sub.add_parser("offline", help="离线降级验收辅助：强校验设备离线并输出人工核对清单。")
    offline.add_argument("--out", help="报告输出文件路径（默认打印到 stdout；请勿指向仓库内路径）。")
    offline.set_defaults(handler=run_offline)

    state = sub.add_parser("device-state", help="只读采集设备型号/系统/ABI/网络/应用与 ASR 模型状态。")
    state.add_argument("--out", help="报告输出文件路径（默认打印到 stdout；请勿指向仓库内路径）。")
    state.set_defaults(handler=run_device_state)

    # Also accept --adb/--serial after the subcommand. SUPPRESS keeps the
    # top-level values intact when the flags are not repeated here.
    for child in (smoke, offline, state):
        child.add_argument("--adb", default=argparse.SUPPRESS,
                           help="adb 可执行文件绝对路径（也可放在子命令之前）。")
        child.add_argument("--serial", default=argparse.SUPPRESS,
                           help="多设备时指定 adb 序列号（也可放在子命令之前）。")
        child.add_argument("--model", default=argparse.SUPPRESS,
                           help="显式指定模型名（也可放在子命令之前；皆空时自动选择端点首个可用模型）。")
        child.add_argument("--list-models", action="store_true", default=argparse.SUPPRESS,
                           help="只列出端点可用模型 ID 后退出（也可放在子命令之前）。")

    args = parser.parse_args()
    if getattr(args, "list_models", False):
        # 只打印模型 ID 列表：不生成报告、不打印 Key、不打印任何模型正文。
        config = load_config(getattr(args, "model", None))
        for model_id in fetch_models(config):
            print(model_id)
        return
    args.handler(args)


if __name__ == "__main__":
    try:
        main()
    except (OSError, RuntimeError, ValueError, subprocess.CalledProcessError) as error:
        sys.exit(str(error))