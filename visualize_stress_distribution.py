"""
应力分布与挠度曲线图 — 基于 AI-ParamCAD BeamSolver (欧拉-伯努利梁理论)
展示三种支撑方式下沿梁长的挠度、弯矩、应力分布
"""
import matplotlib.pyplot as plt
import numpy as np
import matplotlib.font_manager as fm

fm.fontManager.addfont('C:/Windows/Fonts/simhei.ttf')
plt.rcParams['font.family'] = 'SimHei'
plt.rcParams['axes.unicode_minus'] = False

# ── 梁参数 (与 Java BeamSolver 一致) ──
L = 500.0        # mm
F = 2000.0       # N
E = 200_000.0    # MPa (Steel)
b, h = 50.0, 60.0  # 矩形截面 mm
I = b * h**3 / 12.0  # 惯性矩 mm⁴
c = h / 2.0           # 最远纤维距离 mm
yield_strength = 350.0  # MPa
n_pts = 300

x = np.linspace(0, L, n_pts)

# ── 计算函数 ──

def cantilever_deflection(x, L, F, E, I):
    """悬臂梁挠度: δ(x) = F·x²·(3L-x) / (6EI)"""
    return F * x**2 * (3*L - x) / (6 * E * I)

def cantilever_moment(x, L, F):
    """悬臂梁弯矩: M(x) = F·(L-x)"""
    return F * (L - x)

def simply_supported_deflection(x, L, F, E, I):
    """简支梁中点集中力挠度: 左半段 δ(x) = F·x·(3L²-4x²) / (48EI)"""
    d = np.zeros_like(x)
    for i, xi in enumerate(x):
        if xi <= L / 2:
            d[i] = F * xi * (3*L**2 - 4*xi**2) / (48 * E * I)
        else:
            xm = L - xi
            d[i] = F * xm * (3*L**2 - 4*xm**2) / (48 * E * I)
    return d

def simply_supported_moment(x, L, F):
    """简支梁弯矩: 左半段 M(x) = F·x/2, 右半段 M(x) = F·(L-x)/2"""
    m = np.zeros_like(x)
    for i, xi in enumerate(x):
        if xi <= L / 2:
            m[i] = F * xi / 2.0
        else:
            m[i] = F * (L - xi) / 2.0
    return m

def fixed_fixed_deflection(x, L, F, E, I):
    """两端固定梁中点集中力挠度"""
    d = np.zeros_like(x)
    for i, xi in enumerate(x):
        if xi <= L / 2:
            d[i] = F * xi**2 * (3*L - 4*xi) / (48 * E * I)
        else:
            xm = L - xi
            d[i] = F * xm**2 * (3*L - 4*xm) / (48 * E * I)
    return d

def fixed_fixed_moment(x, L, F):
    """两端固定梁弯矩: M(x) = F·(4x-L) / 8 (左) → F·(3L-4x) / 8 (右)"""
    m = np.zeros_like(x)
    for i, xi in enumerate(x):
        if xi <= L / 2:
            m[i] = F * (4*xi - L) / 8.0
        else:
            m[i] = F * (3*L - 4*xi) / 8.0
    return m

# ── 计算各方案 ──
def_cant = cantilever_deflection(x, L, F, E, I)
mom_cant = cantilever_moment(x, L, F)
def_ss = simply_supported_deflection(x, L, F, E, I)
mom_ss = simply_supported_moment(x, L, F)
def_ff = fixed_fixed_deflection(x, L, F, E, I)
mom_ff = fixed_fixed_moment(x, L, F)

# 弯曲应力 σ = M·c / I
stress_cant = np.abs(mom_cant) * c / I
stress_ss = np.abs(mom_ss) * c / I
stress_ff = np.abs(mom_ff) * c / I

# ── 绘图 ──
fig = plt.figure(figsize=(16, 11))
fig.patch.set_facecolor('#FAFBFC')
C = {'cant': '#E74C3C', 'ss': '#2980B9', 'ff': '#27AE60',
     'yield': '#F39C12', 'bg': '#FAFBFC', 'grid': '#E5E5E5'}

# ─── 1. 挠度曲线 ───
ax1 = fig.add_subplot(2, 3, 1)
ax1.set_facecolor(C['bg'])
ax1.fill_between(x, def_cant, alpha=0.15, color=C['cant'])
ax1.plot(x, def_cant, color=C['cant'], linewidth=2.2,
         label=f'悬臂梁 (δ_max={def_cant[-1]:.2f}mm)')
ax1.fill_between(x, def_ss, alpha=0.08, color=C['ss'])
ax1.plot(x, def_ss, color=C['ss'], linewidth=2.2,
         label=f'简支梁 (δ_max={np.max(def_ss):.2f}mm)')
ax1.fill_between(x, def_ff, alpha=0.08, color=C['ff'])
ax1.plot(x, def_ff, color=C['ff'], linewidth=2.2,
         label=f'两端固定 (δ_max={np.max(def_ff):.2f}mm)')
