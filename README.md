<div align="center">

<img src="docs/icon-512.png" width="96" height="96" alt="WristComic Icon" />

# 腕上漫画 · WristComic

**专为 Wear OS 3.0+ 圆形手表打造的纯 Miuix 漫画阅读器**

支持本地 `CBZ / ZIP / 多章节文件夹` 离线阅读，直连拷贝漫画在线浏览、批量缓存与应用内一键更新

<p>
  <a href="https://github.com/kxkl2077/WristComic/releases/latest">
    <img src="https://img.shields.io/github/v/release/kxkl2077/WristComic?style=flat-square&color=0D84FF&label=Release" alt="Latest Release" />
  </a>
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/License-GPL--3.0-30D158?style=flat-square" alt="GPL-3.0 License" />
  </a>
  <img src="https://img.shields.io/badge/Wear%20OS-3.0%2B-1C1C1E?style=flat-square&logo=wearos&logoColor=white" alt="Wear OS 3.0+" />
  <img src="https://img.shields.io/badge/UI-Miuix%200.3.4-0D84FF?style=flat-square" alt="Miuix UI" />
  <img src="https://img.shields.io/badge/Kotlin-2.1.0-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin 2.1.0" />
</p>

[核心特性](#-核心特性) · [内置番外](#-内置示例漫画) · [快速安装](#-快速安装) · [本地导入](#-导入本地漫画) · [手势指南](#-阅读操作指南) · [自行构建](#-自行构建)

</div>

---

## ✨ 核心特性

| 维度 | 亮点说明 |
| :--- | :--- |
| **🎨 纯 Miuix 圆表美学** | 全应用统一采用 [Miuix](https://github.com/compose-miuix-ui/miuix) 组件库与连续曲率平滑圆角，零 Material3 混搭；纯黑 OLED 画布、分组大卡片、**澎湃蓝 / 翡翠绿 / 极简白** 三套强调色、旋转表冠全局滚动与圆表弧形滚动条 |
| **🌊 澎湃动态关于页** | 参考 HyperOS / KernelSU 视觉打造动态流光背景（Android 13+ 启用 **AGSL GPU 着色器**，低版本自动降级为多层流动渐变），搭配软件矢量图标与半透明毛玻璃信息卡片 |
| **⚡ 丝滑动效与线性微震** | 应用启动入场动效、全页面方向性平滑过渡（含进入/退出阅读器）、左边缘右滑返回实时跟手反馈，以及翻页、表冠、进度条与开关的线性马达触感反馈 |
| **📖 沉浸式双模式阅读** | 支持**长条连读**与**单页零黑缝无缝左右翻页**（含日漫从右向左、撑满宽度、最高 5× 缩放）、**阅读器独立亮度滑块**（8%–100% / 跟随系统）、纯黑/护眼灰背景与底部唯一精简选话栏 |
| **📚 聚合书架 & 左滑删除** | 同本漫画的多章节自动合并为一本书，阅读器内随时选话切章；书架卡片支持**从右向左滑至填满直接删除**；本地与在线**阅读历史**统一记录；发现/搜索页进详情返回自动保持原滚动位置 |
| **☁️ 在线阅读 & 单卡缓存** | 直连拷贝漫画（默认 `api.copy5000.com`，支持自定义镜像与测速）；作品详情一键多选批量缓存（支持 30 话分段、从上次往后选）；离线下载页按漫画聚合为**单卡总进度条**，实时显示「第几章 · 第几页」且失败重试严格保序 |
| **🔄 应用内检查更新** | 关于页与设置页内置 GitHub Releases 版本检查、流式下载进度条（支持随时秒取消）及下载完成后自动拉起系统安装包安装 |

---

## 🐱 内置示例漫画

内置原创全彩搞笑番外 **《极其猫与大肥鱼》** 第 1 话「腕上抓包记」（共 7 页，`900×1350` 竖版高清），安装即可直接试读；仓库同时提供独立包 [`samples/极其猫与大肥鱼.cbz`](samples/极其猫与大肥鱼.cbz)。

<div align="center">
  <img src="docs/demo-pages.png" alt="《极其猫与大肥鱼》内置示例漫画预览" width="100%" />
</div>

---

## 🚀 快速安装

前往 [Releases](https://github.com/kxkl2077/WristComic/releases/latest) 下载最新的 `wristcomic-*-release.apk`，通过 ADB 安装到手表：

```bash
adb install -r "wristcomic-1.0.7.1-release.apk"
```

如果手表桌面未立即刷新图标，可直接通过命令启动：

```bash
adb shell am start -n com.wristcomic/.MainActivity
```

> 💡 后续新版本可直接在手表端 **设置 → 检查更新** 或 **关于 → 检查更新** 中一键下载并拉起安装，无需再次连接电脑。

---

## 📂 导入本地漫画

应用读取专属外部目录（**无需额外存储权限**，无广告、不上传任何本地文件）：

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

推送示例漫画并刷新书架：

```bash
adb push "samples/极其猫与大肥鱼.cbz" "/sdcard/Android/data/com.wristcomic/files/Comics/"
```

---

## 🖐️ 阅读操作指南

| 操作 | 交互效果 |
| :--- | :--- |
| **长条连读**：轻点上/下方或上下滑 | 顺滑滚屏浏览，支持双指捏合 / 双击放大与水平拖动 |
| **单页翻页**：左右滑或点屏幕边缘 | 零黑缝无缝切换上一页 / 下一页（日漫模式下自动反转） |
| **轻点画面中央** | 呼出 / 隐藏 HUD（返回、缩放、阅读选项、进度条与底部选话栏） |
| **双击 / 双指捏合** | 画面放大 / 还原（连读 1×–4×，单页 1×–5×） |
| **旋转表冠** | 全局列表顺滑滚动；连读滚屏；单页优先上下滚，到顶/底自动翻页 |
| **拖动底部进度条** | 实时预览目标页码并伴随线性微震，松手立即跳转 |
| **书架卡片左滑** | 从右向左滑出珊瑚红删除层，滑至阈值松手直接删除整本漫画 |

---

## 🛠️ 自行构建

### 环境要求
- **JDK 17** / Android Studio Ladybug 或更新版本
- **AGP 8.5.2** · **Gradle 8.7** · **Kotlin 2.1.0** · **Miuix 0.3.4** · **compileSdk 34 / minSdk 30**

### 编译命令

```bash
# Windows
.\gradlew.bat :app:assembleRelease

# macOS / Linux
./gradlew :app:assembleRelease
```

可选本地项目静态校验：

```bash
python tools/validate_project.py
```

---

## 📄 开源协议与开发者

- **开发者**：[@kxkl2077](https://github.com/kxkl2077)
- **项目地址**：[github.com/kxkl2077/WristComic](https://github.com/kxkl2077/WristComic)
- **UI 组件库**：[compose-miuix-ui/miuix](https://github.com/compose-miuix-ui/miuix)
- **开源协议**：本项目基于 **GNU General Public License v3.0 (GPL-3.0)** 开源，详见 [LICENSE](LICENSE)
