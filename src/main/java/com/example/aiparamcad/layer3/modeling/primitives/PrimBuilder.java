package com.example.aiparamcad.layer3.modeling.primitives;

import com.example.aiparamcad.layer3.modeling.geometry.curve.*;
import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;
import com.example.aiparamcad.layer3.modeling.topology.Edge;
import com.example.aiparamcad.layer3.modeling.topology.Face;
import com.example.aiparamcad.layer3.modeling.topology.GeometryFactory;
import com.example.aiparamcad.layer3.modeling.topology.Loop;
import com.example.aiparamcad.layer3.modeling.topology.Shell;
import com.example.aiparamcad.layer3.modeling.topology.Vertex;

public class PrimBuilder {

    private final GeometryFactory gf;

    public PrimBuilder(GeometryFactory gf) {
        this.gf = gf;
    }

    /** 计算圆上的确定性接缝点，与 FaceSplitter 保持一致以确保边共享 */
    static Vec3 deterministicSeamPoint(Vec3 center, double radius, Vec3 normal) {
        Vec3 ref = (Math.abs(normal.z) < 0.9) ? Vec3.UNIT_Z : Vec3.UNIT_X;
        Vec3 seamDir = normal.cross(ref);
        double len = seamDir.length();
        if (len < 1e-12) {
            ref = Vec3.UNIT_Y;
            seamDir = normal.cross(ref);
            len = seamDir.length();
        }
        seamDir = seamDir.mul(1.0 / len);
        return center.add(seamDir.mul(radius));
    }

    // ================================================================
    //  实心圆柱（轴对齐，默认圆心在原点）
    // ================================================================
    public Shell solidCylinder(double radius, double height, double zOffset) {
        return solidCylinder(radius, height, zOffset, 0, 0);
    }

    // ================================================================
    //  实心圆柱（轴对齐，圆心可平移）
    // ================================================================
    public Shell solidCylinder(double radius, double height, double zOffset,
                               double centerX, double centerY) {
        Vec3 baseCenter = new Vec3(centerX, centerY, zOffset);
        Vec3 topCenter  = new Vec3(centerX, centerY, zOffset + height);

        Vec3 seamBot = deterministicSeamPoint(baseCenter, radius, Vec3.UNIT_Z);
        Vec3 seamTop = deterministicSeamPoint(topCenter, radius, Vec3.UNIT_Z);
        Vertex vBot = gf.vertex(seamBot);
        Vertex vTop = gf.vertex(seamTop);

        CircleCurve botCircle = gf.circle(baseCenter, radius, Vec3.UNIT_Z);
        CircleCurve topCircle = gf.circle(topCenter, radius, Vec3.UNIT_Z);

        Edge eBot = gf.edge(vBot, vBot, botCircle);
        Edge eTop = gf.edge(vTop, vTop, topCircle);

        // 接缝边：同一条边在环中出现两次（正向+反向），构成流形拓扑
        LineCurve seamCurve = new LineCurve(vBot.point, vTop.point);
        Edge seam = gf.edge(vBot, vTop, seamCurve);

        // 曲面
        CylindricalSurface cylSurf = gf.cylinder(baseCenter, Vec3.UNIT_Z, radius, 0, height);
        PlaneSurface topSurf = gf.plane(topCenter, Vec3.UNIT_Z);
        PlaneSurface botSurf = gf.plane(baseCenter, Vec3.UNIT_Z.negate());

        // 侧面
        Face side = new Face(1, cylSurf, true);
        Loop sideLoop = new Loop(1, true);
        sideLoop.addEdge(eBot, false);
        sideLoop.addEdge(seam, false);
        sideLoop.addEdge(eTop, true);
        sideLoop.addEdge(seam, true);
        side.addLoop(sideLoop);

        // 底面（法向 -Z，外环顺时针）
        Face bottom = new Face(2, botSurf, true);
        Loop botLoop = new Loop(2, true);
        botLoop.addEdge(eBot, true);
        bottom.addLoop(botLoop);

        // 顶面（法向 +Z，外环逆时针）
        Face top = new Face(3, topSurf, true);
        Loop topLoop = new Loop(3, true);
        topLoop.addEdge(eTop, false);
        top.addLoop(topLoop);

        Shell shell = new Shell();
        shell.addFace(side);
        shell.addFace(bottom);
        shell.addFace(top);
        return shell;
    }

