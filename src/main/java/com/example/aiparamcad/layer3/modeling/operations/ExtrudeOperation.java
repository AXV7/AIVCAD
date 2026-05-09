package com.example.aiparamcad.layer3.modeling.operations;

import com.example.aiparamcad.layer3.modeling.geometry.curve.*;
import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;

/**
 * 拉伸操作：将 2D 闭合轮廓沿方向拉伸指定距离，生成实体。
 */
public class ExtrudeOperation {

    private final GeometryFactory gf;

    public ExtrudeOperation(GeometryFactory gf) {
        this.gf = gf;
    }

    /**
     * 拉伸轮廓生成实体。
     * @param profile 2D 闭合轮廓（位于 XY 平面）
     * @param direction 拉伸方向（默认 +Z）
     * @param distance 拉伸距离
     * @return 拉伸后的实体 Shell
     */
    public Shell extrude(Profile2D profile, Vec3 direction, double distance) {
        if (distance <= 0) throw new IllegalArgumentException("Distance must be positive");
        Vec3 dir = direction.normalize();
        Vec3 displacement = dir.mul(distance);

        // 确定轮廓平面坐标系
        Vec3 origin = Vec3.ZERO;
        Vec3 uDir, vDir;
        if (Math.abs(dir.z) < 0.9) {
            uDir = dir.cross(Vec3.UNIT_Z).normalize();
        } else {
            uDir = dir.cross(Vec3.UNIT_X).normalize();
        }
        vDir = uDir.cross(dir).normalize();

        int n = profile.size();
        PlaneSurface profilePlane = gf.plane(origin, dir);
        PlaneSurface topPlane = gf.plane(displacement, dir);

        // 创建底部和顶部的 3D 顶点
        Vertex[] botVerts = new Vertex[n];
        Vertex[] topVerts = new Vertex[n];
        for (int i = 0; i < n; i++) {
            double[] pt = profile.get(i);
            Vec3 p3 = profile.embed(pt[0], pt[1], origin, uDir, vDir);
            botVerts[i] = gf.vertex(p3);
            topVerts[i] = gf.vertex(p3.add(displacement));
        }

        // 轮廓边
        Edge[] botEdges = new Edge[n];
        Edge[] topEdges = new Edge[n];
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            LineCurve bc = gf.line(botVerts[i].point, botVerts[j].point);
            LineCurve tc = gf.line(topVerts[i].point, topVerts[j].point);
            botEdges[i] = gf.edge(botVerts[i], botVerts[j], bc);
            topEdges[i] = gf.edge(topVerts[i], topVerts[j], tc);
        }

        // 侧面边
        Edge[] sideEdges = new Edge[n];
        for (int i = 0; i < n; i++) {
            LineCurve sc = gf.line(botVerts[i].point, topVerts[i].point);
            sideEdges[i] = gf.edge(botVerts[i], topVerts[i], sc);
        }

        Shell shell = new Shell();

        // 底面：法向朝下，需顺时针（从+Z看）→ 反向边
        Face bottomFace = new Face(gf.nextFaceId(), profilePlane, false);
        Loop botLoop = new Loop(gf.nextLoopId(), true);
        for (int i = 0; i < n; i++) {
            botLoop.addEdge(botEdges[i], true);
        }
        bottomFace.addLoop(botLoop);
        shell.addFace(bottomFace);

        // 顶面：法向朝上，需逆时针（从+Z看）→ 正向边
        Face topFace = new Face(gf.nextFaceId(), topPlane, true);
        Loop topLoop = new Loop(gf.nextLoopId(), true);
        for (int i = 0; i < n; i++) {
            topLoop.addEdge(topEdges[i], false);
        }
        topFace.addLoop(topLoop);
        shell.addFace(topFace);

        // 每个轮廓边生成一个侧面
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            Vec3 sideNormal = botEdges[i].curve instanceof LineCurve
                    ? computeSideNormal(botVerts[i].point, botVerts[j].point, dir)
                    : dir;
            PlaneSurface sidePlane = gf.plane(botVerts[i].point, sideNormal);
            Face sideFace = new Face(gf.nextFaceId(), sidePlane, true);
            Loop sideLoop = new Loop(gf.nextLoopId(), true);
            sideLoop.addEdge(botEdges[i], false);
            sideLoop.addEdge(sideEdges[j], false);
            sideLoop.addEdge(topEdges[i], true);
            sideLoop.addEdge(sideEdges[i], true);
            sideFace.addLoop(sideLoop);
            shell.addFace(sideFace);
        }

        return shell;
    }

    private Vec3 computeSideNormal(Vec3 a, Vec3 b, Vec3 extrudeDir) {
        Vec3 edgeDir = b.sub(a).normalize();
        return edgeDir.cross(extrudeDir).normalize();
    }
}
