# TVInstaller

**[下载 TVInstaller 合并版 1.0.0](./release/TVInstaller-release-1.0.0.apk?raw=true)**，在 Android 电视上只安装这一个 APK，即可使用 Samba、Web 和 GitHub。

顶部标签固定为 **Samba → Web → GitHub**。第一次启动直接进入 Samba，之后自动恢复上次选择的方式。用遥控器左右移动、按确定切换，按下进入当前页面操作。切换方式前请先完成 Web 上传，离开 Web 页面会关闭接收服务。

![合并版首页](./doc/tvsuite-samba-final.png)

[合并版规格、页面截图与构建](./doc/TVInstaller-unified-spec.md) · [源码工程](./TVInstaller/)

现在只维护 [TVInstaller](./TVInstaller/) 一个 Android 工程。旧独立版可以与新版共存，但保存的凭据、目录、收藏或文件不会自动迁移。

| 文件在哪里 | 选择标签 |
| --- | --- |
| 手机、平板或电脑 | **Web（推荐）**：扫码或直接用浏览器上传 |
| NAS 或电脑共享文件夹 | **Samba**：用电视遥控器浏览局域网共享目录 |
| GitHub 仓库 | **GitHub**：在电视上浏览项目并下载 APK |

首次使用可把上面的 APK 拷入 U 盘安装，或连接电视后在仓库根目录执行 `adb install -r release/TVInstaller-release-1.0.0.apk`。安装其他 APK 时按电视系统提示确认，部分设备需要先允许该来源安装未知应用。

## 1. Web：用浏览器上传（推荐）

手机或电脑上已经有 APK 时，直接把文件传给电视。只需要设备之间能通过局域网互访，不需要外网、云服务或 SMB 共享。

![电视端的二维码、访问地址和接收列表](./doc/tvsuite-web-final.png)

1. **电视端**：将电视连接到家中的路由器（网线或 Wi-Fi 均可），切换到 Web 标签，保持在“接收中”页面。
2. **手机或电脑**：扫描电视上的二维码直接连接；也可以在浏览器输入电视显示的完整 `http://地址:端口`，再输入 6 位连接码。请以实际屏幕为准，截图中的连接码已失效。
3. **上传**：选择一个或多个 APK 或普通文件，电脑还支持拖放。每个文件传完后都会出现在电视和网页的列表里，同名文件自动编号。
4. **安装或管理**：网页点击“安装”，或在电视上用遥控器选中 APK 并按确定键，再在电视系统界面确认。普通文件可在电视上打开，两端都可删除已接收的文件。

![电脑浏览器上传和管理文件](./doc/tvweb-pc.png)

[查看手机浏览器界面](./doc/tvweb-mobile.png) · [功能与技术规格](./doc/TVInstallerFromWeb-spec.md)

仅在可信局域网内使用。传输使用 HTTP，不加密；持有连接码的人可以操作接收列表。用完可暂停接收或退出应用，文件会保留，下次开启会生成新的连接码。

### 手机或另一台电脑如何访问

**实体电视**：例如电视屏幕显示 `http://192.168.1.50:8080/`，同一局域网内的手机、电脑就访问这个地址，或者直接扫屏幕二维码。请使用电视实际显示的 IP 和端口，不需要 ADB。端口默认是 `8080`，被占用时会依次尝试到 `8089`。

**雷电模拟器模拟电视**：默认 NAT 模式下，屏幕显示的可能是模拟器内部 IP，手机和电脑无法直接访问。要测试跨设备扫码，可在网络允许的前提下，在雷电设置中启用网络桥接，选择连接路由器的物理网卡，使用 DHCP 自动获取地址，按提示重启模拟器。重新打开应用，确认屏幕上是路由器分配的、手机可达的地址，再扫描新的二维码。若不便修改模拟器网络，建议直接用实体电视测试。

如果网页打不开，检查是否使用了访客网络、是否开启了无线客户端隔离，以及浏览器是否把 `http://` 改成了 `https://`。不要在路由器上开放公网端口。

<details>
<summary>仅开发调试：不使用桥接，让运行雷电的这台电脑访问网页</summary>

保持应用在前台，在电脑上执行以下命令，将本机端口转发到模拟器：

```shell
adb devices
adb -s emulator-5554 forward --no-rebind tcp:18080 tcp:8080
```

在**这台电脑**打开 [http://127.0.0.1:18080/](http://127.0.0.1:18080/)，输入模拟器当前显示的连接码。将 `emulator-5554` 换成实际设备序列号，最后的 `8080` 换成屏幕上的服务端口。若本机 `18080` 已占用，可另选空闲端口并同步修改浏览器地址。

此地址不能用于手机扫码。模拟器或 ADB 重启后可能需要重新转发；停止调试时可用 `adb -s emulator-5554 forward --remove tcp:18080` 取消。

</details>

## 2. Samba：浏览局域网共享

适用于已经在 NAS 或电脑上开启 SMB 共享的用户，不需要互联网。

1. 进入 Samba 后自动扫描，已发现的设备可立即连接，也可选择“手动添加 IP”。
2. 选择目标设备，输入用户名和密码。连接失败后可直接修改认证框内的内容重试。
3. 在共享目录中选择 APK。应用下载到本地缓存后，调起系统安装器。
4. 再次连接同一设备时优先打开上次目录；目录不可用则回到根目录。

[扫描、认证与目录浏览规格](./doc/TVInstaller-spec.md)

## 3. GitHub：从 GitHub 下载

在电视上浏览预设或收藏的 GitHub 仓库，选择 Release 中的 APK 下载并安装。预设同步和 APK 下载支持多线路自动切换，需要互联网连接。

![GitHub 仓库与浏览器](./doc/tvsuite-github-final.png)

[GitHub 功能与技术规格](./doc/TVInstallerFromGitHub-spec.md)

## 构建

使用 JDK 17 和 Android SDK 35。克隆仓库后，用 Android Studio 打开 `TVInstaller/` 目录，保留同级 `data/config.txt` 作为内置 GitHub 预设。也可在仓库根目录执行：

```powershell
cd TVInstaller
.\gradlew.bat testReleaseUnitTest :app:lintRelease :app:assembleRelease
```

- `app`：唯一应用模块，包含启动入口、标签切换和 GitHub 功能。
- `samba`、`web`：内部 Android 库模块，分别提供局域网共享浏览和网页接收功能，不生成独立 APK。
- 产物：`TVInstaller/app/build/outputs/apk/release/TVInstaller-release-1.0.0.apk`。
- 兼容 Android 4.2+（API 17），使用 Java 8 和原生 Android 控件，无 AndroidX、Kotlin 或本地 SO。

## License

应用主体代码按 GPLv2 发布。
