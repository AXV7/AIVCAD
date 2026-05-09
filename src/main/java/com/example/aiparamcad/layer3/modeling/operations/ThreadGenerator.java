package com.example.aiparamcad.layer3.modeling.operations;

import com.example.aiparamcad.layer3.modeling.booleans.BooleanEngine;
import com.example.aiparamcad.layer3.modeling.booleans.BooleanOp;
import com.example.aiparamcad.layer3.modeling.geometry.curve.LineCurve;
import com.example.aiparamcad.layer3.modeling.geometry.surface.PlaneSurface;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;

import java.util.*;

/**
 * 螺纹生成器。
 *
 * 算法：构建标准螺纹截面的螺旋扫掠工具体，通过布尔差切割圆柱体。
 * 支持 ISO 公制螺纹（60°）和 UNC 统一螺纹。
 */
public class ThreadGenerator {

    private final GeometryFactory gf;

    public ThreadGenerator(GeometryFactory gf) {
        this.gf = gf;
    }

    /**
     * 在圆柱体上切削外螺纹。
     *
     * @param target     目标圆柱体 Shell
     * @param radius     螺纹公称半径
     * @param length     螺纹长度
     * @param pitch      螺距
     * @param threadType 螺纹类型 ("metric" | "unc")
     * @return 带螺纹的 Shell
     */
    public Shell cutExternalThread(Shell target, double radius, double length,
                                    double pitch, String threadType) {
        Shell cutter = buildThreadCutter(radius, length, pitch, threadType);
        return BooleanEngine.compute(target, cutter, BooleanOp.SUBTRACT, gf);
    }

    /**
     * 切削内螺纹（在孔内）。
     */
    public Shell cutInternalThread(Shell target, double radius, double length,
                                    double pitch, String threadType) {
        double depth = getThreadDepth(pitch, threadType);
        Shell cutter = buildThreadCutter(radius + depth * 0.5, length, pitch, threadType);
        return BooleanEngine.compute(target, cutter, BooleanOp.SUBTRACT, gf);
    }

    /**
     * 构建螺纹切削工具体。
     */
    private Shell buildThreadCutter(double radius, double length, double pitch, String threadType) {
        double depth = getThreadDepth(pitch, threadType);
        int stepsPerTurn = 36;
        int totalTurns = (int) Math.ceil(length / pitch) + 2; // 额外一圈用于进刀/退刀
        int totalSteps = totalTurns * stepsPerTurn;
        double zStart = -pitch; // 提前一圈开始

        // 定义螺纹槽截面（r, z_local），4 个点围成一圈螺纹槽
        double[][] profile = {
                {radius, 0},                          // 波峰起点
                {radius - depth, pitch * 0.25},       // 槽底左侧
                {radius - depth, pitch * 0.75},       // 槽底右侧
                {radius, pitch}                        // 波峰终点（下一圈起点）
        };
        int numProfilePoints = profile.length;

        // --- 创建所有螺旋层的顶点 ---
        Vertex[][] layerVertices = new Vertex[totalSteps + 1][numProfilePoints];
        for (int step = 0; step <= totalSteps; step++) {
            double angle = 2.0 * Math.PI * step / stepsPerTurn;
            double zBase = zStart + pitch * step / stepsPerTurn;
            double cosA = Math.cos(angle), sinA = Math.sin(angle);
            for (int j = 0; j < numProfilePoints; j++) {
                double r = profile[j][0];
                double zLocal = profile[j][1];
                double x = r * cosA;
                double y = r * sinA;
                double z = zBase + zLocal;
                layerVertices[step][j] = gf.vertex(x, y, z);
            }
        }

        Shell shell = new Shell();

        // --- 创建层间侧面 ---
        for (int step = 0; step < totalSteps; step++) {
            for (int j = 0; j < numProfilePoints; j++) {
                int jNext = (j + 1) % numProfilePoints;
                Vertex v0 = layerVertices[step][j];
                Vertex v1 = layerVertices[step + 1][j];
                Vertex v2 = layerVertices[step + 1][jNext];
                Vertex v3 = layerVertices[step][jNext];

                // 计算面法向
                Vec3 center = v0.point.add(v1.point).add(v2.point).add(v3.point).mul(0.25);
                Vec3 d1 = v1.point.sub(v0.point);
                Vec3 d2 = v3.point.sub(v0.point);
                Vec3 normal = d1.cross(d2);
                if (normal.length() < 1e-12) {
                    normal = d2.cross(v2.point.sub(v0.point));
                }
                normal = normal.normalize();
                // 法向应指向外侧（径向向外）
                Vec3 radial = new Vec3(center.x, center.y, 0);
                if (radial.length() > 1e-9 && normal.dot(radial.normalize()) < 0) {
                    normal = normal.mul(-1);
                }

                PlaneSurface ps = gf.plane(center, normal);

                // 创建边和面
                Edge e0 = gf.edge(v0, v1, gf.line(v0.point, v1.point));
                Edge e1 = gf.edge(v1, v2, gf.line(v1.point, v2.point));
                Edge e2 = gf.edge(v2, v3, gf.line(v2.point, v3.point));
                Edge e3 = gf.edge(v3, v0, gf.line(v3.point, v0.point));

                Face face = new Face(gf.nextFaceId(), ps, true);
                Loop loop = new Loop(gf.nextLoopId(), true);
                loop.addEdge(e0, false);
                loop.addEdge(e1, false);
                loop.addEdge(e2, false);
                loop.addEdge(e3, false);
                face.addLoop(loop);
                shell.addFace(face);
            }
        }

        // --- 创建底部和顶部端盖 ---
        addEndCap(shell, layerVertices[0], numProfilePoints, false);
        addEndCap(shell, layerVertices[totalSteps], numProfilePoints, true);

        return shell;
    }

    private void addEndCap(Shell shell, Vertex[] profileVerts, int n, boolean reverse) {
        // 计算端盖平面
        Vec3 p0 = profileVerts[0].point;
        Vec3 p1 = profileVerts[1].point;
        Vec3 p2 = profileVerts[n - 1].point;
        Vec3 normal = p1.sub(p0).cross(p2.sub(p0)).normalize();
        if (reverse) normal = normal.mul(-1);

        PlaneSurface ps = gf.plane(p0, normal);
        Face face = new Face(gf.nextFaceId(), ps, true);
        Loop loop = new Loop(gf.nextLoopId(), true);

        for (int j = 0; j < n; j++) {
            int jNext = (j + 1) % n;
            Vertex vA = profileVerts[j];
            Vertex vB = profileVerts[jNext];
            Edge e = gf.edge(vA, vB, gf.line(vA.point, vB.point));
            loop.addEdge(e, reverse);
        }
        face.addLoop(loop);
        shell.addFace(face);
    }

    private double getThreadDepth(double pitch, String threadType) {
        switch (threadType.toLowerCase()) {
            case "metric":
                return 0.6134 * pitch; // ISO metric 60°
            case "unc":
                return 0.6134 * pitch; // UNC/UNF 60° (相同深度)
            case "acme":
                return 0.5 * pitch + 0.254; // ACME 梯形螺纹 29°
            default:
                return 0.6134 * pitch;
        }
    }
}