    // ================================================================
    //  空心圆柱（环形截面）
    // ================================================================
    public Shell hollowCylinder(double outerR, double innerR, double height, double zOffset) {
        if (innerR <= 0 || innerR >= outerR)
            throw new IllegalArgumentException("要求 0 < innerR < outerR");

        Vec3 baseCenter = new Vec3(0, 0, zOffset);
        Vec3 topCenter  = new Vec3(0, 0, zOffset + height);

        Vec3 seamBotOut = deterministicSeamPoint(baseCenter, outerR, Vec3.UNIT_Z);
        Vec3 seamBotIn  = deterministicSeamPoint(baseCenter, innerR, Vec3.UNIT_Z);
        Vec3 seamTopOut = deterministicSeamPoint(topCenter, outerR, Vec3.UNIT_Z);
        Vec3 seamTopIn  = deterministicSeamPoint(topCenter, innerR, Vec3.UNIT_Z);
        Vertex vBotOut = gf.vertex(seamBotOut);
        Vertex vBotIn  = gf.vertex(seamBotIn);
        Vertex vTopOut = gf.vertex(seamTopOut);
        Vertex vTopIn  = gf.vertex(seamTopIn);

        CircleCurve cBotOut = gf.circle(baseCenter, outerR, Vec3.UNIT_Z);
        CircleCurve cBotIn  = gf.circle(baseCenter, innerR, Vec3.UNIT_Z);
        CircleCurve cTopOut = gf.circle(topCenter, outerR, Vec3.UNIT_Z);
        CircleCurve cTopIn  = gf.circle(topCenter, innerR, Vec3.UNIT_Z);

        Edge eBotOut = gf.edge(vBotOut, vBotOut, cBotOut);
        Edge eBotIn  = gf.edge(vBotIn, vBotIn, cBotIn);
        Edge eTopOut = gf.edge(vTopOut, vTopOut, cTopOut);
        Edge eTopIn  = gf.edge(vTopIn, vTopIn, cTopIn);

        // 接缝边：外侧面与内侧面各一条，每条在环中出现两次
        LineCurve seamOutCurve = new LineCurve(vBotOut.point, vTopOut.point);
        Edge seamOut = gf.edge(vBotOut, vTopOut, seamOutCurve);

        LineCurve seamInCurve = new LineCurve(vBotIn.point, vTopIn.point);
        Edge seamIn = gf.edge(vBotIn, vTopIn, seamInCurve);

        // 外侧面
        CylindricalSurface outerCyl = gf.cylinder(baseCenter, Vec3.UNIT_Z, outerR, 0, height);
        Face outerSide = new Face(1, outerCyl, true);
        Loop ol = new Loop(1, true);
        ol.addEdge(eBotOut, false);
        ol.addEdge(seamOut, false);
        ol.addEdge(eTopOut, true);
        ol.addEdge(seamOut, true);
        outerSide.addLoop(ol);

        // 内侧面（法向朝内，sameSense=false）
        CylindricalSurface innerCyl = gf.cylinder(baseCenter, Vec3.UNIT_Z, innerR, 0, height);
        Face innerSide = new Face(2, innerCyl, false);
        Loop il = new Loop(2, true);
        il.addEdge(eBotIn, false);
        il.addEdge(seamIn, false);
        il.addEdge(eTopIn, true);
        il.addEdge(seamIn, true);
        innerSide.addLoop(il);

        // 底面环形面
        PlaneSurface botPlane = gf.plane(baseCenter, Vec3.UNIT_Z.negate());
        Face bottom = new Face(3, botPlane, true);
        Loop botOutLoop = new Loop(3, true);
        botOutLoop.addEdge(eBotOut, true);
        Loop botInLoop  = new Loop(4, false);
        botInLoop.addEdge(eBotIn, false);
        bottom.addLoop(botOutLoop);
        bottom.addLoop(botInLoop);

        // 顶面环形面
        PlaneSurface topPlane = gf.plane(topCenter, Vec3.UNIT_Z);
        Face top = new Face(4, topPlane, true);
        Loop topOutLoop = new Loop(5, true);
        topOutLoop.addEdge(eTopOut, false);
        Loop topInLoop  = new Loop(6, false);
        topInLoop.addEdge(eTopIn, true);
        top.addLoop(topOutLoop);
        top.addLoop(topInLoop);

        Shell shell = new Shell();
        shell.addFace(outerSide);
        shell.addFace(innerSide);
        shell.addFace(bottom);
        shell.addFace(top);
        return shell;
    }

