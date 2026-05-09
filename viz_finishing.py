"""
修整类建模 — 同一零件逐步修整，子图布局确保不溢出
"""
import matplotlib.pyplot as plt
from matplotlib.patches import Polygon, Circle, Ellipse, Arc
import numpy as np

plt.rcParams['font.sans-serif'] = ['Microsoft YaHei', 'SimHei']
plt.rcParams['axes.unicode_minus'] = False

fig = plt.figure(figsize=(16, 24))
fig.patch.set_facecolor('white')

# ============================================================
# 等轴测工具
# ============================================================
s2 = 1.0 / np.sqrt(2)

def iso_pts(ox, oy, w, h, d):
    """8个等轴测顶点 {(x,y,z): (px,py)}"""
    pts = {}
    for x in [0, w]:
        for y in [0, h]:
            for z in [0, d]:
                px = ox + (x - y) * s2
                py = oy + (x + y) * s2 - z
                pts[(x,y,z)] = (px, py)
    return pts

def iso_left(ox, oy, w, h, d):
    p = iso_pts(ox, oy, w, h, d)
    return [p[(0,h,0)], p[(0,h,d)], p[(w,h,d)], p[(w,h,0)]]

def iso_right(ox, oy, w, h, d):
    p = iso_pts(ox, oy, w, h, d)
    return [p[(w,h,0)], p[(w,h,d)], p[(w,0,d)], p[(w,0,0)]]

def iso_top(ox, oy, w, h, d):
    p = iso_pts(ox, oy, w, h, d)
    return [p[(0,0,d)], p[(0,h,d)], p[(w,h,d)], p[(w,0,d)]]

def top_mid(ox, oy, w, h, d):
    return (ox + (w/2 - h/2)*s2, oy + (w/2 + h/2)*s2 - d)

def draw_block(ax, ox, oy, w, h, d):
    ax.add_patch(Polygon(iso_left(ox,oy,w,h,d), facecolor='#eeeeee', edgecolor='#222', lw=2))
    ax.add_patch(Polygon(iso_right(ox,oy,w,h,d), facecolor='#d8d8d8', edgecolor='#222', lw=2))
    ax.add_patch(Polygon(iso_top(ox,oy,w,h,d), facecolor='white', edgecolor='#222', lw=2))
    return iso_pts(ox, oy, w, h, d)

# ============================================================
# 8个子图 — 4×2 网格
# ============================================================
titles = ['01 毛坯', '02 圆角', '03 倒角', '04 钻孔',
          '05 抽壳', '06 成品', '07 螺纹', '08 齿轮']

axes = []
for i in range(4):
    for j in range(2):
        ax = fig.add_axes([0.02 + j*0.49, 0.76 - i*0.24, 0.47, 0.22])
        ax.set_xlim(0, 10); ax.set_ylim(0, 10)
        ax.set_xticks([]); ax.set_yticks([])
        ax.set_facecolor('white')
        for sp in ax.spines.values():
            sp.set_color('#cccccc'); sp.set_linewidth(1)
        axes.append(ax)

W, H, D = 7, 3.5, 4
ox, oy = 3.0, 5.0

# ============ 01: 毛坯 ============
ax = axes[0]
p0 = draw_block(ax, ox, oy, W, H, D)
ax.set_title(titles[0], fontsize=13, color='#333', fontweight='bold', pad=5)

# ============ 02: 圆角 ============
ax = axes[1]
p1 = draw_block(ax, ox, oy, W, H, D)
tm = top_mid(ox, oy, W, H, D)
# 四边圆角弧
ax.add_patch(Arc((ox+0.4, oy+W*0.25-0.5), 2.5, 1.0, angle=10, theta1=0, theta2=90, color='#222', lw=2.5))
ax.add_patch(Arc((ox+W*s2-H*s2, oy+W*s2/2+H*s2/2-0.5), 2.5, 1.0, angle=190, theta1=0, theta2=90, color='#222', lw=2.5))
ax.set_title(titles[1], fontsize=13, color='#333', fontweight='bold', pad=5)

# ============ 03: 倒角 ============
ax = axes[2]
p2 = draw_block(ax, ox, oy, W, H, D)
# 圆角保留
ax.add_patch(Arc((ox+0.4, oy+W*0.25-0.5), 2.5, 1.0, angle=10, theta1=0, theta2=90, color='#222', lw=2, alpha=0.5))
# 前缘倒角
x0,y0 = p2[(0,0,D)]; x1,y1 = p2[(W,0,D)]
ax.plot([x0+1.0, x1-1.0], [y0+0.4, y1+0.4], color='#222', lw=2.5)
ax.plot([x0, x0+1.0], [y0, y0+0.4], color='#222', lw=2)
ax.plot([x1, x1-1.0], [y1, y1+0.4], color='#222', lw=2)
ax.set_title(titles[2], fontsize=13, color='#333', fontweight='bold', pad=5)

# ============ 04: 钻孔 ============
ax = axes[3]
p3 = draw_block(ax, ox, oy, W, H, D)
# 圆角+倒角保留
ax.add_patch(Arc((ox+0.4, oy+W*0.25-0.5), 2.5, 1.0, angle=10, theta1=0, theta2=90, color='#222', lw=1.5, alpha=0.4))
x0,y0 = p3[(0,0,D)]; x1,y1 = p3[(W,0,D)]
ax.plot([x0+1.0, x1-1.0], [y0+0.4, y1+0.4], color='#222', lw=1.5, alpha=0.4)
# 通孔
hc = top_mid(ox, oy, W, H, D)
ax.add_patch(Ellipse((hc[0], hc[1]-0.3), 2.5, 1.0, facecolor='white', edgecolor='#222', lw=2.5))
hl = hc[0]-1.25; hr = hc[0]+1.25
ax.plot([hl,hl], [hc[1]-0.3, hc[1]+5], '--', color='#555', lw=1.5)
ax.plot([hr,hr], [hc[1]-0.3, hc[1]+5], '--', color='#555', lw=1.5)
ax.set_title(titles[3], fontsize=13, color='#333', fontweight='bold', pad=5)

