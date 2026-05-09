 AI-ParamCAD 技术文档

> 版本 0.0.1-SNAPSHOT | Java 21 | Maven | 自研 B-Rep 几何建模内核

---

## 一、项目概述

AI-ParamCAD 是一个自研的边界表示（B-Rep）几何建模引擎，支持：

- **6 种曲面类型**：平面、圆柱面、圆锥面、球面、圆环面、拉伸曲面
- **3 种曲线类型**：直线、圆、渐开线（B-Spline 近似）
- **7 种基本体**：盒子、圆柱、球、圆环、圆锥、三棱柱、阶梯轴
- **布尔运算**：交、并、差（完整 3 阶段流水线）
- **特征操作**：拉伸、旋转、圆角、倒角、拔模、孔、抽壳、阵列、螺纹、齿轮
- **参数化建模**：草图 + 约束求解 + 尺寸驱动 + 特征树
- **STEP 导入/导出**：ISO 10303-21 (AP214) 格式，经 Autodesk 验证
- **分析工具**：包围盒、体积、表面积、距离测量、拓扑验证

---

## 二、项目架构

### 2.1 架构原理

AI-ParamCAD 采用严格的**5 层分层架构**，对应参数化 CAD 流水线的 5 个核心阶段。层间依赖遵循单向规则：

```
Layer 1 (AI分析层) ──→ Layer 2 (优化层), Layer 4 (仿真层)
Layer 2 (优化层)   ──→ Layer 3 (建模层)
Layer 4 (仿真层)   ──→ Layer 3 (建模层)
Layer 5 (导出层)   ──→ Layer 3 (建模层)
Pipeline (编排层)  ──→ 所有 5 层
```

**依赖规则**：
- **Layer 3（建模层）**是零依赖基础层，不依赖任何其他层
- **Layer 2 / Layer 4 / Layer 5** 仅依赖 Layer 3
- **Layer 1** 依赖 Layer 2（VariableDefinition）和 Layer 4（Material, LoadCase）
- **Pipeline** 是跨层编排中枢，依赖所有 5 层

### 2.2 包结构

