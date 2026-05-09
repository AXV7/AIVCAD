"""
Full PPT modification — all 35 slides, save with safe filename
"""
from pptx import Presentation
from pptx.util import Pt
import os

SRC = r"C:\Users\WD\Desktop\终稿20250830.pptx"
DST = r"E:\java\AI-ParamCAD\AI_ParamCAD_presentation.pptx"

prs = Presentation(SRC)

def all_shapes(slide):
    for shape in slide.shapes:
        yield shape
        if shape.shape_type == 6:
            for child in shape.shapes:
                yield from _recurse(child)

def _recurse(shape):
    yield shape
    if hasattr(shape, 'shapes'):
        for child in shape.shapes:
            yield from _recurse(child)

def set_text(shape, text):
    tf = shape.text_frame
    tf.clear()
    tf.paragraphs[0].text = text

# SLIDE 1 - Cover
s = prs.slides[0]
for sh in all_shapes(s):
    if sh.has_text_frame:
        t = sh.text_frame.text.strip()
        if '智绘工品' in t: set_text(sh, 'AI-ParamCAD')
        elif '工业设计垂类' in t: set_text(sh, '——自研B-Rep几何内核与AI驱动参数化CAD系统')

# SLIDE 2 - Pain Points
s = prs.slides[1]
for sh in all_shapes(s):
    if sh.has_text_frame:
        t = sh.text_frame.text.strip()
        if '情景剧演绎' in t: set_text(sh, '行业痛点分析')
        elif '痛点呈现' in t: set_text(sh, 'CAD行业痛点')
        elif '难以精准捕捉' in t: set_text(sh, '国外几何内核技术垄断，国产CAD缺乏自主可控核心引擎')
        elif '设计师灵感缺乏' in t: set_text(sh, '参数化设计能力薄弱，手动迭代效率低下')
        elif '平面设计图转化' in t: set_text(sh, '设计与仿真脱节，FEA验证周期长，缺乏一体化流程')

# SLIDE 3 - Design Process → 5-Layer Pipeline
s = prs.slides[2]
for sh in all_shapes(s):
    if sh.has_text_frame:
        t = sh.text_frame.text.strip()
        if '发散创意' in t: set_text(sh, 'AI需求分析：自然语言输入，LLM解析设计意图，自动提取参数与约束')
        elif '打磨方案' in t: set_text(sh, '设计优化：网格搜索/Nelder-Mead算法，多求解器综合评分，自动寻优')
        elif '分析同类产品' in t: set_text(sh, '几何建模：自研B-Rep内核，8种曲线+6种曲面，特征树+参数化驱动')
        elif '细化概念' in t: set_text(sh, 'FEA仿真：HEX8有限元，6类物理分析，闭环验证优化')
        elif '用模型' in t: set_text(sh, 'STEP导出：ISO 10303-21 AP214标准，兼容Autodesk/Fusion360')
        elif '用户对产品的功能' in t: set_text(sh, '自然语言需求输入 → 参数化CAD模型 → 仿真验证 → 优化迭代 → 最终输出')
        elif '开发感知智能体' in t: set_text(sh, 'L1: AI分析层 — DeepSeek LLM + 规则引擎，NLP需求解析，设计提案生成')
        elif '开发工业产品AI设计平台' in t: set_text(sh, 'L2-3: 优化+建模层 — 参数寻优 → B-Rep几何内核 → 特征操作')
        elif '对3D模型图进行样品打印' in t: set_text(sh, 'L4-5: 仿真+导出层 — FEA多物理场分析 → STEP/IGES/STL导出')
        elif '基于已构建的数据库' in t: set_text(sh, 'Pipeline: 8阶段端到端流水线 — 分析→优化→建模→仿真→导出，全程自动化')
        elif t == '感知智能体': set_text(sh, 'AI分析层(L1)')
        elif t == 'LoRA模型训练': set_text(sh, '优化层(L2)')
        elif t == 'AI应用平台开发': set_text(sh, 'B-Rep建模层(L3)')
        elif t == '3D打印样品制作': set_text(sh, '仿真+导出层(L4-L5)')

