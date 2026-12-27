# 更新日志

本项目遵循 [Keep a Changelog](https://keepachangelog.com/zh-CN/1.1.0/) 风格，版本号遵循 [语义化版本](https://semver.org/lang/zh-CN/)。

## [1.0.2] - 2026-12-28

### 新增

- 菜单「检查更新」：读取仓库 `version.json`（raw.githubusercontent.com，国内网络通常可达），失败自动回退 GitHub Releases API；发现新版本可跳转下载
- 菜单「关于」：显示版本号、GitHub 仓库、开源协议与非官方声明

## [1.0.1] - 2026-12-27

### 修复

- 桌面图标「Z」字垂直居中

### 变更

- 发布 APK 文件名改为 `ZCodeMobile-v<版本号>.apk`（替代默认的 `app-release.apk`）
- 补充开源项目文档（CONTRIBUTING / CODE_OF_CONDUCT / SECURITY / CHANGELOG / Issue 与 PR 模板）

## [1.0.0] - 2026-12-26

### 新增

- 首个公开版本：独立 Android App 加载 ZCode 官方远程访问页面
- 首次配置支持粘贴链接或扫描二维码
- 断线自动重连（5s / 15s / 30s / 60s 退避），网络恢复与回前台自动重连
- 连接密钥加密存储（Android Keystore / EncryptedSharedPreferences）
