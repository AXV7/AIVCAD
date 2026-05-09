import matplotlib.pyplot as plt
import matplotlib.patches as patches
from matplotlib.patches import FancyBboxPatch, Arc, FancyArrowPatch
import matplotlib.font_manager as fm
import numpy as np

# Use SimHei for Chinese text
plt.rcParams['font.sans-serif'] = ['SimHei']
plt.rcParams['axes.unicode_minus'] = False

fig, ax = plt.subplots(1, 1, figsize=(20, 8))
ax.set_xlim(-10, 460)
ax.set_ylim(-60, 60)
ax.set_aspect('equal')
ax.axis('off')

# ── Colors ──
FILL  = '#E8E8E8'
LINE  = '#1A1A2E'
DIM   = '#C0392B'
HATCH = '#888888'
CENTER = '#AAAAAA'

# ── Helper: shaft segment as a rectangle ──
def shaft(x, w, r, fill=True, hatch=False):
    """Draw shaft segment at x, width w, radius r"""
    rect = patches.Rectangle((x, -r), w, 2*r,
                             facecolor=FILL if fill else 'white',
                             edgecolor=LINE, linewidth=1.5, zorder=2)
    ax.add_patch(rect)
    if hatch:
        # add cross-hatch pattern manually for keyway/spline regions
        for hx in np.linspace(x+2, x+w-2, max(3, int(w/4))):
            ax.plot([hx, hx], [-r, r], color=HATCH, linewidth=0.3, alpha=0.5, zorder=3)

# ── Helper: centerline ──
def centerline(x1, x2):
    ax.plot([x1, x2], [0, 0], color=CENTER, linewidth=0.8,
            linestyle='--', dashes=(8, 4), zorder=1)

# ── Helper: dimension line with arrows ──
def dim_h(x1, x2, y, label, offset_label=True):
    """Horizontal dimension between x1,x2 at height y"""
    y = y + 0  # keep as given
    ax.plot([x1, x2], [y, y], color=DIM, linewidth=1.0, zorder=4)
    ax.plot([x1, x1+3], [y-1.5, y+1.5], color=DIM, linewidth=1.0, zorder=4)
    ax.plot([x2, x2-3], [y-1.5, y+1.5], color=DIM, linewidth=1.0, zorder=4)
    # extension lines
    ax.plot([x1, x1], [y+2, y-8], color=DIM, linewidth=0.5, linestyle='--', zorder=3)
    ax.plot([x2, x2], [y+2, y-8], color=DIM, linewidth=0.5, linestyle='--', zorder=3)
    if offset_label:
        ax.text((x1+x2)/2, y+5, label, fontsize=9, ha='center', va='bottom',
                color=DIM, fontweight='bold', zorder=5)
    else:
        ax.text((x1+x2)/2, y-3, label, fontsize=9, ha='center', va='top',
                color=DIM, fontweight='bold', zorder=5)

def dim_v(x, y1, y2, label):
    """Vertical dimension at x between y1,y2"""
    ax.plot([x, x], [y1, y2], color=DIM, linewidth=1.0, zorder=4)
    ax.plot([x-1.5, x+1.5], [y1, y1], color=DIM, linewidth=1.0, zorder=4)
    ax.plot([x-1.5, x+1.5], [y2, y2], color=DIM, linewidth=1.0, zorder=4)
    ax.text(x+5, (y1+y2)/2, label, fontsize=8, ha='left', va='center',
            color=DIM, fontweight='bold', zorder=5)

def dia_dim(x, r, label, side='top'):
    """Diameter dimension callout"""
    y_sign = 1 if side == 'top' else -1
    y = r * y_sign
    ax.plot([x-8, x+8], [y-2*y_sign, y-2*y_sign], color=DIM, linewidth=0.8, zorder=4)
    ax.annotate(label, xy=(x, y-1*y_sign), fontsize=7.5, ha='center', va='bottom' if y_sign<0 else 'top',
                color=DIM, fontweight='bold', zorder=5)

# ── Helper: keyway ──
def keyway(x, w, depth, r, side='top'):
    """Draw keyway on shaft segment"""
    y_sign = 1 if side == 'top' else -1
    y_base = r * y_sign
    y_inner = (r - depth) * y_sign
    rect = patches.Rectangle((x, min(y_base, y_inner)), w, depth,
                             facecolor='white', edgecolor=LINE, linewidth=1.0, zorder=3)
    ax.add_patch(rect)
    # end radii (half-circle cut)
    r_rad = w/2
    if r_rad > 1:
        arc = Arc((x + w/2, y_inner), w, depth, angle=0, theta1=0, theta2=180,
                  color=LINE, linewidth=1.0, zorder=3, fill=False)

