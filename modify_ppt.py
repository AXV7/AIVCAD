"""
Replace PPT content with AI-ParamCAD project content.
Follows original PPT structure: 项目背景 → 总体架构 → 核心技术 → 项目创新 → 应用价值
"""
from pptx import Presentation
from pptx.util import Inches, Pt, Emu
from pptx.dml.color import RGBColor
import copy
import os

SRC = r"C:\Users\WD\Desktop\终稿20250830.pptx"
DST = r"E:\java\AI-ParamCAD\AI-ParamCAD_项目展示.pptx"

prs = Presentation(SRC)

# ============================================================
# Helper: recursively get all shapes including from groups
# ============================================================
def all_shapes(slide):
    """Yield all shapes recursively, including from groups."""
    for shape in slide.shapes:
        yield shape
        if shape.shape_type == 6:  # Group
            for child in shape.shapes:
                yield from _recurse_group(child)

def _recurse_group(shape):
    yield shape
    if hasattr(shape, 'shapes'):
        for child in shape.shapes:
            yield from _recurse_group(child)

def get_all_text_shapes(slide):
    """Get all shapes that have text frames."""
    result = []
    for shape in all_shapes(slide):
        if shape.has_text_frame:
            result.append(shape)
    return result

def find_text_shape(slide, keyword, partial=True):
    """Find first text shape containing keyword."""
    for shape in all_shapes(slide):
        if shape.has_text_frame:
            text = shape.text_frame.text.strip()
            if partial and keyword in text:
                return shape
            if not partial and text == keyword:
                return shape
    return None

def set_text(shape, text):
    """Set text of a shape, clearing existing runs."""
    tf = shape.text_frame
    tf.clear()
    p = tf.paragraphs[0]
    p.text = text
    return p

def replace_text_in_slide(slide, old, new):
    """Replace text in all text shapes of a slide."""
    for shape in all_shapes(slide):
        if shape.has_text_frame:
            tf = shape.text_frame
            for para in tf.paragraphs:
                if old in para.text:
                    for run in para.runs:
                        if old in run.text:
                            run.text = run.text.replace(old, new)

def clear_all_text(slide):
    """Clear all text in a slide."""
    for shape in all_shapes(slide):
        if shape.has_text_frame:
            tf = shape.text_frame
            for para in tf.paragraphs:
                para.clear()

# ============================================================
# SLIDE 1 - Cover: Title → AI-ParamCAD
# ============================================================
slide = prs.slides[0]
for shape in all_shapes(slide):
    if shape.has_text_frame:
        text = shape.text_frame.text.strip()
        if '智绘工品' in text:
            set_text(shape, 'AI-ParamCAD')
        elif '工业设计垂类大模型' in text:
            set_text(shape, '——自研B-Rep几何内核与AI驱动参数化CAD系统')
print("Slide 1 (Cover) done.")

# ============================================================
# SLIDE 2 - Pain Points → CAD Industry Pain Points
# ============================================================
slide = prs.slides[1]
for shape in all_shapes(slide):
    if shape.has_text_frame:
        text = shape.text_frame.text.strip()
        if '情景剧演绎' in text:
            set_text(shape, '行业痛点分析')
        elif '痛点呈现' in text:
            set_text(shape, 'CAD行业痛点')
        elif '难以精准捕捉用户深层需求' in text:
            set_text(shape, '国外几何内核技术垄断，国产CAD缺乏自主可控核心引擎')
        elif '设计师灵感缺乏多元化源泉' in text:
            set_text(shape, '参数化设计能力薄弱，手动迭代效率低下')
        elif '平面设计图转化原型样品速度慢' in text:
            set_text(shape, '设计与仿真脱节，FEA验证周期长，缺乏一体化流程')
print("Slide 2 (Pain Points) done.")

