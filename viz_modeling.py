"""
成型类建模 — 6阶段清晰流程：草图→拉伸→布尔→特征→仿真→导出
3×2布局，每阶段视觉独立，流程箭头连接
"""
import matplotlib.pyplot as plt
from matplotlib.patches import FancyBboxPatch, Circle, Ellipse, Polygon, Arc
import numpy as np

plt.rcParams['font.sans-serif'] = ['Microsoft YaHei', 'SimHei']
plt.rcParams['axes.unicode_minus'] = False

fig, axes = plt.subplots(3, 2, figsize=(18, 14))
fig.patch.set_facecolor('#0a0e27')

stages = axes.flatten()
colors_list = ['#3b82f6','#8b5cf6','#ef4444','#22c55e','#f59e0b','#06b6d4']

for ax in stages:
    ax.set_facecolor('#111827')
    ax.set_xlim(0, 10); ax.set_ylim(0, 10)
    ax.set_xticks([]); ax.set_yticks([])
    for spine in ax.spines.values():
        spine.set_color('#334155'); spine.set_linewidth(1.5)

# ============================================================
# Stage 01: 二维草图 (Sketch)
# ============================================================
ax = stages[0]; c = colors_list[0]
ax.add_patch(FancyBboxPatch((0.05,0.05),9.9,9.9,boxstyle="round,pad=0.15",facecolor='none',edgecolor=c,lw=3))
for i in range(0,11,2):
    ax.plot([i,i],[0,10],color='#1e293b',lw=0.5)
    ax.plot([0,10],[i,i],color='#1e293b',lw=0.5)
rect = FancyBboxPatch((2.5,2.5),5,5,boxstyle="round,pad=0.1",facecolor='#1e3a5f',edgecolor=c,lw=3.5)
ax.add_patch(rect)
ax.add_patch(Circle((5,5),1.2,facecolor='#0a0e27',edgecolor='#60a5fa',lw=2.5))
ax.plot([2,2],[3,7],'|-',color='#f59e0b',lw=2)
ax.plot([2.5,7.5],[9,9],'|-',color='#f59e0b',lw=2)
for pt in [(2.5,2.5),(7.5,2.5),(7.5,7.5),(2.5,7.5)]:
    ax.plot(pt[0],pt[1],'o',color='white',markersize=6)
ax.add_patch(Circle((0.8,9.2),0.55,facecolor=c,edgecolor='white',lw=1.5))
ax.text(0.8,9.2,'01',fontsize=12,color='white',fontweight='bold',ha='center',va='center')
# 阶段间小箭头
ax.annotate('',xy=(9.5,5),xytext=(9.0,5),arrowprops=dict(arrowstyle='->',color=c,lw=3))

# ============================================================
# Stage 02: 拉伸/旋转 (Extrude/Revolve)
# ============================================================
ax = stages[1]; c = colors_list[1]
ax.add_patch(FancyBboxPatch((0.05,0.05),9.9,9.9,boxstyle="round,pad=0.15",facecolor='none',edgecolor=c,lw=3))
front = FancyBboxPatch((2.5,2),5,5.5,boxstyle="round,pad=0.08",facecolor='#2d1b69',edgecolor=c,lw=3.5)
ax.add_patch(front)
top = Polygon([(2.5,7.5),(4.2,9.2),(9.2,9.2),(7.5,7.5)],
              facecolor='#3b2f80',edgecolor=c,lw=2.5)
ax.add_patch(top)
side = Polygon([(7.5,2),(9.2,3.7),(9.2,9.2),(7.5,7.5)],
               facecolor='#1e1050',edgecolor=c,lw=2.5)
ax.add_patch(side)
# 孔贯穿虚线
ax.plot([5,6.7],[5,6.7],':',color='white',lw=1.5,alpha=0.5)
# 拉伸方向
ax.annotate('',xy=(5.5,1.2),xytext=(5.5,2.0),arrowprops=dict(arrowstyle='->',color='#a78bfa',lw=4))
ax.add_patch(Circle((0.8,9.2),0.55,facecolor=c,edgecolor='white',lw=1.5))
ax.text(0.8,9.2,'02',fontsize=12,color='white',fontweight='bold',ha='center',va='center')
ax.annotate('',xy=(9.5,5),xytext=(9.0,5),arrowprops=dict(arrowstyle='->',color=c,lw=3))