# SLIDE 4 - Team
s = prs.slides[3]
for sh in all_shapes(s):
    if sh.has_text_frame:
        t = sh.text_frame.text.strip()
        if '团队分工' in t: set_text(sh, '系统架构与模块分工')
        elif '3D打印与落地验证' in t: set_text(sh, '几何定义：8种曲线/曲面 + 享元模式工厂 + 不可变向量/矩阵')
        elif '智能体开发工程师' in t: set_text(sh, 'AI分析模块')
        elif '智能体设计与搭建' in t: set_text(sh, 'DeepSeek LLM集成 + NLP需求解析 + 设计提案生成 + 反馈循环')
        elif '模型训练工程师' in t: set_text(sh, '优化引擎模块')
        elif '模型迭代训练' in t: set_text(sh, '网格搜索 + Nelder-Mead + 多求解器(梁/压力容器/齿轮)')
        elif 'AI系统开发工程师' in t: set_text(sh, 'B-Rep几何内核')
        elif '项目统筹、协调与管理' in t: set_text(sh, '72文件内核：布尔运算4阶段流水线 + 10种特征操作 + 参数化系统')
        elif '3D打印工程师' in t: set_text(sh, '仿真导出模块')

# TOC slides (5,7,9,28,32)
for idx in [4,6,8,27,31]:
    s = prs.slides[idx]
    for sh in all_shapes(s):
        if sh.has_text_frame:
            t = sh.text_frame.text.strip()
            if t == '总体思路': set_text(sh, '总体架构')
            elif t == '技能要点': set_text(sh, '核心技术')

# SLIDE 6 - Policy
s = prs.slides[5]
for sh in all_shapes(s):
    if sh.has_text_frame:
        t = sh.text_frame.text.strip()
        if '人工智能+产业发展' in t: set_text(sh, '"工业软件自主化"\n核心技术攻关')
        elif '个性化定制' in t: set_text(sh, '几何内核  参数化建模  仿真验证')
        elif '跨领域' in t: set_text(sh, '自研内核  国产替代  AI赋能')
        elif '国务院关于深入实施' in t: set_text(sh, '《"十四五"软件和信息技术服务业发展规划》\n—— 工业软件自主化')
        elif '工业和信息化部等七部门' in t: set_text(sh, '《工业软件高质量发展指导意见》\n工信部 [2025]')

# SLIDE 8 - Architecture
s = prs.slides[7]
for sh in all_shapes(s):
    if sh.has_text_frame:
        t = sh.text_frame.text.strip()
        if '数据来源层' in t: set_text(sh, 'AI分析层(L1)')
        elif '采集处理层' in t: set_text(sh, '设计优化层(L2)')
        elif '模型算法层' in t: set_text(sh, 'B-Rep建模层(L3)')
        elif '交互应用层' in t: set_text(sh, 'FEA仿真层(L4)')
        elif '企业产品' in t and '设计图库' in t: set_text(sh, 'STEP\n几何库')
        elif '创意图库' in t: set_text(sh, '参数化\n模板库')
        elif '工艺知识库' in t: set_text(sh, '材料\n数据库')
        elif '工业设计' in t and '行业数据' in t: set_text(sh, '求解器\n模型库')

# Add L5 text box
txBox = s.shapes.add_textbox(1*914400, 6.5*914400, 8*914400, 0.5*914400)
txBox.text_frame.text = 'STEP导出层(L5): ISO 10303-21 AP214/AP242 | IGES | STL'
txBox.text_frame.paragraphs[0].font.size = Pt(12)

# SLIDE 10 - AI Agent → L1 AI Analysis
s = prs.slides[9]
for sh in all_shapes(s):
    if sh.has_text_frame:
        t = sh.text_frame.text.strip()
        if '感知智能体架构设计' in t: set_text(sh, 'AI分析层架构设计 (Layer 1)')
        elif 'AI-Agent' in t: set_text(sh, 'DeepSeek\nLLM Analyzer')
        elif '对话流' in t: set_text(sh, 'NLP需求\n解析流水线')
        elif '可视化处理' in t: set_text(sh, '设计提案\n生成器')
        elif '数据检索' in t: set_text(sh, '规则引擎\n回退机制')
        elif '引入多模型协同' in t: set_text(sh, '● 双引擎架构：DeepSeek LLM(主) + 规则解析器(回退)\n● 支持6种设计领域模板(梁/轴/齿轮/支架/容器/柱)\n● 多策略提案：轻量/经济/性能/平衡 4种方案\n● FEA反馈闭环：最多3轮迭代优化')