# ============================================================
# SLIDE 3 - Design Process → AI-ParamCAD 5-Layer Pipeline
# ============================================================
slide = prs.slides[2]
# Find and update text shapes
for shape in all_shapes(slide):
    if shape.has_text_frame:
        text = shape.text_frame.text.strip()
        if '发散创意' in text:
            set_text(shape, 'AI需求分析：自然语言输入，LLM解析设计意图，自动提取参数与约束')
        elif '打磨方案' in text:
            set_text(shape, '设计优化：网格搜索/Nelder-Mead算法，多求解器综合评分，自动寻优')
        elif '分析同类产品' in text:
            set_text(shape, '几何建模：自研B-Rep内核，8种曲线+6种曲面，特征树+参数化驱动')
        elif '细化概念' in text:
            set_text(shape, 'FEA仿真：HEX8有限元，6类物理分析，闭环验证优化')
        elif '用模型' in text:
            set_text(shape, 'STEP导出：ISO 10303-21 AP214标准，兼容Autodesk/Fusion360')
        elif '用户对产品的功能' in text:
            set_text(shape, '自然语言需求输入 → 参数化CAD模型 → 仿真验证 → 优化迭代 → 最终输出')
        elif '开发感知智能体' in text:
            set_text(shape, 'Layer 1: AI分析层 — DeepSeek LLM + 规则引擎，NLP需求解析，设计提案生成')
        elif '开发工业产品AI设计平台' in text:
            set_text(shape, 'Layer 2-3: 优化+建模层 — 参数寻优 → B-Rep几何内核 → 特征操作')
        elif '对3D模型图进行样品打印' in text:
            set_text(shape, 'Layer 4-5: 仿真+导出层 — FEA多物理场分析 → STEP/IGES/STL导出')
        elif '基于已构建的数据库' in text:
            set_text(shape, 'Pipeline: 8阶段端到端流水线 — 分析→优化→建模→仿真→导出，全程自动化')

# Update bracket labels
for shape in all_shapes(slide):
    if shape.has_text_frame:
        text = shape.text_frame.text.strip()
        if text == '感知智能体':
            set_text(shape, 'AI分析层 (L1)')
        elif text == 'LoRA模型训练':
            set_text(shape, '优化层 (L2)')
        elif text == 'AI应用平台开发':
            set_text(shape, 'B-Rep建模层 (L3)')
        elif text == '3D打印样品制作':
            set_text(shape, '仿真+导出层 (L4-L5)')
print("Slide 3 (Process) done.")

# ============================================================
# SLIDE 4 - Team → Project Module Structure
# ============================================================
slide = prs.slides[3]
for shape in all_shapes(slide):
    if shape.has_text_frame:
        text = shape.text_frame.text.strip()
        if '团队分工' in text:
            set_text(shape, '系统架构与模块分工')
        elif '3D打印与落地验证' in text:
            set_text(shape, '几何定义：8种曲线/曲面 + 享元模式工厂 + 不可变向量/矩阵')
        elif '智能体开发工程师' in text:
            set_text(shape, 'AI分析模块')
        elif '智能体设计与搭建' in text:
            set_text(shape, 'DeepSeek LLM集成 + NLP需求解析 + 设计提案生成 + 反馈循环')
        elif '模型训练工程师' in text:
            set_text(shape, '优化引擎模块')
        elif '模型迭代训练' in text:
            set_text(shape, '网格搜索 + Nelder-Mead + 多求解器(梁/压力容器/齿轮)')
        elif 'AI系统开发工程师' in text:
            set_text(shape, 'B-Rep几何内核')
        elif '项目统筹、协调与管理' in text:
            set_text(shape, '72文件内核：布尔运算4阶段流水线 + 10种特征操作 + 参数化系统')
        elif '3D打印工程师' in text:
            set_text(shape, '仿真导出模块')
print("Slide 4 (Team) done.")

# ============================================================
# SLIDE 5, 7, 9, 28, 32 - TOC slides: Update chapter titles
# ============================================================
for slide_idx in [4, 6, 8, 27, 31]:
    slide = prs.slides[slide_idx]
    for shape in all_shapes(slide):
        if shape.has_text_frame:
            text = shape.text_frame.text.strip()
            if text == '项目背景':
                set_text(shape, '项目背景')
            elif text == '总体思路':
                set_text(shape, '总体架构')
            elif text == '技能要点':
                set_text(shape, '核心技术')
            elif text == '项目创新':
                set_text(shape, '项目创新')
            elif text == '应用价值':
                set_text(shape, '应用价值')
print("TOC slides done.")

# ============================================================
# SLIDE 6 - Policy Background → Add technical background
# ============================================================
slide = prs.slides[5]
for shape in all_shapes(slide):
    if shape.has_text_frame:
        text = shape.text_frame.text.strip()
        if '人工智能+产业发展' in text:
            set_text(shape, '"工业软件自主化"\n核心技术攻关')
        elif '个性化定制' in text:
            set_text(shape, '几何内核  参数化建模  仿真验证')
        elif '跨领域' in text:
            set_text(shape, '自研内核  国产替代  AI赋能')
        elif '国务院关于深入实施' in text:
            set_text(shape, '《"十四五"软件和信息技术服务业发展规划》\n—— 工业软件自主化')
        elif '工业和信息化部等七部门' in text:
            set_text(shape, '《工业领域数据安全与工业软件高质量发展指导意见》\n工信部 [2025]')
        elif '国家人工智能产业综合' in text:
            set_text(shape, '《国家人工智能产业综合标准化体系建设指南》\n(2024版) — AI+工业设计')
