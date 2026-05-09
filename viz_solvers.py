"""
4大求解器 结构示意图 — 高精度 + 关键标注
"""
import matplotlib.pyplot as plt
from matplotlib.patches import FancyBboxPatch, Circle, Ellipse, Arc
import numpy as np

plt.rcParams['font.sans-serif'] = ['Microsoft YaHei', 'SimHei']
plt.rcParams['axes.unicode_minus'] = False

fig = plt.figure(figsize=(20, 20))
fig.patch.set_facecolor('#0a0e27')

colors = ['#4ecdc4', '#6bcf7f', '#ff6b6b', '#a78bfa']

positions = [(0.02, 0.52), (0.51, 0.52), (0.02, 0.02), (0.51, 0.02)]

# ============ 1. 压力容器 ============
ax = fig.add_axes([0.02, 0.52, 0.47, 0.47])
ax.set_xlim(0,10); ax.set_ylim(0,10); ax.set_xticks([]); ax.set_yticks([])
ax.set_facecolor('#111827')
c = '#4ecdc4'
border = FancyBboxPatch((0.2,0.2),9.6,9.6,boxstyle="round,pad=0.1",facecolor='none',edgecolor=c,lw=2.5,alpha=0.5)
ax.add_patch(border)

# 筒体
cyl = FancyBboxPatch((2.5,2.0),5.0,6.0,boxstyle="round,pad=0.4",facecolor='#1a3a3a',edgecolor=c,lw=4)
ax.add_patch(cyl)
# 内腔
inner = Ellipse((5,5),3.5,1.4,facecolor='#0a1520',edgecolor=c,lw=2.5)
ax.add_patch(inner)
# 压力箭头
for a in [45,135,225,315]:
    r = np.radians(a)
    ax.annotate('',xy=(5+1.2*np.cos(r),5+0.4*np.sin(r)),xytext=(5,5),
                arrowprops=dict(arrowstyle='->',color='#ff4444',lw=3))
# 壁厚标注线
ax.plot([1.8,1.8],[2.5,7.5],':',color=c,lw=2)
ax.plot([2.4,2.4],[2.5,7.5],':',color=c,lw=2)
ax.annotate('t',xy=(1.3,5.5),fontsize=18,color=c,fontweight='bold',ha='center')
# 内压标注
ax.annotate('p',xy=(5,2.8),fontsize=20,color='#ff4444',fontweight='bold',ha='center')
# 半径标注
ax.annotate('R',xy=(3.0,3.8),fontsize=16,color=c,fontweight='bold')
ax.annotate('',xy=(4.5,3.8),xytext=(3.6,3.8),arrowprops=dict(arrowstyle='<->',color=c,lw=1.5))

# ============ 2. 梁求解器 ============
ax = fig.add_axes([0.51, 0.52, 0.47, 0.47])
ax.set_xlim(0,10); ax.set_ylim(0,10); ax.set_xticks([]); ax.set_yticks([])
ax.set_facecolor('#111827')
c = '#6bcf7f'
border = FancyBboxPatch((0.2,0.2),9.6,9.6,boxstyle="round,pad=0.1",facecolor='none',edgecolor=c,lw=2.5,alpha=0.5)
ax.add_patch(border)

# 梁体
beam = FancyBboxPatch((1.5,4.5),7.0,1.2,boxstyle="round,pad=0.15",facecolor='#1a2f1a',edgecolor=c,lw=4)
ax.add_patch(beam)
# 固定支座
ax.plot([1.8,1.8],[2.8,4.5],color=c,lw=3.5)
ax.fill([1.0,1.8,2.6],[2.8,1.8,2.8],color=c,alpha=0.35)
ax.add_patch(Circle((1.8,2.3),0.25,facecolor=c))
# 滑动支座
ax.add_patch(Circle((7.8,3.8),0.6,facecolor='none',edgecolor=c,lw=3))
ax.plot([7.0,8.6],[2.5,2.5],color=c,lw=2.5)
# 载荷箭头
ax.annotate('',xy=(5,6.0),xytext=(5,5.7),arrowprops=dict(arrowstyle='->',color='#ff4444',lw=5))
ax.annotate('F',xy=(5,6.5),fontsize=20,color='#ff4444',fontweight='bold',ha='center')
# 挠度曲线
x = np.linspace(1.5,8.5,50)
y = 4.5 + 1.5*np.sin(np.pi*(x-1.5)/7)
ax.plot(x,y,'--',color='#ffaa00',lw=2.5)
ax.annotate('δ',xy=(8.9,3.0),fontsize=16,color='#ffaa00',fontweight='bold')
# 长度标注
ax.annotate('L',xy=(5,3.6),fontsize=16,color=c,fontweight='bold',ha='center')
ax.annotate('',xy=(7.5,3.4),xytext=(2.5,3.4),arrowprops=dict(arrowstyle='<->',color=c,lw=1.5))
# 截面图标
sec = FancyBboxPatch((7.0,7.5),2.2,2.0,boxstyle="round,pad=0.1",facecolor='#0d1a0d',edgecolor=c,lw=2.5)
ax.add_patch(sec)
ax.plot([7.3,7.3,9.2,9.2,7.3],[7.8,9.5,9.5,7.8,7.8],color=c,lw=1.5,alpha=0.5)
ax.annotate('截面 I',xy=(8.1,8.6),fontsize=12,color=c,fontweight='bold',ha='center')

