package com.example.aiparamcad.layer3.modeling.booleans.splitter;

import com.example.aiparamcad.layer3.modeling.booleans.intersection.IntersectionCurve;
import com.example.aiparamcad.layer3.modeling.booleans.intersection.Pcurve2D;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

/**
 * 二维参数域通用裁剪器（离散多边形版）。
 * 基于 Greiner-Hormann 算法，支持任意简单多边形的裁剪。
 * 当前主要用于分离孔叠加：将新增的内环多边形累加到已有面片中。
 * 重叠孔合并需要此算法稳定运行，作为后续扩展的基础。
 */
public class ParamDomainSplitter {

    private static final Logger logger = LoggerFactory.getLogger(ParamDomainSplitter.class);

    private static final double EPS = 1e-9;

    // ==================== 公开接口 ====================

    /**
     * 原始方法：用于带有 IntersectionCurve 列表的裁剪。
     * 当前离散方案中 FaceSplitter 直接调用 splitWithClips，
     * 本方法保留作为兼容旧接口。
     */
    public List<List<double[]>> split(List<double[]> outerPolygon,
                                      List<List<double[]>> innerPolygons,
                                      List<IntersectionCurve> intersectionCurves) {
        List<List<double[]>> clips = new ArrayList<>();
        for (IntersectionCurve ic : intersectionCurves) {
            Pcurve2D pc = ic.getPcurveA();
            if (pc != null && pc.size() > 1) {
                clips.add(new ArrayList<>(pc.getPoints()));
            }
        }
        return splitWithClips(outerPolygon, innerPolygons, clips);
    }

    /**
     * 使用多边形列表直接裁剪（离散方案的核心入口）。
     * @param outerPolygon  外边界多边形（逆时针）
     * @param innerPolygons 已有内孔多边形列表（顺时针）
     * @param clipPolygons  新增的裁剪多边形列表
     * @return 裁剪后的多边形列表（第一个为外环，后续为内环）
     */
    public List<List<double[]>> splitWithClips(List<double[]> outerPolygon,
                                               List<List<double[]>> innerPolygons,
                                               List<List<double[]>> clipPolygons) {
        // ---- 数据清洗：移除重复点、极小线段 ----
        outerPolygon = cleanPolygon(outerPolygon);
        if (outerPolygon == null || outerPolygon.size() < 3) {
            List<List<double[]>> result = new ArrayList<>();
            result.add(new ArrayList<>(outerPolygon != null ? outerPolygon : new ArrayList<>()));
            return result;
        }

        List<List<double[]>> allClips = new ArrayList<>();
        for (List<double[]> poly : clipPolygons) {
            List<double[]> cleaned = cleanPolygon(poly);
            if (cleaned != null && cleaned.size() >= 3) {
                allClips.add(makeClosed(cleaned));
            }
        }
        for (List<double[]> hole : innerPolygons) {
            List<double[]> cleaned = cleanPolygon(hole);
            if (cleaned != null && cleaned.size() >= 3) {
                allClips.add(makeClosed(cleaned));
            }
        }

        if (allClips.isEmpty()) {
            List<List<double[]>> result = new ArrayList<>();
            result.add(new ArrayList<>(outerPolygon));
            return result;
        }

        // ---- 依次用每个裁剪多边形裁剪所有区域 ----
        List<Region> regions = new ArrayList<>();
        regions.add(new Region(outerPolygon, new ArrayList<>()));

        for (List<double[]> clip : allClips) {
            List<Region> newRegions = new ArrayList<>();
            for (Region region : regions) {
                try {
                    List<List<double[]>> pieces = clipPolygon(region.outer, clip);
                    for (List<double[]> piece : pieces) {
                        List<double[]> cleaned = cleanPolygon(piece);
                        if (cleaned != null && cleaned.size() >= 3) {
                            newRegions.add(new Region(cleaned, new ArrayList<>()));
                        }
                    }
                } catch (Exception e) {
                    logger.warn("ParamDomainSplitter: clip failed for region with {} vertices, preserving region. Error: {}",
                            region.outer.size(), e.getMessage());
                    newRegions.add(region);
                }
            }
            regions = newRegions;
        }

        // ---- 打包返回结果 ----
        List<List<double[]>> result = new ArrayList<>();
        for (Region r : regions) {
            if (!r.outer.isEmpty()) {
                result.add(r.outer);
            }
        }
        return result;
    }

    // ==================== 数据清洗 ====================

    /**
     * 清洗多边形：移除重复点、移除三点共线的冗余中间点。
     * @return 清洗后的多边形，如果点数不足3则返回null
     */
    private List<double[]> cleanPolygon(List<double[]> poly) {
        if (poly == null || poly.size() < 3) return null;
        List<double[]> cleaned = new ArrayList<>();
        double[] prev = poly.get(poly.size() - 1);
        for (int i = 0; i < poly.size(); i++) {
            double[] curr = poly.get(i);
            double[] next = poly.get((i + 1) % poly.size());
            // 跳过与上一点重合的点
            if (Math.abs(curr[0] - prev[0]) < EPS && Math.abs(curr[1] - prev[1]) < EPS) {
                continue;
            }
            // 跳过三点共线的冗余中间点
            if (cleaned.size() > 0) {
                double[] last = cleaned.get(cleaned.size() - 1);
                double cross = (curr[0] - last[0]) * (next[1] - last[1])
                        - (curr[1] - last[1]) * (next[0] - last[0]);
                if (Math.abs(cross) < EPS) {
                    prev = curr;
                    continue;
                }
            }
            cleaned.add(curr);
            prev = curr;
        }
        if (cleaned.size() < 3) return null;
        return cleaned;
    }

