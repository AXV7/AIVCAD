"""
设计空间热力图 — 基于 AI-ParamCAD 求解器参数扫描
展示梁截面和压力容器的二维设计空间, 着色为安全系数 / Von Mises 应力
"""
import matplotlib.pyplot as plt
import numpy as np
import matplotlib.font_manager as fm

fm.fontManager.addfont('C:/Windows/Fonts/simhei.ttf')
plt.rcParams['font.family'] = 'SimHei'
plt.rcParams['axes.unicode_minus'] = False

# ── 物理模型 (复现 Java 求解器逻辑) ──

def beam_safety_factor(width, height, length=500, force=2000, E=200000, yield_strength=350):
    """欧拉-伯努利悬臂梁: I = w*h³/12, δ = F*L³/(3EI), σ = M*c/I, SF = σ_y/σ_vm"""
    I = width * height**3 / 12.0
    c = height / 2.0
    deflection = force * length**3 / (3.0 * E * I)
    bending_moment = force * length
    bending_stress = bending_moment * c / I
    vm_stress = bending_stress  # 纯弯, 无扭转
    sf = yield_strength / vm_stress if vm_stress > 1e-9 else 99
    weight = 7.85e-6 * width * height * length
    return sf, deflection, vm_stress, weight

def vessel_safety_factor(radius, thickness, pressure=2.0, yield_strength=350):
    """薄壁圆柱压力容器: σ_h = p·R/t, σ_l = p·R/(2t), σ_vm = √(σ_h² - σ_h·σ_l + σ_l²)"""
    if thickness < 1e-6:
        return 0, 999, 0
    sh = pressure * radius / thickness
    sl = pressure * radius / (2.0 * thickness)
    vm = np.sqrt(sh**2 - sh * sl + sl**2)
    sf = yield_strength / vm if vm > 1e-9 else 99
    t_r_ratio = thickness / radius
    valid = t_r_ratio < 0.1  # 薄壁假设
    surface_area = 2 * np.pi * (radius + thickness / 2.0)
    weight = 7.85e-6 * surface_area * thickness
    return sf, vm, valid, weight

# ── 生成网格数据 ──
n = 80
# 梁设计空间: 宽度30-100mm × 高度20-100mm
w_vals = np.linspace(30, 100, n)
h_vals = np.linspace(20, 100, n)
W, H = np.meshgrid(w_vals, h_vals)
SF_beam = np.zeros_like(W)
Deflection = np.zeros_like(W)
Stress_beam = np.zeros_like(W)
Weight_beam = np.zeros_like(W)

for i in range(n):
    for j in range(n):
        sf, d, s, wgt = beam_safety_factor(W[i, j], H[i, j])
        SF_beam[i, j] = np.clip(sf, 0.1, 10)
        Deflection[i, j] = np.clip(d, 0.01, 50)
        Stress_beam[i, j] = s
        Weight_beam[i, j] = wgt

# 压力容器设计空间: 半径50-500mm × 壁厚2-30mm
r_vals = np.linspace(50, 500, n)
t_vals = np.linspace(2, 30, n)
R, T = np.meshgrid(r_vals, t_vals)
SF_vessel = np.zeros_like(R)
VM_vessel = np.zeros_like(R)
Valid_vessel = np.zeros_like(R, dtype=bool)

for i in range(n):
    for j in range(n):
        sf, vm, valid, _ = vessel_safety_factor(R[i, j], T[i, j])
        SF_vessel[i, j] = np.clip(sf, 0.05, 15)
        VM_vessel[i, j] = vm
        Valid_vessel[i, j] = valid

# ── 绘图 ──
fig = plt.figure(figsize=(18, 10))
fig.patch.set_facecolor('#FAFBFC')