    // ================================================================
    //  长方体（轴对齐，中心在原点）
    // ================================================================
    public Shell box(double lx, double ly, double lz) {
        double hx = lx / 2.0, hy = ly / 2.0, hz = lz / 2.0;
        // 8个顶点
        Vertex v000 = gf.vertex(-hx, -hy, -hz);
        Vertex v001 = gf.vertex(-hx, -hy,  hz);
        Vertex v010 = gf.vertex(-hx,  hy, -hz);
        Vertex v011 = gf.vertex(-hx,  hy,  hz);
        Vertex v100 = gf.vertex( hx, -hy, -hz);
        Vertex v101 = gf.vertex( hx, -hy,  hz);
        Vertex v110 = gf.vertex( hx,  hy, -hz);
        Vertex v111 = gf.vertex( hx,  hy,  hz);

        // 12条边
        Edge eX0 = gf.edge(v000, v100, new LineCurve(v000.point, v100.point));
        Edge eX1 = gf.edge(v001, v101, new LineCurve(v001.point, v101.point));
        Edge eX2 = gf.edge(v010, v110, new LineCurve(v010.point, v110.point));
        Edge eX3 = gf.edge(v011, v111, new LineCurve(v011.point, v111.point));
        Edge eY0 = gf.edge(v000, v010, new LineCurve(v000.point, v010.point));
        Edge eY1 = gf.edge(v001, v011, new LineCurve(v001.point, v011.point));
        Edge eY2 = gf.edge(v100, v110, new LineCurve(v100.point, v110.point));
        Edge eY3 = gf.edge(v101, v111, new LineCurve(v101.point, v111.point));
        Edge eZ0 = gf.edge(v000, v001, new LineCurve(v000.point, v001.point));
        Edge eZ1 = gf.edge(v010, v011, new LineCurve(v010.point, v011.point));
        Edge eZ2 = gf.edge(v100, v101, new LineCurve(v100.point, v101.point));
        Edge eZ3 = gf.edge(v110, v111, new LineCurve(v110.point, v111.point));

        // 六个面的构建（方向确保外法向朝外）
        Shell shell = new Shell();

        // 面 -X
        Face fNegX = new Face(1, new PlaneSurface(new Vec3(-hx,0,0), Vec3.UNIT_X.negate()), true);
        Loop lNegX = new Loop(1, true);
        lNegX.addEdge(eY0, true); lNegX.addEdge(eZ0, false);
        lNegX.addEdge(eY1, false); lNegX.addEdge(eZ1, true);
        fNegX.addLoop(lNegX);
        shell.addFace(fNegX);

        // 面 +X
        Face fPosX = new Face(2, new PlaneSurface(new Vec3(hx,0,0), Vec3.UNIT_X), true);
        Loop lPosX = new Loop(2, true);
        lPosX.addEdge(eY2, false); lPosX.addEdge(eZ3, false);
        lPosX.addEdge(eY3, true); lPosX.addEdge(eZ2, true);
        fPosX.addLoop(lPosX);
        shell.addFace(fPosX);

        // 面 -Y
        Face fNegY = new Face(3, new PlaneSurface(new Vec3(0,-hy,0), Vec3.UNIT_Y.negate()), true);
        Loop lNegY = new Loop(3, true);
        lNegY.addEdge(eX0, false); lNegY.addEdge(eZ2, false);
        lNegY.addEdge(eX1, true); lNegY.addEdge(eZ0, true);
        fNegY.addLoop(lNegY);
        shell.addFace(fNegY);

        // 面 +Y
        Face fPosY = new Face(4, new PlaneSurface(new Vec3(0,hy,0), Vec3.UNIT_Y), true);
        Loop lPosY = new Loop(4, true);
        lPosY.addEdge(eX2, false); lPosY.addEdge(eZ3, true);
        lPosY.addEdge(eX3, true); lPosY.addEdge(eZ1, false);
        fPosY.addLoop(lPosY);
        shell.addFace(fPosY);

        // 面 -Z
        Face fNegZ = new Face(5, new PlaneSurface(new Vec3(0,0,-hz), Vec3.UNIT_Z.negate()), true);
        Loop lNegZ = new Loop(5, true);
        lNegZ.addEdge(eX0, true); lNegZ.addEdge(eY2, true);
        lNegZ.addEdge(eX2, false); lNegZ.addEdge(eY0, false);
        fNegZ.addLoop(lNegZ);
        shell.addFace(fNegZ);

        // 面 +Z
        Face fPosZ = new Face(6, new PlaneSurface(new Vec3(0,0,hz), Vec3.UNIT_Z), true);
        Loop lPosZ = new Loop(6, true);
        lPosZ.addEdge(eX1, false); lPosZ.addEdge(eY3, false);
        lPosZ.addEdge(eX3, true); lPosZ.addEdge(eY1, true);
        fPosZ.addLoop(lPosZ);
        shell.addFace(fPosZ);

        return shell;
    }

