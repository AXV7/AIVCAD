"""
Pareto 前沿与多目标权衡分析 — 基于 AI-ParamCAD ScoreFunction 多目标评分体系
展示梁/压力容器/齿轮设计中的重量-安全系数-成本三方权衡
"""
import matplotlib.pyplot as plt
import numpy as np
import matplotlib.font_manager as fm

fm.fontManager.addfont('C:/Windows/Fonts/simhei.ttf')
plt.rcParams['font.family'] = 'SimHei'
plt.rcParams['axes.unicode_minus'] = False

np.random.seed(42)

# ── 生成设计候选数据 (模拟 ScoreFunction.DesignCandidate) ──

# 梁设计候选 (截面扫描)
n_beam = 200
beam_w = np.random.uniform(30, 100, n_beam)
beam_h = np.random.uniform(20, 100, n_beam)
L, F, E, sigma_y = 500.0, 2000.0, 200_000.0, 350.0
I_vals = beam_w * beam_h**3 / 12.0
c_vals = beam_h / 2.0
M_max = F * L
beam_stress = M_max * c_vals / I_vals
beam_sf = sigma_y / beam_stress
beam_deflection = F * L**3 / (3 * E * I_vals)
beam_weight = 7.85e-6 * beam_w * beam_h * L
beam_cost = beam_weight * 5.0  # steel 5 yuan/kg

# 评分 (基于 ScoreFunction 逻辑)
target_sf, target_def, target_weight = 1.5, 5.0, 2.0
beam_scores = np.ones(n_beam) * 100
# SF penalty
sf_violation = np.maximum(0, target_sf - beam_sf) / target_sf
beam_scores -= 50 * sf_violation**2
# Deflection penalty
def_violation = np.maximum(0, beam_deflection - target_def) / target_def
beam_scores -= 30 * def_violation**2
# Weight penalty
beam_scores -= 10 * beam_weight / target_weight
beam_scores = np.maximum(0, beam_scores)

# 可行标记
beam_feasible = (beam_sf >= 1.5) & (beam_deflection < 5.0)

# 压力容器候选
n_vessel = 150
vessel_r = np.random.uniform(50, 400, n_vessel)
vessel_t = np.random.uniform(2, 25, n_vessel)
vessel_p = 2.0
vessel_sh = vessel_p * vessel_r / vessel_t
vessel_sl = vessel_p * vessel_r / (2 * vessel_t)
vessel_vm = np.sqrt(vessel_sh**2 - vessel_sh * vessel_sl + vessel_sl**2)
vessel_sf = sigma_y / vessel_vm
vessel_sa = 2 * np.pi * (vessel_r + vessel_t / 2) * 1000  # 单位长度1m圆柱
vessel_weight = 7.85e-6 * vessel_sa * vessel_t
vessel_cost = vessel_weight * 5.0
vessel_valid = (vessel_t / vessel_r) < 0.1
vessel_feasible = (vessel_sf >= 1.5) & vessel_valid

# ── 绘图 ──
fig = plt.figure(figsize=(18, 11))
fig.patch.set_facecolor('#FAFBFC')

# ─── 1. 梁设计: 重量 vs 安全系数 (Pareto 前沿) ───
ax1 = fig.add_subplot(2, 3, 1)
ax1.set_facecolor('#FAFBFC')
# 可行方案
ax1.scatter(beam_weight[beam_feasible], beam_sf[beam_feasible],
            c=beam_scores[beam_feasible], cmap='RdYlGn', s=50, alpha=0.7,
            edgecolors='white', linewidth=0.3, label=f'可行方案 (n={beam_feasible.sum()})')
# 不可行方案
ax1.scatter(beam_weight[~beam_feasible], beam_sf[~beam_feasible],
            c='#BDC3C7', s=25, alpha=0.35, edgecolors='none',
            label=f'不可行方案 (n={(~beam_feasible).sum()})')

# 找 Pareto 前沿 (最大化SF, 最小化重量)
feasible_w = beam_weight[beam_feasible]
feasible_sf = beam_sf[beam_feasible]
feasible_score = beam_scores[beam_feasible]
sorted_idx = np.argsort(feasible_w)
pareto_x, pareto_y = [], []
max_sf_so_far = -np.inf
for idx in sorted_idx:
    if feasible_sf[idx] > max_sf_so_far:
        pareto_x.append(feasible_w[idx])
        pareto_y.append(feasible_sf[idx])
        max_sf_so_far = feasible_sf[idx]
ax1.plot(pareto_x, pareto_y, 'k-', linewidth=2.5, alpha=0.8, label='Pareto 前沿')
ax1.scatter(pareto_x, pareto_y, c='black', s=40, zorder=10, marker='D')

# 最佳方案
best_idx = np.argmax(beam_scores)
ax1.scatter(beam_weight[best_idx], beam_sf[best_idx], s=200, c='gold',
            edgecolors='black', linewidth=2, zorder=15, marker='*')
