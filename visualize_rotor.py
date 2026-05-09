import matplotlib.pyplot as plt
import numpy as np
from matplotlib.patches import Circle, Rectangle, Wedge, Arc
import math

# Rotor parameters (rounded-rectangle slots)
outerR = 55
innerR = 15
coreLen = 60
slotCount = 24
slotW = 8.0     # tangential width
slotH = 12.0    # radial depth
slotCenterR = 45
holeCount = 6
holeR = 8
holeCircleR = 32

# Rounded-rectangle slot geometry
endR = slotW / 2.0              # radius of rounded ends
halfStraight = (slotH - slotW) / 2.0  # half of straight middle section

fig, axes = plt.subplots(1, 3, figsize=(18, 6))

# ── 1. Top-Down View (XY plane) ──
ax1 = axes[0]
ax1.set_aspect('equal')

# Outer circle
ax1.add_patch(Circle((0, 0), outerR, fill=False, color='black', linewidth=2))
# Inner bore
ax1.add_patch(Circle((0, 0), innerR, fill=True, color='lightgray', alpha=0.5))

# Rounded-rectangle slots (middle rect + two end circles)
for i in range(slotCount):
    angle = 2 * math.pi * i / slotCount
    cx = slotCenterR * math.cos(angle)
    cy = slotCenterR * math.sin(angle)
    t = -angle  # rotation angle for matplotlib
    t_deg = np.degrees(t)

    # Middle rectangle: tangential=slotW, radial=slotH-slotW
    mid_rect = Rectangle(
        (cx - slotW/2, cy - halfStraight), slotW, 2*halfStraight,
        angle=t_deg,
        fill=True, color='steelblue', alpha=0.7,
        rotation_point='center'
    )
    ax1.add_patch(mid_rect)

    # Inner end circle
    inner_cx = cx + halfStraight * math.cos(angle + math.pi)
    inner_cy = cy + halfStraight * math.sin(angle + math.pi)
    ax1.add_patch(Circle((inner_cx, inner_cy), endR,
                         fill=True, color='steelblue', alpha=0.7))

    # Outer end circle
    outer_cx = cx + halfStraight * math.cos(angle)
    outer_cy = cy + halfStraight * math.sin(angle)
    ax1.add_patch(Circle((outer_cx, outer_cy), endR,
                         fill=True, color='steelblue', alpha=0.7))

# Weight reduction holes
for i in range(holeCount):
    angle = 2 * math.pi * i / holeCount + math.pi / 6
    cx = holeCircleR * math.cos(angle)
    cy = holeCircleR * math.sin(angle)
    ax1.add_patch(Circle((cx, cy), holeR, fill=True, color='coral', alpha=0.6))

# Slot center line
theta = np.linspace(0, 2*np.pi, 200)
ax1.plot(slotCenterR * np.cos(theta), slotCenterR * np.sin(theta), '--', color='gray', linewidth=0.8)

ax1.set_xlim(-60, 60)
ax1.set_ylim(-60, 60)
ax1.set_title(f'Top-Down View — {slotCount} Rounded-Rect Slots', fontsize=12, fontweight='bold')
ax1.set_xlabel('X (mm)')
ax1.set_ylabel('Y (mm)')

# Make legend
from matplotlib.patches import Patch
legend_elements = [
    Patch(facecolor='steelblue', alpha=0.7, label=f'Slots ({slotCount}x {slotW:.0f}×{slotH:.0f}mm, R{endR:.0f} ends)'),
    Patch(facecolor='coral', alpha=0.6, label=f'Holes ({holeCount}x R{holeR:.0f}mm)'),
    Patch(facecolor='lightgray', alpha=0.5, label=f'Bore (R{innerR:.0f}mm)'),
]
ax1.legend(handles=legend_elements, loc='upper right', fontsize=8)

# ── 2. Top-Down Zoom (one slot detail at angle 0) ──
ax2 = axes[1]
ax2.set_aspect('equal')

ax2.add_patch(Circle((0, 0), outerR, fill=False, color='black', linewidth=2))
ax2.add_patch(Circle((0, 0), innerR, fill=True, color='lightgray', alpha=0.5))

# Inner end cylinder
ax2.add_patch(Circle((slotCenterR - halfStraight, 0), endR,
                     fill=True, color='steelblue', alpha=0.5, label='Cyl end'))
# Outer end cylinder
ax2.add_patch(Circle((slotCenterR + halfStraight, 0), endR,
                     fill=True, color='steelblue', alpha=0.5))
# Middle rectangle
ax2.add_patch(Rectangle((slotCenterR - halfStraight, -slotW/2),
                         2*halfStraight, slotW,
                         fill=True, color='steelblue', alpha=0.5))

# Outline the combined shape
from matplotlib.patches import FancyBboxPatch
# Draw the rounded-rectangle outline
inner_end = slotCenterR - halfStraight
outer_end = slotCenterR + halfStraight
# Top edge
ax2.plot([inner_end, outer_end], [slotW/2, slotW/2], 'b-', linewidth=2)
# Bottom edge
ax2.plot([inner_end, outer_end], [-slotW/2, -slotW/2], 'b-', linewidth=2)
# Inner semicircle
inner_arc = Arc((inner_end, 0), slotW, slotW, angle=90, theta1=0, theta2=180,
                color='blue', linewidth=2)
ax2.add_patch(inner_arc)
# Outer semicircle
outer_arc = Arc((outer_end, 0), slotW, slotW, angle=270, theta1=0, theta2=180,
                color='blue', linewidth=2)