```
com.example.aiparamcad
│
├── layer1/analysis/         # L1: AI分析层（5 文件）
│   ├── DesignAnalyzer.java        # 设计分析器接口（NLP→需求解析）
│   ├── DesignRequirement.java     # 结构化设计需求
│   ├── DesignCandidate.java       # 候选设计方案（变量+模板）
│   ├── Material.java              # 材料数据库
│   └── LoadCase.java              # 载荷工况定义
│
├── layer2/optimization/      # L2: 优化层（16 文件）
│   ├── ParamMapping.java          # 参数到几何的映射器
│   ├── DesignEvaluator.java       # 多求解器综合评分器
│   ├── VariableDefinition.java    # 优化变量定义（名称/类型/界/步长）
│   ├── OptimizationResult.java    # 优化结果封装
│   ├── strategy/
│   │   ├── OptimizationStrategy.java  # 策略接口
│   │   ├── GridSearchStrategy.java    # 网格搜索
│   │   └── NelderMeadStrategy.java    # Nelder-Mead 单纯形法
│   └── solver/
│       ├── ScoreFunction.java     # 评分函数接口
│       ├── SectionProperties.java # 截面特性计算（I, A, S）
│       ├── BeamSolver.java        # 梁挠度/弯曲/屈曲求解
│       ├── PressureVessel.java    # 压力容器壁厚/环向应力
│       ├── GearContact.java       # 齿轮接触/弯曲强度
│       └── BucklingCheck.java     # 欧拉屈曲临界载荷
│
├── layer3/modeling/           # L3: 建模层 — B-Rep几何内核（~99 文件）
│   ├── api/                       # 公共API门面
│   │   ├── CadKernel.java         #   单入口：所有建模操作
│   │   └── CadDocument.java       #   流式 API 封装参数化文档
│   ├── topology/                  # B-Rep 拓扑数据模型（7 文件）
│   │   ├── Vertex, Edge, CoEdge, Loop, Face, Shell
│   │   └── GeometryFactory.java   #   享元模式中心工厂
│   ├── geometry/                  # 几何定义（12 文件）
│   │   ├── curve/                 #   LineCurve, CircleCurve, InvoluteCurve
│   │   ├── surface/               #   Plane, Cylindrical, Conical, Sphere,
│   │   │                          #   Toroidal, Extruded
│   │   └── Profile2D.java
│   ├── booleans/                  # 布尔运算流水线（17 文件）
│   │   ├── BooleanEngine.java     #   主引擎（3阶段流水线）
│   │   ├── intersection/          #   12 个求交器 + 注册表
│   │   ├── splitter/              #   面分割器 + 参数域裁剪器
│   │   ├── selection/             #   面片分类器 + 选择器
│   │   └── stitching/             #   缝合器 + 边配对器
│   ├── primitives/                # 基本体构建（1 文件）
│   │   └── PrimBuilder.java       #   box, cylinder, sphere, torus, cone...
│   ├── operations/                # 特征操作（13 文件）
│   │   ├── ExtrudeOperation, RevolveOperation
│   │   ├── FilletOperation, ChamferOperation
│   │   ├── HoleOperation, ShellOperation, DraftOperation
│   │   ├── PatternOperation, TransformUtil
│   │   ├── ThreadGenerator, GearGenerator
│   │   └── Profile2D.java
│   ├── parametric/                # 参数化系统（12 文件）
│   │   ├── Parameter, DimensionTable, ParametricDocument
│   │   ├── sketch/                #   草图（Point, Line, Arc, Circle）
│   │   ├── constraint/            #   约束求解器（梯度下降）
│   │   └── feature/               #   参数化特征（拉伸/旋转）
│   ├── analysis/                  # 分析工具（1 文件）
│   │   └── Analysis.java          #   包围盒、体积、表面积、拓扑验证
│   ├── assembly/                  # 装配（1 文件）
│   │   └── Assembly.java          #   组件树 + 位置/旋转
│   └── math/                      # 数学基础（2 文件）
│       ├── Vec3.java              #   不可变 3D 向量（32 位坐标）
│       └── Matrix3.java           #   3×3 矩阵
│
├── layer4/simulation/         # L4: 仿真层（9 文件）
│   ├── PhysicsSimulator.java       # 物理仿真器（FEA验证接口）
│   ├── SimulationCase.java         # 仿真工况（载荷+约束+网格）
│   ├── FEAResult.java              # FEA 结果（应力/位移/安全系数）
│   ├── MeshGenerator.java          # 网格生成器接口
│   └── mesh/
│       ├── Mesh.java               # 网格数据模型（节点+六面体单元）
│       ├── Node.java               # 网格节点
│       ├── HexElement.java         # 8节点六面体单元
│       └── MaterialProps.java      # 仿真材料属性（E, ν, σ_yield）
│
├── layer5/export/             # L5: 导出层（4 文件）
│   ├── StepExporter.java           # STEP AP214 导出
│   ├── StepImporter.java           # STEP AP214/AP242 导入
│   ├── ExportFormat.java           # 导出格式枚举
│   └── ImportResult.java           # 导入结果封装
│
├── pipeline/                  # 跨层编排（5 文件）
│   ├── DesignPipeline.java         # 8阶段主流水线驱动
│   ├── PipelineContext.java        # 流水线上下文（阶段间数据传递）
│   ├── PipelineStage.java          # 流水线阶段枚举
│   ├── PipelineResult.java         # 流水线执行结果
│   └── LogUtil.java                # 流水线日志工具
│
└── demo/                      # 演示/测试工具（1 文件）
    └── PartsGenerator.java          # 10零件批量生成器
```

### 2.3 核心数据模型

```
Shell (壳)
  └── Face (面) [1..n]
        ├── Surface (曲面) — 几何载体
        │     ├── pointAt(u,v) — 参数域 → 3D 坐标
        │     ├── normalAt(u,v) — 自然法向
        │     └── toParams(xyz) — 3D → 参数域
        ├── sameSense — 面法向是否与曲面自然法向一致
        └── Loop (环) [1..n]
              ├── isOuter — 外环=第一个，内环=孔
              └── CoEdge (共边) [1..n]
                    ├── Edge (边)
                    │     ├── start: Vertex
                    │     ├── end: Vertex
                    │     └── curve: Curve
                    └── reversed — 是否反向沿曲线
```

`GeometryFactory` 使用享元模式（Flyweight）：所有 Vertex、Edge、Curve、Surface 通过规范键（canonical key，容差 1e-7）缓存，确保几何唯一性。

---

## 三、运行逻辑

### 3.1 基本体素构建

```
CadKernel.box(10, 10, 10)
  → PrimBuilder.box(10, 10, 10)
    → 创建 8 个顶点，12 条边（LineCurve），6 个面（PlaneSurface）
    → 每个面 1 个外环，4 条 CoEdge
    → 拼接成 Shell
```

### 3.2 布尔运算流水线

```
BooleanEngine.compute(Shell A, Shell B, BooleanOp.SUBTRACT, GeometryFactory gf)
```

