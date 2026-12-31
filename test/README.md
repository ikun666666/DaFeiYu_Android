# 大肥鱼 Android 回归测试

在项目根目录执行。使用 JDK 21，应用构建和设备测试还需要与 build.sh 相同的 Android 构建工具及本地签名。

- `bash test/run.sh` 运行 18 组 JVM 测试。网络回复来自测试样本，包括分段传输、拒绝错误动作和单次纠错。
- `bash build.sh` 编译并签名应用。生产版只编译根目录的 Java 源文件。
- `bash test/simulation/run.sh` 启动 Android 16 框架，创建实际 Pet 服务并调用 Talk.submit。系统服务由 Robolectric 提供。成功提升为实时活动的测试主动注入系统标志，只验证收到标志后的行为。
- `bash test/simulation/run.sh --replay` 离线回放 300 个合成问题，使用固定回答。检查上一轮实际消息能否逐条保留、窗口压缩后能否查到旧称与更正。它不访问模型，也不推测服务端命中率。
- `bash test/simulation/run.sh --cache` 在付费环境下连续执行 `--memory` 与 `--archive` 涵盖的 334 轮，使用固定的初始性格和合成数据。每个进程将测试记录保存在独立的 `build/cache-<pid>.jsonl`。按终端提示输入获准测试的密钥。可以用 `bash test/simulation/run.sh --cache | tee build/cache.log` 保留指标，禁止把密钥作为命令行参数或写入日志。每轮校验模型、思考档位和缓存明细，按 2026 年 12 月 Flash 高峰单价估算累计费用，达到 0.42 元会在当前轮结束时中止，不会影响正式应用。运行前按最新单价核对阈值。
- `python3 test/cache_report.py build/cache.log --csv build/cache.csv` 统计完整的 334 轮，支持按顺序传入多份完整日志。按输入 Token 加权，计入首轮、检索与重试。首字时间从调用文字入口算到收到最终回答首段非空正文，完整回复时间到应用结束等待，轮询间隔约 40 毫秒。CSV 只包含统计数字、组号、测试场景和检查标记。空闲与高峰金额用于同价对照，实际扣费由平台决定。
- `bash test/simulation/run.sh --live` 在同一框架里运行连续对话。该命令会连接真实 DeepSeek 接口并产生费用。仅在获得授权后使用，终端会提示输入测试密钥。测试版 Vault 只在内存中保存密钥。用例使用合成对话和模拟设备数据，无需用户日志。WebView 使用模拟的加载完成事件。提醒的时间通过模拟时钟推进。
- `bash test/simulation/run.sh --long` 运行 42 轮合成对话及一次后台自主思考。设置 `FISH_ENDURANCE=1` 可将测试延长至 84 轮，中途额外启动一次请求再打断。这两种测试也会消耗真实 API 额度。测试把模型生成的网页写到 `build/check-lemon.html` 和 `build/check-mint.html`，验证应用在手机本机生成的地址和浏览器 Intent。网页本体的交互需要在浏览器另测。每次模型生成内容可能不同，测试会记录不符的轮次。
- `bash test/simulation/run.sh --memory` 通过文字入口连续发送 300 次短对话，写出测试目录下的合成问答 `build/memory-fixture.jsonl`。把三段记录的时间分别设为三年前、半年前和四天前，重启桌宠服务，再用真实接口追问 13 题。该操作消耗真实 API 额度。
- `bash test/simulation/run.sh --archive` 读取上述测试生成的 300 条问答并追问 13 题。再在每轮后插入 40 条离线合成记录，合计 12,300 条，重启服务，使用真实接口重问同样 13 题。最后只保留原始 300 条，改用 5 个新问法，另外追问 3 题核对说话人和未提及的细节。不要使用用户聊天记录代替合成数据。
- `bash test/compare.sh` 在 14 组独立、固定上下文问题上轮换 Flash 关闭、低和高档思考，确认工具选择、记忆和推理结果。会消耗真实 API 额度，先运行一次 `bash test/run.sh` 准备 JSON 依赖。
- `bash test/device/build.sh` 编译独立的 Android Instrumentation 测试包。它使用与被测 APK 一致的签名，正常安装包中不包含该入口。

## 在干净的安卓虚拟机上运行

虚拟机需支持 x86_64 或 arm64，等待 `sys.boot_completed` 返回 1。将 ANDROID_SERIAL 设置为专用测试虚拟机。下面的命令会在虚拟机里授予悬浮窗和通知权限，测试期间会打开时钟并产生一条短时提醒。请使用干净的模拟器，避免干扰真实设备。

```sh
export ANDROID_SERIAL=emulator-5554
adb install -r build/Rice.apk
adb install -r build/device/smoke.apk
adb shell pm grant studio.rice.whale android.permission.POST_NOTIFICATIONS
adb shell cmd appops set studio.rice.whale SYSTEM_ALERT_WINDOW allow
adb shell wm dismiss-keyguard
adb shell am instrument -w studio.rice.whale.smoke/studio.rice.whale.Smoke
```

测试输出包括系统请求结果和桌宠状态。通过系统日志确认时钟是否真的打开。系统通知的提升标志仅表明 Android 把它作为实时活动处理。前摄区域是否呈现、如何呈现，需要对应厂商系统确认。

## 0.19 新增测试

- 安装 python-docx、openpyxl、python-pptx 后，依次运行 `python3 test/office.py`、`bash test/run.sh`、`python3 test/office.py --verify`。检查跨软件读写、表格数据类型、中文、转义和幻灯片顺序。
- JVM 测试含本地 HTTP MCP 服务、SSE 与 JSON-RPC、模拟半截流取消和 PTC 回归。PTC 性能样例用三次 120 毫秒的模拟 I/O，对比一条与三条工作线程，报告各五次的中位数。模型选路用固定响应。另测过旧请求、异常、越权、混用、无结果和调用上限。
- `bash test/simulation/run.sh --work` 会发出少量付费编程请求，交互读取密钥。成功的脚本保存在 `build/generated19.js`。先检查脚本，再按需用 `SMOKE_JS=build/generated19.js bash test/device/build.sh` 将它作为测试 APK 的素材。应用 APK 不会包含它。
- 在独立的测试模拟器按上文安装两个 APK 后执行 `adb shell am instrument -w -e features 1 studio.rice.whale.smoke/studio.rice.whale.Smoke`。本用例要求在测试进程启动后连接页面导航。在全新测试机的第二个终端，看到第一行 script 结果时使用 `adb shell settings put secure enabled_accessibility_services studio.rice.whale/studio.rice.whale.Navigator` 与 `adb shell settings put secure accessibility_enabled 1`。这会覆盖测试机的无障碍列表，仅适用于一次性模拟器。逐行检查操作回执和失败信息，包括测试页是否实际收到输入、移动后的干扰按钮是否被误触以及卡片是否消失。用例在 540×1080 竖屏上校验过，其他分辨率应同步调整测试页元素和固定坐标。
- `bash test/vision.sh` 是独立付费测试。可先用 `adb shell am start -n studio.rice.whale.smoke/studio.rice.whale.Stage` 打开合成页，用 `adb exec-out screencap -p > build/stage19.png` 捕获画面。请检查画面只包含测试数据后再执行，程序会将图片发送给 DeepSeek。不要使用含私人信息的截图。
