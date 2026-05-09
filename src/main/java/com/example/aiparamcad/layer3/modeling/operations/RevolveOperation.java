package com.example.aiparamcad.layer3.modeling.operations;

import com.example.aiparamcad.layer3.modeling.geometry.curve.*;
import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;

/**
 * 旋转操作：将 2D 轮廓绕 Z 轴旋转指定角度生成实体。
 * 轮廓位于 XZ 平面（profile.x = 半径 r, profile.y = z）。
 */
public class RevolveOperation {

    private final GeometryFactory gf;

    public RevolveOperation(GeometryFactory gf) {
        this.gf = gf;
    }

    /**
     * 绕 Z 轴旋转轮廓生成实体。
     * @param profile 2D 轮廓，X = 半径，Y = Z 坐标
     * @param angle 旋转角度（弧度），整圆为 2π
     * @param segments 圆周分段数
     * @return 旋转实体
     */
    public Shell revolve(Profile2D profile, double angle, int segments) {
        if (segments < 3) throw new IllegalArgumentException("Segments must be at least 3");
        if (angle <= 0 || angle > 2 * Math.PI + 1e-7)
            throw new IllegalArgumentException("Angle must be in (0, 2π]");

        boolean fullCircle = Math.abs(angle - 2 * Math.PI) < 1e-7;
        double delta = angle / segments;

        int n = profile.size();
        int vLayers = fullCircle ? segments : segments + 1;

        // 创建所有顶点层
        Vertex[][] vertices = new Vertex[vLayers][n];
        for (int layer = 0; layer < vLayers; layer++) {
            double a = layer * delta;
            for (int i = 0; i < n; i++) {
                double[] pt = profile.get(i);
                double r = pt[0], z = pt[1];
                vertices[layer][i] = gf.vertex(r * Math.cos(a), r * Math.sin(a), z);
            }
        }

        Shell shell = new Shell();

        // 每个轮廓边沿旋转方向生成侧面
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            double ri = profile.get(i)[0], rj = profile.get(j)[0];

            // 跳过旋转轴上的退化边
            if (Math.abs(ri) < 1e-9 && Math.abs(rj) < 1e-9) continue;

            for (int layer = 0; layer < segments; layer++) {
                int nl = (layer + 1) % vLayers;
                Vertex v00 = vertices[layer][i];
                Vertex v01 = vertices[layer][j];
                Vertex v10 = vertices[nl][i];
                Vertex v11 = vertices[nl][j];

                Edge eBot = gf.edge(v00, v01, gf.line(v00.point, v01.point));
                Edge eRight = gf.edge(v01, v11, gf.line(v01.point, v11.point));
                Edge eTop = gf.edge(v10, v11, gf.line(v10.point, v11.point));
                Edge eLeft = gf.edge(v00, v10, gf.line(v00.point, v10.point));

                Vec3 fCenter = v00.point.add(v01.point).add(v10.point).add(v11.point).mul(0.25);
                Vec3 normal = computeNormal(fCenter, v00, v01, v10);

                Face sideFace = new Face(gf.nextFaceId(), gf.plane(fCenter, normal), true);
                Loop sideLoop = new Loop(gf.nextLoopId(), true);
                sideLoop.addEdge(eBot, false);
                sideLoop.addEdge(eRight, false);
                sideLoop.addEdge(eTop, true);
                sideLoop.addEdge(eLeft, true);
                sideFace.addLoop(sideLoop);
                shell.addFace(sideFace);
            }
        }

        // 端盖（非整圆时）
        if (!fullCircle) {
            addCap(shell, vertices[0], profile, n, 0);
            addCap(shell, vertices[segments], profile, n, segments * delta);
        }

        return shell;
    }

    private Vec3 computeNormal(Vec3 center, Vertex v00, Vertex v01, Vertex v10) {
        Vec3 radial = new Vec3(center.x, center.y, 0);
        if (radial.length() > 1e-9) return radial.normalize();
        // 靠近轴的面，用叉积计算
        Vec3 e1 = v01.point.sub(v00.point);
        Vec3 e2 = v10.point.sub(v00.point);
        Vec3 n = e1.cross(e2).normalize();
        return n.length() > 0.5 ? n : Vec3.UNIT_Z;
    }

    private void addCap(Shell shell, Vertex[] layer, Profile2D profile, int n, double angle) {
        Vec3 normal = new Vec3(Math.cos(angle + Math.PI / 2), Math.sin(angle + Math.PI / 2), 0);
        if (angle < 1e-9) normal = new Vec3(0, -1, 0);
        else if (Math.abs(angle - Math.PI / 2) < 1e-9) normal = new Vec3(-1, 0, 0);

        Face capFace = new Face(gf.nextFaceId(), gf.plane(layer[0].point, normal), true);
        Loop capLoop = new Loop(gf.nextLoopId(), true);

        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            double ri = profile.get(i)[0], rj = profile.get(j)[0];
            if (Math.abs(ri) < 1e-9 && Math.abs(rj) < 1e-9) continue;
            Edge e = gf.edge(layer[i], layer[j], gf.line(layer[i].point, layer[j].point));
            capLoop.addEdge(e, angle < 1e-9);
        }

        capFace.addLoop(capLoop);
        shell.addFace(capFace);
    }
}