# ── Helper: threaded section ──
def thread(x, w, r):
    """Draw threaded section indicator"""
    n_threads = max(4, int(w / 4))
    for i in range(n_threads):
        tx = x + 1.5 + i * 3.5
        ax.plot([tx, tx], [r-0.6, r+0.6], color=LINE, linewidth=0.6, zorder=3)
    # thin boundary lines
    ax.plot([x, x+w], [r+0.3, r+0.3], color=LINE, linewidth=0.4, zorder=3)

# ── Helper: bearing symbol ──
def bearing(x, r_inner, r_outer, width):
    """Draw bearing cross-section symbol"""
    r_mid = (r_inner + r_outer) / 2
    # inner ring
    rect1 = patches.Rectangle((x, -r_mid), width, r_mid - r_inner,
                              facecolor='white', edgecolor=LINE, linewidth=1.0, zorder=3)
    ax.add_patch(rect1)
    rect1b = patches.Rectangle((x, r_inner), width, r_mid - r_inner,
                               facecolor='white', edgecolor=LINE, linewidth=1.0, zorder=3)
    ax.add_patch(rect1b)
    # outer ring
    rect2 = patches.Rectangle((x, -r_outer), width, r_outer - r_mid,
                              facecolor='white', edgecolor=LINE, linewidth=1.0, zorder=3)
    ax.add_patch(rect2)
    rect2b = patches.Rectangle((x, r_mid), width, r_outer - r_mid,
                               facecolor='white', edgecolor=LINE, linewidth=1.0, zorder=3)
    ax.add_patch(rect2b)
    # rolling element
    circle = patches.Ellipse((x + width/2, r_mid), width*0.4, (r_outer-r_inner)*0.4,
                              facecolor=FILL, edgecolor=LINE, linewidth=0.8, zorder=4)
    ax.add_patch(circle)
    circle2 = patches.Ellipse((x + width/2, -r_mid), width*0.4, (r_outer-r_inner)*0.4,
                               facecolor=FILL, edgecolor=LINE, linewidth=0.8, zorder=4)
    ax.add_patch(circle2)

# ── Helper: taper cone (front section) ──
def taper(x_start, x_end, r1, r2):
    """Draw a tapered (conical) section"""
    pts = [(x_start, -r1), (x_end, -r2), (x_end, r2), (x_start, r1)]
    poly = patches.Polygon(pts, facecolor=FILL, edgecolor=LINE, linewidth=1.5, zorder=2)
    ax.add_patch(poly)

# ═══════════════════════════════════════════════
#  MAIN SPINDLE GEOMETRY  (typical CNC spindle)
# ═══════════════════════════════════════════════

# Key positions (x-coordinates of features)
# Layout (left = tool end / nose, right = drive end)

X0 = 0      # spindle nose
# Morse taper: 0 → 40
# Front bearing journal: 40 → 80
# Spacer: 80 → 100
# Gear/spline: 100 → 150
# Main body: 150 → 280
# Rear bearing journal: 280 → 320
# Rear extension: 320 → 360
# Drive end (pulley/key): 360 → 420

# Radii (diameters below; we use radius)
R_NOSE    = 12   # nose tip radius
R_TAPER   = 22   # taper large end radius
R_FRONT_B = 28   # front bearing journal radius
R_GEAR    = 32   # gear/spline radius
R_BODY    = 35   # main body radius
R_REAR_B  = 25   # rear bearing journal radius
R_DRIVE   = 20   # drive end radius

# ── Centerline ──
centerline(-5, 435)

# ── 1. Spindle Nose (short cylindrical pilot) ──
shaft(X0, 15, R_NOSE)

# ── 2. External Taper (tool holder interface) ──
taper(15, 45, R_NOSE, R_TAPER)

# ── 3. Front Bearing Journal ──
shaft(45, 45, R_FRONT_B)
# Bearing symbol
bearing(45, R_FRONT_B, R_FRONT_B + 8, 45)

# ── 4. Spacer / Relief Groove ──
shaft(90, 25, R_GEAR - 3, fill=False)

# ── 5. Spline / Gear Section ──
shaft(115, 45, R_GEAR)
# keyway on top
keyway(120, 30, 4, R_GEAR, side='top')

# ── 6. Main Shaft Body ──
shaft(160, 130, R_BODY)

# ── 7. Rear Bearing Journal ──
shaft(290, 40, R_REAR_B)
bearing(290, R_REAR_B, R_REAR_B + 7, 40)

# ── 8. Rear Extension ──
shaft(330, 25, R_DRIVE)