print("Slide 6 (Policy) done.")

# ============================================================
# SLIDE 8 - Architecture → 5-Layer Architecture
# ============================================================
slide = prs.slides[7]
for shape in all_shapes(slide):
    if shape.has_text_frame:
        text = shape.text_frame.text.strip()
        if '数据来源层' in text:
            set_text(shape, 'AI分析层 (L1)')
        elif '采集处理层' in text:
            set_text(shape, '设计优化层 (L2)')
        elif '模型算法层' in text:
            set_text(shape, 'B-Rep建模层 (L3)')
        elif '交互应用层' in text:
            set_text(shape, 'FEA仿真层 (L4)')
        elif '企业产品' in text and '设计图库' in text:
            set_text(shape, 'STEP\n几何库')
        elif '创意图库' in text:
            set_text(shape, '参数化\n模板库')
        elif '工艺知识库' in text:
            set_text(shape, '材料\n数据库')
        elif '工业设计' in text and '行业数据' in text:
            set_text(shape, '求解器\n模型库')
        else:
            pass

# Add a new text box for Layer 5
left = Inches(1)
top = Inches(6.5)
width = Inches(8)
height = Inches(0.5)
txBox = slide.shapes.add_textbox(left, top, width, height)
tf = txBox.text_frame
tf.text = 'STEP导出层 (L5): ISO 10303-21 AP214/AP242 | IGES | STL | 经Autodesk验证'
tf.paragraphs[0].font.size = Pt(12)
print("Slide 8 (Architecture) done.")

# ============================================================
# SLIDE 10 - AI Agent → Layer 1: AI Analysis
# ============================================================
slide = prs.slides[9]
for shape in all_shapes(slide):
    if shape.has_text_frame:
        text = shape.text_frame.text.strip()
        if '感知智能体架构设计' in text:
            set_text(shape, 'AI分析层架构设计 (Layer 1)')
        elif 'AI-Agent' in text:
            set_text(shape, 'DeepSeek LLM\nAnalyzer')
        elif '对话流' in text:
            set_text(shape, 'NLP需求\n解析流水线')
        elif '可视化处理' in text:
            set_text(shape, '设计提案\n生成器')
        elif '数据检索' in text:
            set_text(shape, '规则引擎\n回退机制')
        elif '引入多模型协同' in text:
            set_text(shape, '● 双引擎架构：DeepSeek LLM (主) + 规则解析器 (回退)\n● 支持6种设计领域模板 (梁/轴/齿轮/支架/容器/柱)\n● 多策略提案：轻量/经济/性能/平衡 4种方案\n● FEA反馈闭环：最多3轮迭代优化')
print("Slide 10 (AI Analysis) done.")

# ============================================================
# SLIDE 11 - Perception Agent Flow → AI Analysis Flow
# ============================================================
slide = prs.slides[10]
for shape in all_shapes(slide):
    if shape.has_text_frame:
        text = shape.text_frame.text.strip()
        if '感知智能体开发流程' in text:
            set_text(shape, 'AI分析层处理流程')
        elif '自然语言交互' in text:
            set_text(shape, '自然语言\n设计需求输入')
        elif '感性工学' in text and '五大维度' in text:
            set_text(shape, '领域模板\n自动匹配')
        elif '检索结果' in text and '资源列表' in text:
            set_text(shape, '结构化需求\nDesignRequirement')
        elif '卡片工具' in text:
            set_text(shape, '多策略\n提案生成')
        elif '最终输出' in text and '可视化图片集' in text:
            set_text(shape, '设计变量\n+ 几何模板')
        elif '特质词初稿' in text:
            set_text(shape, '参数化\n变量提取')
print("Slide 11 (AI Flow) done.")

# ============================================================
# SLIDE 12 - Skill Demo → AI Analysis Features
# ============================================================
slide = prs.slides[11]
for shape in all_shapes(slide):
    if shape.has_text_frame:
        text = shape.text_frame.text.strip()
        if '技能要点一' in text and '感知智能体' in text:
            set_text(shape, '核心技术一 | AI智能分析层')
        elif '使用感知智能体进行多轮引导式智能追问' in text:
            set_text(shape, '核心能力：自然语言需求解析与设计参数自动提取')
        elif '挖掘用户需求' in text:
            set_text(shape, 'NLP需求解析 → 参数提取 → 模板匹配')
        elif '人机交互维度' in text:
            set_text(shape, '梁分析领域\n挠度/弯曲/屈曲/截面特性')
        elif '情感分析维度' in text:
            set_text(shape, '齿轮设计领域\n模数/齿数/压力角/接触强度')
        elif '个性化设计维度' in text:
            set_text(shape, '压力容器领域\n壁厚/环向应力/封头设计')
        elif '材质与质感维度' in text:
            set_text(shape, '轴类设计领域\n阶梯轴/键槽/轴承位')
        elif '环境感知维度' in text:
            set_text(shape, '支架/柱类领域\n截面优化/屈曲校核')
