# Opusetta v2.3.4 — 社区修改版（Smali patches）

本目录是对官方 `Opusetta-v2.3.4-release.apk`（`io.github.shintokosei.opusetta`，versionCode 55，
SHA-256 `e854217a2601d808adff6e9ab6f90546f552c91c97c965f0d229a471fd98301d`）打的可重现补丁。
与旧版一样，真正的逻辑在闭源的私有核心（DEX + `libopst_rt.so`）里，所以补丁在 apktool
反编译出来的 smali 层完成，不修改任何 Java 源码。

> **⚠️ 重要（v2.3.4 实机不可用）**
> 实测 v2.3.4 的私有核心（`libopst_rt.so`）会在 `JNI_OnLoad` 校验自身 APK 的签名证书：
> 把**官方原包不做任何改动、仅重新签名**后安装可以打开进程，但 `nativeloader` 虽显示 `dlopen ok`，
> native 方法均未注册，App 一启动就崩溃：
> `UnsatisfiedLinkError: No implementation found for boolean i.l.f61.l1OOl(android.content.Context)`。
> 官方签名（`282786ea…`）原包可正常运行；任何重签名/改包（包括本目录补丁）都会失败。
> 因此本目录的 v2.3.4 补丁目前只能作为代码层参考，**无法产出可运行的修改版 APK**；
> 真机可用的最后一个修改版仍是 **v2.3.1**（补丁历史见 git 历史 / 本仓库旧版本）。

- 原作者（上游项目）：**ShintoKosei** — https://github.com/ShintoKosei/Opusetta
- 本仓库（修改版 fork）：**skydetechlife/Opusetta** — https://github.com/skydetechlife/Opusetta

## 本仓库修复了什么（What this fork fixes）

上游 v2.3.2–v2.3.4 重写了私有核心（混淆包从 `o.*` 变为 `i.l.*`，native 库从 `libcr_core.so`
变为 `libopst_rt.so`）。旧版（v2.3.1）的 3 个补丁里，只有「远程开关」和「后台上报」在 v2.3.4
仍有对应物；本版按 v2.3.4 重新落点：

| # | 文件 | 改动 | 作用 |
|---|------|------|------|
| 1 | `smali/i/l/b61.smali`、`smali/i/l/i40.smali` | 在 `f61.lOll(…)` 返回的 `tw0` 解包后，把 verdict 寄存器和版本号寄存器强制改为 `0` / `0x37` | 忽略远程开关下发的 `blocked`(1) / `forceUpdate`(2) / 更高版本号(>55) 判定，管理端不再被远程锁死或强制升级 |
| 2 | `smali/i/l/a7.smali` | `IlO10(Context)Z` 直接返回 `false`；`l1l0O(Context,Z)V` 直接 `return-void` | 关闭「使用情况与诊断」匿名上报（App onCreate、管理端 onResume、判定流程触发的 `a7` 上报全部不再发出） |

旧的 v2.3.1 补丁去向：

- **`[FORCE_UPDATE]` 标记解析（旧 `ea2`）**：上游 v2.3.2 起 `UpdateChecker` 已删除该解析
  （`forceUpdate = false`），不再需要补丁。
- **约 4 小时一次的后台心跳 JobService（旧 `BgJob.onStartJob`）**：v2.3.4 清单和代码里已无
  JobService/`onStartJob`；其位置由「使用情况与诊断」匿名上报（见 #2）替代。
- **native `o.Rt.b()` 国家/MCC 奇偶误判（旧 `bc1` 的两处 `if-eqz`）**：v2.3.4 中对应 native 类
  改为 `i.l.a`（`libopst_rt.so`），Java 侧 `b(kind,s)` 的 kind 为 2–20，已没有 `b(0/1)` 的
  守卫调用点（启动前守卫的聚合逻辑移入 native，由 `t01`/`a11`/`w01` 等回调）。旧的
  `if-eqz v12, :cond_xx` 两处分支在新版不存在，这部分补丁未移植；如 v2.3.4 仍出现
  「伪装目标被熔断」，需要另做 native 层验证。

其余守卫逻辑**完全保留**：受限拦截国家码名单（默认 CN/HK/MO）、真实 SIM/MCC/时区/语言泄漏检测、
出口 IP 检查（`checkExitIp` / `blockRiskyIp` / `blockNonTunHttpProxy`）都没有改动。

## 中文

### 改了什么

