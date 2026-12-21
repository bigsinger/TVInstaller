# TVInstaller

在 Android 电视上安装 APK，有三种独立的方式。按文件所在的位置选择一个应用即可，三个应用也可以同时安装。

| 文件在哪里 | 推荐方式 | 下载 APK |
| --- | --- | --- |
| 手机、平板或电脑 | **Web（首选）**：浏览器直接上传，不需要 NAS 或额外客户端 | [TVInstallerFromWeb 1.0.0](./release/TVInstallerFromWeb-release-1.0.0.apk?raw=true) |
| NAS 或电脑共享文件夹 | Samba：用电视遥控器浏览局域网共享目录 | [TVInstallerFromSamba 1.0.0](./release/TVInstallerFromSamba-release-1.0.0.apk?raw=true) |
| GitHub 仓库 | GitHub：在电视上浏览项目并下载 APK | [TVInstallerFromGitHub 1.0.2](./release/TVInstallerFromGitHub-release-1.0.2.apk?raw=true) |

首次使用需先把所选安装器装到电视上，可使用 U 盘或 ADB。后续安装 APK 时，按电视系统提示确认；部分设备需要先允许该来源安装未知应用。

## 1. TVInstallerFromWeb：用浏览器上传（推荐）

手机或电脑上已经有 APK 时，直接把文件传给电视。只需要设备之间能通过局域网互访，不需要外网、云服务或 SMB 共享。

![电视端的二维码、访问地址和接收列表](./doc/tvweb-tv.png)

1. **电视端**：将电视连接到家中的路由器（网线或 Wi-Fi 均可），打开 TVInstallerFromWeb，保持在“接收中”页面。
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

## 2. TVInstallerFromSamba：浏览局域网共享

把安卓电视变成「免 U 盘装 App」的利器——通过局域网 Samba 服务浏览并安装 APK。

![](./screenshot/1.png)

### 痛点

安卓电视安装第三方 App 的常见困扰：U 盘来回插拔、自带商店应用不全、电视文件管理器不认 APK、远程安装工具频繁停更。

### 方案

```
NAS (SMB共享)  ──── SMB协议 ────►  Android TV
  /APK/                          SMB Installer
  ├─ Kodi.apk                     1. 扫描局域网 SMB 服务
  ├─ VLC.apk                      2. 浏览 APK 文件
  ├─ 当贝.apk                     3. 下载到本地
  └─ ...                          4. 调起系统安装
```

整个流程纯局域网完成，不需要互联网和云服务。

### 快速开始

#### 前提

- Android 电视（Android 4.2+，API 17+）
- 同一局域网内有开启 SMB 共享的 NAS 或电脑

#### 安装 App

```bash
# 方式一：U 盘安装（仅第一次需要）
下载 TVInstallerFromSamba-release-1.0.0.apk → 拷入 U 盘 → 电视上安装

# 方式二：ADB 投送
adb connect <电视IP>
adb install TVInstallerFromSamba-release-1.0.0.apk
```

#### 连接 NAS

1. 打开 App，自动扫描局域网内 SMB 设备（约 5-15 秒）
2. 点击你的 NAS 设备
3. 输入 SMB 用户名和密码（可勾选记住密码）
4. 进入 APK 文件列表，选择要安装的 App

### 功能

- **局域网自动扫描** — 多线程并发探测 445 端口，实时展示发现的设备
- **历史设备记忆** — 关闭 App 后自动记住已连接的设备和目录
- **凭证加密存储** — AES-256 加密密码，不存明文
- **APK 文件过滤** — 只显示文件夹和 .apk 文件，按修改时间降序排列
- **下载+安装** — 流式下载到本地缓存，自动调起系统安装界面
- **TV 遥控器适配** — 平台原生控件与显式焦点顺序，全程方向键+OK 完成操作

### 兼容性

| 系统版本 | 适配处理 |
|---------|---------|
| Android 4.2~6.0 | 直接 `Uri.fromFile()` |
| Android 7.0+ | `FileProvider` 生成 content URI |
| Android 8.0+ | 检查并引导"安装未知应用"权限 |
| Android 10+ | 分区存储适配，使用外部缓存目录 |
| Android TV | 平台控件焦点导航，全程遥控器操作 |

### 项目结构

```
TVInstaller/
├── doc/
│   ├── TVInstaller-spec.md          # 技术规格书
│   └── TVInstaller-prototype.html   # 交互原型 (TV/Phone)
├── TVInstallerFromSamba/
│   └── app/src/main/java/com/bigsinger/tvinstaller/
│       ├── ui/
│       │   ├── ScanActivity.java      # 主页面：设备扫描与列表
│       │   └── FileListActivity.java  # 文件浏览页
│       ├── net/
│       │   ├── LanScanner.java        # 局域网 445 端口扫描
│       │   └── SmbRepository.java     # JCIFS-NG SMB 操作封装
│       ├── security/
│       │   ├── Credential.java        # 凭证模型
│       │   └── CredentialStore.java   # AES-256 加密存储
│       ├── service/
│       │   └── ApkDownloadService.java # 后台下载服务
│       └── data/
│           ├── DeviceHistoryStore.java # 历史设备持久化
│           ├── DeviceInfo.java         # 设备信息模型
│           └── SmbEntry.java           # SMB 条目模型
└── README.md
```

### 技术栈

- **开发语言**：Java 8
- **最低 API**：17（Android 4.2）
- **SMB 协议**：JCIFS-NG 2.1.8（纯 Java，支持 SMB v2/v3）
- **TV 适配**：Android 平台原生控件，无 AndroidX/Kotlin/native 依赖
- **密码加密**：AES-256/CBC/PKCS5Padding

### 构建

用 Android Studio 打开 `TVInstallerFromSamba/` 目录，Gradle sync 后直接 Build。

### License

基于 JCIFS-NG（GPLv2）构建，应用主体代码按 GPLv2 发布。


## 3. TVInstallerFromGitHub：从 GitHub 下载

在电视上浏览预设或收藏的 GitHub 仓库，选择 Release 中的 APK 下载并安装。预设同步和 APK 下载支持多线路自动切换，需要互联网连接。

[功能与技术规格](./doc/TVInstallerFromGitHub-spec.md)

![](./screenshot/2.png)