**步骤 1：求交**
```
A 的每个面 × B 的每个面
  → IntersectorRegistry.find(faceA, faceB)
  → Dispatches to 专门求交器 (e.g., BoundedPlaneCylinderIntersector)
  → 返回 List<IntersectionCurve>（3D 折线 + P-curve2D @每个面）
```

**步骤 2：面分割**
```
对于有交线的每个面：
  ├── 平面：添加内环（孔）
  ├── 圆柱面：按 z 值垂直切分（水平交线）；否则用参数域裁剪
  └── 其他曲面：参数域多边形裁剪 (Greiner-Hormann)
```

**步骤 3：分类与选择**
```
对每个面片：
  PatchClassifier.isInside(patch, otherShell):
    1. 在面上取采样点（避开内环/孔）
    2. 3 条不同方向射线对 otherShell 做投射
    3. 多数表决判定内/外

FaceSelector.select(inside, fromB, op):
  - SUBTRACT A面: inside → DISCARD, else KEEP
  - SUBTRACT B面: inside → FLIP_AND_KEEP (孔壁), else DISCARD
  - UNION: outside → KEEP
  - INTERSECT: inside → KEEP
```

**步骤 4：缝合**
```
ShellStitcher.stitch(keptFaces):
  1. 已有 Face 直接添加到新 Shell
  2. EdgePairer 按 (vertexStart, vertexEnd, curve) 键分组 CoEdge
  3. 恰好 2 条 CoEdge 时配对（partner 指针互指）
  4. Shell.isClosed(): 验证每条边恰好有正反两条 CoEdge（接缝边除外）
```

### 3.3 STEP 导出

```
StepExporter.export(Shell, "output.step")

收集阶段：遍历 Face → Loop → CoEdge → Edge → Vertex/Curve/Surface

ID 分配：每种实体类型预留辅助 ID 空间
  ├── CircleCurve: 4 辅助 ID（CARTESIAN_POINT + DIRECTION×2 + AXIS2）
  ├── InvoluteCurve: 24 辅助 ID（B-Spline 采样点）
  └── ExtrudedSurface: 2 辅助 ID（DIRECTION + VECTOR）

写入顺序：
  1. HEADER 段
  2. CARTESIAN_POINT（带去重）
  3. VERTEX_POINT
  4. 曲线（LINE / CIRCLE / B_SPLINE_CURVE_WITH_KNOTS）
  5. 曲面（PLANE / CYLINDRICAL / CONICAL / SPHERICAL / TOROIDAL /
          SURFACE_OF_LINEAR_EXTRUSION）
  6. EDGE_CURVE → ORIENTED_EDGE → EDGE_LOOP →
     FACE_OUTER_BOUND / FACE_BOUND → ADVANCED_FACE
  7. CLOSED_SHELL → MANIFOLD_SOLID_BREP
  8. 单位定义 + 产品结构
```

### 3.4 参数化建模

```
CadDocument doc = cad.createDocument("part");
doc.addParameter("w", 20)
   .addParameter("h", 10)
   .addSketch("base")
   .rectangle(0, 0, 20, 10)
   .addHorizontalConstraint()
   .addDistanceConstraint("w")
   .addExtrude("body", "base", "${h}")
   .rebuild();  // 梯度下降求解约束 → 拉伸 → 返回 Shell

doc.setParameter("w", 30)
   .rebuild();  // 标记脏 → 求解 → 拉伸 → 返回新 Shell
```

---

## 四、公共 API（CadKernel）

### 4.1 基本体创建

| 方法 | 参数 | 返回 |
|------|------|------|
| `box(double lx, ly, lz)` | 长宽高 | Shell (6 面) |
| `cylinder(double radius, height)` | 半径, 高度 | Shell (3 面) |
| `sphere(double radius)` | 半径 | Shell (2 面半球) |
| `torus(double majorR, minorR)` | 主半径, 副半径 | Shell (1 面) |
| `cone(double baseR, topR, height)` | 底半径, 顶半径, 高度 | Shell (3 面) |

### 4.2 布尔运算

```java
Shell result = cad.union(Shell a, Shell b);       // 并
Shell result = cad.subtract(Shell a, Shell b);    // 差 (a - b)
Shell result = cad.intersect(Shell a, Shell b);   // 交
```

### 4.3 特征操作