# SLIDE 11 - AI Flow
s = prs.slides[10]
for sh in all_shapes(s):
    if sh.has_text_frame:
        t = sh.text_frame.text.strip()
        if '感知智能体开发流程' in t: set_text(sh, 'AI分析层处理流程')
        elif '自然语言交互' in t: set_text(sh, '自然语言\n设计需求输入')
        elif '感性工学' in t and '五大维度' in t: set_text(sh, '领域模板\n自动匹配')
        elif '检索结果' in t and '资源列表' in t: set_text(sh, '结构化需求\nDesignRequirement')
        elif '卡片工具' in t: set_text(sh, '多策略\n提案生成')
        elif '最终输出' in t and '可视化图片集' in t: set_text(sh, '设计变量\n+ 几何模板')

# SLIDE 12 - AI Features
s = prs.slides[11]
for sh in all_shapes(s):
    if sh.has_text_frame:
        t = sh.text_frame.text.strip()
        if '技能要点一' in t: set_text(sh, '核心技术一 | AI智能分析层')
        elif '使用感知智能体' in t: set_text(sh, '核心能力：自然语言需求解析与设计参数自动提取')
        elif '挖掘用户需求' in t: set_text(sh, 'NLP需求解析 → 参数提取 → 模板匹配')
        elif '人机交互维度' in t: set_text(sh, '梁分析领域\n挠度/弯曲/屈曲/截面特性')
        elif '情感分析维度' in t: set_text(sh, '齿轮设计领域\n模数/齿数/压力角/接触强度')
        elif '个性化设计维度' in t: set_text(sh, '压力容器领域\n壁厚/环向应力/封头设计')
        elif '材质与质感维度' in t: set_text(sh, '轴类设计领域\n阶梯轴/键槽/轴承位')
        elif '环境感知维度' in t: set_text(sh, '支架/柱类领域\n截面优化/屈曲校核')

# SLIDE 13 - Dual Engine
s = prs.slides[12]
for sh in all_shapes(s):
    if sh.has_text_frame:
        t = sh.text_frame.text.strip()
        if '搭建图片可视化子工作流' in t: set_text(sh, '双引擎架构：DeepSeek LLM + 规则解析器回退')
        elif '创建工作流' in t: set_text(sh, 'LLM解析')
        elif '创建卡片' in t: set_text(sh, '领域识别')
        elif '在智能体添加工作流' in t: set_text(sh, '参数提取')
        elif '添加快捷指令' in t: set_text(sh, '模板映射')
        elif '输入变量值' in t: set_text(sh, '提案输出')

# SLIDE 14 - Optimization Layer
s = prs.slides[13]
for sh in all_shapes(s):
    if sh.has_text_frame:
        t = sh.text_frame.text.strip()
        if '设计类大模型创新应用思路' in t: set_text(sh, '设计优化层思路 (Layer 2)')
        elif '技能要点二' in t: set_text(sh, '核心技术二 | 设计优化层')
        elif '感知智能体' in t and '构建用户意向图集' in t: set_text(sh, '参数定义\nVariableDefinition')
        elif '训练LoRA模型' in t: set_text(sh, '优化搜索\nGridSearch/\nNelderMead')
        elif '依据用户意向' in t: set_text(sh, '迭代寻优，找到满足多目标的最优设计参数组合')
        elif 'AI生成精准匹配' in t: set_text(sh, '最优参数驱动B-Rep内核自动生成几何模型')
        elif '调用设计类模型' in t and 'Stable' in t: set_text(sh, '综合评分\nDesignEvaluator\n多求解器加权')
        elif '2000+图片' in t: set_text(sh, '2种策略')
        elif '10-20张图片' in t: set_text(sh, '3+求解器')
        elif '网络图片爬取' in t: set_text(sh, '梁求解器')
        elif '企业设计图库检索' in t: set_text(sh, '压力容器')
        elif '创意元素图库选取' in t: set_text(sh, '齿轮接触')