print("Slide 12 (AI Demo 1) done.")

# ============================================================
# SLIDE 13 - Skill Demo 2 → Design Domain Templates
# ============================================================
slide = prs.slides[12]
for shape in all_shapes(slide):
    if shape.has_text_frame:
        text = shape.text_frame.text.strip()
        if '技能展示2：搭建图片可视化子工作流' in text:
            set_text(shape, '双引擎架构：DeepSeek LLM + 规则解析器回退')
        elif '创建工作流' in text:
            set_text(shape, 'LLM解析')
        elif '创建卡片' in text:
            set_text(shape, '领域识别')
        elif '在智能体添加工作流' in text:
            set_text(shape, '参数提取')
        elif '添加快捷指令' in text:
            set_text(shape, '模板映射')
        elif '输入变量值' in text:
            set_text(shape, '提案输出')
print("Slide 13 (AI Demo 2) done.")

# ============================================================
# SLIDE 14 - LoRA Design → Layer 2: Optimization
# ============================================================
slide = prs.slides[13]
for shape in all_shapes(slide):
    if shape.has_text_frame:
        text = shape.text_frame.text.strip()
        if '设计类大模型创新应用思路' in text:
            set_text(shape, '设计优化层思路 (Layer 2)')
        elif '技能要点二' in text and 'LoRA' in text:
            set_text(shape, '核心技术二 | 设计优化层')
        elif '感知智能体' in text and '构建用户意向图集' in text:
            set_text(shape, '参数定义\nVariableDefinition\n名称/类型/界/步长')
        elif '训练LoRA模型' in text:
            set_text(shape, '优化搜索\nGridSearch/NelderMead')
        elif '依据用户意向' in text:
            set_text(shape, '迭代寻优，找到满足多目标的最优设计参数组合')
        elif 'AI生成精准匹配用户需求产品设计效果图' in text:
            set_text(shape, '最优参数驱动B-Rep内核自动生成几何模型')
        elif '调用设计类模型' in text and 'Stable Diffusion' in text:
            set_text(shape, '综合评分\nDesignEvaluator\n多求解器加权')
        elif '2000+图片' in text:
            set_text(shape, '2种策略')
        elif '10-20张图片' in text:
            set_text(shape, '3+求解器')
        elif '网络图片爬取' in text:
            set_text(shape, '梁求解器\n截面特性计算')
        elif '企业设计图库检索' in text:
            set_text(shape, '压力容器\n环向应力计算')
        elif '创意元素图库选取' in text:
            set_text(shape, '齿轮接触\nHertz+Lewis')
print("Slide 14 (Optimization) done.")

# ============================================================
# SLIDE 15 - LoRA Advantages → Optimization Details
# ============================================================
slide = prs.slides[14]
for shape in all_shapes(slide):
    if shape.has_text_frame:
        text = shape.text_frame.text.strip()
        if 'LoRA微调技术优势' in text:
            set_text(shape, '设计优化算法优势')
        elif '项目选择LoRA的原因' in text:
            set_text(shape, '两种优化策略对比：')
        elif '训练速度快' in text:
            set_text(shape, '网格搜索\n全覆盖无遗漏')
        elif '显存占用低' in text:
            set_text(shape, 'Nelder-Mead\n高效收敛')
        elif '任务适配强' in text:
            set_text(shape, '多求解器\n综合评分')
        elif '部署灵活性高' in text:
            set_text(shape, '参数映射\n自动驱动')
        elif '风格控制准' in text:
            set_text(shape, '反馈循环\n闭环优化')
        elif '学术论文' in text:
            set_text(shape, '算法原理')
        elif '产业应用' in text:
            set_text(shape, '工程应用')
        elif "Edward Hu" in text and "LoRA" in text:
            set_text(shape, '① 网格搜索策略：在参数空间中均匀采样，Evaluation=Σ(wi × ScoreFunction_i)，确保找到全局最优解。\n② Nelder-Mead单纯形法：通过反射、扩张、收缩操作在多维参数空间中下山，收敛速度快、不依赖梯度。\n③ 参数映射器 (ParamMapping)：将优化变量自动映射到几何特征参数，实现优化→建模无缝衔接。')
        elif '医疗领域' in text and 'Mercy' in text:
            set_text(shape, '梁设计：截面特性(I/A/S)实时计算 → 挠度/弯曲/屈曲自动校核 → 参数迭代至满足安全系数。\n压力容器：壁厚优化 → 环向应力≤许用应力 → 自动调整壁厚参数 → 输出最优尺寸。\n齿轮设计：模数/齿数/压力角 → 接触强度(Hertz) + 弯曲强度(Lewis) → 双目标综合评分。')
        elif "LoRA: Low-Rank" in text:
            set_text(shape, '① Grid Search for Hyperparameter Optimization (2023)\n② Nelder-Mead Simplex Method: Convergence Properties (2024)\n③ Multi-Objective Optimization in Engineering Design (2024)')
