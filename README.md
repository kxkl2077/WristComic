# 腕上漫画 · WristComic

![腕上漫画](docs/emulator-library.png)

一个为 **Wear OS 3+** 设计的漫画阅读器：本地 CBZ / ZIP / 图片文件夹离线读，在线支持拷贝漫画（copy4000.com）搜索、排行、详情、在线阅读与缓存下载。

界面为深色 AMOLED 风格，针对圆形表盘做了安全区处理；支持点按翻页、双击缩放、双指捏合、表冠翻页、日漫右翻和阅读进度续读。

> 头图与下方截图均为 **2.1.0 在 Wear OS 4 模拟器上的真实截图**。示例漫画《星尘快递员》为项目原创内容。

## 功能

- **本地漫画库**：扫描 `Comics` 目录，支持 `.cbz` / `.zip` / 图片文件夹。
- **自然排序**：`page2.png` 会排在 `page10.png` 前面，符合漫画阅读习惯。
- **封面与进度**：自动读取第一页作为封面，记录读到第几页，下次打开直接续读。
- **阅读器**：
  - 左右边缘轻点翻页，中间轻点显示 / 隐藏工具栏；
  - 双击以点击位置为中心放大到 2.6×，再次双击还原；
  - 双指捏合缩放（最大 5×），放大后拖动查看局部；
  - 转动表冠连续翻页；
  - 拖动底部进度条跳到任意页；
  - 可切换从右到左的日漫翻页方向；
  - 阅读时保持屏幕常亮。
- **本地阅读离线可用**：本地漫画库无需网络、不申请存储权限、没有广告，也不会上传漫画文件。
- **内置示例**：《星尘快递员》8 页，安装后即可试读。

- **在线搜索与阅读**：直连拷贝漫画（`copy4000.com`）v3 接口，支持热门榜单、关键词搜索、作品详情（含分卷/分组切换）、章节正倒序与在线阅读。
- **缓存下载**：章节可并发缓存到手表，完成后自动进入书架，断网也能读。

## 界面

以下都是 **2.1.0 在 Wear OS 4（384×384）模拟器上的真实截图**：

| 书架 | 阅读器（沉浸） | 设置 |
| --- | --- | --- |
| ![书架](docs/emulator-library.png) | ![阅读器](docs/emulator-reader.png) | 

示例漫画全页预览：

![示例漫画](docs/demo-pages.png)

## 快速开始

### 1. 环境

- Android Studio（Ladybug 或更新版本），使用内置 **JDK 17**；
- Wear OS 3.0+ 手表或 API 30+ 的 Wear OS 模拟器；
- 项目使用 **AGP 8.5.2 / Gradle 8.7 / Kotlin 1.9.24 / compileSdk 34**。

### 2. 构建

用 Android Studio 打开本目录 `WristComic`，等待 Gradle Sync 完成后：

- 直接点 Run 安装到已连接的手表；或
- 命令行构建：

```bash
# Windows
gradlew.bat :app:assembleDebug

# macOS / Linux
./gradlew :app:assembleDebug
```

APK 输出：

```text
app/build/outputs/apk/debug/app-debug.apk
```

本仓库也保留了这次构建的产物（见 `dist/`），可以直接跳过构建步骤安装。

### 3. 安装

```bash
# 直接安装仓库里的构建产物
adb install -r "dist/wristcomic-2.4.2-release.apk"
```

或者安装刚构建出来的 APK：

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

如果桌面没有出现图标，可以直接启动：

```bash
adb shell am start -n com.wristcomic/.MainActivity
```

### 4. 放入漫画

应用读取的目录是应用专属外部目录，不需要任何存储权限：

```text
/sdcard/Android/data/com.wristcomic/files/Comics/
```

把示例漫画推进去：

```bash
adb push "samples/星尘快递员.cbz" "/sdcard/Android/data/com.wristcomic/files/Comics/"
```