# ============================================================
# Stage 03: 布尔运算 (Boolean = Union/Subtract/Intersect)
# ============================================================
ax = stages[2]; c = colors_list[2]
ax.add_patch(FancyBboxPatch((0.05,0.05),9.9,9.9,boxstyle="round,pad=0.15",facecolor='none',edgecolor=c,lw=3))
# 主体A
A = FancyBboxPatch((1.5,2.5),5,5,boxstyle="round,pad=0.2",facecolor='#3b1515',edgecolor=c,lw=3)
ax.add_patch(A)
# 主体B (半透明)
B = Circle((5.5,5),2.5,facecolor='#5b2020',edgecolor='#ff6b6b',lw=2.5,alpha=0.7,ls='--')
ax.add_patch(B)
# 结果显示 (下半拼)
result = FancyBboxPatch((3.5,1.5),3,3,boxstyle="round,pad=0.1",facecolor='#1a0808',edgecolor='#fca5a5',lw=2.5)
ax.add_patch(result)
ax.add_patch(Circle((5,3),0.8,facecolor='#0a0e27',edgecolor='#fca5a5',lw=2))
# 运算符号
for i,(op,oc) in enumerate([(r'$\cup$','#4ade80'),(r'$-$','#f87171'),(r'$\cap$','#fbbf24')]):
    bx,by = 0.3+i*1.8, 8.5
    ax.add_patch(FancyBboxPatch((bx,by),1.5,1.2,boxstyle="round,pad=0.05",facecolor='#1f1f1f',edgecolor=oc,lw=2))
    ax.text(bx+0.75,by+0.6,op,fontsize=16,color=oc,fontweight='bold',ha='center',va='center')
ax.add_patch(Circle((0.8,9.2),0.55,facecolor=c,edgecolor='white',lw=1.5))
ax.text(0.8,9.2,'03',fontsize=12,color='white',fontweight='bold',ha='center',va='center')
ax.annotate('',xy=(9.5,5),xytext=(9.0,5),arrowprops=dict(arrowstyle='->',color=c,lw=3))

# ============================================================
# Stage 04: 特征操作 (Fillet/Chamfer/Hole/Thread)
# ============================================================
ax = stages[3]; c = colors_list[3]
ax.add_patch(FancyBboxPatch((0.05,0.05),9.9,9.9,boxstyle="round,pad=0.15",facecolor='none',edgecolor=c,lw=3))
body = FancyBboxPatch((0.8,1.5),8.4,5.5,boxstyle="round,pad=0.5",facecolor='#0f2d15',edgecolor=c,lw=3.5)
ax.add_patch(body)
# 圆角弧线
for (axx,ayy,ang) in [(1.5,7.0,0),(1.5,2.0,270),(8.0,7.0,90),(8.0,2.0,180)]:
    ax.add_patch(Arc((axx,ayy),1.8,1.8,angle=ang,theta1=0,theta2=90,color='#4ade80',lw=2.5))
# 倒角
chamfer = Polygon([(5,1.5),(6.2,2.3),(6.2,1.5)],facecolor='#0f2d15',edgecolor='#fbbf24',lw=2.5)
ax.add_patch(chamfer)
# 通孔
ax.add_patch(Circle((3.5,4.5),1.0,facecolor='#0a0e27',edgecolor='#4ade80',lw=2.5))
ax.plot([3.5,3.5],[3.5,5.5],':',color='#4ade80',lw=1.5)
# 螺纹示意
for i in range(5):
    ax.plot([7.8,8.8],[2.5+i*0.7,2.5+i*0.7],color='#d4a574',lw=1.5)
