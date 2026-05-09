"""
材料对比分析图 — 基于 AI-ParamCAD Material 库
对比三种工程材料: AISI 1020 Steel / AL 6061-T6 / Ti-6Al-4V
"""
import matplotlib.pyplot as plt
import numpy as np
import matplotlib.font_manager as fm

fm.fontManager.addfont('C:/Windows/Fonts/simhei.ttf')
plt.rcParams['font.family'] = 'SimHei'
plt.rcParams['axes.unicode_minus'] = False

# ── 材料数据 (来自 Java Material.java) ──
materials = {
    'AISI 1020 钢': {
        'E_GPa': 200, 'yield_MPa': 350, 'ultimate_MPa': 420,
        'density_gcm3': 7.85, 'poisson': 0.29, 'cost_yuan_kg': 5.0,
        'color': '#5D6D7E', 'color_light': '#AAB7C4'
    },
    'AL 6061-T6': {
        'E_GPa': 69, 'yield_MPa': 276, 'ultimate_MPa': 310,
        'density_gcm3': 2.70, 'poisson': 0.33, 'cost_yuan_kg': 20.0,
        'color': '#2980B9', 'color_light': '#85C1E9'
    },
    'Ti-6Al-4V': {
        'E_GPa': 113.8, 'yield_MPa': 880, 'ultimate_MPa': 950,
        'density_gcm3': 4.43, 'poisson': 0.34, 'cost_yuan_kg': 150.0,
        'color': '#E74C3C', 'color_light': '#F1948A'
    },
}

names = list(materials.keys())
colors = [m['color'] for m in materials.values()]
colors_light = [m['color_light'] for m in materials.values()]

# ── 计算派生指标 (梁案例: 悬臂梁 L=500mm F=2000N, 截面50×60mm) ──
L, F, b, h = 500.0, 2000.0, 50.0, 60.0
I = b * h**3 / 12.0
c = h / 2.0
M_max = F * L  # 悬臂梁最大弯矩

beam_metrics = {}
for name, mat in materials.items():
    stress = M_max * c / I
    sf = mat['yield_MPa'] / stress
    area = b * h
    density_kg_mm3 = mat['density_gcm3'] * 1e-3 / 1e3  # g/cm3 -> kg/mm3
    weight = density_kg_mm3 * area * L
    cost = weight * mat['cost_yuan_kg']
    deflection = F * L**3 / (3 * mat['E_GPa'] * 1e3 * I)
    beam_metrics[name] = {
        'weight_kg': weight, 'cost_yuan': cost,
        'deflection_mm': deflection, 'safety_factor': sf,
        'stress_MPa': stress
    }

# ── 绘图 ──
fig = plt.figure(figsize=(18, 11))
fig.patch.set_facecolor('#FAFBFC')

# ─── 1. 力学性能分组柱状图 ───
ax1 = fig.add_subplot(2, 3, 1)
ax1.set_facecolor('#FAFBFC')
metrics_bar = ['弹性模量\n(GPa)', '屈服强度\n(MPa)', '极限强度\n(MPa)']
x = np.arange(len(metrics_bar))
width = 0.25
for i, (name, mat) in enumerate(materials.items()):
    vals = [mat['E_GPa'], mat['yield_MPa'], mat['ultimate_MPa']]
    bars = ax1.bar(x + i * width, vals, width, color=colors[i], alpha=0.88,
                   label=name, edgecolor='white', linewidth=0.5)
    for bar, val in zip(bars, vals):
        ax1.text(bar.get_x() + bar.get_width()/2, bar.get_height() + 3,
                 str(val), ha='center', fontsize=8, fontweight='bold')
ax1.set_xticks(x + width)
ax1.set_xticklabels(metrics_bar, fontsize=9)
ax1.set_ylabel('数值', fontsize=10)
ax1.set_title('力学性能对比', fontsize=11, fontweight='bold')
ax1.legend(fontsize=8)
ax1.grid(True, alpha=0.3, axis='y', color='#E5E5E5')

# ─── 2. 物理属性分组柱状图 ───
ax2 = fig.add_subplot(2, 3, 2)
ax2.set_facecolor('#FAFBFC')
metrics_phys = ['密度\n(g/cm3)', '泊松比\n(x100)', '成本\n(元/kg)']
x2 = np.arange(len(metrics_phys))
for i, (name, mat) in enumerate(materials.items()):
    vals = [mat['density_gcm3'], mat['poisson'] * 100, mat['cost_yuan_kg']]
    bars = ax2.bar(x2 + i * width, vals, width, color=colors[i], alpha=0.88,
                   label=name, edgecolor='white', linewidth=0.5)
    for bar, val in zip(bars, vals):
        ax2.text(bar.get_x() + bar.get_width()/2, bar.get_height() + 0.5,
                 f'{val:.1f}' if val < 100 else str(int(val)),
                 ha='center', fontsize=8, fontweight='bold')
