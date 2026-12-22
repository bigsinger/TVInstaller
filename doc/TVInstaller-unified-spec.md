# TVInstaller 合并版 · v1.0.0

[下载合并版 APK](../release/TVInstaller-release-1.0.0.apk?raw=true) · [源码](../TVInstaller/)

## 入口与记忆

- 一个桌面图标、一个电视启动入口。首次打开显示 Samba，立即加载历史设备并扫描。顶部标签顺序固定为 Samba、Web、GitHub，不按使用频率重排。
- 遥控器左右移动焦点，确定或点击标签才切换。移动焦点不会开启其他服务或写入选择。下键进入当前内容，焦点从页面首行向上回到标签。按当前标签的确定键可回到内容。
- 在页面成功创建后，将稳定标识 SAMBA、WEB 或 GITHUB 存入应用私有的 `navigation/last_mode`。关闭应用或重启后仍有效；无记录或无效标识回退至 Samba。进入设置或系统安装器不改变上次方式。
- 切换会替换当前首页，不累积返回历史。Samba 目录页、GitHub 浏览器历史和安装确认仍沿用原有返回逻辑。回到各方式首页后可切换；在首页按返回退出应用。

## 三种方式

### Samba

![Samba 扫描](tvsuite-samba-final.png)

复用[扫描与共享目录流程](TVInstaller-spec.md)。扫描未结束即可连接已出现的设备，也可手动添加 IP 或刷新。保留凭据选项、失败回填和按设备恢复目录，离开扫描页切换方式时取消扫描。

### Web

![Web 接收](tvsuite-web-final.png)

进入该标签即开启[局域网接收页面](TVInstallerFromWeb-spec.md)。扫码或输入地址和连接码进行上传。文件保存在独立的 inbox 目录，切换方式不会清空。退出此方式停止服务，未完成上传需重试；再次进入时重新配对。截图中的连接码已经失效。

### GitHub

![GitHub 浏览器](tvsuite-github-final.png)

沿用[GitHub 预设与下载流程](TVInstallerFromGitHub-spec.md)，包括同步、收藏、仓库与 Release 入口、多线路下载、断点续传和安装确认。GitHub 下载事件只在 GitHub 界面展示，切换离开时销毁 WebView，若下载在当前进程内继续，返回后恢复最近的下载状态。

## 工程与兼容

- 独立应用 ID：`com.bigsinger.tvsuite`。无需安装其他三个 APK。Android 的应用沙箱相互隔离，独立版数据不会自动迁移。合并版第一次安装外部 APK 时可能需要单独允许安装来源。
- Android 4.2 起（minSdk 17），targetSdk 34。Java 8、Android 原生控件，无 AndroidX、Kotlin、SO。合并版按原各功能划分数据文件、下载缓存和只读 URI：Samba 为 download，GitHub 为 apks，Web 为 inbox。仅进入 Web 后启动局域网服务。
- 仓库只保留一个 [TVInstaller 工程](../TVInstaller/)。`app` 是唯一应用模块，负责启动、标签切换与 GitHub；`samba` 和 `web` 是内部 Android 库模块。构建时将仓库根目录的 [`data/config.txt`](../data/config.txt) 打包为 GitHub 内置预设，无需旧工程。
- 使用 JDK 17 和 Android SDK 35。在 `TVInstaller` 目录运行：

```powershell
.\gradlew.bat testReleaseUnitTest :app:lintRelease :app:assembleRelease
```

输出：`app/build/outputs/apk/release/TVInstaller-release-1.0.0.apk`。Release 启用 R8 和资源压缩，使用本机 Android 调试签名测试。覆盖安装时需要保持签名一致。

## 验证范围

- 从仅含 `TVInstaller/` 和 `data/config.txt` 的干净副本构建 Release，应用 Lint 无错误。13 项单元测试全部通过：方式顺序与恢复 2 项、预设和 GitHub 线路 6 项、Web 接收器 5 项。
- 雷电 Android 9：首次 Samba 扫描，遥控器在标签、设备和底部按钮间移动，Web 上传真实 APK 并调起系统确认后取消，切换停止接收，重新进入保留文件，GitHub 列表及预设同步，重启恢复选择和返回栈。Web 连接测试使用 ADB 转发。
- 未验证：实体电视跨设备网络、真实 NAS 账号登录及安装、合并版从 GitHub 下载至完成安装、不同厂商的系统权限和 WebView 缺失场景。