也可以推入自己的 `.cbz`、`.zip`，或者在 `Comics/` 下新建文件夹放入 `jpg` / `png` / `webp` 图片。放好后回到书架，点「刷新」。

> 如果 adb 没有权限，也可以在 Android Studio 的 **Device Explorer** 中把文件上传到同一个目录。

## 在线功能

### 拷贝漫画源

- 发现页默认加载拷贝漫画（copy4000.com）热门榜，支持关键词搜索与每页 5 条翻页；
- 作品详情支持多分组（如默认 / 单行本 / 全彩版等）切换及正序 / 倒序浏览章节；
- 章节阅读支持「边看边下」，也支持并发缓存（上限 5 并发，单页自动重试 3 次），缓存后直接进入本地书架；
- 设置 →「在线漫画源」支持自定义接口地址（默认 https://api.copy4000.com，填入 https://www.copy4000.com 时会自动适配为官方 v3 接口地址）。

## 操作

| 操作 | 行为 |
| --- | --- |
| 长条连读：点上 / 下方或滑动 | 向上 / 向下顺滑滚屏；支持双击/双指缩放与 2D 平移 |
| 单页翻页：左 / 右滑或点边缘 | 上一页 / 下一页（日漫模式下自动反转）；支持撑满宽度上下滚动 |
| 轻点屏幕中间 | 显示 / 隐藏工具栏（一键切缩放、阅读模式、翻页方向与上下话） |
| 双击 / 双指捏合 | 放大 / 还原（连读 1×–4×，单页 1×–5×），放大后可拖动查看 |
| 转动表冠 | 连读模式下顺滑滚屏；单页模式下优先上下滚动，到顶/底后自动翻页 |
| 拖动底部进度条 | 实时预览页码，松手后精准跳页 |
| 顶部返回按钮 / 系统返回 | 关闭选项面板或回到上一页 |

## 实现说明

- **随机读取**：`ZipFile` 按 entry 打开单页，不把整本 CBZ 解压到内存；文件夹来源直接读取文件。
- **按屏解码**：先读图片边界，再按目标宽度计算 `inSampleSize`，避免大图 OOM；页面缓存按字节数限制在 48MB。
- **自然排序**：逐字符比较并处理数字段，兼容 `001.jpg`、`1.jpg`、`page 10.png` 等命名。
- **进度保存**：`SharedPreferences` 以漫画 id 为键保存页码和最近打开时间；漫画 id 只依赖类型和文件名，移动文件不会丢进度。
- **状态管理**：`MainViewModel` 暴露 `StateFlow`，Compose 使用 `collectAsStateWithLifecycle` 收集。
- **圆形安全区**：列表使用 `ScalingLazyColumn`；阅读器工具栏使用收窄的居中面板，避免被圆形屏幕裁切。

## 支持的漫画

- `.cbz` / `.zip`：内部图片按文件名自然排序，允许子目录；
- 图片文件夹：`Comics/` 下任意一层文件夹，放入 `jpg` / `jpeg` / `png` / `webp` / `bmp` / `gif`；
- 暂不支持 `.cbr` / `.rar` / PDF、加密 ZIP。

## 已知限制

- 支持本地 `.cbz` / 图片文件夹；在线源直连拷贝漫画（`copy4000.com`）。
- 暂未实现书签、双页、条漫自动拼接等进阶功能。
- 极长的条漫图片会整页解码，可能占用较多内存。
- 中文依赖手表系统字体；非中文系统上示例文字可能显示为方框（不影响自己的漫画）。
- 卸载应用会同时删除 `Comics/` 目录，重要文件请先备份。


## 示例漫画

《星尘快递员》第 1 话「寄往月亮的包裹」，8 页。由 `tools/generate_demo_pages.py` 程序化绘制，可重复生成。仅用于演示阅读器，不包含第三方素材。

## 许可

MIT License，见 [LICENSE](LICENSE)。