    /** 确保多边形闭合 */
    private List<double[]> makeClosed(List<double[]> poly) {
        if (poly.size() < 2) return poly;
        List<double[]> closed = new ArrayList<>(poly);
        double[] first = closed.get(0);
        double[] last = closed.get(closed.size() - 1);
        if (Math.abs(first[0] - last[0]) > EPS || Math.abs(first[1] - last[1]) > EPS) {
            closed.add(new double[]{first[0], first[1]});
        }
        return closed;
    }

    // ==================== Greiner-Hormann 算法核心 ====================

    /**
     * 用封闭多边形 clip 裁剪 subject 多边形。
     * @return 裁剪后的子多边形列表
     */
    private List<List<double[]>> clipPolygon(List<double[]> subject, List<double[]> clip) {
        Node subjectList = buildLinkedList(subject);
        Node clipList = buildLinkedList(clip);
        if (subjectList == null || clipList == null) {
            List<List<double[]>> result = new ArrayList<>();
            result.add(new ArrayList<>(subject));
            return result;
        }
        insertIntersections(subjectList, clipList);
        return traverseAndCollect(subjectList);
    }

    // ---------- 链表节点 ----------
    private static class Node {
        double x, y;
        Node next, prev;
        Node partner = null;
        boolean intersect = false;

        Node(double x, double y) { this.x = x; this.y = y; }
    }

    private Node buildLinkedList(List<double[]> polygon) {
        if (polygon.isEmpty()) return null;
        Node head = null, prev = null;
        for (double[] pt : polygon) {
            Node node = new Node(pt[0], pt[1]);
            if (head == null) {
                head = node;
                prev = node;
            } else {
                prev.next = node;
                node.prev = prev;
                prev = node;
            }
        }
        if (head != null && prev != null) {
            prev.next = head;
            head.prev = prev;
        }
        return head;
    }

    private void insertIntersections(Node subject, Node clip) {
        if (subject == null || clip == null) return;
        Node s = subject;
        int maxIter = 10000; // 防止死循环
        int iter = 0;
        do {
            if (iter++ > maxIter) break;
            Node sNext = s.next;
            Node c = clip;
            do {
                Node cNext = c.next;
                double[] inter = segmentIntersection(
                        s.x, s.y, sNext.x, sNext.y,
                        c.x, c.y, cNext.x, cNext.y);
                if (inter != null) {
                    double dx = inter[0] - s.x;
                    double dy = inter[1] - s.y;
                    if (Math.sqrt(dx * dx + dy * dy) < EPS) {
                        s.intersect = true;
                        dx = inter[0] - c.x; dy = inter[1] - c.y;
                        if (Math.sqrt(dx * dx + dy * dy) < EPS) {
                            c.intersect = true;
                            s.partner = c;
                            c.partner = s;
                        }
                    } else {
                        Node iSubject = new Node(inter[0], inter[1]);
                        iSubject.intersect = true;
                        iSubject.next = sNext;
                        iSubject.prev = s;
                        s.next = iSubject;
                        sNext.prev = iSubject;

                        Node iClip = new Node(inter[0], inter[1]);
                        iClip.intersect = true;
                        iClip.next = cNext;
                        iClip.prev = c;
                        c.next = iClip;
                        cNext.prev = iClip;

                        iSubject.partner = iClip;
                        iClip.partner = iSubject;

                        s = iSubject;
                    }
                }
                c = cNext;
            } while (c != clip);
            s = s.next;
        } while (s != subject);
    }

    private List<List<double[]>> traverseAndCollect(Node subject) {
        List<List<double[]>> result = new ArrayList<>();
        Set<Node> visited = new HashSet<>();
        Node current = subject;
        int maxIter = 10000;
        int iter = 0;
        do {
            if (iter++ > maxIter) break;
            if (current.intersect && !visited.contains(current)) {
                List<double[]> poly = new ArrayList<>();
                Node start = current;
                boolean onClip = false;
                do {
                    visited.add(current);
                    poly.add(new double[]{current.x, current.y});
                    if (current.intersect && current.partner != null && !visited.contains(current.partner)) {
                        onClip = !onClip;
                        current = current.partner;
                    } else {
                        current = onClip ? current.prev : current.next;
                    }
                } while (current != start && !visited.contains(current));
                if (poly.size() >= 3) {
                    result.add(poly);
                }
            }
            current = current.next;
        } while (current != subject && !visited.contains(current));
        return result;
    }

    private double[] segmentIntersection(double x1, double y1, double x2, double y2,
                                         double x3, double y3, double x4, double y4) {
        double d = (x1 - x2) * (y3 - y4) - (y1 - y2) * (x3 - x4);
        if (Math.abs(d) < EPS) return null;
        double t = ((x1 - x3) * (y3 - y4) - (y1 - y3) * (x3 - x4)) / d;
        double u = -((x1 - x2) * (y1 - y3) - (y1 - y2) * (x1 - x3)) / d;
        if (t >= -EPS && t <= 1.0 + EPS && u >= -EPS && u <= 1.0 + EPS) {
            return new double[]{x1 + t * (x2 - x1), y1 + t * (y2 - y1)};
        }
        return null;
    }

    // ==================== 内部区域类 ====================
    private static class Region {
        List<double[]> outer;
        List<List<double[]>> holes;

        Region(List<double[]> outer, List<List<double[]>> holes) {
            this.outer = new ArrayList<>(outer);
            this.holes = new ArrayList<>();
            for (List<double[]> h : holes) {
                this.holes.add(new ArrayList<>(h));
            }
        }
    }
}