1. **远程开关（`smali/i/l/b61.smali`、`smali/i/l/i40.smali`）**

   v2.3.4 的私有核心把远程判定放在 native `f61.lOll(int,int,int)` 里，返回一个 `tw0`
   （两个 int：verdict 和 version）。两个调用点：

   - `b61.smali`：管理端 `RemoteGate.checkOnAppResume` 的后台线程。verdict `1` = blocked，
     `2` = 强制更新；另外本地已锁（`z`）或 version > 55（`0x37`）时也走强制更新分支，
     最后通过 `c61` 回调给 UI 设置 `forceUpdateLock`。
   - `i40.smali`（case 11）：hook 侧恢复时的同类检查，返回同样的 verdict。

   补丁在两个 `move-result` 之后分别插入 `const/4 …, 0x0`（verdict 恒为 0）和
   `const/16 …, 0x37`（version 恒为 55），后续 `if-eqz v4, :cond_7` 一定进入正常分支
   （重置本地标记并回调 `blocked=false, forceUpdate=false`）。

2. **关闭「使用情况与诊断」上报（`smali/i/l/a7.smali`）**

   v2.3.4 新增的 `a7` 类负责匿名统计上报（上游 README 写明默认开启、可在设置关闭）。
   其入口很多（`App.onCreate` → `a7.l01`、`MainActivity.onResume` → `a7.llO`、远程判定分支
   → `a7.O0II`），最终都走 `a7.IlO10(Context)` 的前置判断和 `a7.l1l0O(Context,Z)` 的发送。
   补丁把这两个方法改成 `return false` / `return-void`，所有入口都变成空操作。

### 构建

```bash
apktool d -f Opusetta-v2.3.4-release.apk -o apkt
python3 mods/scripts/apply_patches.py apkt
apktool b apkt -o rebuilt.apk
python3 mods/scripts/add_meta.py apkt/original rebuilt.apk
zipalign -f -P 16 4 rebuilt.apk rebuilt-aligned.apk
apksigner sign --ks <your.keystore> --ks-key-alias <alias> \
  --ks-pass pass:<pw> --key-pass pass:<pw> --out Opusetta-v2.3.4-mod.apk rebuilt-aligned.apk
```

说明：
- `apktool b` 会把 `META-INF/xposed/*`、`version-control-info.textproto` 等挪到 `original/`，
  必须用 `add_meta.py` 补回，否则 LSPosed 不识别模块。
- `zipalign` 用 `-P 16`（16 KB page），**不要**同时加 `-p`（两者冲突）。
- 签名用的是自己的密钥，签名与官方版不同，因此**必须先卸载官方版再安装**（会丢配置）。
- 验证：`apksigner verify --verbose`（v2+v3 通过）、`zipalign -c -P 16 -v 4`。

### 验证情况（实测）

- `mods/scripts/apply_patches.py` 对 v2.3.4 的 apktool 反编译树干净应用（无 `.rej`）。
- `apktool b` 重建成功（资源 + smali 均通过）。
- **真机实测失败**：重签名后的 v2.3.4（包括官方原包仅重签名）安装后启动即崩：
  `UnsatisfiedLinkError: No implementation found for boolean i.l.f61.l1OOl(android.content.Context)`。
  logcat 里 `nativeloader` 显示 `Load .../base.apk!/lib/arm64-v8a/libopst_rt.so ... ok`，随后
  native 方法却全部未注册，说明 `JNI_OnLoad` 因签名校验未通过而跳过了 `RegisterNatives`。
  官方签名原包（`282786ea…`）同机可正常启动。
- 结论：v2.3.4 起私有核心绑定官方签名证书，重签名/改包的版本无法运行；真机已回滚到
  v2.3.1 修改版（`versionCode 52`）。若要继续用 v2.3.4，需要在 native 层绕过该校验。

### 注意

- 仅适用于 v2.3.4（versionCode 55）的官方 APK；其它版本 smali 行号/标签不同，补丁会失败。
- 去掉远程开关/上报后，该模块不再接收作者的远程控制、强制升级与「使用情况与诊断」上报，
  请自行权衡。
- 本项目与上游作者无关；仅供个人研究与自用，请遵守当地法律与软件许可。

---

## English

- Original author (upstream project): **ShintoKosei** — https://github.com/ShintoKosei/Opusetta
- This fork: **skydetechlife/Opusetta** — https://github.com/skydetechlife/Opusetta

### What this fork fixes (v2.3.4)

Upstream v2.3.2–v2.3.4 rewrote the private core (obfuscation package `o.*` → `i.l.*`, native library
`libcr_core.so` → `libopst_rt.so`). Of the three v2.3.1 patches, only the remote gate and the
background upload still have counterparts; this version re-targets them for v2.3.4:

| # | Files | Change | Effect |
|---|-------|--------|--------|
| 1 | `smali/i/l/b61.smali`, `smali/i/l/i40.smali` | right after unpacking the `tw0` returned by `f61.lOll(…)`, force the verdict register to `0` and the version register to `0x37` | ignore the remote gate's `blocked`(1) / `forceUpdate`(2) / higher-version(>55) verdicts — the manager is no longer remotely locked or force-upgraded |
| 2 | `smali/i/l/a7.smali` | `IlO10(Context)Z` returns `false` immediately; `l1l0O(Context,Z)V` returns immediately | disable the anonymous "Usage & diagnostics" upload (App onCreate, manager onResume and gate-path `a7` reports all become no-ops) |

Fate of the old v2.3.1 patches:

- **`[FORCE_UPDATE]` tag parsing (old `ea2`)**: upstream removed the parsing in `UpdateChecker`
  from v2.3.2 (`forceUpdate = false`), so the patch is no longer needed.
- **~4-hour background heartbeat JobService (old `BgJob.onStartJob`)**: v2.3.4 has no JobService /
  `onStartJob`; its place is taken by the "Usage & diagnostics" upload above, disabled by #2.
- **native `o.Rt.b()` country/MCC parity false positive (old `bc1` two `if-eqz` branches)**: the
  native class is now `i.l.a` (`libopst_rt.so`), Java-side `b(kind,s)` uses kinds 2–20, and there
  are no `b(0/1)` guard call sites left (the pre-launch guard aggregation moved into native behind
  `t01`/`a11`/`w01` callbacks). The old branches no longer exist, so this part is not ported; if
  v2.3.4 still shows a false "restricted target" trip, it needs native-level verification.

Everything else in the guard is **unchanged**: the blocked-country list (default CN/HK/MO), real
SIM/MCC/timezone/locale leak detection, and exit-IP checks (`checkExitIp`, `blockRiskyIp`,
`blockNonTunHttpProxy`).

### Build

```bash
apktool d -f Opusetta-v2.3.4-release.apk -o apkt
python3 mods/scripts/apply_patches.py apkt
apktool b apkt -o rebuilt.apk
python3 mods/scripts/add_meta.py apkt/original rebuilt.apk
zipalign -f -P 16 4 rebuilt.apk rebuilt-aligned.apk
apksigner sign --ks <your.keystore> --ks-key-alias <alias> \
  --ks-pass pass:<pw> --key-pass pass:<pw> --out Opusetta-v2.3.4-mod.apk rebuilt-aligned.apk
```

Notes:
- `apktool b` moves `META-INF/xposed/*`, `version-control-info.textproto`, etc. into `original/`;
  copy them back with `add_meta.py` or LSPosed will not recognise the module.
- Use `zipalign -P 16` (16 KB pages) — do **not** combine `-p` with `-P` (they conflict).
- The APK is signed with your own key, so **uninstall the official build first** (signature
  mismatch; config is lost).
- Checks: `apksigner verify --verbose` (v2+v3 pass), `zipalign -c -P 16 -v 4`.

### Verification status (on-device)

- `mods/scripts/apply_patches.py` applies cleanly to the v2.3.4 apktool tree (no `.rej`).
- `apktool b` rebuilds successfully (resources + smali).
- **On-device test failed**: any re-signed v2.3.4 build (even the untouched official APK
  re-signed only) crashes on launch with
  `UnsatisfiedLinkError: No implementation found for boolean i.l.f61.l1OOl(android.content.Context)`.
  Logcat shows `nativeloader` loading `base.apk!/lib/arm64-v8a/libopst_rt.so ... ok`, yet no native
  methods are registered — the `JNI_OnLoad` signature check skips `RegisterNatives`. The
  official-signed APK (`282786ea…`) launches fine on the same device.
- Conclusion: from v2.3.4 the private core is bound to the official signing certificate, so
  re-signed/modified builds cannot run. The device was rolled back to the v2.3.1 mod
  (`versionCode 52`). Supporting v2.3.4 would require bypassing the check at the native layer.

### Caveats

- Applies only to the official v2.3.4 (versionCode 55) APK; other versions have different labels
  and the patches will fail.
- Removing the remote gate/upload means this build no longer follows the author's remote control,
  force-upgrade or "Usage & diagnostics" upload — use at your own discretion.
- Not affiliated with the upstream author; for personal research and use only.