    // ================================================================
    //  实心球体
    //  两个半球面，以赤道圆为边界
    // ================================================================
    public Shell solidSphere(double radius, Vec3 center) {
        if (radius <= 0) throw new IllegalArgumentException("Radius must be positive");

        Vec3 northPole = center.add(Vec3.UNIT_Z.mul(radius));
        Vec3 southPole = center.sub(Vec3.UNIT_Z.mul(radius));
        Vec3 equatorPt = center.add(new Vec3(radius, 0, 0));

        Vertex vEq = gf.vertex(equatorPt);
        CircleCurve equatorCurve = gf.circle(center, radius, Vec3.UNIT_Z);
        Edge equatorEdge = gf.edge(vEq, vEq, equatorCurve);

        // 上半球面 (φ ∈ [0, π/2])
        SphereSurface upperSphere = gf.sphere(center, radius);
        Face upperFace = new Face(gf.nextFaceId(), upperSphere, true);
        Loop upperLoop = new Loop(gf.nextLoopId(), true);
        upperLoop.addEdge(equatorEdge, false);
        upperFace.addLoop(upperLoop);

        // 下半球面 (φ ∈ [π/2, π])
        SphereSurface lowerSphere = gf.sphere(center, radius);
        Face lowerFace = new Face(gf.nextFaceId(), lowerSphere, true);
        Loop lowerLoop = new Loop(gf.nextLoopId(), true);
        lowerLoop.addEdge(equatorEdge, true);
        lowerFace.addLoop(lowerLoop);

        Shell shell = new Shell();
        shell.addFace(upperFace);
        shell.addFace(lowerFace);
        return shell;
    }

    // ================================================================
    //  实心圆环体
    // ================================================================
    public Shell solidTorus(double majorRadius, double minorRadius, Vec3 center) {
        if (majorRadius <= 0) throw new IllegalArgumentException("Major radius must be positive");
        if (minorRadius <= 0) throw new IllegalArgumentException("Minor radius must be positive");
        if (minorRadius >= majorRadius) throw new IllegalArgumentException("Minor radius must be < major radius");

        double R = majorRadius, r = minorRadius;
        // 环面外侧点：center + (R+r, 0, 0) 在 θ=0, φ=0
        Vec3 pSeam = center.add(new Vec3(R + r, 0, 0));

        Vertex vSeam = gf.vertex(pSeam);
        ToroidalSurface torusSurf = gf.torus(center, Vec3.UNIT_Z, R, r);

        // 小圆闭合边 (θ=0 处沿 φ 方向整圈, 起点=终点=接缝点)
        CircleCurve minorCircle = gf.circle(
                center.add(new Vec3(R, 0, 0)), r, Vec3.UNIT_X.negate());
        Edge eMinor = gf.edge(vSeam, vSeam, minorCircle);

        // 大圆闭合边 (φ=0 处沿 θ 方向整圈, 起点=终点=接缝点, 在 z=0 平面上)
        CircleCurve majorCircle = gf.circle(center, R + r, Vec3.UNIT_Z);
        Edge eMajor = gf.edge(vSeam, vSeam, majorCircle);

        Face face = new Face(gf.nextFaceId(), torusSurf, true);
        Loop loop = new Loop(gf.nextLoopId(), true);
        loop.addEdge(eMinor, false);
        loop.addEdge(eMajor, false);
        loop.addEdge(eMinor, true);
        loop.addEdge(eMajor, true);
        face.addLoop(loop);

        Shell shell = new Shell();
        shell.addFace(face);
        return shell;
    }

