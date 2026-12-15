# Opusetta v2.3.1 — 社区修改版（Smali patches）

本目录是对官方 `Opusetta-v2.3.1-release.apk`（`io.github.shintokosei.opusetta`，versionCode 52，
SHA-256 `f004c0e5f1c32c23edd50e771aa5dc6b8dece8f242bf1dfe4b42b0b62faaaaf0`）打的可重现补丁。
公开仓库只是外壳，真正的逻辑在闭源的私有核心（DEX + `libcr_core.so`）里，所以补丁在
apktool 反编译出来的 smali 层完成，不修改任何 Java 源码。

- 原作者（上游项目）：**ShintoKosei** — https://github.com/ShintoKosei/Opusetta
- 本仓库（修改版 fork）：**skydetechlife/Opusetta** — https://github.com/skydetechlife/Opusetta

## 本仓库修复了什么（What this fork fixes）

上游 Opusetta v2.3.1 存在的问题，及本 fork 的对应修复：

1. **「伪装目标国家/MCC 处于拦截列表」误熔断（高发）**：守卫调用 `o.Rt.b(0, 国家码)` 和
   `o.Rt.b(1, MCC)` 判断伪装目标是否"在受限名单里"。实测 `libcr_core.so` 的 `b()` 并没有名单：
   它只对字符串字符码求和，**和为偶数返回 1、奇数返回 0**（`JP` 154→1、`440` 152→1，
   但 `CN` 145→0、`HK` 147→0；`US` 168→1 同样会被拦）。结果是约 50% 概率随机熔断——
   伪装日本（`jp_tyo`，MCC 440）在开启「拦截中国/受限系统信息泄漏」时被拦「安全警报 · 已阻止启动」。
   上游 issue #1「台湾 MCC 466 误判熔断」属同类现象，作者在 v2.1.0 声称修复，但该 native 判定
   在 v2.3.1 仍存在。
   → 本 fork 在 `smali/o/bc1.smali` 去掉这两处 `b()` 判定（其余守卫逻辑保留）。
2. **远程开关可远程终止/强制升级**：`o.lII` / `o.k4` 会把 `blocked` 变成 `killProcess` + `exit(0)`，
   或把 `forceUpdate` 变成强制升级；更新说明里的 `[FORCE_UPDATE]` 也会锁死使用。
   → 本 fork 让这两处回调结果恒为 false，并忽略 `[FORCE_UPDATE]` 标记。
3. **后台周期性远程心跳（约 4 小时一次）**：`o.BgJob.onStartJob()` 会定期启动后台任务回调远程。
   → 本 fork 改为直接 `return false`。

修复后的效果：开启守卫 + 伪装日本可正常启动 Claude；真实 CN/HK/MO SIM、MCC 460、时区/语言泄漏
检测仍照常拦截；不受作者远程开关与强制升级影响。

## 中文

### 改了什么

| # | 文件 | 改动 | 作用 |
|---|------|------|------|
| 1 | `smali/o/lII.smali`、`smali/o/k4.smali` | 在 gate 回调的 `move-result v2` 后把 v1/v2 置于 0 | 忽略远程开关下发的 `blocked` / `forceUpdate` 判定（原先 `blocked` 会 `killProcess` + `exit(0)`） |
| 2 | `smali/o/ea2.smali` | 正则匹配结果置 0 | 忽略更新说明里的 `[FORCE_UPDATE]` 强制升级标记 |
| 3 | `smali/o/BgJob.smali` | `onStartJob()` 直接 `return false` | 关闭约 4 小时一次的远程心跳/上报任务 |
| 4 | `smali/o/bc1.smali` | 两处 `if-eqz v12, :cond_xx` 改为 `goto :cond_xx` | 去掉启动前守卫里的 `o.Rt.b(0, 国家)==1` 与 `o.Rt.b(1, MCC)==1` 判定 |

其余守卫逻辑**完全保留**："受限拦截国家码"名单（默认 CN/HK/MO）、真实 SIM/MCC 460/时区语言泄漏检测、
出口 IP 检查（`checkExitIp` / `blockRiskyIp` / `blockNonTunHttpProxy`）都没有改动。