# ─── 1. 梁安全系数热力图 ───
ax1 = fig.add_subplot(2, 3, 1)
im1 = ax1.contourf(W, H, SF_beam, levels=25, cmap='RdYlGn', alpha=0.92)
# 约束边界: SF=1.5 (目标最小安全系数)
cs1 = ax1.contour(W, H, SF_beam, levels=[1.0, 1.5, 2.0, 3.0, 5.0],
                  colors='black', linewidths=[1.2, 1.8, 1.2, 0.8, 0.6],
                  linestyles=['--', '-', '--', ':', ':'])
ax1.clabel(cs1, inline=True, fontsize=8, fmt='SF=%.1f')
ax1.set_xlabel('截面宽度 W (mm)', fontsize=10)
ax1.set_ylabel('截面高度 H (mm)', fontsize=10)
ax1.set_title('梁安全系数热力图\n悬臂梁 L=500mm F=2000N 钢材', fontsize=11, fontweight='bold')
cbar1 = plt.colorbar(im1, ax=ax1, shrink=0.82)
cbar1.set_label('安全系数 SF', fontsize=9)

# ─── 2. 梁挠度热力图 ───
ax2 = fig.add_subplot(2, 3, 2)
im2 = ax2.contourf(W, H, Deflection, levels=25, cmap='YlOrRd_r', alpha=0.92)
cs2 = ax2.contour(W, H, Deflection, levels=[0.5, 1.0, 2.0, 5.0, 10.0, 20.0],
                  colors='black', linewidths=0.8, linestyles='--')
ax2.clabel(cs2, inline=True, fontsize=7, fmt='%.1fmm')
ax2.set_xlabel('截面宽度 W (mm)', fontsize=10)
ax2.set_ylabel('截面高度 H (mm)', fontsize=10)
ax2.set_title('梁最大挠度热力图\n(越小越好)', fontsize=11, fontweight='bold')
cbar2 = plt.colorbar(im2, ax=ax2, shrink=0.82)
cbar2.set_label('挠度 δ (mm)', fontsize=9)

# ─── 3. 梁重量热力图 ───
ax3 = fig.add_subplot(2, 3, 3)
im3 = ax3.contourf(W, H, Weight_beam, levels=25, cmap='Blues', alpha=0.92)
cs3 = ax3.contour(W, H, Weight_beam, levels=[0.5, 1.0, 2.0, 3.0, 5.0],
                  colors='white', linewidths=0.8, linestyles='--')
ax3.clabel(cs3, inline=True, fontsize=7, fmt='%.1fkg')
ax3.set_xlabel('截面宽度 W (mm)', fontsize=10)
ax3.set_ylabel('截面高度 H (mm)', fontsize=10)
ax3.set_title('梁重量热力图\n(轻量化目标)', fontsize=11, fontweight='bold')
cbar3 = plt.colorbar(im3, ax=ax3, shrink=0.82)
cbar3.set_label('重量 (kg)', fontsize=9)

# ─── 4. 压力容器安全系数热力图 ───
ax4 = fig.add_subplot(2, 3, 4)
# 遮罩薄壁假设无效区域
SF_vessel_masked = np.ma.masked_where(~Valid_vessel, SF_vessel)
im4 = ax4.contourf(R, T, SF_vessel_masked, levels=25, cmap='RdYlGn', alpha=0.92)
# 无效区域打斜线
ax4.contourf(R, T, ~Valid_vessel, levels=[0.5, 1.5], colors='none',
             hatches=['////'], alpha=0.3)
cs4 = ax4.contour(R, T, SF_vessel, levels=[1.0, 1.5, 2.0, 3.0, 5.0, 10.0],
                  colors='black', linewidths=[1.2, 1.8, 1.2, 0.8, 0.6, 0.4],
                  linestyles=['--', '-', '--', ':', ':', ':'])
ax4.clabel(cs4, inline=True, fontsize=7, fmt='SF=%.1f')
ax4.set_xlabel('内半径 R (mm)', fontsize=10)
ax4.set_ylabel('壁厚 t (mm)', fontsize=10)
ax4.set_title('压力容器安全系数热力图\n圆柱 p=2MPa 钢材 (斜线=薄壁假设失效)', fontsize=11, fontweight='bold')
cbar4 = plt.colorbar(im4, ax=ax4, shrink=0.82)
cbar4.set_label('安全系数 SF', fontsize=9)