ax2.set_xticks(x2 + width)
ax2.set_xticklabels(metrics_phys, fontsize=9)
ax2.set_ylabel('数值', fontsize=10)
ax2.set_title('物理属性 & 成本对比', fontsize=11, fontweight='bold')
ax2.legend(fontsize=8)
ax2.grid(True, alpha=0.3, axis='y', color='#E5E5E5')

# ─── 3. 雷达图 (多维度综合对比) ───
ax3 = fig.add_subplot(2, 3, 3, projection='polar')
ax3.set_facecolor('#FAFBFC')
categories = ['弹性模量', '屈服强度', '极限强度', '低密度\n(倒数)', '低成本\n(倒数)', '低泊松比\n(倒数)']
N = len(categories)
angles = np.linspace(0, 2 * np.pi, N, endpoint=False).tolist()
angles += angles[:1]

# 归一化到 0-10 分
def normalize_radar():
    raw = {}
    for name, mat in materials.items():
        raw[name] = [
            mat['E_GPa'] / 200 * 10,           # 弹性模量
            mat['yield_MPa'] / 880 * 10,        # 屈服强度
            mat['ultimate_MPa'] / 950 * 10,     # 极限强度
            (1 / mat['density_gcm3']) / (1/2.70) * 10,  # 低密度越好
            (1 / mat['cost_yuan_kg']) / (1/5.0) * 10,   # 低成本越好
            (1 / mat['poisson']) / (1/0.34) * 10,       # 低泊松比
        ]
    return raw

radar_data = normalize_radar()
for i, (name, mat) in enumerate(materials.items()):
    values = radar_data[name] + radar_data[name][:1]
    ax3.fill(angles, values, alpha=0.15, color=colors[i])
    ax3.plot(angles, values, color=colors[i], linewidth=2.2, label=name)
    ax3.scatter(angles[:-1], values[:-1], color=colors[i], s=40, zorder=5)

ax3.set_xticks(angles[:-1])
ax3.set_xticklabels(categories, fontsize=8)
ax3.set_ylim(0, 10)
ax3.set_yticks([2, 4, 6, 8, 10])
ax3.set_yticklabels(['2', '4', '6', '8', '10'], fontsize=7)
ax3.set_title('多维度综合对比 (归一化 0-10)', fontsize=11, fontweight='bold', pad=20)
ax3.legend(fontsize=7.5, loc='upper right', bbox_to_anchor=(1.3, 1.1))

# ─── 4. 梁案例: 重量 vs 成本气泡图 ───
ax4 = fig.add_subplot(2, 3, 4)
ax4.set_facecolor('#FAFBFC')
for i, (name, mat) in enumerate(materials.items()):
    bm = beam_metrics[name]
    sf = bm['safety_factor']
    size = sf * 100
    ax4.scatter(bm['weight_kg'], bm['cost_yuan'], s=size, color=colors[i],
                alpha=0.8, edgecolor='white', linewidth=1.5, zorder=5,
                label=f"{name}\n  (SF={sf:.1f})")
    ax4.annotate(f"{name}\n{bm['weight_kg']:.2f}kg {bm['cost_yuan']:.1f}元",
                 (bm['weight_kg'], bm['cost_yuan']),
                 textcoords="offset points", xytext=(10, -15),
                 fontsize=7.5, color=colors[i],
                 bbox=dict(boxstyle='round', fc='white', alpha=0.85))
ax4.set_xlabel('重量 (kg)', fontsize=10)
ax4.set_ylabel('成本 (元)', fontsize=10)
ax4.set_title('梁设计案例: 重量 vs 成本\n(悬臂梁 50×60mm L=500mm, 气泡=安全系数)', fontsize=11, fontweight='bold')
ax4.legend(fontsize=7.5)
ax4.grid(True, alpha=0.3, color='#E5E5E5')

# ─── 5. 比强度 / 比刚度 对比 ───
ax5 = fig.add_subplot(2, 3, 5)
ax5.set_facecolor('#FAFBFC')
# 比强度 = yield / density, 比刚度 = E / density
specific_strength = []
specific_stiffness = []
for name, mat in materials.items():
    specific_strength.append(mat['yield_MPa'] / mat['density_gcm3'])
    specific_stiffness.append(mat['E_GPa'] / mat['density_gcm3'])