    // ================================================================
    //  实体圆锥/圆台（轴对齐 Z，baseCenter 在原点 Z=zOffset）
    // ================================================================
    public Shell solidCone(double baseRadius, double topRadius, double height, double zOffset) {
        if (baseRadius <= 0) throw new IllegalArgumentException("Base radius must be positive");
        if (topRadius < 0) throw new IllegalArgumentException("Top radius must be non-negative");
        if (height <= 0) throw new IllegalArgumentException("Height must be positive");

        Vec3 baseCenter = new Vec3(0, 0, zOffset);
        Vec3 topCenter = new Vec3(0, 0, zOffset + height);

        Vec3 seamBot = deterministicSeamPoint(baseCenter, baseRadius, Vec3.UNIT_Z);
        Vec3 seamTop = deterministicSeamPoint(topCenter, Math.max(topRadius, 1e-9), Vec3.UNIT_Z);
        Vertex vBot = gf.vertex(seamBot);
        Vertex vTop = gf.vertex(seamTop);

        CircleCurve botCircle = gf.circle(baseCenter, baseRadius, Vec3.UNIT_Z);
        CircleCurve topCircle = topRadius > 0
                ? gf.circle(topCenter, topRadius, Vec3.UNIT_Z)
                : gf.circle(topCenter, 1e-9, Vec3.UNIT_Z);

        Edge eBot = gf.edge(vBot, vBot, botCircle);
        Edge eTop = topRadius > 0
                ? gf.edge(vTop, vTop, topCircle)
                : gf.edge(vTop, vTop, topCircle);

        LineCurve seamCurve = new LineCurve(vBot.point, vTop.point);
        Edge seam = gf.edge(vBot, vTop, seamCurve);

        ConicalSurface coneSurf = gf.cone(baseCenter, Vec3.UNIT_Z, baseRadius, topRadius, height);

        // 侧面
        Face side = new Face(1, coneSurf, true);
        Loop sideLoop = new Loop(1, true);
        sideLoop.addEdge(eBot, false);
        sideLoop.addEdge(seam, false);
        sideLoop.addEdge(eTop, true);
        sideLoop.addEdge(seam, true);
        side.addLoop(sideLoop);

        Shell shell = new Shell();
        shell.addFace(side);

        // 底面
        PlaneSurface botPlane = gf.plane(baseCenter, Vec3.UNIT_Z.negate());
        Face bottom = new Face(2, botPlane, true);
        Loop botLoop = new Loop(2, true);
        botLoop.addEdge(eBot, true);
        bottom.addLoop(botLoop);
        shell.addFace(bottom);

        // 顶面（仅当 topRadius > 0 时）
        if (topRadius > 0) {
            PlaneSurface topPlane = gf.plane(topCenter, Vec3.UNIT_Z);
            Face top = new Face(3, topPlane, true);
            Loop topLoop = new Loop(3, true);
            topLoop.addEdge(eTop, false);
            top.addLoop(topLoop);
            shell.addFace(top);
        }

        return shell;
    }

