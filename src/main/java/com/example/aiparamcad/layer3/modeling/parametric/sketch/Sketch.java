package com.example.aiparamcad.layer3.modeling.parametric.sketch;

import java.util.*;

/**
 * 2D 草图容器：管理几何实体、约束和尺寸。
 * 是参数化建模的核心数据结构。
 */
public class Sketch {

    private final String name;
    private final List<SketchEntity> entities = new ArrayList<>();
    private final List<SketchPoint> points = new ArrayList<>();
    private final List<SketchLine> lines = new ArrayList<>();
    private final List<SketchArc> arcs = new ArrayList<>();
    private final List<SketchCircle> circles = new ArrayList<>();

    public Sketch(String name) {
        this.name = name;
    }

    // ---- 工厂方法 ----

    public SketchPoint addPoint(double x, double y) {
        SketchPoint p = new SketchPoint(x, y);
        points.add(p);
        entities.add(p);
        return p;
    }

    public SketchPoint addFixedPoint(double x, double y) {
        SketchPoint p = addPoint(x, y);
        p.setFixed(true);
        return p;
    }

    public SketchLine addLine(SketchPoint start, SketchPoint end) {
        SketchLine l = new SketchLine(start, end);
        lines.add(l);
        entities.add(l);
        return l;
    }

    public SketchCircle addCircle(SketchPoint center, SketchPoint radiusPt) {
        SketchCircle c = new SketchCircle(center, radiusPt);
        circles.add(c);
        entities.add(c);
        return c;
    }

    public SketchCircle addCircle(SketchPoint center, double radius) {
        SketchPoint rp = addPoint(center.getX() + radius, center.getY());
        return addCircle(center, rp);
    }

    public SketchArc addArc(SketchPoint center, SketchPoint start, SketchPoint end, boolean ccw) {
        SketchArc a = new SketchArc(center, start, end, ccw);
        arcs.add(a);
        entities.add(a);
        return a;
    }

    // ---- 便捷方法：常见轮廓 ----

    /**
     * 创建矩形轮廓。
     * @return 四个角点 [左下, 右下, 右上, 左上]
     */
    public SketchPoint[] createRectangle(double x, double y, double width, double height) {
        SketchPoint[] corners = {
            addPoint(x, y),
            addPoint(x + width, y),
            addPoint(x + width, y + height),
            addPoint(x, y + height)
        };
        for (int i = 0; i < 4; i++) {
            addLine(corners[i], corners[(i + 1) % 4]);
        }
        return corners;
    }

    /**
     * 创建由直线段组成的多边形轮廓。
     */
    public List<SketchLine> createPolygon(double[][] pts) {
        List<SketchPoint> skPts = new ArrayList<>();
        for (double[] xy : pts) {
            skPts.add(addPoint(xy[0], xy[1]));
        }
        List<SketchLine> result = new ArrayList<>();
        for (int i = 0; i < skPts.size(); i++) {
            result.add(addLine(skPts.get(i), skPts.get((i + 1) % skPts.size())));
        }
        return result;
    }

    // ---- 查询 ----

    public String getName() { return name; }

    public List<SketchEntity> getEntities() { return Collections.unmodifiableList(entities); }
    public List<SketchPoint> getPoints() { return Collections.unmodifiableList(points); }
    public List<SketchLine> getLines() { return Collections.unmodifiableList(lines); }
    public List<SketchArc> getArcs() { return Collections.unmodifiableList(arcs); }
    public List<SketchCircle> getCircles() { return Collections.unmodifiableList(circles); }

    /** 获取所有非固定点（求解器的自由变量） */
    public List<SketchPoint> getFreePoints() {
        return points.stream().filter(p -> !p.isFixed()).toList();
    }

    /** 获取所有自由变量的数量 (每个自由点贡献 2 个变量: x, y) */
    public int getFreeVariableCount() {
        return getFreePoints().size() * 2;
    }

    /**
     * 导出为 2D 轮廓点序列（用于拉伸操作）。
     * 按边顺序追踪外环。
     */
    public List<double[]> exportProfile() {
        if (points.isEmpty()) return Collections.emptyList();
        // 按实体追踪：找到连续的外环
        List<double[]> profile = new ArrayList<>();
        Set<SketchPoint> visited = new HashSet<>();
        SketchPoint current = points.get(0);
        for (int safety = 0; safety < points.size() + 1; safety++) {
            profile.add(new double[]{current.getX(), current.getY()});
            visited.add(current);
            // 找连接的下一个点
            SketchPoint next = findNextConnected(current, visited);
            if (next == null || next == points.get(0)) {
                if (profile.size() >= 3) break;
            }
            if (next == null || visited.contains(next)) break;
            current = next;
        }
        return profile;
    }

    private SketchPoint findNextConnected(SketchPoint from, Set<SketchPoint> exclude) {
        for (SketchLine l : lines) {
            if (l.getStart() == from && !exclude.contains(l.getEnd())) return l.getEnd();
            if (l.getEnd() == from && !exclude.contains(l.getStart())) return l.getStart();
        }
        return null;
    }

    @Override
    public String toString() {
        return String.format("Sketch[%s, entities=%d, freeVars=%d]", name, entities.size(), getFreeVariableCount());
    }
}