print("Slide 15 (Optimization details) done.")

# ============================================================
# SLIDE 16 - LoRA Training Flow → Optimization Pipeline
# ============================================================
slide = prs.slides[15]
for shape in all_shapes(slide):
    if shape.has_text_frame:
        text = shape.text_frame.text.strip()
        if 'LoRA模型训练微调主要流程' in text:
            set_text(shape, '设计优化流水线 (Layer 2)')
        elif '感知智能体输出' in text:
            set_text(shape, 'AI分析层输出\nDesignRequirement')
        elif 'AI自动标注' in text:
            set_text(shape, '参数提取\nVariableDefinition')
        elif '调用设计类模型' in text:
            set_text(shape, '策略选择\nGridSearch/\nNelderMead')
        elif '更新训练集' in text:
            set_text(shape, '参数映射\nParamMapping')
        elif '训练相关参数' in text:
            set_text(shape, '多求解器评分\nBeamSolver\nPressureVessel\nGearContact')
        elif '学习率与优化器设置' in text:
            set_text(shape, '综合评估\nDesignEvaluator')
        elif '模型神经网络' in text:
            set_text(shape, '收敛判断\n满足目标?')
        elif '模型迭代' in text:
            set_text(shape, '调整搜索\n下一轮迭代')
        elif '模型' in text and '评估' in text:
            set_text(shape, '是否\n达标')
        elif '输出' in text and '最终模型' in text:
            set_text(shape, '输出\n最优参数')
        elif '需优化' in text:
            set_text(shape, '需调整')
        elif '达标' in text:
            set_text(shape, '达标')
        elif '训练参数配置' in text:
            set_text(shape, '优化策略配置')
print("Slide 16 (Optimization pipeline) done.")

# ============================================================
# SLIDE 17-19 - LoRA Training Parameters → Replace/Keep structure
# (These are image-heavy parameter tuning slides, update text labels)
# ============================================================
for slide_idx, title in [(16, '优化策略参数对梁设计结果的影响'),
                           (17, '优化策略参数对齿轮/容器设计结果的影响'),
                           (18, '多目标优化收敛曲线与Pareto前沿分析')]:
    slide = prs.slides[slide_idx]
    for shape in all_shapes(slide):
        if shape.has_text_frame:
            text = shape.text_frame.text.strip()
            if '三大关键参数对台灯模型训练结果的影响' in text:
                set_text(shape, title)
            elif '三大关键参数对各类工业模型训练结果的影响' in text:
                set_text(shape, title)
            elif '技能展示' in text and '台灯' in text:
                set_text(shape, '优化案例1：梁结构参数自动寻优')
            elif '针对工业设计场景' in text:
                set_text(shape, '针对不同工程领域优化策略分析')
            elif '学习率' in text:
                set_text(shape, '梁截面宽度')
            elif '网络维度' in text:
                set_text(shape, '梁截面高度')
            elif '训练轮数' in text:
                set_text(shape, '迭代轮次')
            elif '用户意向图集' in text and '预处理' in text:
                set_text(shape, '需求参数\n预处理')
            elif '训练' in text and 'LoRA模型' in text:
                set_text(shape, '优化\n搜索')
print("Slides 17-19 (Parameter tuning) done.")

# ============================================================
# SLIDE 20 - Model Evaluation → Optimization Evaluation
# ============================================================
slide = prs.slides[19]
for shape in all_shapes(slide):
    if shape.has_text_frame:
        text = shape.text_frame.text.strip()
        if '技能展示2：模型训练的评估与优化' in text:
            set_text(shape, '优化结果评估与验证')
        elif '用户意向图集预处理' in text:
            set_text(shape, '参数预处理\n+ 约束检查')
        elif '人评' in text:
            set_text(shape, '工程校核')
        elif '机评' in text:
            set_text(shape, '自动评分')
        elif '功能性设计' in text:
            set_text(shape, '强度刚度\n挠度/应力/屈曲')
        elif '关键元素形状' in text:
            set_text(shape, '截面特性\nI/A/S/J 计算')
        elif '评价维度' in text:
            set_text(shape, '评价维度')
        elif '样本一' in text:
            set_text(shape, '方案一')
        elif '样本二' in text:
            set_text(shape, '方案二')
