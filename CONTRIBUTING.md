# 参与贡献

感谢你愿意为 ZCode Mobile 做贡献！无论是提 Issue、改进文档还是提交代码，都非常欢迎。

## 🐛 报告问题

- 先搜索 [已有 Issue](../../issues)，避免重复
- 使用 [Issue 模板](../../issues/new/choose) 提交，尽量附上：
  - 手机型号、Android 版本、App 版本号
  - 复现步骤（什么操作、看到了什么、期望什么）
  - 如与连接有关：是「扫码 / 粘贴链接」环节失败，还是连接成功后断线

> ⚠️ 请**不要**在 Issue 里贴出你的完整远程访问链接（其中包含连接密钥）。截图或日志中如含密钥，请打码或删除。

## 💻 开发环境

| 工具 | 版本 |
| --- | --- |
| JDK | 17 |
| Android SDK | platform 34 |
| Gradle | 8.9（使用仓库自带 `./gradlew` 即可） |

```bash
git clone https://github.com/liruiqing76/zcode-mobile.git
cd zcode-mobile
./gradlew assembleRelease
# 产物: app/build/outputs/apk/release/ZCodeMobile-v<版本号>.apk
```

本地调试可直接 `./gradlew installDebug`（需要已连接的设备或模拟器）。

## 📐 代码约定

- 语言：Kotlin（纯 Android SDK，不引入 Jetpack Compose / Capacitor 等框架）
- 注释用中文，与现有风格保持一致
- 不引入任何数据采集、埋点、广告 SDK
- 改动界面或行为时，同步更新 `README.md` 与 `CHANGELOG.md`

## 🔀 提交流程

1. Fork 本仓库并基于 `main` 创建分支：`git checkout -b feat/xxx`
2. 提交信息建议用 [Conventional Commits](https://www.conventionalcommits.org/zh-hans/) 风格，如 `fix: 修复断线重连后白屏`
3. 确保 `./gradlew assembleRelease` 通过
4. 提交 Pull Request，说明动机与改动点

## 🔐 安全问题

请**不要**在公开 Issue 中披露安全漏洞，按 [SECURITY.md](SECURITY.md) 的流程私下报告。

## 📜 行为准则

参与本项目即表示你同意遵守 [行为准则](CODE_OF_CONDUCT.md)。
