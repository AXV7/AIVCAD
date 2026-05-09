import matplotlib.pyplot as plt
from matplotlib.patches import FancyBboxPatch
import matplotlib.font_manager as fm

fm.fontManager.addfont('C:/Windows/Fonts/simhei.ttf')
plt.rcParams['font.family'] = 'SimHei'
plt.rcParams['axes.unicode_minus'] = False

fig, ax = plt.subplots(1, 1, figsize=(14, 11))
ax.set_xlim(0, 14)
ax.set_ylim(-0.8, 11)
ax.set_aspect('equal')
ax.axis('off')

C = {'l1':'#E74C3C','l2':'#F39C12','l3':'#2980B9','l4':'#27AE60',
     'l5':'#8E44AD','bg':'#FAFBFC','arr':'#95A5A6','txt':'#2C3E50',
     'dep':'#BDC3C7'}
fig.patch.set_facecolor(C['bg'])
ax.set_facecolor(C['bg'])

BW, BH = 7.2, 1.40     # 框尺寸
CX = 7.0                # 中心
GAP = 0.55              # 层间距
TOP = 9.00              # L1 顶部 y=10.40, 标题在10.75上方

# 计算各层底部 Y
bots = []
ty = TOP
for i in range(5):
    bots.append(ty - BH)
    ty = ty - BH - GAP
# 各层 top = bots[i]+BH, center = bots[i]+BH/2

def draw_layer(x, yb, color, title, items):
    ax.add_patch(FancyBboxPatch((x+0.08, yb-0.08), BW, BH,
        boxstyle='round,pad=0.12', fc='#0000000C', ec='none', zorder=0))
    ax.add_patch(FancyBboxPatch((x, yb), BW, BH,
        boxstyle='round,pad=0.12', fc='white', ec=color, linewidth=2.2, zorder=1))
    bar_h = 0.46
    ax.add_patch(FancyBboxPatch((x+0.02, yb+BH-bar_h), BW-0.04, bar_h,
        boxstyle='round,pad=0.06', fc=color, ec='none', alpha=0.94, zorder=2))
    ax.text(x+BW/2, yb+BH-bar_h/2, title, ha='center', va='center',
            fontsize=10, fontweight='bold', color='white', zorder=10)
    for i, item in enumerate(items):
        ax.text(x+0.25, yb+BH-bar_h-0.36 - i*0.33, item,
                ha='left', va='top', fontsize=8.2, color=C['txt'], zorder=10)

def arrow_d(y1, y2, c=None, lw=2.0):
    ax.annotate('', xy=(CX, y2), xytext=(CX, y1),
        arrowprops=dict(arrowstyle='->', color=c or C['arr'], lw=lw), zorder=5)

def arrow_r(x1, y1, x2, y2, c=None, lw=1.4, rad=0.0):
    ax.annotate('', xy=(x2, y2), xytext=(x1, y1),
        arrowprops=dict(arrowstyle='->', color=c or C['arr'], lw=lw,
            connectionstyle='arc3,rad=%s' % rad), zorder=5)

def tag(x, y, text, c=None, fs=7.0):
    ax.text(x, y, text, ha='center', va='center', fontsize=fs, color=c or C['arr'],
            bbox=dict(boxstyle='round,pad=0.10', fc='white', alpha=0.90,
                      ec=c or C['arr'], linewidth=0.6), zorder=8)

# ═══ 标题 ═══
ax.text(CX, 10.75, 'AI-ParamCAD  五层流水线架构',
        ha='center', va='center', fontsize=20, fontweight='bold', color=C['txt'])
ax.text(CX, 10.30, 'B-Rep 参数化 CAD + AI 驱动设计优化',
        ha='center', va='center', fontsize=9.5, color=C['arr'])