x5 = np.arange(len(names))
width5 = 0.35
bars_ss = ax5.bar(x5 - width5/2, specific_strength, width5, color=colors_light,
                  alpha=0.9, label='比强度 (MPa.cm3/g)', edgecolor='white')
bars_se = ax5.bar(x5 + width5/2, specific_stiffness, width5, color=colors,
                  alpha=0.9, label='比刚度 (GPa.cm3/g)', edgecolor='white')
for bar, val in zip(bars_ss, specific_strength):
    ax5.text(bar.get_x() + bar.get_width()/2, bar.get_height() + 1,
             f'{val:.1f}', ha='center', fontsize=9, fontweight='bold')
for bar, val in zip(bars_se, specific_stiffness):
    ax5.text(bar.get_x() + bar.get_width()/2, bar.get_height() + 1,
             f'{val:.1f}', ha='center', fontsize=9, fontweight='bold')
ax5.set_xticks(x5)
ax5.set_xticklabels(names, fontsize=9)
ax5.set_ylabel('比强度 / 比刚度', fontsize=10)
ax5.set_title('轻量化指标: 比强度 & 比刚度\n(航空航天关键指标)', fontsize=11, fontweight='bold')
ax5.legend(fontsize=8)
ax5.grid(True, alpha=0.3, axis='y', color='#E5E5E5')

# ─── 6. 性能-成本矩阵 (散点 + 等高线) ───
ax6 = fig.add_subplot(2, 3, 6)
ax6.set_facecolor('#FAFBFC')

# 模拟多个候选设计的性能-成本分布
np.random.seed(123)
n_candidates = 80
# 钢: 低成本低性能区
steel_perf = np.random.normal(350, 40, n_candidates)
steel_cost = np.random.normal(5, 1.5, n_candidates)
# 铝: 中成本中性能区
al_perf = np.random.normal(276, 25, n_candidates)
al_cost = np.random.normal(20, 4, n_candidates)
# 钛: 高性能高成本区
ti_perf = np.random.normal(880, 50, n_candidates)
ti_cost = np.random.normal(150, 20, n_candidates)

ax6.scatter(steel_perf, steel_cost, c=colors[0], alpha=0.5, s=30,
            label=f'AISI 1020 钢', edgecolors='none')
ax6.scatter(al_perf, al_cost, c=colors[1], alpha=0.5, s=30,
            label=f'AL 6061-T6', edgecolors='none')
ax6.scatter(ti_perf, ti_cost, c=colors[2], alpha=0.5, s=30,
            label=f'Ti-6Al-4V', edgecolors='none')

# 绘制 Pareto 前沿 (最大化性能, 最小化成本)
all_perf = np.concatenate([steel_perf, al_perf, ti_perf])
all_cost = np.concatenate([steel_cost, al_cost, ti_cost])
# 简单近似: 找每个性能水平的最低成本
sorted_idx = np.argsort(all_perf)
pareto_x, pareto_y = [], []
min_cost_so_far = np.inf
for idx in sorted_idx[::-1]:  # 从高性能到低性能
    if all_cost[idx] < min_cost_so_far:
        pareto_x.append(all_perf[idx])
        pareto_y.append(all_cost[idx])
        min_cost_so_far = all_cost[idx]
ax6.plot(pareto_x, pareto_y, 'k--', linewidth=2, alpha=0.7, label='近似 Pareto 前沿')
ax6.fill_between(pareto_x, pareto_y, 200, alpha=0.05, color='green')
ax6.text(600, 120, 'Pareto 最优区域', fontsize=8, color='green')

ax6.set_xlabel('屈服强度 (MPa) — 越大越好 →', fontsize=10)
ax6.set_ylabel('成本 (元/kg) -- 越低越好', fontsize=10)
ax6.set_title('材料性能-成本 Pareto 前沿\n(最大化强度, 最小化成本)', fontsize=11, fontweight='bold')
ax6.legend(fontsize=7.5, loc='upper left')
ax6.grid(True, alpha=0.3, color='#E5E5E5')

plt.suptitle('AI-ParamCAD Material 库 — 工程材料对比分析',
             fontsize=15, fontweight='bold', y=1.01)
plt.tight_layout()
plt.savefig('E:/java/AI-ParamCAD/material_comparison.png', dpi=200,
            bbox_inches='tight', facecolor='#FAFBFC', edgecolor='none')
print('Done: E:/java/AI-ParamCAD/material_comparison.png')
plt.close()
