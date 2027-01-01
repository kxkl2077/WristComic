<div align="center">

<img src="docs/icon-512.png" width="96" height="96" alt="WristComic Icon" />

# 腕上漫画 · WristComic

**专为 Wear OS 3.0+ 圆形手表打造的纯 Miuix 漫画阅读器**

支持本地 `CBZ / ZIP / 多章节文件夹`、**Wi-Fi 无线传漫**、**自建 OPDS/NAS 书库**，直连拷贝漫画追更缓存、Wear OS 表盘瓷贴与双通道一键更新

<p>
  <a href="https://github.com/kxkl2077/WristComic/releases/latest">
    <img src="https://img.shields.io/github/v/release/kxkl2077/WristComic?style=flat-square&color=0D84FF&label=Release" alt="Latest Release" />
  </a>
  <a href="https://github.com/kxkl2077/WristComic/releases">
    <img src="https://img.shields.io/github/v/release/kxkl2077/WristComic?include_prereleases&style=flat-square&color=FF9F0A&label=Beta" alt="Latest Beta" />
  </a>
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/License-GPL--3.0-30D158?style=flat-square" alt="GPL-3.0 License" />
  </a>
  <img src="https://img.shields.io/badge/Wear%20OS-3.0%2B-1C1C1E?style=flat-square&logo=wearos&logoColor=white" alt="Wear OS 3.0+" />
  <img src="https://img.shields.io/badge/UI-Miuix%200.3.4-0D84FF?style=flat-square" alt="Miuix UI" />
  <img src="https://img.shields.io/badge/Kotlin-2.1.0-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin 2.1.0" />
</p>