# SLIDE 15 - Optimization Advantages
s = prs.slides[14]
for sh in all_shapes(s):
    if sh.has_text_frame:
        t = sh.text_frame.text.strip()
        if 'LoRA微调技术优势' in t: set_text(sh, '设计优化算法优势')
        elif '项目选择LoRA的原因' in t: set_text(sh, '两种优化策略对比：')
        elif '训练速度快' in t: set_text(sh, '网格搜索\n全覆盖无遗漏')
        elif '显存占用低' in t: set_text(sh, 'Nelder-Mead\n高效收敛')
        elif '任务适配强' in t: set_text(sh, '多求解器\n综合评分')
        elif '部署灵活性高' in t: set_text(sh, '参数映射\n自动驱动')
        elif '风格控制准' in t: set_text(sh, '反馈循环\n闭环优化')
        elif '学术论文' in t: set_text(sh, '算法原理')
        elif '产业应用' in t: set_text(sh, '工程应用')
        elif 'Edward Hu' in t: set_text(sh, '网格搜索策略：在参数空间中均匀采样，确保找到全局最优解；Nelder-Mead单纯形法：通过反射、扩张、收缩操作下山，收敛快、不依赖梯度。')
        elif '医疗领域' in t: set_text(sh, '梁设计：截面特性(I/A/S)实时计算→挠度/弯曲/屈曲自动校核\n压力容器：壁厚优化→环向应力校核→自动调整→输出最优尺寸\n齿轮设计：模数/齿数/压力角→接触强度+弯曲强度双目标评分')

# SLIDE 16 - Optimization Pipeline
s = prs.slides[15]
for sh in all_shapes(s):
    if sh.has_text_frame:
        t = sh.text_frame.text.strip()
        if 'LoRA模型训练微调主要流程' in t: set_text(sh, '设计优化流水线 (Layer 2)')
        elif '感知智能体输出' in t: set_text(sh, 'AI分析层输出\nDesignRequirement')
        elif 'AI自动标注' in t: set_text(sh, '参数提取\nVariableDefinition')
        elif '调用设计类模型' in t and 'Stable' in t: set_text(sh, '策略选择\nGridSearch/\nNelderMead')
        elif '更新训练集' in t: set_text(sh, '参数映射\nParamMapping')
        elif '训练相关参数' in t: set_text(sh, '多求解器评分\nBeam/PV/Gear')
        elif '学习率与优化器设置' in t: set_text(sh, '综合评估\nDesignEvaluator')
        elif '模型神经网络' in t: set_text(sh, '收敛判断')
        elif '模型迭代' in t: set_text(sh, '调整搜索')
        elif '需优化' in t: set_text(sh, '需调整')
        elif '达标' in t: set_text(sh, '达标')
        elif 'SD-trainer' in t: set_text(sh, '优化配置')
        elif '输出' in t and '最终模型' in t: set_text(sh, '输出最优参数')
        elif '训练参数配置' in t: set_text(sh, '策略配置')

# SLIDE 17-19 - Parameter tuning
for idx, title in [(16,'优化参数对梁设计的影响'), (17,'优化参数对齿轮/容器的影响'), (18,'多目标优化与Pareto分析')]:
    s = prs.slides[idx]
    for sh in all_shapes(s):
        if sh.has_text_frame:
            t = sh.text_frame.text.strip()
            if '三大关键参数对台灯' in t: set_text(sh, title)
            elif '三大关键参数对各类工业' in t: set_text(sh, title)
            elif '技能展示' in t and '台灯' in t: set_text(sh, '案例：梁结构参数自动寻优')
            elif 'SD-trainer' in t: set_text(sh, '参数配置')
            elif '学习率' in t: set_text(sh, '截面宽度')
            elif '网络维度' in t: set_text(sh, '截面高度')
            elif '训练轮数' in t: set_text(sh, '迭代轮次')
            elif '针对工业设计场景' in t: set_text(sh, '针对不同工程领域优化分析')
            elif '用户意向图集' in t and '预处理' in t: set_text(sh, '需求参数预处理')
            elif '训练' in t and 'LoRA模型' in t: set_text(sh, '优化搜索')