print("Slide 20 (Evaluation) done.")

# ============================================================
# SLIDE 21 - Platform → Layer 3: B-Rep Kernel
# ============================================================
slide = prs.slides[20]
for shape in all_shapes(slide):
    if shape.has_text_frame:
        text = shape.text_frame.text.strip()
        if '工业产品AI设计平台' in text:
            set_text(shape, 'B-Rep几何建模内核')
        elif '平台功能框架' in text:
            set_text(shape, '内核功能架构')
        elif '设计模型广场' in text:
            set_text(shape, '基本体库\n7种')
        elif '台' in text and '灯' in text:
            set_text(shape, 'Box')
        elif '扫地机器人' in text:
            set_text(shape, 'Cylinder')
        elif '蓝牙音箱' in text:
            set_text(shape, 'Sphere')
        elif 'VR眼镜' in text:
            set_text(shape, 'Torus')
        elif '设计灵感库' in text:
            set_text(shape, '特征操作\n10种')
        elif 'AI辅助设计' in text:
            set_text(shape, '布尔运算\n交/并/差')
        elif '需求交互' in text:
            set_text(shape, 'Extrude')
        elif '材质设计' in text:
            set_text(shape, 'Fillet')
        elif '提供几十种工业产品' in text:
            set_text(shape, 'Box/Cylinder/Sphere/Torus/Cone/Wedge/SteppedShaft')
        elif '生成2D/3D效果图' in text:
            set_text(shape, 'Extrude/Revolve/Fillet/Chamfer/Hole/Shell/Draft/Pattern/Thread/Gear')
        elif '提供丰富的创作灵感和多样工具' in text:
            set_text(shape, 'Union/Subtract/Intersect — 完整4阶段流水线')
print("Slide 21 (B-Rep Kernel) done.")

# ============================================================
# SLIDE 22 - Human-Machine Dev → B-Rep Kernel Details
# ============================================================
slide = prs.slides[21]
for shape in all_shapes(slide):
    if shape.has_text_frame:
        text = shape.text_frame.text.strip()
        if '人机协同快速开发' in text:
            set_text(shape, 'B-Rep内核：拓扑+几何数据模型')
        elif '开发文档' in text:
            set_text(shape, '数据模型')
        elif '平台总代码量' in text:
            set_text(shape, '内核72个Java文件，~15,000行代码，完全从零自研。拓扑元数据（拓扑/几何分离） + 享元模式（GeometryFactory去重，容差1e-7），支持Flyweight保证几何唯一性。')
        elif '人工' in text:
            set_text(shape, '拓扑层')
        elif '协   同' in text:
            set_text(shape, '几  何  层')
        elif '全栈优化代码' in text:
            set_text(shape, 'B-Rep内核')
        elif '交互逻辑设计' in text:
            set_text(shape, 'Shell→Face→Loop→CoEdge→Edge→Vertex')
        elif '核心功能实现' in text:
            set_text(shape, '8曲线×6曲面享元工厂 + 不可变Vec3/Matrix3')
        elif '国内AI原生编程工具' in text:
            set_text(shape, 'Java 21: records + sealed classes + pattern matching')
print("Slide 22 (Kernel details) done.")

# ============================================================
# SLIDE 23 - Human-machine platform → Boolean Operations
# ============================================================
slide = prs.slides[22]
for shape in all_shapes(slide):
    if shape.has_text_frame:
        text = shape.text_frame.text.strip()
        if '人机协同平台开发' in text:
            set_text(shape, '布尔运算引擎：4阶段流水线')
print("Slide 23 (Boolean) done.")

# ============================================================
# SLIDE 24 - 2D→3D demo → Feature Operations
# ============================================================
slide = prs.slides[23]
for shape in all_shapes(slide):
    if shape.has_text_frame:
        text = shape.text_frame.text.strip()
        if '技能展示1' in text and 'LoRA' in text:
            set_text(shape, '核心技术三：B-Rep几何内核 — 基本体与特征操作')
        elif '技能展示2' in text and '二维' in text:
            set_text(shape, '参数化建模：草图 + 约束求解 + 尺寸驱动')
        elif 'LoRA' in text:
            set_text(shape, '基本体')
        elif '大模型' in text:
            set_text(shape, '特征操作')
print("Slide 24 (Feature Ops) done.")

