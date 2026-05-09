package com.example.aiparamcad.layer3.modeling.operations;

import com.example.aiparamcad.layer3.modeling.booleans.BooleanEngine;
import com.example.aiparamcad.layer3.modeling.booleans.BooleanOp;
import com.example.aiparamcad.layer3.modeling.geometry.curve.*;
import com.example.aiparamcad.layer3.modeling.geometry.surface.ExtrudedSurface;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;

import java.util.*;

/**
 * 渐开线齿轮生成器。
 *
 * 参数：模数、齿数、压力角、齿宽。
 * 算法：渐开线齿廓（InvoluteCurve） + 齿根/齿顶弧段（CircleCurve 弧）→ 拉伸成实体。
 * 可选中心孔通过布尔减实现。
 */
public class GearGenerator {

    private final GeometryFactory gf;

    public GearGenerator(GeometryFactory gf) {
        this.gf = gf;
    }

    /**
     * 创建标准渐开线齿轮实体。
     *
     * @param module         模数 m
     * @param numTeeth       齿数 z
     * @param pressureAngle  压力角 α (度)，标准 20°
     * @param faceWidth      齿宽 b
     * @param boreRadius     中心孔半径，0 表示无孔
     * @return 齿轮 Shell
     */
    public Shell createGear(double module, int numTeeth, double pressureAngle,
                            double faceWidth, double boreRadius) {
        double alpha = Math.toRadians(pressureAngle);

        double pitchRadius = module * numTeeth / 2.0;
        double baseRadius = pitchRadius * Math.cos(alpha);
        double addendumRadius = pitchRadius + module;
        double dedendumRadius = pitchRadius - 1.25 * module;

        List<Curve> profileCurves = generateGearProfile(
                pitchRadius, baseRadius, addendumRadius, dedendumRadius, numTeeth, alpha);

        Shell gear = extrudeProfile(profileCurves, faceWidth);

        if (boreRadius > 0 && boreRadius < dedendumRadius) {
            Shell bore = buildCylinder(boreRadius, faceWidth + 2, -1);
            gear = BooleanEngine.compute(gear, bore, BooleanOp.SUBTRACT, gf);
        }

        return gear;
    }

    /** 无中心孔的齿轮 */
    public Shell createGear(double module, int numTeeth, double pressureAngle, double faceWidth) {
        return createGear(module, numTeeth, pressureAngle, faceWidth, 0);
    }

    /**
     * 生成完整的齿轮外轮廓曲线列表。
     * 每条曲线为闭合轮廓的一段，连续首尾相连。
     * 渐开线齿廓使用 InvoluteCurve，齿根/齿顶弧段使用 LineCurve 弦近似。
     */
    private List<Curve> generateGearProfile(double rp, double rb, double ra, double rf,
                                             int z, double alpha) {
        double tMax = Math.sqrt((ra / rb) * (ra / rb) - 1.0);
        double tPitch = Math.sqrt((rp / rb) * (rp / rb) - 1.0);
        double phiPitch = involuteAngle(tPitch);
        double tRoot = Math.max(1e-9, Math.sqrt(Math.max(0, (rf / rb) * (rf / rb) - 1.0)));

        if (tRoot < 1e-9) tRoot = 1e-9; // 齿根低于基圆时用极小值

        int rootSegments = 4;
        int tipSegments = 3;

        // 预计算每个齿的四个关键点角度
        double[][] leftRootAngles = new double[z][];
        double[] prevRightRootPt = null;

        for (int tooth = 0; tooth < z; tooth++) {
            double toothCenter = 2.0 * Math.PI * tooth / z;
            double halfTooth = Math.PI / (2.0 * z);

            double rotL = toothCenter - halfTooth - phiPitch;
            double rotR = toothCenter + halfTooth + phiPitch;

            double[] leftRoot = involutePoint2D(tRoot, rb, rotL, false);
            double[] rightRoot = involutePoint2D(tRoot, rb, rotR, true);
            double[] leftTip = involutePoint2D(tMax, rb, rotL, false);
            double[] rightTip = involutePoint2D(tMax, rb, rotR, true);

            leftRootAngles[tooth] = new double[]{
                    Math.atan2(leftRoot[1], leftRoot[0]),
                    Math.atan2(leftTip[1], leftTip[0]),       // unused for root
                    Math.atan2(rightTip[1], rightTip[0]),
                    Math.atan2(rightRoot[1], rightRoot[0]),
                    rotL, rotR  // store rotation angles for InvoluteCurve creation
            };
        }

        List<Curve> profile = new ArrayList<>();

        for (int tooth = 0; tooth < z; tooth++) {
            double toothCenter = 2.0 * Math.PI * tooth / z;
            double halfTooth = Math.PI / (2.0 * z);
            double rotL = toothCenter - halfTooth - phiPitch;
            double rotR = toothCenter + halfTooth + phiPitch;

            // --- 齿根弧段（前一个齿的右齿根 → 当前齿的左齿根）---
            int prevTooth = (tooth - 1 + z) % z;
            double[] prevRR = involutePoint2D(tRoot, rb,
                    prevTooth * 2.0 * Math.PI / z + halfTooth + phiPitch, true);
            double[] thisLR = involutePoint2D(tRoot, rb, rotL, false);
            double prevRRAngle = Math.atan2(prevRR[1], prevRR[0]);
            double thisLRAngle = Math.atan2(thisLR[1], thisLR[0]);
            double rootArcLen = angleDiff(prevRRAngle, thisLRAngle);

            for (int s = 0; s < rootSegments; s++) {
                double a1 = prevRRAngle + rootArcLen * s / rootSegments;
                double a2 = prevRRAngle + rootArcLen * (s + 1) / rootSegments;
                Vec3 p1 = new Vec3(rf * Math.cos(a1), rf * Math.sin(a1), 0);
                Vec3 p2 = new Vec3(rf * Math.cos(a2), rf * Math.sin(a2), 0);
                profile.add(gf.line(p1, p2));
            }

            // --- 左齿廓渐开线（齿根 → 齿顶）---
            profile.add(gf.involute(rb, rotL, false, tRoot, tMax, 0));

            // --- 齿顶弧段（左齿顶 → 右齿顶）---
            double[] leftTip = involutePoint2D(tMax, rb, rotL, false);
            double[] rightTip = involutePoint2D(tMax, rb, rotR, true);
            double leftTipAngle = Math.atan2(leftTip[1], leftTip[0]);
            double rightTipAngle = Math.atan2(rightTip[1], rightTip[0]);
            double tipArcLen = angleDiff(leftTipAngle, rightTipAngle);

            for (int s = 0; s < tipSegments; s++) {
                double a1 = leftTipAngle + tipArcLen * s / tipSegments;
                double a2 = leftTipAngle + tipArcLen * (s + 1) / tipSegments;
                Vec3 p1 = new Vec3(ra * Math.cos(a1), ra * Math.sin(a1), 0);
                Vec3 p2 = new Vec3(ra * Math.cos(a2), ra * Math.sin(a2), 0);
                profile.add(gf.line(p1, p2));
            }

            // --- 右齿廓渐开线（齿顶 → 齿根）---
            // 使用 tMax→tRoot 递减参数域，使 getStartPoint()=齿顶, getEndPoint()=齿根
            profile.add(gf.involute(rb, rotR, true, tMax, tRoot, 0));
        }

        return profile;
    }