# SLIDE 20 - Evaluation
s = prs.slides[19]
for sh in all_shapes(s):
    if sh.has_text_frame:
        t = sh.text_frame.text.strip()
        if '技能展示2：模型训练的评估与优化' in t: set_text(sh, '优化结果评估与验证')
        elif 'SD-trainer' in t: set_text(sh, '评估配置')
        elif '用户意向图集预处理' in t: set_text(sh, '参数预处理+约束检查')
        elif '人评' in t: set_text(sh, '工程校核')
        elif '机评' in t: set_text(sh, '自动评分')
        elif '功能性设计' in t: set_text(sh, '强度刚度\n挠度/应力/屈曲')
        elif '关键元素形状' in t: set_text(sh, '截面特性\nI/A/S/J计算')
        elif '样本一' in t: set_text(sh, '方案一')
        elif '样本二' in t: set_text(sh, '方案二')

# SLIDE 21 - B-Rep Kernel
s = prs.slides[20]
for sh in all_shapes(s):
    if sh.has_text_frame:
        t = sh.text_frame.text.strip()
        if '工业产品AI设计平台' in t: set_text(sh, 'B-Rep几何建模内核')
        elif '平台功能框架' in t: set_text(sh, '内核功能架构')
        elif '设计模型广场' in t: set_text(sh, '基本体库 7种')
        elif '台' in t and '灯' in t: set_text(sh, 'Box')
        elif '扫地机器人' in t: set_text(sh, 'Cylinder')
        elif '蓝牙音箱' in t: set_text(sh, 'Sphere')
        elif 'VR眼镜' in t: set_text(sh, 'Torus')
        elif '设计灵感库' in t: set_text(sh, '特征操作 10种')
        elif 'AI辅助设计' in t: set_text(sh, '布尔运算 交/并/差')
        elif '需求交互' in t: set_text(sh, 'Extrude')
        elif '材质设计' in t: set_text(sh, 'Fillet')
        elif '提供几十种工业产品' in t: set_text(sh, 'Box/Cylinder/Sphere/Torus/Cone/Wedge/SteppedShaft')
        elif '生成2D/3D效果图' in t: set_text(sh, 'Extrude/Revolve/Fillet/Chamfer/Hole/Shell/Draft/Pattern/Thread/Gear')
        elif '提供丰富的创作灵感' in t: set_text(sh, 'Union/Subtract/Intersect — 完整4阶段流水线')

# SLIDE 22 - Topology+Geometry
s = prs.slides[21]
for sh in all_shapes(s):
    if sh.has_text_frame:
        t = sh.text_frame.text.strip()
        if '人机协同快速开发' in t: set_text(sh, 'B-Rep内核：拓扑+几何数据模型')
        elif '开发文档' in t: set_text(sh, '数据模型')
        elif '平台总代码量15000+' in t: set_text(sh, '内核72个Java文件，完全从零自研。拓扑几何分离 + 享元模式(GeometryFactory去重，容差1e-7)')
        elif '人工' in t: set_text(sh, '拓扑层')
        elif '协   同' in t: set_text(sh, '几何层')
        elif '全栈优化代码' in t: set_text(sh, 'B-Rep内核')
        elif '交互逻辑设计' in t: set_text(sh, 'Shell→Face→Loop→CoEdge→Edge→Vertex')
        elif '核心功能实现' in t: set_text(sh, '8曲线x6曲面享元工厂 + Vec3/Matrix3')
        elif '国内AI原生编程工具' in t: set_text(sh, 'Java 21: records + sealed classes')

# SLIDE 23 - Boolean
s = prs.slides[22]
for sh in all_shapes(s):
    if sh.has_text_frame:
        t = sh.text_frame.text.strip()
        if '人机协同平台开发' in t: set_text(sh, '布尔运算引擎：4阶段流水线')