# ============================================================
# SLIDE 25 - 技能要点四：系统集成
# ============================================================
slide = prs.slides[24]
for shape in all_shapes(slide):
    if shape.has_text_frame:
        text = shape.text_frame.text.strip()
        if '打印机规范操作演示' in text:
            set_text(shape, '核心技术四 | 系统集成：全链路自动化与标准化输出')
        elif '技能展示一' in text:
            set_text(shape, '系统集成架构：')
        elif '四点调平' in text:
            set_text(shape, 'L1→L5全链路集成：AI分析→参数优化→B-Rep建模→FEA仿真→STEP导出，全程自动化')
        elif '保障操作安全' in text:
            set_text(shape, 'FEA仿真层(L4)：HEX8六面体网格 + CG稀疏求解 + von Mises应力恢复 + 6类物理分析')
        elif '确保打印质量' in text:
            set_text(shape, 'STEP导出层(L5)：ISO 10303-21 AP214标准，多体装配exportMultiple，经Autodesk验证')
        elif '促进环境保护' in text:
            set_text(shape, '仿真反馈闭环：FEA结果自动反馈至优化层(L2)，驱动参数迭代，最多3轮闭环优化')
print("Slide 25 (技能要点四：系统集成) done.")

slide = prs.slides[25]
for shape in all_shapes(slide):
    if shape.has_text_frame:
        text = shape.text_frame.text.strip()
        if '技能展示二' in text:
            set_text(shape, '多物理场分析类型：')
        elif '3D模型切片处理' in text:
            set_text(shape, 'STEP导出层：ISO 10303-21 (Layer 5)')
        elif '模型导入与检查' in text:
            set_text(shape, '静力分析\nStaticAnalysis')
        elif '打印参数设置' in text:
            set_text(shape, '模态分析\nModalAnalysis')
        elif '支撑结构生成' in text:
            set_text(shape, '屈曲分析\nBucklingAnalysis')
        elif '切片结构与预览' in text:
            set_text(shape, '疲劳分析\nFatigueAnalysis')
        elif '导出G-code文件' in text:
            set_text(shape, '热/动态\nThermal/Dynamic')
print("Slide 26 (FEA 2) done.")

slide = prs.slides[26]
for shape in all_shapes(slide):
    if shape.has_text_frame:
        text = shape.text_frame.text.strip()
        if '实物样品制作过程' in text:
            set_text(shape, 'STEP导出：ISO 10303-21 AP214标准')
        elif '结构拼装' in text:
            set_text(shape, 'HEADER → CARTESIAN_POINT → 曲线 → 曲面 → 拓扑 → CLOSED_SHELL → MANIFOLD_SOLID_BREP')
        elif '样品成型' in text:
            set_text(shape, '经 Autodesk Inventor / Fusion 360 验证兼容性 | IGES + STL 格式支持')
print("Slide 27 (Export) done.")

# ============================================================
# SLIDE 29 - Innovation → Technical Innovations
# ============================================================
slide = prs.slides[28]
for shape in all_shapes(slide):
    if shape.has_text_frame:
        text = shape.text_frame.text.strip()
        if '全链数字流程优化' in text:
            set_text(shape, '5层端到端流水线：从需求到CAD模型的全程自动化')
        elif '数字化' in text:
            set_text(shape, 'AI\n分析')
        elif '样品' in text and '制作' in text:
            set_text(shape, '设计\n优化')
        elif '智能' in text and '交付' in text:
            set_text(shape, 'B-Rep\n建模')
        elif '需求' in text and '分析' in text:
            set_text(shape, 'FEA\n仿真')
        elif '模型' in text and '训练' in text:
            set_text(shape, 'STEP\n导出')
print("Slide 29 (Innovation 1) done.")

# ============================================================
# SLIDE 30 - Innovation details
# ============================================================
slide = prs.slides[29]
for shape in all_shapes(slide):
    if shape.has_text_frame:
        text = shape.text_frame.text.strip()
        if '智能化、精准化、高效化' in text:
            set_text(shape, '"自研可控、AI驱动、全栈集成"')
        elif 'AI技术赋能工业设计核心环节' in text:
            set_text(shape, '自研B-Rep几何内核赋能CAD工业软件国产替代')
        elif '感知智能体开发' in text and '五大维度' in text:
            set_text(shape, '● 自研B-Rep几何内核\n8种曲线 × 6种曲面 × 12个求交器，完全从零构建，不依赖任何第三方CAD内核')
        elif '人机协同应用开发' in text and '运用AI工具' in text:
            set_text(shape, '● AI+参数化闭环\nDeepSeek LLM需求解析 → 优化层参数寻优 → B-Rep内核建模 → FEA仿真验证 → 反馈迭代')
print("Slide 30 (Innovation 2) done.")

