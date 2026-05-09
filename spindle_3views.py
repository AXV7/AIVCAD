import matplotlib.pyplot as plt
import matplotlib.patches as patches
import numpy as np
import matplotlib.font_manager as fm

plt.rcParams['font.sans-serif'] = ['SimHei']
plt.rcParams['axes.unicode_minus'] = False

fig = plt.figure(figsize=(18, 6), facecolor='white')

# ═══════════════════════════════════════════════
#  Panel 1: FRONT VIEW — concentric circles
# ═══════════════════════════════════════════════
ax1 = fig.add_subplot(1, 3, 1)
ax1.set_xlim(-42, 42)
ax1.set_ylim(-42, 42)
ax1.set_aspect('equal')

radii = [12, 22, 28, 29, 32, 35, 25, 20, 19]
colors_c = ['#D8D8D8','#D8D8D8','#B0B0B0','#D8D8D8','#B0B0B0','#D8D8D8','#B0B0B0','#D8D8D8','#D8D8D8']

for r, c in zip(reversed(radii), reversed(colors_c)):
    ax1.add_patch(patches.Circle((0, 0), r, facecolor=c,
                                  edgecolor='#333333', linewidth=1.2))

# keyway marks
kw1 = patches.Rectangle((-4, 28), 8, 4, facecolor='white', edgecolor='#333333', linewidth=0.8)
ax1.add_patch(kw1)
kw2 = patches.Rectangle((-3, 17), 6, 3, facecolor='white', edgecolor='#333333', linewidth=0.8)
ax1.add_patch(kw2)

ax1.axhline(0, color='#BBBBBB', linewidth=0.6, linestyle='--', dashes=(6,4))
ax1.axvline(0, color='#BBBBBB', linewidth=0.6, linestyle='--', dashes=(6,4))
ax1.plot(0, 0, 'o', color='#333333', markersize=3)

# Labels
for r, label in [(35, 'φ70 本体'), (28, 'φ56'), (20, 'φ40'), (12, 'φ24')]:
    ax1.annotate(label, xy=(r*0.7, r*1.05), fontsize=6.5, ha='center',
                color='#555555', fontweight='bold')

ax1.set_title('正视图 (Front View)\n从主轴鼻端方向观察', fontsize=11,
              fontweight='bold', color='#1A1A2E', pad=10)
ax1.axis('off')

# ═══════════════════════════════════════════════
#  Panel 2: SIDE VIEW — 2D profile
# ═══════════════════════════════════════════════
ax2 = fig.add_subplot(1, 3, 2)
ax2.set_xlim(-20, 460)
ax2.set_ylim(-42, 42)
ax2.set_aspect('equal')
ax2.axis('off')

# Profile segments
profile = [
    (0, 15, 12, '#D8D8D8'),
    (15, 30, 12, '#D8D8D8'),   # cone simplified
    (45, 45, 28, '#B0B0B0'),
    (90, 25, 29, '#D8D8D8'),
    (115, 45, 32, '#B0B0B0'),
    (160, 130, 35, '#D8D8D8'),
    (290, 40, 25, '#B0B0B0'),
    (330, 80, 20, '#D8D8D8'),
    (410, 25, 19, '#D8D8D8'),
]

for x, w, r, color in profile:
    rect = patches.Rectangle((x, -r), w, 2*r, facecolor=color,
                             edgecolor='#333333', linewidth=1.0)
    ax2.add_patch(rect)

# Taper line (cone)
ax2.plot([15, 45], [12, 22], color='#D8D8D8', linewidth=0)
ax2.plot([15, 45], [-12, -22], color='#D8D8D8', linewidth=0)
# redraw cone as polygon
cone_poly = patches.Polygon([(15, -12), (45, -22), (45, 22), (15, 12)],
                            facecolor='#D8D8D8', edgecolor='#333333', linewidth=1.0)
ax2.add_patch(cone_poly)

# Keyways
ax2.add_patch(patches.Rectangle((122, 30), 30, 2.5, facecolor='white',
                                 edgecolor='#333333', linewidth=0.6))
ax2.add_patch(patches.Rectangle((345, 18.5), 35, 2, facecolor='white',
                                 edgecolor='#333333', linewidth=0.6))

# Thread indicator
for i in range(6):
    tx = 412 + i*3.5
    ax2.plot([tx, tx], [18.2, 20.2], color='#333333', linewidth=0.5)

# Centerline
ax2.plot([-5, 450], [0, 0], '--', color='#BBBBBB', linewidth=0.6)