# ═══ 五层 ═══
layers_data = [
    (C['l1'], '第一层 · AI 分析层',
     ['IntentParser       自然语言需求解析',
      'SpecGenerator      参数化方案生成',
      'DesignOptimizer    设计目标自动优化']),
    (C['l2'], '第二层 · 优化层',
     ['ParamMapping       设计变量参数映射',
      'ParamOptimizer     遗传算法 / 粒子群 / 模拟退火',
      'ConstraintSolver   多约束联合求解']),
    (C['l3'], '第三层 · B-Rep 建模内核（基础层 · 零上层依赖）',
     ['api / topology     CadKernel · Shell · Face · Loop · Edge',
      'geometry           Curve / Surface / NURBS 几何体',
      'booleans           UNION / SUBTRACT / INTERSECT · 面分割缝合']),
    (C['l4'], '第四层 · 仿真层',
     ['MeshGenerator      自适应网格生成',
      'FeaSolver          有限元分析求解器',
      'Material            材料属性库 · 载荷工况']),
    (C['l5'], '第五层 · 导出层',
     ['StepExporter       STEP 导出 (AP203 / AP214)',
      'IgesExporter       IGES 导出',
      'StlExporter        STL 网格导出']),
]
for i, (c, title, items) in enumerate(layers_data):
    draw_layer(CX-BW/2, bots[i], c, title, items)

# ═══ 主流程 ↓ 箭头 ═══
flow = ['需求解析', '优化参数', '几何构建', '仿真验证']
for i in range(4):
    y1 = bots[i] - 0.06
    y2 = bots[i+1] + BH + 0.06
    arrow_d(y1, y2)
    tag(CX+1.6, (y1+y2)/2, flow[i], C['arr'], 7.0)

# ═══ 右侧：层间依赖关系 ═══
# 简洁表示：下方各层向上依赖 L3，L1 额外依赖 L2/L4
RX = CX + BW/2 + 0.40

# L5→L3  L4→L3  L2→L3  三条并排向上
for j, (src_idx, clr) in enumerate([(4, C['l5']), (3, C['l4']), (1, C['l2'])]):
    xpos = RX + j * 0.40
    y_src = bots[src_idx] + BH/2
    y_dst = bots[2] + BH/2
    arrow_r(xpos, y_src, xpos, y_dst, clr, 1.3, rad=0.12)

tag(RX+0.40, bots[2]+BH/2+0.35, 'L2 / L4 / L5\n均依赖第三层内核', C['l3'], 6.5)

# L1→L2
arrow_r(RX+1.40, bots[0]+BH*0.65, RX+1.40, bots[1]+BH*0.35, C['l1'], 1.3, rad=0.12)
tag(RX+1.90, (bots[0]+bots[1])/2+BH/2, 'L1 依赖\nL2 优化', C['l1'], 6.2)

# L1→L4 (长弧线)
arrow_r(RX+1.80, bots[0]+BH*0.7, RX+1.80, bots[3]+BH*0.3, C['l1'], 1.3, rad=0.30)
tag(RX+2.35, (bots[0]+bots[3])/2+BH/2, 'L1 依赖\nL4 仿真', C['l1'], 6.2)

# ═══ 底部图例 ═══
leg = [(C['l1'],'第一层  AI分析'), (C['l2'],'第二层  优化'),
       (C['l3'],'第三层  建模内核'), (C['l4'],'第四层  仿真'),
       (C['l5'],'第五层  导出')]
for i, (c, t) in enumerate(leg):
    xp = 2.5 + i * 2.0
    ax.plot(xp, -0.25, 's', color=c, markersize=8, markeredgewidth=0)
    ax.text(xp+0.22, -0.25, t, ha='left', va='center', fontsize=7.5, color=C['txt'])

ax.add_patch(FancyBboxPatch((0.8, -0.55), 12.4, 0.22,
    boxstyle='round,pad=0.04', fc='#FFF8E1', ec='#F9A825', linewidth=1, zorder=1))
ax.text(CX, -0.44,
    '依赖规则：第三层(建模内核) = 基础层，零上层依赖  |  '
    '第二/四/五层 → 仅依赖第三层  |  '
    '第一层 → 依赖第二层 + 第四层',
    ha='center', va='center', fontsize=6.8, color='#E65100', fontweight='bold', zorder=10)

plt.tight_layout(pad=0.3)
plt.savefig('E:/java/AI-ParamCAD/layers_architecture.png', dpi=200,
            bbox_inches='tight', facecolor=C['bg'], edgecolor='none')
print('Done: E:/java/AI-ParamCAD/layers_architecture.png')
plt.close()
