> 历史资料：本目录的探测针对 **v2.3.1** 的 `libcr_core.so` / `o.Rt`。v2.3.4 改为 `libopst_rt.so` / `i.l.a`，在 app_process 环境下 `JNI_OnLoad` 返回 `JNI_ERR`（伪装进程名后进程也会退出），v2.3.1 式黑盒探测无法直接复用。

# Native probe (app_process)

Black-box probe used to characterise `libcr_core.so`'s `o.Rt` natives on a rooted device.

```bash
# 1) compile + dex (JDK 21 + build-tools' d8.jar)
javac --release 8 -d classes src/Main.java src/o/Rt.java
mkdir -p out && java -cp $ANDROID_HOME/build-tools/<ver>/lib/d8.jar com.android.tools.r8.D8 \
    --output out classes/Main.class classes/o/Rt.class

# 2) push dex + the lib from the APK (lib/arm64-v8a/libcr_core.so)
adb push out/classes.dex /data/local/tmp/probe.dex
adb push libcr_core.so /data/local/tmp/libcr_core.so

# 3) run as root
adb shell 'su -c "cd /data/local/tmp && CLASSPATH=/data/local/tmp/probe.dex app_process /data/local/tmp Main /data/local/tmp/libcr_core.so"'
```

`src/o/Rt.java` must be in package `o` with exactly the natives declared by the real `o.Rt`
(`a(int)String`, `b(int,String)int`, `c(int,byte[])String`, `d(int,String,String,int)int`,
`e(byte[])String`, `f(byte[])String`, `g(byte[],String)String`), otherwise `JNI_OnLoad`'s
`RegisterNatives` will not bind.

`probe-sample.out` is the captured output from `Main.java` (all 676 two-letter codes, all MCCs 000–999,
misc strings). Summary: `b(kind, s)` returns `1` iff the sum of `s`'s character codes is even.
