# AI-ParamCAD

AI-ParamCAD 是一个 AI 驱动的参数化 CAD 原型系统，核心目标是把自然语言机械设计需求转成可优化、可建模、可导出的工程设计结果。

项目包含自研 B-Rep 几何建模内核、参数优化、简化 FEA 仿真、STEP 导出，以及本地 Web GUI 工作台。

## 核心能力

- 自然语言需求解析：识别零件类型、尺寸、载荷、材料和约束。
- AI 方案生成：支持 DeepSeek/OpenAI 兼容接口，也支持离线规则兜底。
- 参数优化：网格搜索和 Nelder-Mead 策略，结合工程公式评分。
- B-Rep 建模：基本体、曲线曲面、拓扑结构、特征操作、布尔运算。
- 工程仿真：结构载荷、HEX/TET 网格、线弹性 FEA、多物理分析模块。
- 文件导出：STEP AP214、STL、IGES、VTK、Three.js HTML 等。
- 本地 GUI：浏览器页面输入需求、运行流水线、预览 3D 模型、下载 STEP。

## 技术栈

- Java 21
- Maven
- JUnit 5 / AssertJ
- Jackson
- SLF4J / Logback
- Java 内置 HTTP Server
- Three.js 前端 3D 预览

## 快速启动

### 1. 环境要求

安装 JDK 21，并确保命令行可用：

```powershell
java -version
```

如果 Maven 中央仓库下载较慢，可以配置 Maven 镜像，例如在 `C:\Users\<你的用户名>\.m2\settings.xml` 中配置国内镜像。

### 2. 启动 GUI 工作台

在项目根目录运行：

```powershell
.\run-gui.cmd
```

或：

```powershell
.\mvnw.cmd compile exec:java -Dexec.mainClass=com.example.aiparamcad.demo.DemoGuiServer
```

启动后访问：

```text
http://localhost:8088
```

GUI 中可以输入机械设计需求，点击“生成”，系统会自动完成：

```text
需求解析 -> AI 方案生成 -> 参数优化 -> B-Rep 建模 -> STEP 导出
```

导出的 STEP 文件会保存到：

```text
output_parts/
```

### 3. 启动完整命令行流水线

```powershell
.\run-full-pipeline.cmd
```

该模式适合在终端中输入需求并直接导出 STEP。

### 4. 启动 Layer 1 AI 分析演示

```powershell
.\run-ai-demo.cmd
```

该模式只展示自然语言需求解析和多方案生成，不继续执行建模和导出。

## AI 配置

配置文件位于：

```text
src/main/resources/ai-config.xml
```

出于安全原因，仓库中不保存真实 API Key。推荐使用环境变量：

```powershell
$env:DEEPSEEK_API_KEY="你的 DeepSeek API Key"
```

然后将 `ai-config.xml` 中对应 provider 的 `enabled` 改为 `true`。

如果未配置可用 AI，系统会使用规则兜底方案。

## 常用命令

编译：

```powershell
.\mvnw.cmd compile
```

运行测试：

```powershell
.\mvnw.cmd test
```

只运行 GUI 相关测试：

```powershell
.\mvnw.cmd -Dtest=GuiPipelineServiceTest test
```

## 项目结构

```text
src/main/java/com/example/aiparamcad
├── layer1/analysis       AI 分析与需求解析
├── layer2/optimization   参数优化与工程公式求解
├── layer3/modeling       B-Rep 建模内核
├── layer4/simulation     FEA 与多物理仿真
├── layer5/export         STEP/STL/IGES 导出
├── pipeline              端到端设计流水线
└── demo                  GUI、命令行和导出演示入口

src/main/resources/gui    本地 Web GUI 静态页面
docs/                     技术设计文档
output_parts/             运行生成的 STEP 输出，默认不提交
test-output/              测试输出，默认不提交
```

## 当前 GUI 状态

当前 GUI 是 MVP 版本，已经支持：

- 本地浏览器访问。
- 输入自然语言机械设计需求。
- 调用后端完整流水线。
- 展示方案标题、领域、材料、几何类型、优化评分和参数。
- Three.js 近似 3D 预览。
- 下载导出的 STEP 文件。
- Apple 风格设计系统改版界面。

需要注意：当前 3D 预览是根据 `geometryType + parameters` 生成的近似模型，不是直接解析 STEP/B-Rep 后渲染真实拓扑。

## 后续升级计划

### 短期

- 展示 AI 返回的多个方案，并允许用户手动选择方案。
- 在 GUI 中显示完整流水线阶段进度和错误详情。
- 增加 API Key 配置状态提示，避免用户误以为 AI 已启用。
- 优化中文需求解析，修复部分单位和载荷识别不准的问题。

### 中期

- 前端直接渲染后端真实网格或 Three.js 导出结果。
- 增加 STEP 文件预览或转换流程，减少近似预览误差。
- 显示 FEA 应力云图、位移云图和安全系数分布。
- 支持参数面板手动编辑，并重新优化/重建模型。
- 增加任务历史、导出记录和方案对比。

### 长期

- 引入真正的草图编辑器和约束可视化。
- 完善 B-Rep 布尔运算鲁棒性和复杂曲面支持。
- 支持装配体、零件树、特征树和参数依赖图。
- 支持更多 AI 后端和本地模型。
- 构建可部署的前后端分离版本。

## 安全说明

- 不要把真实 API Key 写入仓库。
- `output_parts/`、`test-output/`、`target/` 等运行产物默认已加入 `.gitignore`。
- 如果曾经误提交过密钥，请立即在供应商平台轮换密钥。