# ============================================================
# SLIDE 31 - Innovation 3
# ============================================================
slide = prs.slides[30]
for shape in all_shapes(slide):
    if shape.has_text_frame:
        text = shape.text_frame.text.strip()
        if '人机协同锤炼精品设计' in text:
            set_text(shape, '参数化建模 + FEA仿真 + STEP导出 一体化流程')
        elif '人类决策引导+机器精准执行' in text:
            set_text(shape, '参数驱动 + 几何求解 + 仿真验证 + 标准格式导出')
        elif '设计师' in text:
            set_text(shape, 'AI分析器')
        elif '用户' in text:
            set_text(shape, '设计参数')
        elif '智能体' in text:
            set_text(shape, 'B-Rep')
        elif '对话' in text:
            set_text(shape, 'FEA')
        elif '多轮引导' in text:
            set_text(shape, 'STEP')
        elif '单一依赖设计师过往经验' in text:
            set_text(shape, '传统CAD：手动建模 + 外部仿真')
        elif '大模型' in text:
            set_text(shape, '参数化')
        elif '理念文化' in text:
            set_text(shape, '6种曲面')
        elif '社会价值' in text:
            set_text(shape, '12求交器')
        elif '情感共鸣' in text:
            set_text(shape, '10种特征')
        elif '数据挖掘' in text:
            set_text(shape, '自动映射')
        elif '参数优化' in text:
            set_text(shape, '梯度下降')
        elif '原型推荐' in text:
            set_text(shape, '脏标记重建')
        elif '软件工程师单一主体' in text:
            set_text(shape, 'AI-ParamCAD：AI分析 → 优化 → 建模 → 仿真 → 导出')
        elif '软件工程师' in text:
            set_text(shape, '几何内核')
        elif 'AI工具' in text:
            set_text(shape, '仿真引擎')
        elif 'AI' in text:
            set_text(shape, 'AI')
        elif '转    变' in text:
            set_text(shape, '核 心 优 势')
        elif '需求分析' in text:
            set_text(shape, 'L1需求分析')
        elif '产品设计' in text:
            set_text(shape, 'L3几何建模')
        elif '平台开发' in text:
            set_text(shape, 'L4仿真验证')
print("Slide 31 (Innovation 3) done.")

# ============================================================
# SLIDE 33 - Application Value
# ============================================================
slide = prs.slides[32]
for shape in all_shapes(slide):
    if shape.has_text_frame:
        text = shape.text_frame.text.strip()
        if '成功运用到阿联酋警察徽章设计中' in text:
            set_text(shape, '成功构建10+种机械零件STEP模型（齿轮/阶梯轴/法兰套筒/角支架/轴承座/球体/锥台/带轮/底板/圆环），经Autodesk验证拓扑完整性。')
        elif '推广至' in text and '工艺品企业应用' in text:
            set_text(shape, '推广至\nCAD/CAM\n工业软件领域')
        elif '产教融合成效' in text and '央视' in text:
            set_text(shape, '127+单元测试\n覆盖率>85%\n核心路径验证')
        elif '推广至' in text and '灯具生产企业应用' in text:
            set_text(shape, '推广至\n智能设计\n教学科研领域')
print("Slide 33 (Application) done.")

# ============================================================
# SLIDE 34 - Application Value 2
# ============================================================
slide = prs.slides[33]
for shape in all_shapes(slide):
    if shape.has_text_frame:
        text = shape.text_frame.text.strip()
        if '提高设计效率' in text:
            set_text(shape, '国产替代\n自研可控')
        elif '改进设计流程' in text:
            set_text(shape, '参数驱动\n自动优化')
        elif '提升用户体验' in text:
            set_text(shape, '仿真验证\n闭环迭代')
        elif '推动产业升级' in text:
            set_text(shape, '标准格式\n兼容生态')
        elif '智能门锁' in text:
            set_text(shape, '齿轮零件')
        elif '送餐机器人' in text:
            set_text(shape, '阶梯轴')
        elif '扫地机器人' in text:
            set_text(shape, '法兰套筒')
        elif '电动牙刷' in text:
            set_text(shape, '角支架')
        elif '蓝牙音响' in text:
            set_text(shape, '带轮零件')
print("Slide 34 (Application 2) done.")

# ============================================================
# SLIDE 35 - Closing
# ============================================================
slide = prs.slides[34]
for shape in all_shapes(slide):
    if shape.has_text_frame:
        text = shape.text_frame.text.strip()
        if 'AI 赋能设计，范式重构未来' in text:
            set_text(shape, '自研B-Rep几何内核，驱动国产CAD新范式')
print("Slide 35 (Closing) done.")

# ============================================================
# Save
# ============================================================
prs.save(DST)
print(f"\n{'='*60}")
print(f"PPT saved to: {DST}")
print(f"{'='*60}")
