# PinLink · 核心板连线助手

PinLink 是一款离线 Android 应用，面向单片机实验与电子制作场景：内置常见单片机核心板与模块的引脚定义，点选两个引脚即可建立连线，并可将接线关系一键导出为 TXT、Markdown、PNG 图片、PDF 或 Word 文档。

以 STM32F103C8T6 核心板连接 HC-SR04 超声波模块为例，`3V3 → VCC`、`GND → GND`、`PA0 → TRIG`、`PA1 → ECHO` 四根线点选完成后，即可直接导出接线表。

## 功能特性

### 内置器件库 + 自定义器件
- 内置 6 款常用核心板与 13 款常用模块，开箱即用。
- 支持新建自定义核心板和模块，每个器件最多 48 个引脚。
- 内置器件只读；自定义器件保存在本机，可随时编辑、删除，并直接用于连线与导出。

### OCR 引脚识别
- 在新建 / 编辑核心板、模块页面，可通过**拍照**或**从相册选图**识别引脚信息。
- 使用离线捆绑的 ML Kit 中文文字识别模型，无需联网。
- 自动从识别结果中提取引脚名称，过滤常见误识别字符、推断电源 / 地线 / 信号类型，并与已有引脚去重合并。
- 添加前展示识别结果与新增引脚预览，可跳过已存在引脚，支持一键撤销。

### 点选连线工作台
- 每个项目选择一块核心板，每款模块最多可添加 4 块（自动编号 `#1`、`#2`…）。
- 点选核心板引脚与模块引脚建立一对一连线；再次点击可更换颜色、重新连接或断开。
- 自动校验引脚类型：电源 ↔ 电源、地线 ↔ 地线、信号 ↔ 信号；每个引脚仅允许连接一根线。
- 同一连线会在两端引脚上同步高亮，工作进度与自定义器件均保存在本机。

### 多格式导出
所有格式均在设备本地生成，不依赖网络或云端服务；保存时调用系统文件选择器（SAF），可自由选择保存位置。

| 格式 | 扩展名 | 内容说明 | 复制文本 |
| --- | --- | --- | --- |
| TXT | `.txt` | 每行一根连线，支持简洁格式（`PA0-TRIG`）与带模块名格式（`PA0-HC-SR04.TRIG`，同型号多块自动加编号） | 支持 |
| Markdown | `.md` | 标题、生成时间、模块清单与引脚连接表，含表格字符转义 | 支持 |
| 图片 | `.png` | 1240px 宽、按内容自适应高度的接线报告图，含核心板、模块清单、彩色连线列表，适合分享或打印 | - |
| PDF | `.pdf` | A4 版式接线表，连线较多时自动分页，续页重复表头并显示页码 | - |
| Word | `.docx` | OpenXML 文档，含标题、模块信息和可编辑的引脚连接表格，表头跨页重复 | - |

导出面板提供各格式的实时预览（图片格式直接渲染预览图），并展示当前格式提示与文件扩展名。

## 内置器件

### 核心板

| 核心板 | 说明 |
| --- | --- |
| STM32F103C8T6 最小系统板 | Blue Pill · Cortex-M3 · 72MHz · 3.3V |
| Arduino UNO R3 | ATmega328P · 5V · 14 数字 / 6 模拟 |
| ESP32 DevKit V1 | 30 引脚 · Wi-Fi + 蓝牙 · 3.3V 逻辑 |
| 51 单片机最小系统板 | STC89C52RC · 8051 · 5V |
| ESP8266 NodeMCU | ESP-12E · Wi-Fi · 3.3V 逻辑 |
| Raspberry Pi Pico | RP2040 · 双核 Cortex-M0+ · 3.3V |

### 常用模块

| 模块 | 说明 |
| --- | --- |
| HC-SR04 超声波模块 | 2cm–400cm 测距 · 5V |
| DHT11 温湿度传感器 | 温度 ±2℃ · 湿度 ±5% · 单总线 |
| 0.96 寸 OLED 显示屏 | SSD1306 · 128×64 · I2C |
| LCD1602 液晶屏 | 16×2 字符 · PCF8574 · I2C |
| SG90 舵机 | 180° 微型舵机 · 5V |
| 1 路继电器模块 | 5V · 高低电平触发 |
| 有源蜂鸣器模块 | 3.3–5V · 高电平触发 |
| 单色 LED 模块 | 3.3–5V · 高电平点亮 |
| 红外接收模块 | VS1838B · 38kHz 遥控 |
| MQ-2 烟雾传感器 | 烟雾 / 可燃气体 · 5V |
| 土壤湿度传感器 | 电阻式 · 数字 + 模拟输出 |
| RC522 RFID 读卡模块 | 13.56MHz · SPI 接口 · 3.3V |
| HC-05 蓝牙模块 | 蓝牙串口 · 3.3V 逻辑电平 |