ax1.annotate(f'最佳\nW={beam_weight[best_idx]:.2f}kg SF={beam_sf[best_idx]:.1f}\nScore={beam_scores[best_idx]:.0f}',
             (beam_weight[best_idx], beam_sf[best_idx]),
             textcoords="offset points", xytext=(15, -15),
             fontsize=8, fontweight='bold',
             bbox=dict(boxstyle='round', fc='lightyellow', alpha=0.9))

ax1.axhline(y=1.5, color='red', linestyle='--', linewidth=1, alpha=0.5)
ax1.axvline(x=2.0, color='blue', linestyle='--', linewidth=1, alpha=0.5)
ax1.set_xlabel('重量 (kg)', fontsize=10)
ax1.set_ylabel('安全系数 SF', fontsize=10)
ax1.set_title('梁设计 Pareto 前沿\n(最大化安全系数, 最小化重量)', fontsize=11, fontweight='bold')
ax1.legend(fontsize=7, loc='upper right')
ax1.grid(True, alpha=0.3, color='#E5E5E5')
cbar1 = plt.colorbar(ax1.collections[0], ax=ax1, shrink=0.7)
cbar1.set_label('评分', fontsize=8)

# ─── 2. 梁设计: 三目标权衡 (重量-挠度-安全系数) ───
ax2 = fig.add_subplot(2, 3, 2, projection='3d')
ax2.set_facecolor('#FAFBFC')
sc2 = ax2.scatter(beam_weight[beam_feasible],
                  beam_deflection[beam_feasible],
                  beam_sf[beam_feasible],
                  c=beam_scores[beam_feasible], cmap='RdYlGn',
                  s=30, alpha=0.7, edgecolors='white', linewidth=0.2)
ax2.set_xlabel('重量 (kg)', fontsize=9)
ax2.set_ylabel('挠度 (mm)', fontsize=9)
ax2.set_zlabel('安全系数 SF', fontsize=9)
ax2.set_title('梁设计三目标权衡\n重量 ↓ / 挠度 ↓ / 安全系数 ↑', fontsize=11, fontweight='bold')
cbar2 = plt.colorbar(sc2, ax=ax2, shrink=0.6)
cbar2.set_label('评分', fontsize=8)

# ─── 3. 压力容器: 重量 vs 安全系数 ───
ax3 = fig.add_subplot(2, 3, 3)
ax3.set_facecolor('#FAFBFC')
ax3.scatter(vessel_weight[vessel_feasible], vessel_sf[vessel_feasible],
            c='#27AE60', s=40, alpha=0.6, edgecolors='white', linewidth=0.3,
            label=f'可行方案 (n={vessel_feasible.sum()})')
ax3.scatter(vessel_weight[~vessel_feasible], vessel_sf[~vessel_feasible],
            c='#BDC3C7', s=20, alpha=0.3, edgecolors='none',
            label=f'不可行 (n={(~vessel_feasible).sum()})')

# Pareto
fw = vessel_weight[vessel_feasible]
fsf = vessel_sf[vessel_feasible]
sorted_idx2 = np.argsort(fw)
px, py = [], []
max_sf = -np.inf
for idx in sorted_idx2:
    if fsf[idx] > max_sf:
        px.append(fw[idx])
        py.append(fsf[idx])
        max_sf = fsf[idx]
ax3.plot(px, py, 'k-', linewidth=2.5, alpha=0.8, label='Pareto 前沿')
ax3.scatter(px, py, c='black', s=30, zorder=10, marker='D')

# 最佳
best_vessel_idx = np.argmax(vessel_sf * np.where(vessel_feasible, 1, 0))
if vessel_feasible[best_vessel_idx]:
    ax3.scatter(vessel_weight[best_vessel_idx], vessel_sf[best_vessel_idx],
                s=200, c='gold', edgecolors='black', linewidth=2, zorder=15, marker='*')

ax3.axhline(y=1.5, color='red', linestyle='--', linewidth=1, alpha=0.5)
ax3.set_xlabel('重量 (kg)', fontsize=10)
ax3.set_ylabel('安全系数 SF', fontsize=10)
ax3.set_title('压力容器 Pareto 前沿\n(圆柱 p=2MPa 钢材)', fontsize=11, fontweight='bold')
ax3.legend(fontsize=7, loc='upper right')
ax3.grid(True, alpha=0.3, color='#E5E5E5')

# ─── 4. 评分函数热力图: 重量-安全系数平面的评分分布 ───
ax4 = fig.add_subplot(2, 3, 4)
ax4.set_facecolor('#FAFBFC')
w_grid = np.linspace(beam_weight.min(), beam_weight.max(), 60)
sf_grid = np.linspace(max(0.5, beam_sf.min()), beam_sf.max(), 60)
WW, SFSF = np.meshgrid(w_grid, sf_grid)
# 模拟评分函数
score_grid = np.ones_like(WW) * 100
sf_v = np.maximum(0, 1.5 - SFSF) / 1.5
score_grid -= 50 * sf_v**2
score_grid -= 10 * WW / 2.0
score_grid = np.maximum(0, score_grid)