# ============ 05: 抽壳 ============
ax = axes[4]
p4 = draw_block(ax, ox, oy, W, H, D)
# 之前特征
ax.add_patch(Arc((ox+0.4, oy+W*0.25-0.5), 2.5, 1.0, angle=10, theta1=0, theta2=90, color='#222', lw=1.5, alpha=0.35))
x0,y0 = p4[(0,0,D)]; x1,y1 = p4[(W,0,D)]
ax.plot([x0+1.0, x1-1.0], [y0+0.4, y1+0.4], color='#222', lw=1.5, alpha=0.35)
hc = top_mid(ox, oy, W, H, D)
ax.add_patch(Ellipse((hc[0], hc[1]-0.3), 2.5, 1.0, facecolor='white', edgecolor='#222', lw=1.5, alpha=0.35))
# 内腔虚线
io, jo = ox+1.2, oy+0.8; iw, ih, id_ = W-2.4, H-1.8, D-1.5
for f in [iso_left, iso_right, iso_top]:
    ax.add_patch(Polygon(f(io, jo, iw, ih, id_), facecolor='none', edgecolor='#888', lw=1.3, ls='--'))
ax.set_title(titles[4], fontsize=13, color='#333', fontweight='bold', pad=5)

# ============ 06: 成品 ============
ax = axes[5]
p5 = draw_block(ax, ox, oy, W, H, D)
# 所有特征完整
ax.add_patch(Arc((ox+0.4, oy+W*0.25-0.5), 2.5, 1.0, angle=10, theta1=0, theta2=90, color='#222', lw=2.5))
x0,y0 = p5[(0,0,D)]; x1,y1 = p5[(W,0,D)]
ax.plot([x0+1.0, x1-1.0], [y0+0.4, y1+0.4], color='#222', lw=2.5)
ax.plot([x0, x0+1.0], [y0, y0+0.4], color='#222', lw=2)
ax.plot([x1, x1-1.0], [y1, y1+0.4], color='#222', lw=2)
hc = top_mid(ox, oy, W, H, D)
ax.add_patch(Ellipse((hc[0], hc[1]-0.3), 2.5, 1.0, facecolor='white', edgecolor='#222', lw=2.5))
io, jo = ox+1.2, oy+0.8
for f in [iso_left, iso_right, iso_top]:
    ax.add_patch(Polygon(f(io, jo, iw, ih, id_), facecolor='none', edgecolor='#888', lw=1.3, ls='--'))
ax.set_title(titles[5], fontsize=13, color='#333', fontweight='bold', pad=5)

# ============ 07: 螺纹 ============
ax = axes[6]
# 圆柱等轴测
cx, cy = 5, 5.5
cr = 2.8; ch = 5
ew = cr*2*s2; eh = cr*0.6
ax.add_patch(Ellipse((cx, cy-ch), ew, eh, facecolor='#f5f5f5', edgecolor='#222', lw=2.5))
ax.add_patch(Arc((cx, cy), ew, eh, angle=0, theta1=180, theta2=360, color='#222', lw=2.5))
ax.plot([cx-ew, cx-ew], [cy, cy-ch], color='#222', lw=2.5)
ax.plot([cx+ew, cx+ew], [cy, cy-ch], color='#222', lw=2.5)
# 螺旋线
for i in range(60):
    t = i/59*5*np.pi; r = cr+0.15
    x3 = r*np.cos(t); y3 = r*np.sin(t); z3 = ch-i*ch/60
    px = cx + (x3-y3)*s2; py = cy + (x3+y3)*s2 - z3
    if 0<=px<=10 and 0<=py<=10:
        ax.plot(px, py, '.', color='#222', markersize=1.2)
ax.set_title(titles[6], fontsize=13, color='#333', fontweight='bold', pad=5)

# ============ 08: 齿轮 ============
ax = axes[7]
# 齿轮等轴测
gx, gy = 5, 5.5
gr = 2.8
gew = gr*2*s2; geh = gr*0.6
ax.add_patch(Ellipse((gx, gy+1.5), gew, geh, facecolor='#f8f8f8', edgecolor='#222', lw=2.5))
# 齿形
for i in range(16):
    a = 2*np.pi*i/16
    xo = gx + (gr+0.6)*s2*np.cos(a)
    yo = gy+1.5 + (gr+0.6)*0.6*np.sin(a)
    xi = gx + (gr-0.8)*s2*np.cos(a)
    yi = gy+1.5 + (gr-0.8)*0.6*np.sin(a)
    ax.plot([xo, xi], [yo, yi], color='#222', lw=2)
# 内孔
ax.add_patch(Ellipse((gx, gy+1.5), 3.5, 1.2, facecolor='white', edgecolor='#222', lw=2.5))
ax.set_title(titles[7], fontsize=13, color='#333', fontweight='bold', pad=5)

plt.savefig(r'E:\java\AI-ParamCAD\finishing_diagram.png', dpi=300, facecolor='white',
            bbox_inches='tight', edgecolor='none', pad_inches=0.1)
print("Done")
plt.close()
