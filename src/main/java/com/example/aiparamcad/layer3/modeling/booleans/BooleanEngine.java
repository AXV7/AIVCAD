package com.example.aiparamcad.layer3.modeling.booleans;

import com.example.aiparamcad.layer3.modeling.topology.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.geometry.curve.CircleCurve;
import com.example.aiparamcad.layer3.modeling.geometry.curve.LineCurve;
import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.booleans.intersection.*;
import com.example.aiparamcad.layer3.modeling.booleans.splitter.FaceSplitter;
import com.example.aiparamcad.layer3.modeling.booleans.selection.PatchClassifier;
import com.example.aiparamcad.layer3.modeling.booleans.selection.FaceSelector;
import com.example.aiparamcad.layer3.modeling.booleans.stitching.ShellStitcher;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

public class BooleanEngine {

    private static final Logger logger = LoggerFactory.getLogger(BooleanEngine.class);

    public static Shell compute(Shell A, Shell B, BooleanOp op, GeometryFactory gf) {
        FaceSplitter splitter = new FaceSplitter(gf);
        PatchClassifier classifier = new PatchClassifier();

        List<Face> facesA = new ArrayList<>(A.getFaces());
        List<Face> facesB = new ArrayList<>(B.getFaces());

        // 1. 求交 —— 记录每个面相关的交线（分别存储A面和B面）
        IntersectorRegistry registry = new IntersectorRegistry();
        Map<Face, List<IntersectionCurve>> curvesForA = new HashMap<>();
        Map<Face, List<IntersectionCurve>> curvesForB = new HashMap<>();
        for (Face f : facesA) curvesForA.put(f, new ArrayList<>());
        for (Face f : facesB) curvesForB.put(f, new ArrayList<>());

        for (Face fA : facesA) {
            for (Face fB : facesB) {
                Intersector ints = registry.find(fA, fB);
                if (ints != null) {
                    List<IntersectionCurve> curves = ints.intersect(fA, fB);
                    logger.debug("[BooleanEngine] 求交: " + fA.surface.getClass().getSimpleName() +
                            " x " + fB.surface.getClass().getSimpleName() + " -> " + curves.size() + " curves");
                    for (IntersectionCurve c : curves) {
                        List<IntersectionCurve> listA = curvesForA.get(fA);
                        List<IntersectionCurve> listB = curvesForB.get(fB);
                        if (listA != null) listA.add(c);
                        if (listB != null) listB.add(c);
                        logger.debug("  交线点数: " + c.getPolyline3D().size() +
                                ", 精确曲线: " + (c.getExactCurve3D() != null ? c.getExactCurve3D().getClass().getSimpleName() : "null") +
                                ", pcurveA点数: " + (c.getPcurveA() != null ? c.getPcurveA().size() : 0) +
                                ", pcurveB点数: " + (c.getPcurveB() != null ? c.getPcurveB().size() : 0));
                    }
                }
            }
        }

        // 2. 裁剪 —— 分别分割A面和B面（指定正确的pcurve来源）
        List<Face> patchesA = new ArrayList<>();
        for (Face f : facesA) {
            List<IntersectionCurve> curves = curvesForA.get(f);
            if (curves == null || curves.isEmpty()) {
                patchesA.add(f);
            } else {
                patchesA.addAll(splitter.split(f, curves, true)); // true表示当前面是A
            }
        }

        List<Face> patchesB = new ArrayList<>();
        for (Face f : facesB) {
            List<IntersectionCurve> curves = curvesForB.get(f);
            if (curves == null || curves.isEmpty()) {
                patchesB.add(f);
            } else {
                patchesB.addAll(splitter.split(f, curves, false)); // false表示当前面是B
            }
        }

        // 3. 预先翻转所有B面，保留原始面与翻转面的对应关系
        //    flippedB 与 patchesB 同序，用于最终保留
        List<Face> flippedB = new ArrayList<>();
        for (Face fB : patchesB) {
            flippedB.add(deepCopyWithFlippedSense(fB, gf));
        }

        // 4. 分类选取 —— 根据布尔运算类型决定保留哪些面
        Set<Face> keptFaces = new LinkedHashSet<>();

        // 4.1 来自A的面
        for (Face patch : patchesA) {
            boolean inside = classifier.isInside(patch, B);
            FaceSelector.Action action = FaceSelector.select(inside, false, op); // false = 属于A
            if (action == FaceSelector.Action.KEEP) {
                keptFaces.add(patch);
            }
        }

        // 4.2 来自B的面：先判断原始B面是否在A内部，再决定是否保留其翻转版本
        for (int i = 0; i < patchesB.size(); i++) {
            Face origB = patchesB.get(i);
            boolean inside = classifier.isInside(origB, A);
            FaceSelector.Action action = FaceSelector.select(inside, true, op); // true = 属于B
            if (action == FaceSelector.Action.KEEP || action == FaceSelector.Action.FLIP_AND_KEEP) {
                keptFaces.add(flippedB.get(i));
            }
        }

        // 5. 缝合
        ShellStitcher stitcher = new ShellStitcher();
        Shell result = stitcher.stitch(new ArrayList<>(keptFaces), gf);

        // 6. 清理退化面
        result = removeDefinitelyDegenerateFaces(result, gf);
        result = cleanupDegenerateFaces(result, gf);

        // 7. 尝试修复不封闭的壳
        if (!result.isClosed()) {
            logger.info("尝试修复不封闭的壳...");
            Shell repaired = repairAndRestitch(result, gf);
            if (repaired.isClosed()) {
                logger.info("修复成功，壳体已封闭");
                result = repaired;
            }
        }

        // 8. 过滤碎片实体
        result = filterDebrisShells(result);

        // 9. 封闭性验证
        if (!result.isClosed()) {
            logger.warn("布尔运算结果不封闭！可能存在悬边。faceCount={}", result.faceCount());
        }
        return result;
    }