ax.add_patch(Circle((0.8,9.2),0.55,facecolor=c,edgecolor='white',lw=1.5))
ax.text(0.8,9.2,'04',fontsize=12,color='white',fontweight='bold',ha='center',va='center')
ax.annotate('',xy=(9.5,5),xytext=(9.0,5),arrowprops=dict(arrowstyle='->',color=c,lw=3))

# ============================================================
# Stage 05: FEA仿真验证 (FEA Check)
# ============================================================
ax = stages[4]; c = colors_list[4]
ax.add_patch(FancyBboxPatch((0.05,0.05),9.9,9.9,boxstyle="round,pad=0.15",facecolor='none',edgecolor=c,lw=3))
body = FancyBboxPatch((1.5,1.5),7,6,boxstyle="round,pad=0.3",facecolor='#2d1a05',edgecolor=c,lw=3.5)
ax.add_patch(body)
# 网格
for i in range(7):
    ax.plot([2.2+i*1.0,2.2+i*1.0],[2,7.5],color=c,lw=0.5,alpha=0.25)
for i in range(6):
    ax.plot([2,7.8],[2.2+i*1.0,2.2+i*1.0],color=c,lw=0.5,alpha=0.25)
# 应力集中区
for r,al in [(1.6,0.1),(1.1,0.15),(0.6,0.25)]:
    ax.add_patch(Circle((4.5,5),r,facecolor='none',edgecolor='#f97316',lw=1.5,alpha=al))
ax.plot(4.5,5,'*',color='#ff4444',markersize=14)
# 载荷
ax.annotate('',xy=(5,8.2),xytext=(5,7.8),arrowprops=dict(arrowstyle='->',color='#ff4444',lw=5))
ax.add_patch(Circle((0.8,9.2),0.55,facecolor=c,edgecolor='white',lw=1.5))
ax.text(0.8,9.2,'05',fontsize=12,color='white',fontweight='bold',ha='center',va='center')
ax.annotate('',xy=(9.5,5),xytext=(9.0,5),arrowprops=dict(arrowstyle='->',color=c,lw=3))

# ============================================================
# Stage 06: 标准导出 (STEP/IGES/STL)
# ============================================================
ax = stages[5]; c = colors_list[5]
ax.add_patch(FancyBboxPatch((0.05,0.05),9.9,9.9,boxstyle="round,pad=0.15",facecolor='none',edgecolor=c,lw=3))
# 成品
final = FancyBboxPatch((1.5,2),7,6,boxstyle="round,pad=0.4",facecolor='#062530',edgecolor=c,lw=4)
ax.add_patch(final)
ax.add_patch(Circle((5,5),1.6,facecolor='#0a0e27',edgecolor='#67e8f9',lw=3))
ax.plot([5,5],[3.4,6.6],'--',color='#67e8f9',lw=1.5,alpha=0.6)
# 格式标签
for i,ext in enumerate(['STEP','IGES','STL']):
    bx,by = 1+i*3, 0.4
    ax.add_patch(FancyBboxPatch((bx,by),2.5,1.0,boxstyle="round,pad=0.06",facecolor='#0e3a42',edgecolor=c,lw=2))
    ax.text(bx+1.25,by+0.5,ext,fontsize=12,color='#67e8f9',fontweight='bold',ha='center',va='center')
# 发射线
for i in range(12):
    a = 2*np.pi*i/12
    ax.annotate('',xy=(9.2+0.5*np.cos(a),9.2+0.5*np.sin(a)),xytext=(9.2,9.2),
                arrowprops=dict(arrowstyle='->',color='#22c55e',lw=1.5))
ax.add_patch(Circle((0.8,9.2),0.55,facecolor=c,edgecolor='white',lw=1.5))
ax.text(0.8,9.2,'06',fontsize=12,color='white',fontweight='bold',ha='center',va='center')

plt.savefig(r'E:\java\AI-ParamCAD\modeling_diagram.png', dpi=300, facecolor='#0a0e27',
            bbox_inches='tight', edgecolor='none', pad_inches=0.2)
print("Done")
plt.close()
