import matplotlib.pyplot as plt
import matplotlib.patches as patches
import numpy as np
import matplotlib.font_manager as fm

plt.rcParams['font.sans-serif'] = ['SimHei']
plt.rcParams['axes.unicode_minus'] = False

fig, ax = plt.subplots(figsize=(6, 6), facecolor='white')
ax.set_xlim(-42, 42)
ax.set_ylim(-42, 42)
ax.set_aspect('equal')
ax.axis('off')

radii = [12, 22, 28, 29, 32, 35, 25, 20, 19]
colors = ['#D0D0D0','#D0D0D0','#A0A0A0','#D0D0D0','#A0A0A0','#D0D0D0','#A0A0A0','#D0D0D0','#D0D0D0']

for r, c in zip(reversed(radii), reversed(colors)):
    ax.add_patch(patches.Circle((0, 0), r, facecolor=c, edgecolor='#333333', linewidth=1.2))

ax.axhline(0, color='#AAAAAA', linewidth=0.6, linestyle='--')
ax.axvline(0, color='#AAAAAA', linewidth=0.6, linestyle='--')
ax.plot(0, 0, 'o', color='#333333', markersize=4)

ax.set_title('正视图 - Front View', fontsize=14, fontweight='bold', pad=14)

plt.savefig(r'E:\java\AI-ParamCAD\test_view.png', dpi=150, facecolor='white', edgecolor='none')
plt.close()
print("Saved test_view.png")