    /**
     * 仅移除确定退化的面：外环只有 1 条边且该边不是闭合曲线（非圆盘面）。
     * 这类面在拓扑上不可能构成有效区域，必须清除。
     */
    private static Shell removeDefinitelyDegenerateFaces(Shell shell, GeometryFactory gf) {
        List<Face> goodFaces = new ArrayList<>();
        int removed = 0;
        for (Face face : shell.getFaces()) {
            Loop outer = face.getOuterLoop();
            if (outer == null) { removed++; continue; }
            List<CoEdge> coEdges = outer.getCoEdges();
            if (coEdges.size() == 1 && !coEdges.get(0).edge.isClosed()) {
                logger.warn("移除退化面 Face[{}]：单边非闭合", face.id);
                removed++;
                continue;
            }
            goodFaces.add(face);
        }
        if (removed > 0 && !goodFaces.isEmpty()) {
            logger.info("清理了 {} 个退化面，剩余 {} 个面", removed, goodFaces.size());
            ShellStitcher stitcher = new ShellStitcher();
            return stitcher.stitch(goodFaces, gf);
        }
        return shell;
    }

    /**
     * 移除退化面：边数 < 3 或面积近似为零的面。
     */
    private static Shell cleanupDegenerateFaces(Shell shell, GeometryFactory gf) {
        List<Face> goodFaces = new ArrayList<>();
        int removed = 0;
        for (Face face : shell.getFaces()) {
            if (!isValidFace(face)) {
                logger.warn("移除退化面 Face[{}]：仅 {} 条边", face.id,
                        face.getOuterLoop() != null ? face.getOuterLoop().getCoEdges().size() : 0);
                removed++;
                continue;
            }
            if (hasZeroArea(face)) {
                logger.warn("移除零面积面 Face[{}]", face.id);
                removed++;
                continue;
            }
            goodFaces.add(face);
        }
        if (removed > 0) {
            logger.info("清理了 {} 个退化面，剩余 {} 个面", removed, goodFaces.size());
            if (goodFaces.isEmpty()) return shell; // 保留原壳，避免全删
            ShellStitcher stitcher = new ShellStitcher();
            return stitcher.stitch(goodFaces, gf);
        }
        return shell;
    }

    /** 统计一个面中不重复的 Edge 数量 */
    private static int countDistinctEdges(Face face) {
        Set<String> edgeKeys = new HashSet<>();
        for (Loop loop : face.getLoops()) {
            for (CoEdge ce : loop.getCoEdges()) {
                edgeKeys.add(ce.edge.key());
            }
        }
        return edgeKeys.size();
    }

    /**
     * 判断面是否有效（非退化）。
     * 有效面：边数≥3，或包含闭合曲线边（如整圆构成的圆盘面）。
     */
    private static boolean isValidFace(Face face) {
        Loop outer = face.getOuterLoop();
        if (outer == null) return false;
        List<CoEdge> coEdges = outer.getCoEdges();
        if (coEdges.isEmpty()) return false;

        // 至少 3 条边：正常多边形面
        if (coEdges.size() >= 3) return true;

        // 1-2 条边：检查是否有闭合曲线边（如圆、椭圆等）
        for (CoEdge ce : coEdges) {
            if (ce.edge.isClosed()) return true;
        }

        return false; // <3 条边且无闭合曲线 → 退化
    }