    // ================================================================
    //  三棱柱（轴对齐，XZ 面对称）
    //  底面为直角三角形，直角边沿 X 和 Y 轴
    // ================================================================
    public Shell wedge(double lx, double ly, double lz) {
        if (lx <= 0 || ly <= 0 || lz <= 0)
            throw new IllegalArgumentException("Dimensions must be positive");

        double hx = lx / 2.0;
        double hz = lz / 2.0;

        // 6 个顶点：底部三角形 3 个 + 顶部三角形 3 个
        Vertex v0 = gf.vertex(-hx, 0, -hz);  // 底-左
        Vertex v1 = gf.vertex(hx, 0, -hz);   // 底-右
        Vertex v2 = gf.vertex(-hx, ly, -hz); // 底-后
        Vertex v3 = gf.vertex(-hx, 0, hz);   // 顶-左
        Vertex v4 = gf.vertex(hx, 0, hz);    // 顶-右
        Vertex v5 = gf.vertex(-hx, ly, hz);  // 顶-后

        // 9 条边
        Edge e01 = gf.edge(v0, v1, gf.line(v0.point, v1.point));
        Edge e02 = gf.edge(v0, v2, gf.line(v0.point, v2.point));
        Edge e12 = gf.edge(v1, v2, gf.line(v1.point, v2.point));
        Edge e34 = gf.edge(v3, v4, gf.line(v3.point, v4.point));
        Edge e35 = gf.edge(v3, v5, gf.line(v3.point, v5.point));
        Edge e45 = gf.edge(v4, v5, gf.line(v4.point, v5.point));
        Edge e03 = gf.edge(v0, v3, gf.line(v0.point, v3.point));
        Edge e14 = gf.edge(v1, v4, gf.line(v1.point, v4.point));
        Edge e25 = gf.edge(v2, v5, gf.line(v2.point, v5.point));

        Shell shell = new Shell();

        // 底面三角形（法向 -Z）
        Face fBot = new Face(1, gf.plane(new Vec3(0, 0, -hz), Vec3.UNIT_Z.negate()), true);
        Loop lBot = new Loop(1, true);
        lBot.addEdge(e01, false); lBot.addEdge(e12, false); lBot.addEdge(e02, true);
        fBot.addLoop(lBot);
        shell.addFace(fBot);

        // 顶面三角形（法向 +Z）
        Face fTop = new Face(2, gf.plane(new Vec3(0, 0, hz), Vec3.UNIT_Z), true);
        Loop lTop = new Loop(2, true);
        lTop.addEdge(e34, false); lTop.addEdge(e45, false); lTop.addEdge(e35, true);
        fTop.addLoop(lTop);
        shell.addFace(fTop);

        // 前面 XZ 矩形（法向 -Y）
        Face fFront = new Face(3, gf.plane(new Vec3(0, 0, 0), Vec3.UNIT_Y.negate()), true);
        Loop lFront = new Loop(3, true);
        lFront.addEdge(e01, true); lFront.addEdge(e14, false); lFront.addEdge(e34, true); lFront.addEdge(e03, true);
        fFront.addLoop(lFront);
        shell.addFace(fFront);

        // 后面 YZ 矩形（法向 -X）
        Face fBack = new Face(4, gf.plane(new Vec3(-hx, 0, 0), Vec3.UNIT_X.negate()), true);
        Loop lBack = new Loop(4, true);
        lBack.addEdge(e02, false); lBack.addEdge(e25, false); lBack.addEdge(e35, false); lBack.addEdge(e03, false);
        fBack.addLoop(lBack);
        shell.addFace(fBack);

        // 斜面（XY 斜边拉伸，法向指向外）
        Vec3 slopeNormal = new Vec3(ly, hx, 0).normalize();
        Face fSlope = new Face(5, gf.plane(v1.point, slopeNormal), true);
        Loop lSlope = new Loop(5, true);
        lSlope.addEdge(e12, true); lSlope.addEdge(e25, false); lSlope.addEdge(e45, true); lSlope.addEdge(e14, true);
        fSlope.addLoop(lSlope);
        shell.addFace(fSlope);

        return shell;
    }

