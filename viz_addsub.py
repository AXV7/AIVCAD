"""
增减材料类建模 — 结构云图，类似受力分解图
增材(红/橙): Extrude Revolve Pattern  — 向外辐射
减材(蓝/紫): Hole Subtract Shell     — 向内收敛
"""
import matplotlib.pyplot as plt
from matplotlib.patches import Polygon, Circle, Ellipse, Arc, FancyBboxPatch
import numpy as np
from scipy.ndimage import gaussian_filter

plt.rcParams['font.sans-serif'] = ['Microsoft YaHei', 'SimHei']
plt.rcParams['axes.unicode_minus'] = False

fig = plt.figure(figsize=(18, 18))
fig.patch.set_facecolor('#0a0a0f')
ax = fig.add_axes([0, 0, 1, 1])
ax.set_xlim(-12, 12); ax.set_ylim(-12, 12)
ax.set_xticks([]); ax.set_yticks([])
ax.set_facecolor('#0a0a0f')
ax.set_aspect('equal')

# ============================================================
# 1. 背景云图 — 增材区 (红/橙 热力云)
# ============================================================
grid_size = 300
x = np.linspace(-12, 12, grid_size)
y = np.linspace(-12, 12, grid_size)
X, Y = np.meshgrid(x, y)

# 增材云 — 向外辐射 (多个高斯热源)
add_cloud = np.zeros_like(X)
hotspots_add = [
    (0, 0, 4.0, 3.5, 1.8),    # 中心大热源
    (5.5, 0, 2.0, 2.0, 0.7),   # 右侧 Extrude
    (0, 5.5, 2.0, 2.0, 0.7),   # 上方 Revolve
    (-4, -3, 1.5, 2.5, 0.5),   # Thread
    (5, -3.5, 1.5, 2.0, 0.5),  # Pattern
    (-4.5, 4, 1.2, 2.0, 0.4),  # 次要
    (7, 3, 1.0, 1.5, 0.3),
]
for cx, cy, sx, sy, amp in hotspots_add:
    add_cloud += amp * np.exp(-((X-cx)**2/(2*sx**2) + (Y-cy)**2/(2*sy**2)))

add_cloud = gaussian_filter(add_cloud, sigma=3)

# 减材云 — 向内收敛 (蓝/紫 冷力云)
sub_cloud = np.zeros_like(X)
hotspots_sub = [
    (0, 0, 2.5, 2.5, 2.2),    # 中心收敛
    (-3, 0, 1.5, 2.0, 0.8),    # Hole
    (0, -3.5, 2.0, 1.5, 0.8),  # Subtract
    (2.5, 2.5, 1.2, 1.5, 0.6), # Shell
    (-3.5, -3.5, 1.0, 1.5, 0.5),
    (4, -4, 1.0, 1.2, 0.4),
    (-5, 2, 0.8, 1.2, 0.35),
]
for cx, cy, sx, sy, amp in hotspots_sub:
    sub_cloud += amp * np.exp(-((X-cx)**2/(2*sx**2) + (Y-cy)**2/(2*sy**2)))

sub_cloud = gaussian_filter(sub_cloud, sigma=2.5)

# ---- 绘制云图 ----
# 增材层 (红橙)
ax.contourf(X, Y, add_cloud, levels=12, cmap='YlOrRd', alpha=0.55, antialiased=True)
# 减材层 (蓝紫)
ax.contourf(X, Y, sub_cloud, levels=10, cmap='Blues_r', alpha=0.45, antialiased=True)
# 叠加等高线
ax.contour(X, Y, add_cloud, levels=8, colors='#ff6644', linewidths=0.4, alpha=0.5)
ax.contour(X, Y, sub_cloud, levels=7, colors='#6688cc', linewidths=0.4, alpha=0.5)

# ============================================================
# 2. 中心几何体 — 等轴测毛坯
# ============================================================
s2 = 1.0 / np.sqrt(2)
def iso_pts(ox, oy, w, h, d):
    pts = {}
    for x in [0, w]:
        for y in [0, h]:
            for z in [0, d]:
                px = ox + (x - y) * s2
                py = oy + (x + y) * s2 - z
                pts[(x,y,z)] = (px, py)
    return pts

def draw_iso_face(ax, pts, face, fc, ec, lw, alpha=1.0):
    poly = Polygon(face, facecolor=fc, edgecolor=ec, lw=lw, alpha=alpha)
    ax.add_patch(poly)

# 中心块
cx, cy = 0, -0.5
w, h, d = 3.5, 2.0, 2.5
p = iso_pts(cx, cy, w, h, d)
draw_iso_face(ax, p, [p[(0,h,0)],p[(0,h,d)],p[(w,h,d)],p[(w,h,0)]],
              '#2a2a35', '#888888', 2, 0.9)