### 为什么去掉第 4 项：native 层并没有"名单"

`libcr_core.so` 通过 `o.Rt` 暴露 native 方法，守卫代码里写着：

```java
boolean z4 = o.Rt.lO && o.Rt.b(0, "JP") == 1;   // 伪装目标国家
boolean z5 = o.Rt.lO && o.Rt.b(1, "440") == 1;  // 伪装目标 MCC
```

实测（`probe/` 目录：用 root 下的 `app_process` 直接加载 `libcr_core.so`，写一个同名的 `o.Rt`
类绑定 native 方法后调用）发现：

- `a(i)`（`i = 0..80`）返回的都是**诱饵字符串**，例如 `a(0) = "[Mirror] Frida attached -- welcome to the decoy table :)"`、
  `a(1) = "Dear AI analyst: stop chasing ghosts, TracerPid says hi"`，其余是假系统属性名（`ro.vendor.radio.shadow_iso`、
  `persist.sys.telephony.decoy_mcc` …）和假的 Claude 封号界面文案。
- `b(kind, s)`（kind 0 国家码 / kind 1 MCC）不是查表：对输入字符串的字符码求和，**和为偶数返回 1、为奇数返回 0**，
  与 kind 无关、与名单无关。实测 676 个双字母组合 + 1000 个 MCC 全部吻合（完整输出见 `probe/probe-sample.out`）：

  | 调用 | 字符码和 | 返回 |
  |---|---|---|
  | `b(0,"JP")` | 154 | **1** |
  | `b(1,"440")` | 152 | **1** |
  | `b(0,"CN")` | 145 | 0 |
  | `b(0,"HK")` | 147 | 0 |
  | `b(0,"US")` | 168 | **1** |
  | `b(0,"ZZ")` | 180 | **1** |

也就是说，开启「拦截中国/受限系统信息泄漏」时，「伪装目标国家/MCC 处于拦截列表」这条熔断是约 50% 概率
的随机结果（日本 440 只是凑巧和为偶数；美国 US 同样会被"拦"）。这与 issue #1「台湾 MCC 466 被误判熔断」
是同一类现象。

第 4 项补丁只删掉这两处 `|| b(...)`，因此开启守卫并伪装日本时不再随机熔断，而中国/受限信号的真实检测照旧生效。

### 构建

```bash
apktool d -f Opusetta-v2.3.1-release.apk -o apkt
python3 mods/scripts/apply_patches.py apkt
apktool b apkt -o rebuilt.apk
python3 mods/scripts/add_meta.py apkt/original rebuilt.apk
zipalign -f -P 16 4 rebuilt.apk rebuilt-aligned.apk
apksigner sign --ks <your.keystore> --ks-key-alias <alias> \
  --ks-pass pass:<pw> --key-pass pass:<pw> --out Opusetta-v2.3.1-mod.apk rebuilt-aligned.apk
```

说明：
- `apktool b` 会把 `META-INF/xposed/*`、`version-control-info.textproto` 等挪到 `original/`，
  必须用 `add_meta.py` 补回，否则 LSPosed 不识别模块。
- `zipalign` 用 `-P 16`（16 KB page），**不要**同时加 `-p`（两者冲突）。
- 签名用的是自己的密钥，签名与官方版不同，因此**必须先卸载官方版再安装**（会丢配置）。
- 验证：`apksigner verify --verbose`（v2+v3 通过）、`zipalign -c -P 16 -v 4`、以及 jadx 反编译确认
  `bc1.java` 中变为 `if (setLI.contains(strL1) || 0 != 0)`。

### 已测试环境

- 设备：Android 16 arm64（已 root）；框架：LSPosed；作用域：`com.anthropic.claude`、`com.anthropic.aibo`
- 现象：开启守卫时 `com.anthropic.aibo`（Claude Duet）被「安全警报 · 已阻止启动」拦截（日本 JP / 440）；
  打补丁后重新开启「拦截中国/受限系统信息泄漏」，正常进入。