    // ================================================================
    //  阶梯轴（多段圆柱，支持台阶面）
    //  用法：segments[i] = {radius, zStart, zEnd}
    // ================================================================
    public Shell steppedShaft(double[][] segments) {
        if (segments == null || segments.length == 0)
            throw new IllegalArgumentException("段数组不能为空");

        Shell shell = new Shell();
        int faceId = 1;

        for (int i = 0; i < segments.length; i++) {
            double r      = segments[i][0];
            double zStart = segments[i][1];
            double zEnd   = segments[i][2];
            double h      = zEnd - zStart;
            if (h <= 0) continue;

            Vec3 segCenter = new Vec3(0, 0, zStart);
            Vec3 seamBot = deterministicSeamPoint(new Vec3(0, 0, zStart), r, Vec3.UNIT_Z);
            Vec3 seamTop = deterministicSeamPoint(new Vec3(0, 0, zEnd), r, Vec3.UNIT_Z);
            Vertex vBot = gf.vertex(seamBot);
            Vertex vTop = gf.vertex(seamTop);

            CircleCurve cBot = gf.circle(new Vec3(0,0,zStart), r, Vec3.UNIT_Z);
            CircleCurve cTop = gf.circle(new Vec3(0,0,zEnd),   r, Vec3.UNIT_Z);

            Edge eBot  = gf.edge(vBot, vBot, cBot);
            Edge eTop  = gf.edge(vTop, vTop, cTop);

            LineCurve seamCurve = new LineCurve(vBot.point, vTop.point);
            Edge seam = gf.edge(vBot, vTop, seamCurve);

            // 侧面
            CylindricalSurface cylSurf = gf.cylinder(segCenter, Vec3.UNIT_Z, r, 0, h);
            Face side = new Face(faceId++, cylSurf, true);
            Loop sl = new Loop(i+1, true);
            sl.addEdge(eBot, false);
            sl.addEdge(seam, false);
            sl.addEdge(eTop, true);
            sl.addEdge(seam, true);
            side.addLoop(sl);
            shell.addFace(side);

            // 第一段底面
            if (i == 0) {
                PlaneSurface botPlane = gf.plane(new Vec3(0,0,zStart), Vec3.UNIT_Z.negate());
                Face bottom = new Face(faceId++, botPlane, true);
                Loop bl = new Loop(i+1, true);
                bl.addEdge(eBot, true);
                bottom.addLoop(bl);
                shell.addFace(bottom);
            }

            // 最后一段顶面
            if (i == segments.length - 1) {
                PlaneSurface topPlane = gf.plane(new Vec3(0,0,zEnd), Vec3.UNIT_Z);
                Face top = new Face(faceId++, topPlane, true);
                Loop tl = new Loop(i+1, true);
                tl.addEdge(eTop, false);
                top.addLoop(tl);
                shell.addFace(top);
            }

            // 段间台阶面（环形）
            if (i < segments.length - 1) {
                double nextR = segments[i+1][0];
                double zMid = zEnd;
                boolean rIsOuter = (r > nextR);
                double outerR = Math.max(r, nextR);
                double innerR = Math.min(r, nextR);
                Vec3 stepNormal = (r > nextR) ? Vec3.UNIT_Z : Vec3.UNIT_Z.negate();

                Vec3 seamMid = deterministicSeamPoint(new Vec3(0, 0, zMid), nextR, Vec3.UNIT_Z);
                Edge eOuter = rIsOuter ? eTop : gf.edge(
                        gf.vertex(seamMid), gf.vertex(seamMid),
                        gf.circle(new Vec3(0,0,zMid), nextR, Vec3.UNIT_Z)
                );
                Edge eInner = rIsOuter ?
                        gf.edge(gf.vertex(seamMid), gf.vertex(seamMid),
                                gf.circle(new Vec3(0,0,zMid), nextR, Vec3.UNIT_Z))
                        : eTop;

                Face step = new Face(faceId++, gf.plane(new Vec3(0,0,zMid), stepNormal), true);
                Loop sOuter = new Loop(1, true);
                sOuter.addEdge(eOuter, rIsOuter ? false : false);
                Loop sInner = new Loop(2, false);
                sInner.addEdge(eInner, true);
                step.addLoop(sOuter);
                step.addLoop(sInner);
                shell.addFace(step);
            }
        }
        return shell;
    }
}