## 使用流程

1. 打开应用，在首页选择核心板（或先到「器件库」添加自定义核心板 / 模块）。
2. 进入工作台，点击「添加模块」加入需要的模块。
3. 依次点击核心板引脚与模块引脚完成连线，同类型引脚自动配对校验。
4. 点击底部「导出接线表」，选择 TXT / MD / 图片 / PDF / Word，预览后复制文本或保存文件。

自定义器件：底部导航进入「器件库」→ 点击「新建核心板」或「新建模块」→ 填写名称与引脚，可使用 OCR 从照片识别引脚 → 保存后即可在工作台使用。

## 项目结构

```text
app/src/main/java/com/example/pinlink/
├── MainActivity.kt              # 入口与导航（home / workspace / devices / editor）
├── data/
│   ├── Models.kt                # 数据模型与常量
│   ├── BuiltInLibrary.kt        # 内置核心板与模块引脚定义
│   ├── WiringLogic.kt           # 连线校验与引脚配对规则
│   ├── PinOcrParser.kt          # OCR 文本解析、类型推断与去重合并
│   └── AppStore.kt              # SharedPreferences 本地持久化
├── export/
│   ├── ExportFormats.kt         # 导出格式定义、Markdown 与报告预览
│   ├── ExportFileBuilder.kt     # 按格式生成导出文件字节
│   ├── WiringReportRenderer.kt  # PNG 接线图与 A4 多页 PDF 渲染
│   └── DocxExporter.kt          # 手写最小 OpenXML (.docx) 打包
├── ui/
│   ├── AppViewModel.kt          # 应用状态与业务操作
│   ├── components/Common.kt     # 通用 Compose 组件
│   ├── theme/Theme.kt           # Material 3 主题
│   └── screens/
│       ├── HomeScreen.kt        # 首页：选择核心板
│       ├── WorkspaceScreen.kt   # 连线工作台与文件保存
│       ├── DevicesScreen.kt     # 器件库列表
│       ├── DeviceEditorScreen.kt# 新建/编辑器件与 OCR 识别
│       └── ExportSheet.kt       # 导出面板
app/src/test/java/com/example/pinlink/
├── WiringLogicTest.kt           # 连线与校验逻辑测试
├── PinOcrParserTest.kt          # OCR 解析与合并测试
└── ExportFormatsTest.kt         # Markdown / 预览 / DOCX 导出测试
```

## 技术栈

- **语言**：Kotlin 2.4.0
- **UI**：Jetpack Compose（BOM 2025.12.00）+ Material 3
- **导航**：Navigation Compose 2.9.0
- **OCR**：ML Kit 中文文字识别（`com.google.mlkit:text-recognition-chinese:16.0.1`，模型随 APK 离线打包）
- **构建**：Android Gradle Plugin 9.2.1 · Gradle 9.4.1
- **SDK**：minSdk 26 / targetSdk 36 / compileSdk 36，Java 11 字节码
- **导出实现**：不引入额外第三方库
  - PNG：Android `Canvas` / `Bitmap`
  - PDF：系统内置 `android.graphics.pdf.PdfDocument`
  - DOCX：`java.util.zip.ZipOutputStream` 手写最小 OpenXML 包
  - 保存：`ACTION_CREATE_DOCUMENT` + 自定义 `ActivityResultContract`，按格式动态设置 MIME 类型

## 构建与运行

环境要求：JDK 17+（推荐 Android Studio 自带 JBR 21）、Android SDK 36。

```bash
# 构建 Debug APK
./gradlew assembleDebug

# 产物位置
app/build/outputs/apk/debug/app-debug.apk

# 运行单元测试
./gradlew testDebugUnitTest
```

Windows 下使用 `gradlew.bat`。`local.properties` 中配置 `sdk.dir` 指向本机 Android SDK 即可；该文件已被 `.gitignore` 忽略，不会提交到仓库。

> 若项目位于包含中文的路径下且单元测试构建报路径编码问题，可通过 Gradle init 脚本将 `buildDir` 指向纯英文临时目录，例如：
>
> ```groovy
> // ascii-build.init.gradle
> allprojects { buildDir = new File("C:/pinlink-build", project.name) }
> ```
>
> ```bash
> ./gradlew -I ascii-build.init.gradle testDebugUnitTest
> ```

## 数据与隐私

- 应用**不申请网络权限**，不包含任何联网、统计或上传逻辑。
- 自定义器件与当前项目状态通过 `SharedPreferences` 保存在应用私有目录。
- OCR 识别在本机离线运行；拍照生成的临时图片仅保存在应用缓存目录，识别后自动清理。
- 导出的接线表文件完全由用户在系统文件选择器中指定保存位置。

## 许可

当前仓库为私有项目，未附带开源许可证。