ax2.add_patch(outer_arc)

# Dimension annotations
ax2.annotate(f'{slotW:.0f}mm', xy=(slotCenterR, -slotW/2-4),
            fontsize=9, ha='center', color='blue',
            bbox=dict(boxstyle='round,pad=0.2', fc='white', alpha=0.7))
ax2.annotate('', xy=(slotCenterR-2, -slotW/2-1), xytext=(slotCenterR+2, -slotW/2-1),
            arrowprops=dict(arrowstyle='<->', color='blue'))

ax2.annotate(f'{slotH:.0f}mm', xy=(slotCenterR+halfStraight+endR+5, 0),
            fontsize=9, ha='center', color='red',
            bbox=dict(boxstyle='round,pad=0.2', fc='white', alpha=0.7))
ax2.annotate('', xy=(inner_end-endR, -5), xytext=(outer_end+endR, -5),
            arrowprops=dict(arrowstyle='<->', color='red'))

ax2.annotate(f'R={slotCenterR:.0f}', xy=(slotCenterR/2-5, 7),
            fontsize=9, ha='center', color='green')
ax2.annotate('', xy=(2, 6), xytext=(slotCenterR-halfStraight-endR-1, 6),
            arrowprops=dict(arrowstyle='<->', color='green'))

ax2.annotate(f'R{endR:.0f}', xy=(inner_end, 0),
            fontsize=8, ha='center', color='darkblue')

ax2.set_xlim(-5, 60)
ax2.set_ylim(-15, 15)
ax2.set_title('Slot Detail — Rounded Rectangle (1 of 24)', fontsize=12, fontweight='bold')
ax2.set_xlabel('Radial direction →')

# ── 3. Axial Cross-Section (XZ plane) ──
ax3 = axes[2]

# Rotor body
rect = plt.Rectangle((-outerR, 0), 2*outerR, coreLen, fill=False, color='black', linewidth=2)
ax3.add_patch(rect)

# Inner bore
ax3.axvline(x=-innerR, ymin=0.05, ymax=0.95, color='gray', linestyle='--', linewidth=1)
ax3.axvline(x=innerR, ymin=0.05, ymax=0.95, color='gray', linestyle='--', linewidth=1)
ax3.fill_between([-innerR, innerR], 0, coreLen, alpha=0.15, color='gray')

# Slots in cross-section — show end cylinders (CircleCurve intersections)
# Inner end cylinders create proper cavity walls at their z=const planes
for i in range(slotCount):
    angle = 2 * math.pi * i / slotCount
    x_inner = (slotCenterR - halfStraight) * math.cos(angle)
    x_outer = (slotCenterR + halfStraight) * math.cos(angle)
    # Show slot components near the XZ plane
    if abs(math.sin(angle)) < 0.3:
        # Inner end cylinder cross-section
        if abs(x_inner) < outerR - 3:
            ax3.add_patch(plt.Rectangle((x_inner - endR, 2), 2*endR, coreLen-4,
                                         fill=True, color='steelblue', alpha=0.5))
        # Outer end cylinder cross-section
        if abs(x_outer) < outerR - 3:
            ax3.add_patch(plt.Rectangle((x_outer - endR, 2), 2*endR, coreLen-4,
                                         fill=True, color='steelblue', alpha=0.5))

# Weight reduction holes
for i in range(holeCount):
    angle = 2 * math.pi * i / holeCount + math.pi / 6
    x = holeCircleR * math.cos(angle)
    if abs(x) < outerR - 3:
        ax3.add_patch(plt.Rectangle((x - holeR, 4), 2*holeR, coreLen-8,
                                     fill=True, color='coral', alpha=0.4))

# Labels
ax3.text(outerR + 3, coreLen/2, f'{coreLen:.0f}mm', va='center', fontsize=9)
ax3.annotate('', xy=(outerR+1, 0), xytext=(outerR+1, coreLen),
            arrowprops=dict(arrowstyle='<->', color='green'))

ax3.set_xlim(-outerR-15, outerR+15)
ax3.set_ylim(-5, coreLen+20)
ax3.set_aspect('equal')
ax3.set_title('Axial Cross-Section (XZ)', fontsize=12, fontweight='bold')
ax3.set_xlabel('X (mm)')
ax3.set_ylabel('Z (mm)')

legend_elements2 = [
    Patch(facecolor='steelblue', alpha=0.7, label=f'Slots ({slotCount}x {slotW:.0f}×{slotH:.0f}mm, R{endR:.0f} ends)'),
    Patch(facecolor='coral', alpha=0.6, label=f'Holes ({holeCount}x R{holeR:.0f}mm)'),
    Patch(facecolor='lightgray', alpha=0.5, label=f'Bore (R{innerR:.0f}mm)'),
]
ax3.legend(handles=legend_elements2, loc='upper right', fontsize=8)

plt.suptitle(
    f'Rotor Core Structure — Rounded-Rectangle Slots\n'
    f'{slotCount} slots {slotW:.0f}×{slotH:.0f}mm (R{endR:.0f} ends) @ R={slotCenterR:.0f}, '
    f'bore R={innerR:.0f}→{outerR:.0f}, length={coreLen:.0f}mm',
    fontsize=14, fontweight='bold', y=1.02)
plt.tight_layout()
plt.savefig('E:/java/AI-ParamCAD/rotor_structure.png', dpi=150, bbox_inches='tight')
print('Saved: E:/java/AI-ParamCAD/rotor_structure.png')
plt.close()