    /** 粗略判断面是否面积为零（通过外环顶点共线性/共点性） */
    private static boolean hasZeroArea(Face face) {
        Loop outer = face.getOuterLoop();
        if (outer == null) return true;
        List<CoEdge> coEdges = outer.getCoEdges();
        if (coEdges.isEmpty()) return true;

        // 若包含闭合曲线边（圆等），一定有面积
        for (CoEdge ce : coEdges) {
            if (ce.edge.isClosed()) return false;
        }

        if (coEdges.size() < 3) return true;

        // 检查所有顶点是否共线或重合（仅对直线边组成的多边形）
        List<Vec3> pts = new ArrayList<>();
        for (CoEdge ce : coEdges) {
            pts.add(ce.start().point);
        }
        // 去重
        List<Vec3> unique = new ArrayList<>();
        for (Vec3 p : pts) {
            boolean dup = false;
            for (Vec3 u : unique) {
                if (p.epsilonEquals(u, 1e-9)) { dup = true; break; }
            }
            if (!dup) unique.add(p);
        }
        if (unique.size() < 3) return true;
        // 检查是否所有顶点共线
        Vec3 dir = unique.get(1).sub(unique.get(0)).normalize();
        for (int i = 2; i < unique.size(); i++) {
            Vec3 toPt = unique.get(i).sub(unique.get(0));
            double cross = dir.cross(toPt).length();
            if (cross > 1e-7) return false;
        }
        return true;
    }

    /**
     * 过滤布尔运算产生的碎片实体。
     * 将面按连通性分组，移除 ≤ 2 个面的孤立碎片。
     */
    private static Shell filterDebrisShells(Shell shell) {
        List<Face> allFaces = new ArrayList<>(shell.getFaces());
        if (allFaces.size() <= 3) return shell; // 已经是小壳，不处理

        // 构建面邻接图（共享边即相邻）
        Map<Face, Set<Face>> adj = new HashMap<>();
        for (Face f : allFaces) adj.put(f, new HashSet<>());

        Map<String, List<Face>> edgeToFaces = new HashMap<>();
        for (Face f : allFaces) {
            for (Loop loop : f.getLoops()) {
                for (CoEdge ce : loop.getCoEdges()) {
                    edgeToFaces.computeIfAbsent(ce.edge.key(), k -> new ArrayList<>()).add(f);
                }
            }
        }
        for (List<Face> shared : edgeToFaces.values()) {
            for (int i = 0; i < shared.size(); i++) {
                for (int j = i + 1; j < shared.size(); j++) {
                    adj.get(shared.get(i)).add(shared.get(j));
                    adj.get(shared.get(j)).add(shared.get(i));
                }
            }
        }

        // DFS 找连通分量
        Set<Face> visited = new HashSet<>();
        List<List<Face>> components = new ArrayList<>();
        for (Face f : allFaces) {
            if (!visited.contains(f)) {
                List<Face> comp = new ArrayList<>();
                Deque<Face> stack = new ArrayDeque<>();
                stack.push(f);
                visited.add(f);
                while (!stack.isEmpty()) {
                    Face cur = stack.pop();
                    comp.add(cur);
                    for (Face nb : adj.get(cur)) {
                        if (!visited.contains(nb)) {
                            visited.add(nb);
                            stack.push(nb);
                        }
                    }
                }
                components.add(comp);
            }
        }

        if (components.size() <= 1) return shell; // 单一连通分量

        // 保留最大的连通分量，移除碎片
        components.sort((a, b) -> Integer.compare(b.size(), a.size()));
        List<Face> kept = components.get(0);
        int removed = 0;
        for (int i = 1; i < components.size(); i++) {
            if (components.get(i).size() <= 2) {
                removed += components.get(i).size();
                logger.info("移除碎片实体 ({} 个面)", components.get(i).size());
            } else {
                kept.addAll(components.get(i)); // 保留较大的分量
            }
        }
        if (removed > 0) {
            Shell cleaned = new Shell();
            for (Face f : kept) cleaned.addFace(f);
            return cleaned;
        }
        return shell;
    }