    private double angleDiff(double from, double to) {
        double d = to - from;
        while (d < 0) d += 2.0 * Math.PI;
        while (d > 2.0 * Math.PI) d -= 2.0 * Math.PI;
        return d;
    }

    private double[] involutePoint2D(double t, double rb, double rotation, boolean mirror) {
        double x = rb * (Math.cos(t) + t * Math.sin(t));
        double y = rb * (Math.sin(t) - t * Math.cos(t));
        if (mirror) y = -y;
        double cosR = Math.cos(rotation), sinR = Math.sin(rotation);
        return new double[]{cosR * x - sinR * y, sinR * x + cosR * y};
    }

    private double involuteAngle(double t) {
        return Math.atan2(Math.sin(t) - t * Math.cos(t),
                Math.cos(t) + t * Math.sin(t));
    }

    /** 将 2D 曲线轮廓拉伸为封闭实体 */
    private Shell extrudeProfile(List<Curve> profileCurves, double height) {
        int n = profileCurves.size();
        if (n == 0) return new Shell();

        // 收集所有唯一顶点：每个曲线段创建一个底顶点和一个顶顶点
        // 曲线首尾相连：curve[i].endPoint == curve[i+1].startPoint
        Vertex[] bv = new Vertex[n]; // 底顶点（曲线起点处）
        Vertex[] tv = new Vertex[n]; // 顶顶点（曲线起点处）
        Vertex[] bvNext = new Vertex[n]; // 底顶点（曲线终点处）

        for (int i = 0; i < n; i++) {
            Curve c = profileCurves.get(i);
            Vec3 startPt = c.getStartPoint();
            Vec3 endPt = c.getEndPoint();
            bv[i] = gf.vertex(startPt);
            tv[i] = gf.vertex(new Vec3(startPt.x, startPt.y, height));
            bvNext[i] = gf.vertex(endPt);
        }

        // 创建边
        Edge[] bottomEdges = new Edge[n]; // 曲线处底边
        Edge[] topEdges = new Edge[n];    // 曲线处顶边
        Edge[] vertEdges = new Edge[n];   // 曲线起点处的竖直边

        for (int i = 0; i < n; i++) {
            Curve c = profileCurves.get(i);
            Curve cTop = null;
            if (c instanceof InvoluteCurve) {
                InvoluteCurve ic = (InvoluteCurve) c;
                cTop = gf.involute(ic.baseRadius, ic.rotation, ic.mirror,
                        ic.tMin, ic.tMax, height);
            } else if (c instanceof LineCurve) {
                LineCurve lc = (LineCurve) c;
                cTop = gf.line(
                        new Vec3(lc.getStart().x, lc.getStart().y, height),
                        new Vec3(lc.getEnd().x, lc.getEnd().y, height));
            }
            bottomEdges[i] = gf.edge(bv[i], bvNext[i], c);
            topEdges[i] = gf.edge(tv[i],
                    gf.vertex(new Vec3(c.getEndPoint().x, c.getEndPoint().y, height)), cTop);
            vertEdges[i] = gf.edge(bv[i], tv[i],
                    gf.line(bv[i].point, tv[i].point));
        }

        Shell shell = new Shell();

        // 底面 — 所有底边反向（外法向朝 -Z）
        Face botFace = new Face(gf.nextFaceId(),
                gf.plane(bv[0].point, new Vec3(0, 0, -1)), true);
        Loop botLoop = new Loop(gf.nextLoopId(), true);
        for (int i = 0; i < n; i++) {
            botLoop.addEdge(bottomEdges[i], true);
        }
        botFace.addLoop(botLoop);
        shell.addFace(botFace);

        // 顶面 — 所有顶边正向（外法向朝 +Z）
        Face topFace = new Face(gf.nextFaceId(),
                gf.plane(tv[0].point, new Vec3(0, 0, 1)), true);
        Loop topLoop = new Loop(gf.nextLoopId(), true);
        for (int i = 0; i < n; i++) {
            topLoop.addEdge(topEdges[i], false);
        }
        topFace.addLoop(topLoop);
        shell.addFace(topFace);

        // 侧面 — 每个轮廓曲线拉伸一个面
        for (int i = 0; i < n; i++) {
            Curve c = profileCurves.get(i);
            int j = (i + 1) % n;

            // 选择曲面类型
            com.example.aiparamcad.layer3.modeling.geometry.surface.Surface sideSurf;
            if (c instanceof InvoluteCurve) {
                sideSurf = gf.extrudedSurface(c, Vec3.UNIT_Z, 0, height);
            } else {
                // LineCurve 使用平面
                Vec3 edgeDir = bvNext[i].point.sub(bv[i].point);
                Vec3 normal = edgeDir.cross(Vec3.UNIT_Z).normalize();
                sideSurf = gf.plane(bv[i].point, normal);
            }

            Face face = new Face(gf.nextFaceId(), sideSurf, true);
            Loop loop = new Loop(gf.nextLoopId(), true);

            // 判断 InvoluteCurve 的参数方向是否与环遍历方向一致
            boolean rightFlankReversed = false;
            if (c instanceof InvoluteCurve) {
                InvoluteCurve ic = (InvoluteCurve) c;
                // 右齿廓（mirror=true）参数从 tRoot→tMax，但遍历方向为齿顶→齿根
                rightFlankReversed = ic.mirror;
            }

            loop.addEdge(bottomEdges[i], false);          // 沿底边正向
            loop.addEdge(vertEdges[j], false);             // 到下一个起点
            loop.addEdge(topEdges[i], true);               // 沿顶边反向
            loop.addEdge(vertEdges[i], true);              // 回到起点
            face.addLoop(loop);
            shell.addFace(face);
        }

        return shell;
    }