```java
// 拉伸 — 2D 轮廓沿方向拉伸
Shell result = cad.extrude(Profile2D profile, Vec3 direction, double distance);

// 旋转 — 2D 轮廓绕轴旋转
Shell result = cad.revolve(Profile2D profile, Vec3 axisOrigin,
                           Vec3 axisDir, double angle);

// 圆角 — 滚动球算法（平面边）
Shell result = cad.fillet(Shell s, int faceId1, int faceId2, double radius);

// 倒角
Shell result = cad.chamfer(Shell s, int faceId1, int faceId2, double distance);

// 孔 — 基于布尔减
Shell result = cad.hole(Shell s, Vec3 position, Vec3 direction,
                        double diameter, double depth, boolean blind);

// 抽壳
Shell result = cad.shell(Shell s, double wallThickness);

// 拔模
Shell result = cad.draft(Shell s, int neutralFaceId, Vec3 direction,
                         double angle, List<Integer> faceIds);

// 阵列
Shell result = cad.rectangularPattern(Shell feature, Vec3 dir1, double spacing1,
                                      int count1, Vec3 dir2, double spacing2,
                                      int count2);
Shell result = cad.circularPattern(Shell feature, Vec3 axisOrigin,
                                   Vec3 axisDir, int count);

// 螺纹 — 螺旋扫掠 + 布尔减
Shell result = cad.thread(Shell cylinder, double nominalDiameter,
                          double length, double pitch, String standard);
// standard: "metric" | "unc" | "acme"

// 齿轮 — 渐开线齿廓拉伸
Shell result = cad.gear(double module, int numTeeth, double pressureAngle,
                        double faceWidth, double boreRadius);
```

### 4.4 分析与验证

```java
Analysis.BoundingBox bb = cad.getBoundingBox(Shell s);
// bb.min, bb.max, bb.size(), bb.center()

double volume = cad.getVolume(Shell s);      // 散度定理近似
double area = cad.getSurfaceArea(Shell s);   // 三角剖分近似

List<String> issues = cad.validate(Shell s);
// 检查：空壳、非偶数边引用、缺少外环、未闭合等
```

### 4.5 STEP 导入/导出

```java
// 导出
cad.saveStep(Shell s, "output.step");

// 导入（几何层，拓扑重建为高级功能）
Shell imported = cad.loadStep("input.step");
```

### 4.6 参数化文档

```java
CadDocument doc = cad.createDocument("part_name");

doc.addParameter("name", defaultValue)      // 注册维度参数
   .addSketch("sketch_name")                // 创建草图
   .rectangle(x, y, w, h)                   // 在草图中绘制矩形
   .addHorizontalConstraint()                // 水平约束
   .addVerticalConstraint()                  // 垂直约束
   .addDistanceConstraint("param_name")      // 距离 = 参数值
   .addCoincidentConstraint()                // 重合约束
   .addParallelConstraint()                  // 平行约束
   .addPerpendicularConstraint()             // 垂直约束
   .addExtrude("feature_name", "sketch_name", "height_param") // 拉伸
   .addRevolve("feature_name", "sketch_name", "angle_param")   // 旋转
   .rebuild();                               // 全量重建，返回 Shell

doc.setParameter("name", newValue).rebuild(); // 修改参数并重建
doc.saveStep("output.step");                  // 导出
```

---

## 五、开发指南

### 5.1 构建

```bash
# 编译
.\mvnw compile

# 运行全部测试 (~127 tests)
.\mvnw test

# 运行特定测试
.\mvnw test -Dtest=Phase5Test

# 打包
.\mvnw package
```

### 5.2 添加新曲面类型

1. `geometry/surface/` 新建类，继承 `Surface`
2. 实现 `pointAt(u,v)`, `normalAt(u,v)`, `getUMin/Max`, `getVMin/Max`, `getType()`
3. `SurfaceType` 枚举添加新值
4. `GeometryFactory` 添加工厂方法 + `cacheCanonicalKey` 分支
5. `StepExporter` 添加新曲面类型的导出分支
6. `StepImporter` 添加解析分支（可选）

### 5.3 添加新求交器

1. `booleans/intersection/` 新建类，实现 `Intersector` 接口
2. 实现 `canHandle(Surface, Surface)` 和 `intersect(Face, Face)`
3. `IntersectorRegistry` 构造函数中注册

### 5.4 测试导出验证

导出的 STEP 文件可在以下工具中验证：
- **Autodesk Inventor / Fusion 360**: 导入 STEP，检查拓扑完整性
- **FreeCAD**: 开源替代，可检查实体闭合性
- **在线 STEP 查看器**: 快速预览

---

## 六、未来发展方向

### 6.1 当前限制（已知问题）