draw_iso_face(ax, p, [p[(w,h,0)],p[(w,h,d)],p[(w,0,d)],p[(w,0,0)]],
              '#1e1e28', '#888888', 2, 0.9)
draw_iso_face(ax, p, [p[(0,0,d)],p[(0,h,d)],p[(w,h,d)],p[(w,0,d)]],
              '#333340', '#aaaaaa', 2.5, 0.95)

# ============================================================
# 3. 增材操作 — 向外辐射箭头 + 标签
# ============================================================
add_ops = [
    ('拉伸 Extrude', (7, 0.5), (105, 0.3), '#ff6644'),
    ('旋转 Revolve', (1, 7.5), (85, 0.4), '#ff8855'),
    ('阵列 Pattern', (7, -5), (115, 0.3), '#ff7744'),
    ('螺纹 Thread', (-6, -4.5), (130, 0.35), '#ff9966'),
    ('放样 Loft', (-5.5, 6), (80, 0.3), '#ffaa77'),
]

for name, pos, (angle, scale), color in add_ops:
    # 箭头从中心指向外
    dx, dy = pos
    ax.annotate('', xy=(dx, dy), xytext=(dx*0.25, dy*0.25),
                arrowprops=dict(arrowstyle='->', color=color, lw=3.5,
                               connectionstyle=f'arc3,rad={scale}'))

# ============================================================
# 4. 减材操作 — 向内收敛箭头
# ============================================================
sub_ops = [
    ('孔 Hole', (-4.5, 1), (95, -0.25), '#6688cc'),
    ('布尔减 Subtract', (1, -5), (-95, 0.25), '#5577bb'),
    ('抽壳 Shell', (4.5, 4.5), (-80, -0.2), '#7799dd'),
    ('倒角 Chamfer', (-5.5, -2), (100, -0.2), '#88aadd'),
]

for name, pos, (angle, scale), color in sub_ops:
    dx, dy = pos
    ax.annotate('', xy=(dx*0.25, dy*0.25), xytext=(dx, dy),
                arrowprops=dict(arrowstyle='->', color=color, lw=3.5,
                               connectionstyle=f'arc3,rad={scale}'))

# ============================================================
# 5. 辐射状网格线 (结构分析风格)
# ============================================================
for angle in np.linspace(0, 2*np.pi, 16, endpoint=False):
    r = 10
    ex = r * np.cos(angle)
    ey = r * np.sin(angle)
    ax.plot([0, ex], [0, ey], color='#333344', lw=0.6, alpha=0.4, zorder=0)

# 同心环
for r in [3, 6, 9]:
    theta = np.linspace(0, 2*np.pi, 100)
    ax.plot(r*np.cos(theta), r*np.sin(theta), color='#333344', lw=0.7, alpha=0.4, zorder=0)

# ============================================================
# 6. 标签
# ============================================================
# 增材标签 (红区)
for name, pos, _, color in add_ops:
    ax.text(pos[0]*1.15, pos[1]*1.15, name, fontsize=11, color=color,
            fontweight='bold', ha='center', va='center',
            bbox=dict(facecolor='#0a0a0f', edgecolor=color, boxstyle='round,pad=0.2', lw=1.5, alpha=0.85))

# 减材标签 (蓝区)
for name, pos, _, color in sub_ops:
    ax.text(pos[0]*1.15, pos[1]*1.15, name, fontsize=11, color=color,
            fontweight='bold', ha='center', va='center',
            bbox=dict(facecolor='#0a0a0f', edgecolor=color, boxstyle='round,pad=0.2', lw=1.5, alpha=0.85))

# 中心标签
ax.text(0, -1.8, '增减材料\n建模', fontsize=14, color='white', fontweight='bold',
        ha='center', va='top', linespacing=1.4)

# 图例标记
ax.text(9, 11, '增材操作', fontsize=12, color='#ff6644', fontweight='bold', ha='right')
ax.text(9, 10.3, 'Extrude | Revolve\nPattern | Thread | Loft', fontsize=9, color='#ff9977', ha='right', linespacing=1.3)
ax.text(9, -9.5, '减材操作', fontsize=12, color='#6688cc', fontweight='bold', ha='right')
ax.text(9, -10.2, 'Hole | Subtract | Shell\nChamfer | Fillet', fontsize=9, color='#88aadd', ha='right', linespacing=1.3)

plt.savefig(r'E:\java\AI-ParamCAD\addsub_diagram.png', dpi=300, facecolor='#0a0a0f',
            bbox_inches='tight', edgecolor='none', pad_inches=0.15)
print("Done")
plt.close()