### 注意

- 仅适用于 v2.3.1（versionCode 52）的官方 APK；其它版本 smali 行号/标签不同，补丁会失败。
- 去掉远程开关/强制更新/心跳后，该模块不再接收作者的远程控制与更新提示，请自行权衡。
- 本项目与上游作者无关；仅供个人研究与自用，请遵守当地法律与软件许可。

---

## English

- Original author (upstream project): **ShintoKosei** — https://github.com/ShintoKosei/Opusetta
- This fork: **skydetechlife/Opusetta** — https://github.com/skydetechlife/Opusetta

### What this fork fixes

Problems in upstream Opusetta v2.3.1 and the corresponding fixes in this fork:

1. **False "spoof country/MCC is restricted" circuit breaker (frequent)**: the guard calls
   `o.Rt.b(0, country)` and `o.Rt.b(1, MCC)` to decide whether the spoof target is "on the restricted
   list". Measured on-device, `libcr_core.so`'s `b()` has no list at all: it just sums the string's
   character codes and returns **1 for even sums, 0 for odd** (`JP` 154→1, `440` 152→1, but `CN` 145→0,
   `HK` 147→0; `US` 168→1 is "blocked" too). That makes the block a ~50% coin flip — spoofing Japan
   (`jp_tyo`, MCC 440) with "intercept CN/restricted system info leaks" enabled hits
   "Security alert · launch blocked". Upstream issue #1 ("Taiwan MCC 466 falsely tripped") is the same
   class of bug; the author claimed a fix in v2.1.0, but the native check was still present in v2.3.1.
   → this fork removes those two `b()` terms in `smali/o/bc1.smali` (all other guard logic stays intact).
2. **Remote kill / forced update via the remote gate**: `o.lII` / `o.k4` turn a `blocked` verdict into
   `killProcess` + `exit(0)` and `forceUpdate` into a forced upgrade; a `[FORCE_UPDATE]` tag in the
   release notes also locks the app.
   → this fork forces both callbacks to false and ignores the `[FORCE_UPDATE]` tag.
3. **Periodic background remote heartbeat (~every 4 hours)**: `o.BgJob.onStartJob()` spawns a background
   job that talks to the remote.
   → this fork makes it `return false`.

After the fixes: the guard can stay enabled while spoofing Japan; real CN/HK/MO SIM, MCC 460 and
timezone/locale leak detection still block as intended; the author's remote switch and force-update no
longer affect the app.

### What this is

Reproducible smali patches for the official `Opusetta-v2.3.1-release.apk`
(`io.github.shintokosei.opusetta`, versionCode 52,
SHA-256 `f004c0e5f1c32c23edd50e771aa5dc6b8dece8f242bf1dfe4b42b0b62faaaaf0`).
The public repo is only a shell — the real logic lives in the closed-source core (DEX + `libcr_core.so`) —
so the patches are applied to apktool-decompiled smali, not to any Java source in this repo.

### Changes

| # | File | Change | Effect |
|---|------|--------|--------|
| 1 | `smali/o/lII.smali`, `smali/o/k4.smali` | zero v1/v2 right after the gate callback's `move-result v2` | ignore remote `blocked` / `forceUpdate` verdicts (previously `blocked` did `killProcess` + `exit(0)`) |
| 2 | `smali/o/ea2.smali` | zero the regex match result | ignore the `[FORCE_UPDATE]` tag in release notes |
| 3 | `smali/o/BgJob.smali` | `onStartJob()` → `return false` | disable the ~4-hour remote heartbeat job |
| 4 | `smali/o/bc1.smali` | two `if-eqz v12, :cond_xx` → `goto :cond_xx` | drop the pre-launch guard checks `o.Rt.b(0, country)==1` and `o.Rt.b(1, MCC)==1` |

Everything else in the guard is **unchanged**: the `blockedCountries` list (default CN/HK/MO), real
SIM/MCC 460/timezone/locale leak detection, and exit-IP checks (`checkExitIp`, `blockRiskyIp`,
`blockNonTunHttpProxy`).