max_def = np.max(def_cant)
ax1.plot(L, def_cant[-1], 'o', color=C['cant'], markersize=8, zorder=5)
ax1.plot(L/2, np.max(def_ss), 's', color=C['ss'], markersize=8, zorder=5)
ax1.plot(L/2, np.max(def_ff), '^', color=C['ff'], markersize=8, zorder=5)
ax1.set_xlabel('梁长方向 x (mm)', fontsize=10)
ax1.set_ylabel('挠度 δ (mm)', fontsize=10)
ax1.set_title('挠度曲线对比\n悬臂梁/简支梁/两端固定', fontsize=11, fontweight='bold')
ax1.legend(fontsize=7.5)
ax1.grid(True, alpha=0.3, color=C['grid'])
# 添加支撑方式示意图标注
ax1.annotate('固定端', xy=(5, -max_def*0.12), fontsize=8, color=C['cant'],
             bbox=dict(boxstyle='round', fc='white', alpha=0.8))
ax1.annotate('自由端', xy=(L-40, -max_def*0.15), fontsize=8, color=C['cant'],
             bbox=dict(boxstyle='round', fc='white', alpha=0.8))

# ─── 2. 弯矩图 ───
ax2 = fig.add_subplot(2, 3, 2)
ax2.set_facecolor(C['bg'])
ax2.fill_between(x, mom_cant, alpha=0.15, color=C['cant'])
ax2.plot(x, mom_cant, color=C['cant'], linewidth=2.2,
         label=f'悬臂梁 (M_max={np.max(np.abs(mom_cant))/1000:.1f}kN·mm)')
ax2.fill_between(x, mom_ss, alpha=0.08, color=C['ss'])
ax2.plot(x, mom_ss, color=C['ss'], linewidth=2.2,
         label=f'简支梁 (M_max={np.max(mom_ss)/1000:.1f}kN·mm)')
ax2.fill_between(x, mom_ff, alpha=0.08, color=C['ff'])
ax2.plot(x, mom_ff, color=C['ff'], linewidth=2.2,
         label=f'两端固定 (M_max={np.max(np.abs(mom_ff))/1000:.1f}kN·mm)')
ax2.axhline(y=0, color='black', linewidth=0.8)
ax2.set_xlabel('梁长方向 x (mm)', fontsize=10)
ax2.set_ylabel('弯矩 M (N·mm)', fontsize=10)
ax2.set_title('弯矩图对比', fontsize=11, fontweight='bold')
ax2.legend(fontsize=7.5)
ax2.grid(True, alpha=0.3, color=C['grid'])

# ─── 3. 弯曲应力分布 ───
ax3 = fig.add_subplot(2, 3, 3)
ax3.set_facecolor(C['bg'])
ax3.fill_between(x, stress_cant, alpha=0.15, color=C['cant'])
ax3.plot(x, stress_cant, color=C['cant'], linewidth=2.2,
         label=f'悬臂梁 (σ_max={np.max(stress_cant):.0f}MPa)')
ax3.fill_between(x, stress_ss, alpha=0.08, color=C['ss'])
ax3.plot(x, stress_ss, color=C['ss'], linewidth=2.2,
         label=f'简支梁 (σ_max={np.max(stress_ss):.0f}MPa)')
ax3.fill_between(x, stress_ff, alpha=0.08, color=C['ff'])
ax3.plot(x, stress_ff, color=C['ff'], linewidth=2.2,
         label=f'两端固定 (σ_max={np.max(stress_ff):.0f}MPa)')
ax3.axhline(y=yield_strength, color=C['yield'], linewidth=2, linestyle='--',
            label=f'屈服强度 σ_y={yield_strength:.0f}MPa')
# 标注安全/危险区域
ax3.fill_between(x, 0, yield_strength, alpha=0.05, color='green')
ax3.fill_between(x, yield_strength, max(np.max(stress_cant), yield_strength)*1.1,
                 alpha=0.1, color='red')
ax3.text(L*0.5, yield_strength*1.05, '危险区域', fontsize=8, color='red', ha='center')
ax3.text(L*0.5, yield_strength*0.3, '安全区域', fontsize=8, color='green', ha='center')
ax3.set_xlabel('梁长方向 x (mm)', fontsize=10)
ax3.set_ylabel('弯曲应力 σ (MPa)', fontsize=10)
ax3.set_title('弯曲应力分布 & 屈服边界', fontsize=11, fontweight='bold')
ax3.legend(fontsize=7.5)
ax3.grid(True, alpha=0.3, color=C['grid'])

# ─── 4. 不同截面尺寸的挠度对比 (参数扫描) ───
ax4 = fig.add_subplot(2, 3, 4)
ax4.set_facecolor(C['bg'])
heights = [30, 40, 50, 60, 70, 80]
colors_h = plt.cm.RdYlGn(np.linspace(0.2, 0.9, len(heights)))
for hi, h_val in enumerate(heights):
    I_h = b * h_val**3 / 12.0
    def_h = cantilever_deflection(x, L, F, E, I_h)
    ax4.plot(x, def_h, color=colors_h[hi], linewidth=1.8,
             label=f'h={h_val}mm (δ_max={def_h[-1]:.2f}mm)')