# ─── 5. 压力容器 Von Mises 应力热力图 ───
ax5 = fig.add_subplot(2, 3, 5)
VM_masked = np.ma.masked_where(~Valid_vessel, VM_vessel)
im5 = ax5.contourf(R, T, VM_masked, levels=25, cmap='coolwarm', alpha=0.92)
ax5.contourf(R, T, ~Valid_vessel, levels=[0.5, 1.5], colors='none',
             hatches=['////'], alpha=0.3)
cs5 = ax5.contour(R, T, VM_vessel, levels=[50, 100, 175, 350, 500, 700],
                  colors='black', linewidths=0.8, linestyles='--')
ax5.clabel(cs5, inline=True, fontsize=7, fmt='%.0fMPa')
ax5.set_xlabel('内半径 R (mm)', fontsize=10)
ax5.set_ylabel('壁厚 t (mm)', fontsize=10)
ax5.set_title('压力容器 Von Mises 应力热力图\n(越低越安全)', fontsize=11, fontweight='bold')
cbar5 = plt.colorbar(im5, ax=ax5, shrink=0.82)
cbar5.set_label('Von Mises 应力 (MPa)', fontsize=9)

# ─── 6. 约束边界叠加 (可行域可视化) ───
ax6 = fig.add_subplot(2, 3, 6)
ax6.set_facecolor('#FAFBFC')
# 可行域: SF >= 1.5 AND deflection < 5mm
feasible_beam = (SF_beam >= 1.5) & (Deflection < 5.0)
ax6.contourf(W, H, feasible_beam, levels=[0.5, 1.5], colors=['#FFCCCC', '#CCFFCC'], alpha=0.6)
ax6.contour(W, H, SF_beam, levels=[1.5], colors='#E74C3C', linewidths=2.5, linestyles='-')
ax6.contour(W, H, Deflection, levels=[5.0], colors='#2980B9', linewidths=2.5, linestyles='-')
# 标记最优区域
optimal_region = (SF_beam >= 1.5) & (Deflection < 5.0) & (Weight_beam < 1.5)
if optimal_region.any():
    ax6.contourf(W, H, optimal_region, levels=[0.5, 1.5], colors=['#90EE90'], alpha=0.9)
ax6.set_xlabel('截面宽度 W (mm)', fontsize=10)
ax6.set_ylabel('截面高度 H (mm)', fontsize=10)
ax6.set_title('可行域与最优域\n绿色=可行 SF≥1.5 & δ<5mm  深绿=最优 W<1.5kg', fontsize=11, fontweight='bold')

# 图例
from matplotlib.patches import Patch
from matplotlib.lines import Line2D
legend_elements = [
    Patch(facecolor='#CCFFCC', alpha=0.6, label='可行域 (SF≥1.5, δ<5mm)'),
    Patch(facecolor='#90EE90', alpha=0.9, label='最优域 (W<1.5kg)'),
    Patch(facecolor='#FFCCCC', alpha=0.6, label='不可行域'),
    Line2D([0], [0], color='#E74C3C', linewidth=2.5, label='SF=1.5 安全边界'),
    Line2D([0], [0], color='#2980B9', linewidth=2.5, label='δ=5mm 刚度边界'),
]
ax6.legend(handles=legend_elements, loc='upper left', fontsize=7.5)
ax6.grid(True, alpha=0.2)

plt.suptitle('AI-ParamCAD 优化层 — 设计空间探索热力图',
             fontsize=15, fontweight='bold', y=1.01)
plt.tight_layout()
plt.savefig('E:/java/AI-ParamCAD/design_space_heatmap.png', dpi=200,
            bbox_inches='tight', facecolor='#FAFBFC', edgecolor='none')
print('Done: E:/java/AI-ParamCAD/design_space_heatmap.png')
plt.close()
