# 大肥鱼 · Android 桌面宠物

<img align="right" width="140" alt="大肥鱼立绘" src="res/drawable-nodpi/rice.png">

大肥鱼住在屏幕边上。轻点头发可以摸摸头，点围裙可以喂饭、喝水、洗澡、玩球。双击打字，长按说话，拖动时她会跟着晃。身体状态会随时间变化，清醒时会看书、拍球、追蝴蝶，累了也会睡觉。

接入 DeepSeek 后，可以交给她一件持续几步的事。比如把两份开销表导入作品库，让她按类别合计，最后把结果导出成 Excel。对话、照料和大多数设置都从桌宠进入。

**[使用指南与实测记录](GUIDE-0.19.md)** · [开发与测试](test/README.md) · [素材出处](assets/NOTICE.txt)

## 先试这几句

| 想做的事 | 可以这样说 |
| --- | --- |
| 了解她的配置 | 自我说明 / 配置状态 / 撤销上次配置 |
| 交给她一个小程序 | 帮我写一段 JavaScript，把三笔饭钱 19.9、20.1、10 按分相加，断言结果是 50 元并实际运行 |
| 一起处理几份作品 | 帮我对比作品 #1 和 #2，只列变化的行。请换成自己实际的作品编号 |
| 离开全屏画面 | 开启自动避让 / 贴边 / 暂时隐藏 |
| 查看应用 | 应用列表 / 搜索应用 浏览器 / 关闭当前应用 |
| 试一次视觉定位 | 开启屏幕操作 / 预览操作 找到搜索按钮 / 屏幕耗时 |

## 从源码打包

支持 Android 8.0 及以上，屏幕取图操作需要 Android 11 及以上。应用包名为 `studio.rice.whale`。建议使用 Linux、JDK 21、Android SDK Build Tools 35 或更新版，并安装 Bash、curl、zip、unzip 和 sha256sum。首次构建需要下载 Android 36 平台、语音模型和 Java 依赖，构建脚本会校验下载内容。

```sh
git clone https://gitee.com/jaxleon/dafeiyu-android.git
cd dafeiyu-android
export ANDROID_SDK_ROOT="$HOME/Android/Sdk"
bash build.sh
bash tools/pack-mobile.sh
```

也可以直接把 `FISH_ANDROID_TOOLS` 指向包含 aapt2、d8 和 apksigner 的目录。通用 APK 在 `build/Rice.apk`，包含 x86、x86_64、armeabi-v7a、arm64-v8a。手机精简版和通用版的带版本文件在 `build/dist/`。

首次构建自动生成本机调试签名，保存在 `~/.android/dafeiyu-debug.jks`。自行发布时请安全配置环境变量 `FISH_KEYSTORE` 和 `FISH_STORE_PASS`，使用自己的签名。不同签名的包不能覆盖安装，卸载会清除本机数据。请保管好签名文件，仓库没有分发签名私钥和 API 凭据。

## 工作方式和隐私

- **日常与记忆**　身体时钟、动作切换、照料和 SQLite 记忆检索都在手机上完成。模型回答时会按需发送相关历史、近期对话和设备状态。语音、主动思考、图像和联网服务可能产生费用。
- **工具与编程**　支持本地文档解析、创建作品、网页预览和隔离执行 JavaScript。PTC 让模型写短程序，在本机调用受限工具并筛选结果。普通附件脚本没有工具权限。没有通用终端、Git 客户端或完整的多语言编译环境。
- **屏幕**　页面导航属于可选的无障碍服务。需要视觉操作时还要另外开启屏幕识别，当前截图会带坐标网格发送至 DeepSeek。请避开隐私页面。系统弹窗、不同桌面、权限和厂商后台管理都会影响可用性。
- **外部服务**　连接 MCP 前请核实服务提供方，查询参数会发送给该服务。应用只接入明确声明只读且非破坏性的工具，服务端声明无法代替信任审查。

## 目录导读

| 入口 | 内容 |
| --- | --- |
| `Pet.java`、`Companion.java`、`assets/live/` | 悬浮窗、互动、Live2D 与备用动画 |
| `Talk.java`、`Deep.java`、`Diary.java`、`Recall.java` | 对话、模型、记忆与上下文 |
| `ScreenPilot.java`、`ScreenTask.java`、`ScreenFrame.java` | 目标记录、画面变化检测、手势与失效重判 |
| `Ptc.java`、`ProgramTools.java`、`ScriptService.java` | 并发查询、工具权限、脚本隔离 |
| `Workspace.java`、`Office.java`、`Mcp.java` | 作品、文档和外部工具 |

## 来源与许可

本项目是社区角色的非官方 Android 改编，与 DeepSeek 官方无隶属关系。参考 [YunYueSama 的大肥鱼项目](https://github.com/YunYueSama/codex-deepseek-pet)，在此基础上改编了立绘、图标、模型和互动动作。角色原型来自上善无形，女仆造型参考 ZipZipPipe，Q 版参考这个刀子真甜。

请查看[完整署名](assets/NOTICE.txt)、[参考项目许可](assets/LICENSE.txt)、[素材说明](assets/ASSET_LICENSE.md)和[语音依赖说明](assets/kws/NOTICE.txt)。Live2D Cubism Core 遵循 [Live2D 的许可](https://www.live2d.com/eula/live2d-proprietary-software-license-agreement_en.html)。Rhino 的许可和声明随 APK 打包。第三方授权各自适用，本仓库没有为所有代码与素材统一指定新许可。
