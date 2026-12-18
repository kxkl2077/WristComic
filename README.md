# 腕上漫画 · WristComic

专为 **Wear OS 3.0+ 圆形表盘** 打造的漫画阅读器：支持本地 CBZ / ZIP / 多章节图片文件夹离线阅读，同时直连拷贝漫画（`copy4000.com`）实现热门浏览、关键词搜索、在线阅读与批量缓存下载。

> 当前版本：**`v1.0.0-alpha.1`** · 开发者：**[kxkl2077](https://github.com/kxkl2077/WristComic)**

## 核心特性

- **Wear OS 圆形表盘专属设计**
  - 纯黑 OLED 边缘融合 + 微亮顶光深冷灰卡片 + 冰蓝主色（告别刺眼橙色），夜间阅读更舒适；
  - 顶部固定表盘时间与边缘渐隐，右侧内置圆形表圈弧形滚动条；
  - 书架与发现页采用**双列封面海报网格**，直观看封面选书，滑屏更省力。
- **书架按漫画聚合 & 阅读器内换章**
  - 同一本漫画的多个章节自动合并为书架上的一本书，不再一章占一格；
  - 下载章节按 `Comics/<作品名>/<章节名>/` 分层保存，并兼容旧版平铺目录与手动导入的多章节文件夹；
  - 阅读器内置**选话目录**与**上一话 / 下一话**快捷切换，记住每本漫画上次读到的章节与页码。
- **作品详情批量缓存**
  - 作品详情页提供统一的**「缓存」**入口，点击进入多选页面勾选章节（支持一键「全选未缓」、正倒序切换、自动跳过已缓存章节）；
  - 后台限流并发下载，进度实时可见，断网也能随时看。
- **沉浸式阅读器**
  - 支持**长条连读**与**单页翻页**（含日漫从右向左、单页撑满宽度）；
  - 支持双击缩放、双指捏合（最高 5×）、拖动平移、表冠滚屏/翻页与底部进度条实时预览跳页；
  - 支持阅读时屏幕常亮。
- **关于与隐私**
  - 应用内提供独立「关于」页面展示版本与开发者信息；
  - 本地书架无需存储权限、无广告、不上传本地文件。

## 快速开始

### 1. 环境要求

- Android Studio（Ladybug 或更新版本），JDK 17
- Wear OS 3.0+ 手表或 API 30+ 模拟器
- AGP 8.5.2 / Gradle 8.7 / Kotlin 1.9.24 / compileSdk 34

### 2. 构建

```bash
# Windows
.\gradlew.bat :app:assembleRelease

# macOS / Linux
./gradlew :app:assembleRelease
```

### 3. 安装

```bash
# 安装仓库内的 Release 包
adb install -r "dist/wristcomic-1.0.0-alpha.1-release.apk"
```

如果桌面未立即显示图标，可通过命令启动：

```bash
adb shell am start -n com.wristcomic/.MainActivity
```

### 4. 导入本地漫画

应用读取专属外部目录（无需额外存储权限）：

```text
/sdcard/Android/data/com.wristcomic/files/Comics/
```

支持以下目录结构：

```text
Comics/
├── 星尘快递员.cbz                 # 单本 CBZ / ZIP
├── 短篇漫画/                      # 单话图片文件夹
│   ├── 001.jpg
│   └── 002.jpg
└── 连载漫画/                      # 多章节漫画（书架自动合并为一本书）
    ├── 第1话/
    │   └── 001.webp
    └── 第2话.cbz
```

推送示例漫画：

```bash
adb push "samples/星尘快递员.cbz" "/sdcard/Android/data/com.wristcomic/files/Comics/"
```

推送完成后回到书架点击底部「刷新」即可识别。

## 阅读操作指南

| 操作 | 行为 |
| --- | --- |
| 长条连读：点上 / 下方或滑动 | 向上 / 向下顺滑滚屏；支持缩放与平移 |
| 单页翻页：左 / 右滑或点边缘 | 切换上一页 / 下一页（日漫模式下自动反转） |
| 轻点画面中央 | 呼出 / 隐藏 HUD（顶部章节选话、缩放、选项、进度条与上下话） |
| 双击 / 双指捏合 | 放大 / 还原（连读 1×–4×，单页 1×–5×） |
| 转动表冠 | 连读滚屏；单页模式下优先上下滚动，到顶/底后自动翻页 |
| 拖动底部进度条 | 实时预览页码，松手后跳转 |

## 示例漫画

内置原创示例漫画《星尘快递员》8 页，安装后即可试读（由 `tools/generate_demo_pages.py` 生成）：

![示例漫画预览](docs/demo-pages.png)

## 开发者与许可

- **开发者**：[kxkl2077](https://github.com/kxkl2077)
- **项目仓库**：[github.com/kxkl2077/WristComic](https://github.com/kxkl2077/WristComic)
- **开源协议**：GNU General Public License v3.0 (GPL-3.0)，见 [LICENSE](LICENSE)