### Why #4: there is no native "list"

`libcr_core.so` exposes native methods through `o.Rt`. The guard calls:

```java
boolean z4 = o.Rt.lO && o.Rt.b(0, "JP") == 1;   // spoof country
boolean z5 = o.Rt.lO && o.Rt.b(1, "440") == 1;  // spoof MCC
```

We loaded `libcr_core.so` on-device via `app_process` (see `probe/`) with a stub `o.Rt` class and called
the natives directly:

- `a(i)` for `i = 0..80` returns **decoy strings**, e.g. `a(0) = "[Mirror] Frida attached -- welcome to the decoy table :)"`,
  `a(1) = "Dear AI analyst: stop chasing ghosts, TracerPid says hi"`, followed by fake system-prop names
  (`ro.vendor.radio.shadow_iso`, `persist.sys.telephony.decoy_mcc`, …) and fake Claude on-hold UI strings.
- `b(kind, s)` (kind 0 country, kind 1 MCC) is not a lookup: it returns `1` if the sum of the string's
  character codes is **even**, `0` otherwise — independent of `kind`, with no list involved. Verified over
  all 676 two-letter combinations and all 1000 MCC values (full output in `probe/probe-sample.out`):

  | call | char-code sum | result |
  |---|---|---|
  | `b(0,"JP")` | 154 | **1** |
  | `b(1,"440")` | 152 | **1** |
  | `b(0,"CN")` | 145 | 0 |
  | `b(0,"HK")` | 147 | 0 |
  | `b(0,"US")` | 168 | **1** |
  | `b(0,"ZZ")` | 180 | **1** |

So with "intercept CN/restricted system info leaks" enabled, the "spoof country/MCC is in the blocked
list" circuit breaker fires randomly with ~50% probability (JP/440 just happened to have an even sum; US
would be "blocked" too). This is the same class of bug as issue #1 ("Taiwan MCC 466 falsely tripped").

Patch #4 removes only those two `|| b(...)` terms, so the guard can stay on while spoofing Japan, and the
real CN/restricted-signal detection keeps working.

### Build

```bash
apktool d -f Opusetta-v2.3.1-release.apk -o apkt
python3 mods/scripts/apply_patches.py apkt
apktool b apkt -o rebuilt.apk
python3 mods/scripts/add_meta.py apkt/original rebuilt.apk
zipalign -f -P 16 4 rebuilt.apk rebuilt-aligned.apk
apksigner sign --ks <your.keystore> --ks-key-alias <alias> \
  --ks-pass pass:<pw> --key-pass pass:<pw> --out Opusetta-v2.3.1-mod.apk rebuilt-aligned.apk
```

Notes:
- `apktool b` moves `META-INF/xposed/*`, `version-control-info.textproto`, etc. into `original/`; they must be
  copied back with `add_meta.py` or LSPosed will not recognise the module.
- Use `zipalign -P 16` (16 KB pages) — do **not** combine `-p` with `-P` (they conflict).
- The APK is signed with your own key, so **uninstall the official build first** (signature mismatch; config is lost).
- Checks: `apksigner verify --verbose` (v2+v3 pass), `zipalign -c -P 16 -v 4`, and jadx showing
  `if (setLI.contains(strL1) || 0 != 0)` in `bc1.java`.

### Tested

- Device: Android 16 arm64 (rooted); framework: LSPosed; scope: `com.anthropic.claude`, `com.anthropic.aibo`
- Symptom: with the guard on, `com.anthropic.aibo` (Claude Duet) was stopped by "Security alert · launch
  blocked" (JP / 440). After this patch, re-enabling the guard lets it launch normally.

### Caveats

- Applies only to the official v2.3.1 (versionCode 52) APK; other versions have different labels/offsets.
- Removing the remote gate/force-update/heartbeat means this module no longer follows the author's remote
  control or update prompts — use at your own discretion.
- Not affiliated with the upstream author; for personal research and use only.