# Diameter annotations
for x, r, d_text in [(7, 12, 'φ24'), (30, 22, 'φ44'), (67, 28, 'φ56'),
                       (137, 32, 'φ64'), (225, 35, 'φ70'),
                       (310, 25, 'φ50'), (370, 20, 'φ40')]:
    ax2.annotate(d_text, xy=(x, r+3), fontsize=6.5, ha='center',
                color='#C0392B', fontweight='bold')

# Section labels
for x, label, ypos in [(7, '鼻端', -22), (30, '锥度', -22), (67, '前轴承', -22),
                         (137, '花键', -22), (225, '主轴本体', -22),
                         (310, '后轴承', -22), (370, '皮带轮', -22),
                         (422, 'M39', -22)]:
    ax2.text(x, ypos, label, fontsize=5.5, ha='center', color='#555555')

# Overall dim
ax2.annotate('', xy=(0, -32), xytext=(435, -32),
            arrowprops=dict(arrowstyle='<->', color='#C0392B', lw=1.0))
ax2.text(217, -36, '435 mm', fontsize=7, ha='center', color='#C0392B', fontweight='bold')

ax2.set_title('侧视图 (Side View)\n主轴轴向剖视', fontsize=11,
              fontweight='bold', color='#1A1A2E', pad=10)

# ═══════════════════════════════════════════════
#  Panel 3: ISOMETRIC VIEW — 3D projection
# ═══════════════════════════════════════════════
ax3 = fig.add_subplot(1, 3, 3, projection='3d')

N = 64

def add_seg_3d(ax, r1, r2, z0, z1, color='#C0C0C0'):
    theta = np.linspace(0, 2*np.pi, N)
    z = np.linspace(z0, z1, 2)
    th, zz = np.meshgrid(theta, z)
    if r1 == r2:
        X = r1 * np.cos(th)
        Y = r1 * np.sin(th)
    else:
        rr = r1 + (r2 - r1) * (zz - z0) / (z1 - z0)
        X = rr * np.cos(th)
        Y = rr * np.sin(th)
    ax.plot_surface(X, Y, zz, color=color, shade=True, alpha=1.0,
                    edgecolor='none', antialiased=True, rcount=2, ccount=N)

    # end caps
    for cap_z, cap_r in [(z0, r1), (z1, r2)]:
        rr_c = np.linspace(0, cap_r, 10)
        th_c, rr2 = np.meshgrid(theta, rr_c)
        Xc = rr2 * np.cos(th_c)
        Yc = rr2 * np.sin(th_c)
        Zc = np.full_like(Xc, cap_z)
        ax.plot_surface(Xc, Yc, Zc, color=color, shade=True, alpha=1.0,
                        edgecolor='none', antialiased=True)

# Draw spindle
add_seg_3d(ax3, 12, 12, 0, 15)
add_seg_3d(ax3, 12, 22, 15, 45)
add_seg_3d(ax3, 28, 28, 45, 90, '#A8A8A8')
add_seg_3d(ax3, 29, 29, 90, 115)
add_seg_3d(ax3, 32, 32, 115, 160, '#A8A8A8')
add_seg_3d(ax3, 35, 35, 160, 290)
add_seg_3d(ax3, 25, 25, 290, 330, '#A8A8A8')
add_seg_3d(ax3, 20, 20, 330, 410)
add_seg_3d(ax3, 19, 19, 410, 435)

# Centerline
ax3.plot([0, 0], [0, 0], [-5, 445], 'k--', linewidth=0.5, alpha=0.3)

ax3.set_xlim(-40, 40)
ax3.set_ylim(-40, 40)
ax3.set_zlim(-5, 445)
ax3.view_init(elev=25, azim=45)
ax3.set_box_aspect([80, 80, 450])

ax3.set_facecolor('white')
ax3.xaxis.pane.fill = False
ax3.yaxis.pane.fill = False
ax3.zaxis.pane.fill = False
ax3.xaxis.pane.set_edgecolor('#CCCCCC')
ax3.yaxis.pane.set_edgecolor('#CCCCCC')
ax3.zaxis.pane.set_edgecolor('#CCCCCC')
ax3.grid(False)
ax3.set_xticklabels([])
ax3.set_yticklabels([])
ax3.set_zticklabels([])

ax3.set_title('45° 轴测图 (Isometric)\n三维透视视角', fontsize=11,
              fontweight='bold', color='#1A1A2E', pad=14)

# ═══════════════════════════════════════════════
#  SAVE — same method as the successful first drawing
# ═══════════════════════════════════════════════
plt.tight_layout(pad=2)
plt.savefig(r'E:\java\AI-ParamCAD\spindle_3views.png', dpi=200,
            bbox_inches='tight', facecolor='white', edgecolor='none')
plt.close()
print("Saved: spindle_3views.png")