    /** 构建用于布尔减的圆柱工具体 */
    private Shell buildCylinder(double radius, double height, double zOffset) {
        Vec3 baseCenter = new Vec3(0, 0, zOffset);
        Vec3 topCenter = new Vec3(0, 0, zOffset + height);
        Vertex vBot = gf.vertex(radius, 0, zOffset);
        Vertex vTop = gf.vertex(radius, 0, zOffset + height);

        LineCurve seamCurve = new LineCurve(vBot.point, vTop.point);
        Edge seam = gf.edge(vBot, vTop, seamCurve);
        Edge eBot = gf.edge(vBot, vBot, gf.circle(baseCenter, radius, Vec3.UNIT_Z));
        Edge eTop = gf.edge(vTop, vTop, gf.circle(topCenter, radius, Vec3.UNIT_Z));

        Face side = new Face(gf.nextFaceId(),
                gf.cylinder(baseCenter, Vec3.UNIT_Z, radius, 0, height), true);
        Loop sideLoop = new Loop(gf.nextLoopId(), true);
        sideLoop.addEdge(eBot, false);
        sideLoop.addEdge(seam, false);
        sideLoop.addEdge(eTop, true);
        sideLoop.addEdge(seam, true);
        side.addLoop(sideLoop);

        Face bottom = new Face(gf.nextFaceId(),
                gf.plane(baseCenter, Vec3.UNIT_Z.negate()), true);
        Loop botLoop = new Loop(gf.nextLoopId(), true);
        botLoop.addEdge(eBot, true);
        bottom.addLoop(botLoop);

        Face top = new Face(gf.nextFaceId(),
                gf.plane(topCenter, Vec3.UNIT_Z), true);
        Loop topLoop = new Loop(gf.nextLoopId(), true);
        topLoop.addEdge(eTop, false);
        top.addLoop(topLoop);

        Shell shell = new Shell();
        shell.addFace(side);
        shell.addFace(bottom);
        shell.addFace(top);
        return shell;
    }
}