# ── 9. Drive Pulley Seat ──
shaft(355, 55, R_DRIVE)
keyway(365, 35, 3, R_DRIVE, side='top')

# ── 10. Threaded End ──
shaft(410, 25, R_DRIVE - 1)
thread(410, 25, R_DRIVE - 1)

# ═══════════════════════════════════════════════
#  DIMENSIONS
# ═══════════════════════════════════════════════

# ── Section width dimensions (below shaft) ──
dim_h(0, 15,  -18, '15', offset_label=False)
dim_h(15, 45,  -23, '30', offset_label=False)
dim_h(45, 90,  -18, '45', offset_label=False)
dim_h(90, 115, -23, '25', offset_label=False)
dim_h(115, 160, -18, '45', offset_label=False)
dim_h(160, 290, -23, '130', offset_label=False)
dim_h(290, 330, -18, '40', offset_label=False)
dim_h(330, 410, -23, '80', offset_label=False)
dim_h(410, 435, -18, '25', offset_label=False)

# ── Overall length ──
dim_h(0, 435, -40, '435 (总长)', offset_label=False)

# ── Diameter annotations (top) ──
dia_dim(7,  R_NOSE,    'φ24',  side='top')
dia_dim(30, R_TAPER,   'φ44',  side='top')
dia_dim(67, R_FRONT_B, 'φ56',  side='top')
dia_dim(137,R_GEAR,    'φ64',  side='top')
dia_dim(225,R_BODY,    'φ70',  side='top')
dia_dim(310,R_REAR_B,  'φ50',  side='top')
dia_dim(370,R_DRIVE,   'φ40',  side='top')

# ═══════════════════════════════════════════════
#  CALLOUT LABELS
# ═══════════════════════════════════════════════

label_y_top = 54
arr_kw = dict(arrowstyle='->', color='#2C3E50', linewidth=1.2, zorder=6)
text_kw = dict(fontsize=8, color='#2C3E50', fontweight='bold', ha='center', zorder=6)

def callout(x, text, y=label_y_top):
    ax.annotate(text, xy=(x, 38), xytext=(x, y),
                arrowprops=arr_kw, **text_kw)

callout(7,   '主轴鼻端\nSpindle Nose')
callout(30,  '莫氏锥度\nMorse Taper', y=56)
callout(67,  '前轴承位\nFront Bearing\n(角接触球轴承)', y=56)
callout(115, '花键段\nSpline', y=55)
callout(225, '主轴本体\nMain Body')
callout(310, '后轴承位\nRear Bearing\n(深沟球轴承)', y=56)
callout(370, '皮带轮安装位\nPulley Seat')
callout(422, '锁紧螺纹\nM39×1.5')

# ── Keyway callouts (bottom) ──
ax.annotate('键槽 8×4\nKeyway', xy=(135, -33), xytext=(135, -35),
            fontsize=7.5, ha='center', color='#555555', zorder=6)
ax.annotate('键槽 6×3\nKeyway', xy=(382, -21), xytext=(382, -25),
            fontsize=7.5, ha='center', color='#555555', zorder=6)

# ═══════════════════════════════════════════════
#  SECTION MARKERS
# ═══════════════════════════════════════════════

section_y = 50
for sx in [15, 45, 90, 115, 160, 290, 330, 355, 410]:
    ax.plot([sx, sx], [-45, section_y], color='#7F8C8D', linewidth=0.5,
            linestyle=':', alpha=0.4, zorder=1)

# ═══════════════════════════════════════════════
#  TITLE BLOCK
# ═══════════════════════════════════════════════

title_box = patches.FancyBboxPatch((140, -56), 185, 12,
                                    boxstyle="round,pad=0.3",
                                    facecolor='#1A1A2E', edgecolor='#1A1A2E',
                                    linewidth=1.5, zorder=8)
ax.add_patch(title_box)
ax.text(232, -50, 'CNC 主轴结构设计图  |  CNC Spindle Assembly Drawing',
        fontsize=10, ha='center', va='center', color='white',
        fontweight='bold', zorder=9)

# ── Material / Scale / Unit note ──
ax.text(435, -56, '材料: 40Cr\n热处理: HRC48-52\n单位: mm',
        fontsize=6.5, ha='right', va='bottom', color='#555555', zorder=6,
        linespacing=1.3)

# ═══════════════════════════════════════════════
#  SAVE
# ═══════════════════════════════════════════════

plt.tight_layout(pad=1.5)
plt.savefig(r'E:\java\AI-ParamCAD\spindle_design.png', dpi=200,
            bbox_inches='tight', facecolor='white', edgecolor='none')
print("Saved: E:\\java\\AI-ParamCAD\\spindle_design.png")