[核心特性](#-核心特性) · [内置番外](#-内置示例漫画) · [快速安装](#-快速安装) · [传漫与书库](#-导入漫画与自建书库) · [手势指南](#-阅读操作指南) · [自行构建](#-自行构建)

</div>

---

## ✨ 核心特性

| 维度 | 亮点说明 |
| :--- | :--- |
| **🎨 纯 Miuix 圆表美学** | 全应用统一采用 [Miuix](https://github.com/compose-miuix-ui/miuix) 组件库与连续曲率平滑圆角，零 Material3 混搭；纯黑 OLED 画布、分组大卡片、**澎湃蓝 / 翡翠绿 / 极简白** 三套强调色、旋转表冠全局滚动与圆表弧形滚动条 |
| **🌊 澎湃动态关于页 & 统计** | 参考 HyperOS / KernelSU 视觉打造动态流光背景（Android 13+ 启用 **AGSL GPU 着色器**，低版本平滑降级），搭配软件矢量图标、毛玻璃卡片与**腕上阅读统计**（累计页数 / 时长 / 已读本数） |
| **📖 专业阅读器增强** | 支持**长条连读**与**单页零黑缝无缝左右翻页**（日漫 RTL、撑满宽度、5× 缩放）、**OLED 黑白反色夜览**、**暖光护眼滤镜**、**智能自动裁白边**、**阅读器独立亮度条**以及**下一话静默预读缓存** |
| **⌚ 腕上黑科技交互** | **摸鱼极速切表盘**（阅读器内一键切换纯黑极简数字表盘，双击立即恢复）、**自动滚屏**（支持多档速度，解放双手）、**翻腕单手翻页**（陀螺仪手腕翻转触发翻页）以及线性马达触感反馈 |
| **🧩 Wear OS 表盘瓷贴** | 内置 `腕上续读` Wear OS Tile，表盘左滑直接查看最近阅读的漫画、章节与进度条，点击「继续阅读」直达上次页码 |
| **📡 Wi-Fi 无线传漫 & NAS** | 内置纯 Kotlin **局域网 HTTP 传漫服务器**，手机/电脑浏览器扫码或输地址即可无线投送 `CBZ/ZIP` 漫画到手表；内置 **OPDS 1.2 客户端**，支持直连自建 **Komga / Kavita / LANraragi** 书库并缓存到本地 |
| **⭐ 在线追更 & 单卡缓存** | 直连拷贝漫画（默认 `api.copy5000.com`，支持自定义镜像与测速）；支持**在线收藏与一键检查更新红点**；作品详情支持多选批量缓存，下载页聚合为**单卡总进度条**且失败重试严格保序 |
| **🧹 空间清理 & 镜像更新** | 设置页内置**存储空间统计**，支持一键清理临时图片缓存与**清理已读完章节**；内置**正式版 / 测试版双通道更新检查**，支持**国内加速镜像自动回退**、流式下载进度条与拉起安装 |

---

## 🐱 内置示例漫画

内置原创全彩搞笑番外 **《极其猫与大肥鱼》** 第 1 话「腕上抓包记」（共 7 页，`900×1350` 竖版高清），安装即可直接试读；仓库同时提供独立包 [`samples/极其猫与大肥鱼.cbz`](samples/极其猫与大肥鱼.cbz)。

<div align="center">
  <img src="docs/demo-pages.png" alt="《极其猫与大肥鱼》内置示例漫画预览" width="100%" />
</div>

---

## 🚀 快速安装

前往 [Releases](https://github.com/kxkl2077/WristComic/releases) 下载最新的正式版或测试版 APK，通过 ADB 安装到手表：

```bash
adb install -r "wristcomic-1.0.8-beta.1-release.apk"
```

如果手表桌面未立即刷新图标，可直接通过命令启动：

```bash
adb shell am start -n com.wristcomic/.MainActivity
```

> 💡 后续更新可直接在手表端 **设置 → 软件更新** 或 **关于 → 检查更新** 中切换「正式版 / 测试版」通道，并支持开启国内加速镜像一键下载安装。

---

## 📂 导入漫画与自建书库

### 方式一：Wi-Fi 无线传漫（推荐，无需电脑/ADB）
1. 确保手表与手机/电脑连接同一 Wi-Fi；
2. 在手表打开 **设置 → Wi-Fi 无线传漫**；
3. 手机/电脑浏览器打开屏幕显示的 `http://手表IP:8765`，选好 `CBZ / ZIP`（可选填漫画名与章节名）直接发送。

### 方式二：自建 NAS / OPDS 书库
在 **发现 → 自建书库** 或 **设置 → 自建书库 (OPDS)** 中填入你的 **Komga / Kavita / Calibre-Web** 等 OPDS 1.2 地址与账号密码，即可浏览目录并将漫画下载到本地离线阅读。

### 方式三：ADB 推送到本地目录
应用读取专属外部目录（**无需额外存储权限**，不上传任何本地文件）：

```text
/sdcard/Android/data/com.wristcomic/files/Comics/
```

支持单本压缩包、单话文件夹以及多章节嵌套目录（同系列自动在书架合并为一本书）：

```text
Comics/
├── 极其猫与大肥鱼.cbz              # 单本 CBZ / ZIP
├── 短篇漫画/                      # 单话图片文件夹
│   ├── 001.jpg
│   └── 002.jpg
└── 连载漫画/                      # 多章节漫画（书架自动合并为一本书）
    ├── cover.jpg                  # 可选：自定义系列封面
    ├── 第1话/
    │   └── 001.webp
    └── 第2话.cbz
```

---

## 🖐️ 阅读操作指南

| 操作 | 交互效果 |
| :--- | :--- |
| **长条连读**：轻点上/下方或上下滑 | 顺滑滚屏浏览，支持双指捏合 / 双击放大与水平拖动 |
| **单页翻页**：左右滑或点屏幕边缘 | 零黑缝无缝切换上一页 / 下一页（日漫模式下自动反转） |
| **轻点画面中央** | 呼出 / 隐藏 HUD（返回、缩放、**摸鱼切表盘**、阅读选项、进度条与底部选话栏） |
| **摸鱼伪装表盘** | HUD 顶栏点击「表盘」秒切纯黑时间表盘，双击屏幕瞬间回到漫画 |
| **自动滚屏 / 翻腕翻页** | 在阅读器「选项」内随时开启多档自动滚屏、翻腕翻页、OLED 反色、暖光护眼与智能切白边 |
| **双击 / 双指捏合** | 画面放大 / 还原（连读 1×–4×，单页 1×–5×） |
| **旋转表冠** | 全局列表顺滑滚动；连读滚屏；单页优先上下滚，到顶/底自动翻页 |
| **书架卡片左滑** | 从右向左滑出珊瑚红删除层，滑至阈值松手直接删除整本漫画 |

---

## 🛠️ 自行构建

### 环境要求
- **JDK 17** / Android Studio Ladybug 或更新版本
- **AGP 8.5.2** · **Gradle 8.7** · **Kotlin 2.1.0** · **Miuix 0.3.4** · **compileSdk 34 / minSdk 30**

### 编译与校验命令

```bash
# 静态校验
python tools/validate_project.py

# Windows 构建 Release APK
.\gradlew.bat :app:assembleRelease

# macOS / Linux 构建 Release APK
./gradlew :app:assembleRelease
```

> 仓库已配置 [GitHub Actions 自动构建与发版工作流](.github/workflows/release.yml)：推送 `v*` 正式标签或 `v*-beta.*` / `v*-alpha.*` 测试标签后自动签名打包并发布对应 Release。

---

## 📄 开源协议与开发者

- **开发者**：[@kxkl2077](https://github.com/kxkl2077)
- **项目地址**：[github.com/kxkl2077/WristComic](https://github.com/kxkl2077/WristComic)
- **UI 组件库**：[compose-miuix-ui/miuix](https://github.com/compose-miuix-ui/miuix)
- **开源协议**：本项目基于 **GNU General Public License v3.0 (GPL-3.0)** 开源，详见 [LICENSE](LICENSE)