    /**
     * 尝试修复不封闭的壳：合并几何上重复但 key 不同的边，然后重新缝合。
     */
    private static Shell repairAndRestitch(Shell shell, GeometryFactory gf) {
        // 收集所有边
        Map<String, Edge> edgeMap = new LinkedHashMap<>();
        Map<String, List<CoEdge>> edgeToCoEdges = new LinkedHashMap<>();
        for (Face face : shell.getFaces()) {
            for (Loop loop : face.getLoops()) {
                for (CoEdge ce : loop.getCoEdges()) {
                    edgeMap.put(ce.edge.key(), ce.edge);
                    edgeToCoEdges.computeIfAbsent(ce.edge.key(), k -> new ArrayList<>()).add(ce);
                }
            }
        }

        // 寻找几何相同但 key 不同的边对
        List<Edge> edgeList = new ArrayList<>(edgeMap.values());
        Map<Edge, Edge> mergeMap = new HashMap<>(); // 旧边 → 规范边
        double tol = 1e-6;

        for (int i = 0; i < edgeList.size(); i++) {
            Edge ei = edgeList.get(i);
            if (mergeMap.containsKey(ei)) continue;
            for (int j = i + 1; j < edgeList.size(); j++) {
                Edge ej = edgeList.get(j);
                if (mergeMap.containsKey(ej)) continue;
                if (ei.key().equals(ej.key())) continue;

                // 检查几何等价：端点可互换 + 同类型曲线
                if (!ei.curve.getClass().equals(ej.curve.getClass())) continue;

                boolean sameDir = ei.start.point.epsilonEquals(ej.start.point, tol)
                        && ei.end.point.epsilonEquals(ej.end.point, tol);
                boolean revDir = ei.start.point.epsilonEquals(ej.end.point, tol)
                        && ei.end.point.epsilonEquals(ej.start.point, tol);

                if (sameDir || revDir) {
                    // 检查曲线是否几何等价（按长度和类型粗略判断）
                    if (Math.abs(ei.curve.length() - ej.curve.length()) < tol) {
                        mergeMap.put(ej, ei);
                        logger.debug("合并几何等价边: {} ← {}", ei.key(), ej.key());
                    }
                }
            }
        }

        if (mergeMap.isEmpty()) return shell;

        // 重建面，替换被合并的边
        List<Face> repairedFaces = new ArrayList<>();
        for (Face face : shell.getFaces()) {
            Face newFace = new Face(gf.nextFaceId(), face.surface, face.isSameSense());
            boolean faceChanged = false;
            for (Loop loop : face.getLoops()) {
                Loop newLoop = new Loop(gf.nextLoopId(), loop.isOuter);
                for (CoEdge ce : loop.getCoEdges()) {
                    Edge canonicalEdge = mergeMap.getOrDefault(ce.edge, ce.edge);
                    if (canonicalEdge != ce.edge) faceChanged = true;
                    // 处理合并边可能的方向反转
                    Edge origEdge = ce.edge;
                    boolean reversed = ce.reversed;
                    if (canonicalEdge != origEdge) {
                        boolean origSameDir = origEdge.start.point.epsilonEquals(
                                canonicalEdge.start.point, tol);
                        if (!origSameDir) reversed = !reversed;
                    }
                    newLoop.addEdge(canonicalEdge, reversed);
                }
                newFace.addLoop(newLoop);
            }
            repairedFaces.add(newFace);
        }

        logger.info("边合并修复: {} 条边合并, 重新缝合 {} 个面",
                mergeMap.size(), repairedFaces.size());
        ShellStitcher stitcher = new ShellStitcher();
        return stitcher.stitch(repairedFaces, gf);
    }

    /**
     * 深拷贝一个面，翻转其法向标志，并赋予新的Face ID。
     * 内部的Loop和CoEdge引用相同的Edge对象，但Loop本身需要新ID。
     */
    private static Face deepCopyWithFlippedSense(Face original, GeometryFactory gf) {
        Face copy = new Face(gf.nextFaceId(), original.surface, !original.isSameSense());
        for (Loop loop : original.getLoops()) {
            Loop newLoop = new Loop(gf.nextLoopId(), loop.isOuter);
            for (CoEdge ce : loop.getCoEdges()) {
                // 直接复用同一个Edge，方向不变；CoEdge不独立拥有ID，直接存储引用
                newLoop.addCoEdge(new CoEdge(ce.edge, ce.reversed));
            }
            copy.addLoop(newLoop);
        }
        return copy;
    }
}