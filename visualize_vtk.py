"""
读取 VTK 非结构网格，渲染 3D 应力云图 + 位移云图。
只显示外表面，内部面自动剔除。
用法: python visualize_vtk.py [file.vtk]
"""
import matplotlib
matplotlib.use('Agg')
import sys
import numpy as np
from mpl_toolkits.mplot3d.art3d import Poly3DCollection
import matplotlib.pyplot as plt
from matplotlib.colors import Normalize
from matplotlib import cm

# HEX8 的 6 个面，每个面 4 个节点索引（VTK 顺序）
HEX_FACES = [
    [0, 1, 2, 3],  # -Z
    [4, 5, 6, 7],  # +Z
    [0, 1, 5, 4],  # -Y
    [1, 2, 6, 5],  # +X
    [2, 3, 7, 6],  # +Y
    [3, 0, 4, 7],  # -X
]

def face_key(node_ids):
    """规范化 face 标识: 排序后的四元组（用于查找共享面）"""
    return tuple(sorted(node_ids))

def parse_vtk(path):
    with open(path) as f:
        lines = [l.strip() for l in f if l.strip()]

    pi = [i for i, l in enumerate(lines) if l.startswith('POINTS')][0]
    npts = int(lines[pi].split()[1])
    pts = np.array([list(map(float, lines[pi+1+i].split())) for i in range(npts)])

    ci = [i for i, l in enumerate(lines) if l.startswith('CELLS')][0]
    ncells, _ = map(int, lines[ci].split()[1:3])
    cells = []
    for i in range(ncells):
        parts = list(map(int, lines[ci+1+i].split()))
        cells.append(parts[1:])

    data_start = [i for i, l in enumerate(lines) if l.startswith('POINT_DATA')][0]

    def read_scalar(name):
        si = [i for i, l in enumerate(lines) if l.startswith(f'SCALARS {name}')][0]
        return np.array([float(lines[si+2+i]) for i in range(npts)])

    return pts, cells, read_scalar('displacement'), read_scalar('von_mises_stress')


def boundary_faces(cells):
    """找出只属于一个单元的外表面。"""
    face_to_elems = {}
    for ei, cell in enumerate(cells):
        for fi, f in enumerate(HEX_FACES):
            nids = [cell[i] for i in f]
            key = face_key(nids)
            face_to_elems.setdefault(key, []).append((ei, nids))
    # 只保留出现一次的（外表面）
    result = []
    for key, owners in face_to_elems.items():
        if len(owners) == 1:
            result.append(owners[0][1])  # node ids
    return result


def draw_surface(ax, pts, faces, values, title, cmap=cm.jet):
    verts = [[pts[i] for i in f] for f in faces]
    face_vals = [np.mean([values[i] for i in f]) for f in faces]

    norm = Normalize(vmin=values.min(), vmax=values.max())
    smap = cm.ScalarMappable(norm=norm, cmap=cmap)

    mesh = Poly3DCollection(verts, alpha=0.9, linewidths=0.15, edgecolors='#333333')
    mesh.set_facecolor([smap.to_rgba(v) for v in face_vals])
    ax.add_collection3d(mesh)

    ax.set_xlabel('X (mm)'); ax.set_ylabel('Y (mm)'); ax.set_zlabel('Z (mm)')
    ax.set_title(title)
    return smap


def main():
    path = sys.argv[1] if len(sys.argv) > 1 else 'test-output/cantilever_beam.vtk'
    pts, cells, disp, stress = parse_vtk(path)
    bfaces = boundary_faces(cells)

    print(f"节点: {len(pts)},  单元: {len(cells)},  外表面: {len(bfaces)}")
    print(f"位移 max={disp.max():.4f} mm,  应力 max={stress.max():.1f} MPa")

    fig = plt.figure(figsize=(14, 6))

    ax1 = fig.add_subplot(1, 2, 1, projection='3d')
    m1 = draw_surface(ax1, pts, bfaces, stress, 'Von Mises Stress (MPa)', cm.jet)
    plt.colorbar(m1, ax=ax1, shrink=0.6, label='MPa')

    ax2 = fig.add_subplot(1, 2, 2, projection='3d')
    m2 = draw_surface(ax2, pts, bfaces, disp, 'Displacement (mm)', cm.plasma)
    plt.colorbar(m2, ax=ax2, shrink=0.6, label='mm')

    for ax in [ax1, ax2]:
        ax.view_init(elev=25, azim=-60)
        ax.set_box_aspect([1, 0.3, 0.5])

    plt.tight_layout()
    out = path.replace('.vtk', '.png')
    plt.savefig(out, dpi=150, bbox_inches='tight')
    print(f"已保存: {out}")


if __name__ == '__main__':
    main()