# ============ 3. 齿轮接触 ============
ax = fig.add_axes([0.02, 0.02, 0.47, 0.47])
ax.set_xlim(0,10); ax.set_ylim(0,10); ax.set_xticks([]); ax.set_yticks([])
ax.set_facecolor('#111827')
c = '#ff6b6b'
border = FancyBboxPatch((0.2,0.2),9.6,9.6,boxstyle="round,pad=0.1",facecolor='none',edgecolor=c,lw=2.5,alpha=0.5)
ax.add_patch(border)

# 齿轮A
g1 = Circle((3.0,6.0),2.0,facecolor='#2a1515',edgecolor=c,lw=3.5)
ax.add_patch(g1)
# 齿轮B
g2 = Circle((7.2,3.2),2.4,facecolor='#2a1515',edgecolor=c,lw=3.5)
ax.add_patch(g2)
# 啮合点
mesh = Circle((5.4,4.7),0.4,facecolor='#ffff00',edgecolor='#ff4444',lw=2.5)
ax.add_patch(mesh)
# 齿形
for gc, gr, n in [((3.0,6.0),2.0,16),((7.2,3.2),2.4,18)]:
    for i in range(n):
        a = 2*np.pi*i/n
        r_inner = gr-0.3; r_outer = gr+0.2
        ax.plot([gc[0]+r_inner*np.cos(a),gc[0]+r_outer*np.cos(a)],
                [gc[1]+r_inner*np.sin(a),gc[1]+r_outer*np.sin(a)],
                color=c,lw=1.2,alpha=0.5)
# 扭矩弧线
ax.annotate('T',xy=(3.0,3.2),fontsize=20,color=c,fontweight='bold',ha='center')
# 标注
ax.annotate('Z0',xy=(3.0,6.0),fontsize=16,color='white',fontweight='bold',ha='center',va='center')
ax.annotate('Z1',xy=(7.2,3.2),fontsize=16,color='white',fontweight='bold',ha='center',va='center')
ax.annotate('m, α',xy=(5.4,4.0),fontsize=14,color='#ffff00',fontweight='bold',ha='center')

# ============ 4. 压杆屈曲 ============
ax = fig.add_axes([0.51, 0.02, 0.47, 0.47])
ax.set_xlim(0,10); ax.set_ylim(0,10); ax.set_xticks([]); ax.set_yticks([])
ax.set_facecolor('#111827')
c = '#a78bfa'
border = FancyBboxPatch((0.2,0.2),9.6,9.6,boxstyle="round,pad=0.1",facecolor='none',edgecolor=c,lw=2.5,alpha=0.5)
ax.add_patch(border)

# 柱体
col = FancyBboxPatch((3.8,2.0),2.4,6.0,boxstyle="round,pad=0.25",facecolor='#1a1530',edgecolor=c,lw=4)
ax.add_patch(col)
# 轴力箭头
ax.annotate('',xy=(5,8.5),xytext=(5,8.2),arrowprops=dict(arrowstyle='->',color='#ff4444',lw=6))
ax.annotate('P',xy=(5,9.0),fontsize=22,color='#ff4444',fontweight='bold',ha='center')
# 屈曲变形曲线
x = np.linspace(2.0,8.0,50)
y = 6.0 + 3.0*np.sin(np.pi*(x-2.0)/6)**2
ax.plot(x,y,'--',color='#ffaa00',lw=3)
# 铰支座
ax.add_patch(Circle((3.5,1.3),0.45,facecolor=c,edgecolor='white',lw=2))
ax.add_patch(Circle((6.5,1.3),0.45,facecolor=c,edgecolor='white',lw=2))
ax.fill([3.0,3.5,4.0],[0.8,1.5,0.8],color=c,alpha=0.3)
ax.fill([6.0,6.5,7.0],[0.8,1.5,0.8],color=c,alpha=0.3)
# 标注
ax.annotate('L',xy=(5,1.5),fontsize=16,color=c,fontweight='bold',ha='center')
ax.annotate('',xy=(7.2,1.1),xytext=(2.8,1.1),arrowprops=dict(arrowstyle='<->',color=c,lw=1.5))
ax.annotate('I_min',xy=(2.5,5.0),fontsize=14,color=c,fontweight='bold',ha='center')
ax.annotate('K',xy=(8.5,2.8),fontsize=14,color=c,fontweight='bold')

# 保存高精度
plt.savefig(r'E:\java\AI-ParamCAD\solver_diagram.png',dpi=300,facecolor='#0a0e27',
            bbox_inches='tight',edgecolor='none',pad_inches=0.2)
print("Done — 300dpi")
plt.close()