# SLIDE 24 - Feature Ops
s = prs.slides[23]
for sh in all_shapes(s):
    if sh.has_text_frame:
        t = sh.text_frame.text.strip()
        if '技能展示1' in t and 'LoRA' in t: set_text(sh, '核心技术三：B-Rep几何内核 — 基本体与特征操作')
        elif '技能展示2' in t and '二维' in t: set_text(sh, '参数化建模：草图 + 约束求解 + 尺寸驱动')
        elif t == 'LoRA': set_text(sh, '基本体')
        elif '大模型' in t: set_text(sh, '特征操作')

# SLIDE 25 - 技能要点四：系统集成
s = prs.slides[24]
for sh in all_shapes(s):
    if sh.has_text_frame:
        t = sh.text_frame.text.strip()
        if '打印机规范操作演示' in t: set_text(sh, '核心技术四 | 系统集成：全链路自动化与标准化输出')
        elif '技能展示一' in t: set_text(sh, '系统集成架构：')
        elif '四点调平' in t: set_text(sh, 'L1→L5全链路集成：AI分析→参数优化→B-Rep建模→FEA仿真→STEP导出，全程自动化')
        elif '保障操作安全' in t: set_text(sh, 'FEA仿真层(L4)：HEX8六面体网格 + CG稀疏求解 + von Mises应力恢复 + 6类物理分析')
        elif '确保打印质量' in t: set_text(sh, 'STEP导出层(L5)：ISO 10303-21 AP214标准，多体装配exportMultiple，经Autodesk验证')
        elif '促进环境保护' in t: set_text(sh, '仿真反馈闭环：FEA结果自动反馈至优化层(L2)，驱动参数迭代，最多3轮闭环优化')

# SLIDE 26 - Multi-physics
s = prs.slides[25]
for sh in all_shapes(s):
    if sh.has_text_frame:
        t = sh.text_frame.text.strip()
        if '技能展示二' in t: set_text(sh, '多物理场分析：')
        elif '3D模型切片处理' in t: set_text(sh, 'STEP导出层：ISO 10303-21 (Layer 5)')
        elif '模型导入与检查' in t: set_text(sh, '静力分析')
        elif '打印参数设置' in t: set_text(sh, '模态分析')
        elif '支撑结构生成' in t: set_text(sh, '屈曲分析')
        elif '切片结构与预览' in t: set_text(sh, '疲劳分析')
        elif '导出G-code文件' in t: set_text(sh, '热/动态分析')

# SLIDE 27 - Export
s = prs.slides[26]
for sh in all_shapes(s):
    if sh.has_text_frame:
        t = sh.text_frame.text.strip()
        if '实物样品制作过程' in t: set_text(sh, 'STEP导出：ISO 10303-21 AP214标准')
        elif '结构拼装' in t: set_text(sh, 'HEADER→CARTESIAN_POINT→曲线→曲面→拓扑→CLOSED_SHELL→MANIFOLD_SOLID_BREP')
        elif '样品成型' in t: set_text(sh, '经 Autodesk Inventor / Fusion 360 验证兼容性')

# SLIDE 29 - Innovation 1
s = prs.slides[28]
for sh in all_shapes(s):
    if sh.has_text_frame:
        t = sh.text_frame.text.strip()
        if '全链数字流程优化' in t: set_text(sh, '5层端到端流水线：从需求到CAD模型的全程自动化')
        elif '数字化' in t: set_text(sh, 'AI分析')
        elif t == '样品\n制作': set_text(sh, '设计优化')
        elif '智能' in t and '交付' in t: set_text(sh, 'B-Rep建模')
        elif '需求' in t and '分析' in t: set_text(sh, 'FEA仿真')
        elif '模型' in t and '训练' in t: set_text(sh, 'STEP导出')

# SLIDE 30 - Innovation 2
s = prs.slides[29]
for sh in all_shapes(s):
    if sh.has_text_frame:
        t = sh.text_frame.text.strip()
        if '智能化、精准化、高效化' in t: set_text(sh, '"自研可控、AI驱动、全栈集成"')
        elif 'AI技术赋能工业设计核心环节' in t: set_text(sh, '自研B-Rep几何内核赋能CAD工业软件国产替代')
        elif '感知智能体开发' in t: set_text(sh, '● 自研B-Rep几何内核\n8种曲线x6种曲面x12个求交器，完全从零构建')
        elif '人机协同应用开发' in t: set_text(sh, '● AI+参数化闭环\nDeepSeek LLM→优化→B-Rep建模→FEA仿真→反馈迭代')