| 类别 | 问题 | 影响 |
|------|------|------|
| 求交 | 无 ExtrudedSurface 求交器 | 齿轮不能布尔运算 |
| 求交 | CylinderCylinder 不支持斜交 | 斜交圆柱无法布尔 |
| 求交 | 数值求交器在极值点附近不稳定 | 复杂曲面交线可能断裂 |
| 分割 | 非平面/圆柱面的参数域裁剪依赖 GH 算法 | 球面/圆环面分割不稳定 |
| 分类 | Ray casting 对边界点敏感 | 已通过边界偏移修复（PatchClassifier） |
| 缝合 | 无容差顶点合并 | `isClosed()` 依赖精确顶点坐标匹配 |
| 特征 | 圆角仅支持平面边 | 圆柱边/曲面边圆角未实现 |
| 特征 | 渐开线齿面用 ExtrudedSurface | 齿轮不能带中心孔 |
| STEP | 无 AP242 装配结构导出 | 装配体导出为多体而非装配结构 |
| 参数化 | 约束求解器为梯度下降（不稳定） | 复杂约束系统可能发散 |

### 6.2 短期规划（Phase 1-2）

1. **ExtrudedSurface 求交器**
   - Plane × ExtrudedSurface（平面切割拉伸面）
   - CylindricalSurface × ExtrudedSurface（圆柱-拉伸面交叉）
   - 目标是让齿轮支持中心孔布尔运算

2. **斜交圆柱求交支持**
   - 扩展 `CylinderCylinderIntersector` 处理非平行轴
   - 使用 `GenericNumericalIntersector` 作为后备

3. **容差顶点合并**
   - `ShellStitcher` 添加顶点焊接（weld vertices within 1e-7）
   - 提高 `isClosed()` 的健壮性

4. **球面/圆环面分割**
   - 替代/增强 Greiner-Hormann 算法
   - 2D Delaunay 三角化 + 约束边裁剪
   - 或几何级裁剪（沿等参线分割）

### 6.3 中期规划（Phase 3-4）

5. **NURBS 曲线/曲面支持**
   - 添加 `NurbsCurve` 和 `NurbsSurface` 类
   - STEP 导入/导出 NURBS 实体
   - 用于导入 CAD 系统中任意自由曲面

6. **真正的约束求解器**
   - 替换梯度下降为 Newton-Raphson + 雅可比矩阵
   - 支持过约束/欠约束检测
   - DOF 分析（自由度计数）

7. **圆角/倒角扩展**
   - 圆柱边上的等半径圆角
   - 变半径圆角
   - 三面交汇角处理（球面帽）

8. **STEP AP242 导出**
   - 装配结构（`NEXT_ASSEMBLY_USAGE_OCCURRENCE`）
   - 颜色/材质属性
   - PMI（产品制造信息）

### 6.4 长期展望

9. **OpenCASCADE 兼容层**
   - 使 AI-ParamCAD 能够与 OpenCASCADE 生态互操作
   - 读写 `.brep` / `.iges` / `.x_t` 格式

10. **GPU 加速**
    - 求交器并行化（Java 虚拟线程 / 并行流）
    - 网格生成并行化

11. **AI 辅助建模**
    - LLM 自然语言 → CAD 操作序列
    - 约束推断（从手绘草图自动识别约束）
    - 设计优化（遗传算法 + 参数化模型）

---

## 七、项目统计

| 指标 | 数值 |
|------|------|
| Java 源文件 | 139 (Layer1: 5, Layer2: 16, Layer3: ~99, Layer4: 9, Layer5: 4, Pipeline: 5, Demo: 1) |
| 测试文件 | 15 |
| 总测试数 | ~127 |
| 架构层数 | 5 (AI分析 → 优化 → 建模 → 仿真 → 导出) + 1 编排层 |
| 曲面类型 | 6 (Plane, Cylindrical, Conical, Sphere, Toroidal, Extruded) |
| 曲线类型 | 3 (Line, Circle, Involute) |
| 基本体 | 7 (Box, Cylinder, Sphere, Torus, Cone, Wedge, SteppedShaft) |
| 求交器 | 12 (含通用数值求交器) |
| 特征操作 | 10 (Extrude, Revolve, Fillet, Chamfer, Hole, Shell, Draft, Pattern, Thread, Gear) |
| 优化策略 | 2 (Grid Search, Nelder-Mead) |
| 工程求解器 | 3 (BeamSolver, PressureVessel, GearContact) |
| 构建系统 | Maven (mvnw), Java 21 |
| 外部依赖 | Apache Commons Math3, Jackson, SLF4J/Logback, JUnit 5, AssertJ |