im4 = ax4.contourf(WW, SFSF, score_grid, levels=20, cmap='RdYlGn', alpha=0.9)
cs4 = ax4.contour(WW, SFSF, score_grid, levels=[30, 50, 70, 85, 95],
                  colors='black', linewidths=1, linestyles='--')
ax4.clabel(cs4, inline=True, fontsize=8, fmt='Score=%.0f')
ax4.scatter(beam_weight[best_idx], beam_sf[best_idx], s=180, c='gold',
            edgecolors='black', linewidth=2, zorder=15, marker='*')
ax4.axhline(y=1.5, color='red', linewidth=1.5, alpha=0.6)
ax4.axvline(x=2.0, color='blue', linewidth=1.5, alpha=0.6)
ax4.set_xlabel('重量 (kg)', fontsize=10)
ax4.set_ylabel('安全系数 SF', fontsize=10)
ax4.set_title('评分函数等高线\nScore(W, SF) = 100 - SF罚 - W罚', fontsize=11, fontweight='bold')
cbar4 = plt.colorbar(im4, ax=ax4, shrink=0.82)
cbar4.set_label('综合评分', fontsize=9)

# ─── 5. 成本-安全系数-重量 气泡图 ───
ax5 = fig.add_subplot(2, 3, 5)
ax5.set_facecolor('#FAFBFC')
# 按重量分气泡大小
sizes = np.clip((3.0 - beam_weight[beam_feasible]) * 80, 15, 250)
sc5 = ax5.scatter(beam_cost[beam_feasible], beam_sf[beam_feasible],
                  s=sizes, c=beam_weight[beam_feasible],
                  cmap='viridis_r', alpha=0.7, edgecolors='white', linewidth=0.5)
ax5.axhline(y=1.5, color='red', linestyle='--', linewidth=1, alpha=0.5)
ax5.set_xlabel('成本 (元)', fontsize=10)
ax5.set_ylabel('安全系数 SF', fontsize=10)
ax5.set_title('成本-安全系数气泡图\n(气泡大小 = 重量, 颜色 = 重量)', fontsize=11, fontweight='bold')
cbar5 = plt.colorbar(sc5, ax=ax5, shrink=0.82)
cbar5.set_label('重量 (kg)', fontsize=9)
ax5.grid(True, alpha=0.3, color='#E5E5E5')

# ─── 6. 多域设计综合对比 (梁 vs 容器 vs 齿轮) ───
ax6 = fig.add_subplot(2, 3, 6)
ax6.set_facecolor('#FAFBFC')

# 模拟齿轮数据
np.random.seed(99)
n_gear = 80
gear_weight = np.random.uniform(0.5, 5.0, n_gear)
gear_sf = np.random.uniform(0.8, 5.0, n_gear)
gear_feasible = gear_sf >= 1.5

# 合并
domains = [
    (beam_weight[beam_feasible], beam_sf[beam_feasible], '#E74C3C', '梁设计',
     beam_scores[beam_feasible]),
    (vessel_weight[vessel_feasible], vessel_sf[vessel_feasible], '#2980B9', '压力容器',
     np.ones(vessel_feasible.sum()) * 75),
    (gear_weight[gear_feasible], gear_sf[gear_feasible], '#27AE60', '齿轮传动',
     np.ones(gear_feasible.sum()) * 80),
]

for w_vals, sf_vals, color, label, scores in domains:
    ax6.scatter(w_vals, sf_vals, c=color, s=35, alpha=0.55,
                edgecolors='white', linewidth=0.3, label=label)
    # 凸包
    if len(w_vals) > 2:
        points = np.column_stack([w_vals, sf_vals])
        from scipy.spatial import ConvexHull
        try:
            hull = ConvexHull(points)
            for simplex in hull.simplices:
                ax6.plot(points[simplex, 0], points[simplex, 1],
                         color=color, linewidth=1.5, alpha=0.4)
        except Exception:
            pass

ax6.axhline(y=1.5, color='red', linestyle='--', linewidth=1.5, alpha=0.6, label='SF=1.5 最小安全线')
ax6.set_xlabel('重量 (kg)', fontsize=10)
ax6.set_ylabel('安全系数 SF', fontsize=10)
ax6.set_title('多域设计空间对比\n(梁 / 压力容器 / 齿轮传动)', fontsize=11, fontweight='bold')
ax6.legend(fontsize=8, loc='upper right')
ax6.grid(True, alpha=0.3, color='#E5E5E5')

plt.suptitle('AI-ParamCAD 优化层 — 多目标 Pareto 权衡分析\n'
             'ScoreFunction(W, SF, delta, cost) = 100 - Sigma weight_i * violation_i^2',
             fontsize=14, fontweight='bold', y=1.01)
plt.tight_layout()
plt.savefig('E:/java/AI-ParamCAD/pareto_tradeoff.png', dpi=200,
            bbox_inches='tight', facecolor='#FAFBFC', edgecolor='none')
print('Done: E:/java/AI-ParamCAD/pareto_tradeoff.png')
plt.close()