# SLIDE 31 - Innovation 3
s = prs.slides[30]
for sh in all_shapes(s):
    if sh.has_text_frame:
        t = sh.text_frame.text.strip()
        if '人机协同锤炼精品设计' in t: set_text(sh, '参数化建模+FEA仿真+STEP导出一体化')
        elif '人类决策引导' in t: set_text(sh, '参数驱动+几何求解+仿真验证+标准格式导出')
        elif '设计师' in t: set_text(sh, 'AI分析器')
        elif '智能体' in t: set_text(sh, 'B-Rep')
        elif '对话' in t: set_text(sh, 'FEA')
        elif '多轮引导' in t: set_text(sh, 'STEP')
        elif '单一依赖设计师过往经验' in t: set_text(sh, '传统CAD：手动建模+外部仿真')
        elif '大模型' in t: set_text(sh, '参数化')
        elif '理念文化' in t: set_text(sh, '6种曲面')
        elif '社会价值' in t: set_text(sh, '12求交器')
        elif '情感共鸣' in t: set_text(sh, '10种特征')
        elif '数据挖掘' in t: set_text(sh, '自动映射')
        elif '参数优化' in t: set_text(sh, '梯度下降')
        elif '原型推荐' in t: set_text(sh, '脏标记重建')
        elif '软件工程师单一主体' in t: set_text(sh, 'AI-ParamCAD：AI分析→优化→建模→仿真→导出')
        elif '软件工程师' in t: set_text(sh, '几何内核')
        elif 'AI工具' in t: set_text(sh, '仿真引擎')
        elif t == 'AI': set_text(sh, 'AI')
        elif '转    变' in t: set_text(sh, '核心优势')
        elif '需求分析' in t: set_text(sh, 'L1')
        elif '产品设计' in t: set_text(sh, 'L3')
        elif '平台开发' in t: set_text(sh, 'L4')
        elif '用户' in t and '对话' not in t and '需求' not in t: pass

# SLIDE 33 - Application
s = prs.slides[32]
for sh in all_shapes(s):
    if sh.has_text_frame:
        t = sh.text_frame.text.strip()
        if '阿联酋警察徽章' in t: set_text(sh, '成功构建10+种机械零件STEP模型（齿轮/阶梯轴/法兰套筒/角支架/轴承座/球体/锥台/带轮/底板/圆环），经Autodesk验证拓扑完整性。')
        elif '工艺品企业应用' in t: set_text(sh, '推广至CAD/CAM工业软件领域')
        elif '产教融合成效' in t: set_text(sh, '127+单元测试，覆盖率>85%，核心路径验证')
        elif '灯具生产企业应用' in t: set_text(sh, '推广至智能设计教学科研领域')

# SLIDE 34 - Application 2
s = prs.slides[33]
for sh in all_shapes(s):
    if sh.has_text_frame:
        t = sh.text_frame.text.strip()
        if '提高设计效率' in t: set_text(sh, '国产替代\n自研可控')
        elif '改进设计流程' in t: set_text(sh, '参数驱动\n自动优化')
        elif '提升用户体验' in t: set_text(sh, '仿真验证\n闭环迭代')
        elif '推动产业升级' in t: set_text(sh, '标准格式\n兼容生态')
        elif '智能门锁' in t: set_text(sh, '齿轮零件')
        elif '送餐机器人' in t: set_text(sh, '阶梯轴')
        elif '扫地机器人' in t: set_text(sh, '法兰套筒')
        elif '电动牙刷' in t: set_text(sh, '角支架')
        elif '蓝牙音响' in t: set_text(sh, '带轮零件')

# SLIDE 35 - Closing
s = prs.slides[34]
for sh in all_shapes(s):
    if sh.has_text_frame:
        t = sh.text_frame.text.strip()
        if 'AI 赋能设计' in t: set_text(sh, '自研B-Rep几何内核，驱动国产CAD新范式')

prs.save(DST)
print(f"Saved: {DST}")
print(f"Size: {os.path.getsize(DST)/1024/1024:.1f} MB")
print("Done — 35 slides modified")