ax4.set_xlabel('梁长方向 x (mm)', fontsize=10)
ax4.set_ylabel('挠度 δ (mm)', fontsize=10)
ax4.set_title(f'截面高度对挠度的影响\n(悬臂梁, b={b:.0f}mm 固定)', fontsize=11, fontweight='bold')
ax4.legend(fontsize=7)
ax4.grid(True, alpha=0.3, color=C['grid'])

# ─── 5. 不同载荷的应力对比 (柱状图) ───
ax5 = fig.add_subplot(2, 3, 5)
ax5.set_facecolor(C['bg'])
forces = [500, 1000, 2000, 5000, 10000]
support_types = ['悬臂梁', '简支梁', '两端固定']
stress_data = {}
for st in support_types:
    stress_data[st] = []
    for f_val in forces:
        if st == '悬臂梁':
            mom = cantilever_moment(x, L, f_val)
        elif st == '简支梁':
            mom = simply_supported_moment(x, L, f_val)
        else:
            mom = fixed_fixed_moment(x, L, f_val)
        stress_data[st].append(np.max(np.abs(mom)) * c / I)

x_pos = np.arange(len(forces))
width = 0.25
bars1 = ax5.bar(x_pos - width, stress_data['悬臂梁'], width, color=C['cant'], alpha=0.85,
                label='悬臂梁', edgecolor='white')
bars2 = ax5.bar(x_pos, stress_data['简支梁'], width, color=C['ss'], alpha=0.85,
                label='简支梁', edgecolor='white')
bars3 = ax5.bar(x_pos + width, stress_data['两端固定'], width, color=C['ff'], alpha=0.85,
                label='两端固定', edgecolor='white')
ax5.axhline(y=yield_strength, color=C['yield'], linewidth=2, linestyle='--',
            label=f'屈服强度 {yield_strength}MPa')
# 标注超限
for i, f_val in enumerate(forces):
    if stress_data['悬臂梁'][i] > yield_strength:
        ax5.text(x_pos[i] - width, stress_data['悬臂梁'][i] + 5, '✗', ha='center', fontsize=10, color='red')
for i, f_val in enumerate(forces):
    if stress_data['简支梁'][i] > yield_strength:
        ax5.text(x_pos[i], stress_data['简支梁'][i] + 5, '✗', ha='center', fontsize=10, color='red')
ax5.set_xticks(x_pos)
ax5.set_xticklabels([f'{f}N' for f in forces])
ax5.set_xlabel('载荷 F', fontsize=10)
ax5.set_ylabel('最大弯曲应力 σ_max (MPa)', fontsize=10)
ax5.set_title(f'不同载荷下最大应力对比\n(截面 {b:.0f}×{h:.0f}mm 钢材)', fontsize=11, fontweight='bold')
ax5.legend(fontsize=7.5)
ax5.grid(True, alpha=0.3, axis='y', color=C['grid'])

# ─── 6. 安全系数随截面变化曲线 ───
ax6 = fig.add_subplot(2, 3, 6)
ax6.set_facecolor(C['bg'])
aspect_ratios = np.linspace(0.5, 3.0, 50)
areas = [400, 900, 1600, 2500]  # mm²
colors_area = ['#E74C3C', '#F39C12', '#2980B9', '#27AE60']
for ai, area in enumerate(areas):
    sf_vals = []
    for ar in aspect_ratios:
        w = np.sqrt(area / ar)
        hgt = w * ar
        I_ar = w * hgt**3 / 12.0
        mom_max = cantilever_moment(np.array([0]), L, F)[0]
        stress_max = mom_max * (hgt/2) / I_ar
        sf_vals.append(yield_strength / stress_max if stress_max > 1e-9 else 99)
    ax6.plot(aspect_ratios, sf_vals, color=colors_area[ai], linewidth=2,
             label=f'A={area}mm2 (w*h~{np.sqrt(area):.0f}x{np.sqrt(area):.0f})')
ax6.axhline(y=1.5, color='red', linestyle='--', linewidth=1.5, alpha=0.7)
ax6.text(2.6, 1.6, '最小安全系数 1.5', fontsize=8, color='red')
ax6.set_xlabel('截面高宽比 h/w', fontsize=10)
ax6.set_ylabel('安全系数 SF', fontsize=10)
ax6.set_title('截面形状对安全系数的影响\n(悬臂梁, 等面积约束)', fontsize=11, fontweight='bold')
ax6.legend(fontsize=7.5)
ax6.grid(True, alpha=0.3, color=C['grid'])

plt.suptitle('AI-ParamCAD BeamSolver — 梁应力/挠度分布分析\n'
             f'欧拉-伯努利梁理论  |  钢材 E=200GPa σ_y=350MPa  |  L={L:.0f}mm F={F:.0f}N',
             fontsize=13, fontweight='bold', y=1.01)
plt.tight_layout()
plt.savefig('E:/java/AI-ParamCAD/stress_distribution.png', dpi=200,
            bbox_inches='tight', facecolor=C['bg'], edgecolor='none')
print('Done: E:/java/AI-ParamCAD/stress_distribution.png')
plt.close()
