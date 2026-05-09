package com.example.aiparamcad.layer5.export;

import com.example.aiparamcad.layer3.modeling.geometry.curve.*;
import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.util.*;

/**
 * STEP AP214/AP242 导入器。
 *
 * 解析 ISO-10303-21 格式文件，重建 B-Rep 拓扑结构。
 * 支持常见几何实体和拓扑实体的解析。
 */
public class StepImporter {

    private static final Logger logger = LoggerFactory.getLogger(StepImporter.class);

    private final GeometryFactory gf;
    private final Map<Integer, Object> entityMap = new HashMap<>();
    private final Map<Integer, String> entityRaw = new HashMap<>();

    public StepImporter(GeometryFactory gf) {
        this.gf = gf;
    }

    /**
     * 从 STEP 文件导入并返回 Shell。
     */
    public Shell importFile(String filePath) throws IOException {
        entityMap.clear();
        entityRaw.clear();

        parseFile(filePath);
        return buildShell();
    }

    // ======================== 文件解析 ========================

    private void parseFile(String filePath) throws IOException {
        try (BufferedReader reader = new BufferedReader(new FileReader(filePath))) {
            String line;
            boolean inData = false;

            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.equals("DATA;")) {
                    inData = true;
                    continue;
                }
                if (line.equals("ENDSEC;")) {
                    inData = false;
                    break;
                }
                if (!inData || line.isEmpty()) continue;

                parseEntity(line);
            }
        }
        logger.info("STEP import: {} entities parsed.", entityRaw.size());
    }

    private void parseEntity(String line) {
        int eq = line.indexOf('=');
        if (eq < 0) return;

        int id = Integer.parseInt(line.substring(1, eq).trim());
        String rest = line.substring(eq + 1).trim();
        entityRaw.put(id, rest);

        // 解析实体类型
        int paren = rest.indexOf('(');
        if (paren < 0) return;
        String type = rest.substring(0, paren).trim();

        try {
            switch (type) {
                case "CARTESIAN_POINT" -> entityMap.put(id, parseCartesianPoint(rest));
                case "DIRECTION" -> entityMap.put(id, parseDirection(rest));
                case "VECTOR" -> entityMap.put(id, parseVector(rest));
                case "LINE" -> entityMap.put(id, parseLine(rest));
                case "CIRCLE" -> entityMap.put(id, parseCircle(rest));
                case "AXIS2_PLACEMENT_3D" -> entityMap.put(id, parseAxis2Placement(rest));
                case "PLANE" -> entityMap.put(id, parsePlane(rest));
                case "CYLINDRICAL_SURFACE" -> entityMap.put(id, parseCylindricalSurface(rest));
                case "CONICAL_SURFACE" -> entityMap.put(id, parseConicalSurface(rest));
                case "SPHERICAL_SURFACE" -> entityMap.put(id, parseSphericalSurface(rest));
                case "TOROIDAL_SURFACE" -> entityMap.put(id, parseToroidalSurface(rest));
                case "VERTEX_POINT" -> entityMap.put(id, parseVertexPoint(rest));
                case "EDGE_CURVE" -> entityMap.put(id, null); // 延迟到拓扑构建
                case "ORIENTED_EDGE" -> entityMap.put(id, null);
                case "EDGE_LOOP" -> entityMap.put(id, null);
                case "FACE_OUTER_BOUND", "FACE_BOUND" -> entityMap.put(id, null);
                case "ADVANCED_FACE" -> entityMap.put(id, null);
                case "CLOSED_SHELL" -> entityMap.put(id, null);
                case "MANIFOLD_SOLID_BREP" -> entityMap.put(id, null);
                default -> logger.debug("Skipping entity: {}", type);
            }
        } catch (Exception e) {
            logger.warn("Failed to parse entity #{}: {} — {}", id, type, e.getMessage());
        }
    }

    // ======================== 几何实体解析 ========================

    /** 解析 CARTESIAN_POINT('',(x,y,z)) */
    private Vec3 parseCartesianPoint(String rest) {
        String inner = extractParen(rest);
        double[] coords = parseReals(inner);
        return new Vec3(coords[0], coords[1], coords[2]);
    }

    /** 解析 DIRECTION('',(x,y,z)) */
    private Vec3 parseDirection(String rest) {
        return parseCartesianPoint(rest);
    }

    /** 解析 VECTOR('',#dir,length) */
    private Vec3 parseVector(String rest) {
        String[] parts = splitArgs(extractParen(rest));
        Vec3 dir = get(parseRef(parts[1]), Vec3.class);
        double len = parseReal(parts[2]);
        return dir.mul(len);
    }

    /** 解析 LINE('',#point,#vector) */
    private LineCurve parseLine(String rest) {
        String[] parts = splitArgs(extractParen(rest));
        Vec3 origin = get(parseRef(parts[1]), Vec3.class);
        Vec3 vector = get(parseRef(parts[2]), Vec3.class);
        return new LineCurve(origin, origin.add(vector));
    }

    /** 解析 CIRCLE('',#axis,radius) */
    private CircleCurve parseCircle(String rest) {
        String[] parts = splitArgs(extractParen(rest));
        Axis2Placement axis = get(parseRef(parts[1]), Axis2Placement.class);
        double radius = parseReal(parts[2]);
        return new CircleCurve(axis.origin, radius, axis.direction);
    }

    /** 解析 AXIS2_PLACEMENT_3D('',#origin,#zDir,#xDir) */
    private Axis2Placement parseAxis2Placement(String rest) {
        String[] parts = splitArgs(extractParen(rest));
        Vec3 origin = get(parseRef(parts[1]), Vec3.class);
        Vec3 direction = get(parseRef(parts[2]), Vec3.class);
        Vec3 refDir = parts.length > 3 && !parts[3].equals("$") ?
                get(parseRef(parts[3]), Vec3.class) : null;
        return new Axis2Placement(origin, direction, refDir);
    }

    /** 解析 PLANE('',#axis) */
    private PlaneSurface parsePlane(String rest) {
        String[] parts = splitArgs(extractParen(rest));
        Axis2Placement axis = get(parseRef(parts[1]), Axis2Placement.class);
        return new PlaneSurface(axis.origin, axis.direction);
    }

    /** 解析 CYLINDRICAL_SURFACE('',#axis,radius) */
    private CylindricalSurface parseCylindricalSurface(String rest) {
        String[] parts = splitArgs(extractParen(rest));
        Axis2Placement axis = get(parseRef(parts[1]), Axis2Placement.class);
        double radius = parseReal(parts[2]);
        return new CylindricalSurface(axis.origin, axis.direction, radius, 0, 1);
    }

    /** 解析 CONICAL_SURFACE('',#axis,baseRadius,semiAngle) */
    private ConicalSurface parseConicalSurface(String rest) {
        String[] parts = splitArgs(extractParen(rest));
        Axis2Placement axis = get(parseRef(parts[1]), Axis2Placement.class);
        double baseRadius = parseReal(parts[2]);
        double semiAngle = parseReal(parts[3]);
        double height = 1.0; // 默认高度
        double topRadius = baseRadius - height * Math.tan(semiAngle);
        return new ConicalSurface(axis.origin, axis.direction, baseRadius, topRadius, height);
    }

    /** 解析 SPHERICAL_SURFACE('',#axis,radius) */
    private SphereSurface parseSphericalSurface(String rest) {
        String[] parts = splitArgs(extractParen(rest));
        Axis2Placement axis = get(parseRef(parts[1]), Axis2Placement.class);
        double radius = parseReal(parts[2]);
        return new SphereSurface(axis.origin, radius);
    }

    /** 解析 TOROIDAL_SURFACE('',#axis,majorR,minorR) */
    private ToroidalSurface parseToroidalSurface(String rest) {
        String[] parts = splitArgs(extractParen(rest));
        Axis2Placement axis = get(parseRef(parts[1]), Axis2Placement.class);
        double majorR = parseReal(parts[2]);
        double minorR = parseReal(parts[3]);
        return new ToroidalSurface(axis.origin, axis.direction, majorR, minorR);
    }

    /** 解析 VERTEX_POINT('',#point) */
    private Vertex parseVertexPoint(String rest) {
        String[] parts = splitArgs(extractParen(rest));
        Vec3 pt = get(parseRef(parts[1]), Vec3.class);
        return gf.vertex(pt);
    }

    // ======================== 拓扑重建 ========================

    private Shell buildShell() {
        // 重建实体（第二轮解析）
        rebuildEntities();
        return findAndBuildShell();
    }

    private void rebuildEntities() {
        for (var entry : entityRaw.entrySet()) {
            int id = entry.getKey();
            String raw = entry.getValue();
            String type = raw.substring(0, raw.indexOf('(')).trim();

            try {
                switch (type) {
                    case "EDGE_CURVE" -> entityMap.put(id, parseEdgeCurve(raw));
                    case "ORIENTED_EDGE" -> entityMap.put(id, parseOrientedEdge(raw));
                    case "EDGE_LOOP" -> entityMap.put(id, parseEdgeLoop(raw));
                    case "FACE_OUTER_BOUND" -> entityMap.put(id, parseFaceBound(raw, true));
                    case "FACE_BOUND" -> entityMap.put(id, parseFaceBound(raw, false));
                    case "ADVANCED_FACE" -> entityMap.put(id, parseAdvancedFace(raw));
                    case "CLOSED_SHELL" -> entityMap.put(id, parseClosedShell(raw));
                    case "MANIFOLD_SOLID_BREP" -> entityMap.put(id, parseManifoldSolid(raw));
                }
            } catch (Exception e) {
                logger.warn("Failed to rebuild entity #{}: {}", id, e.getMessage());
            }
        }
    }

    private Edge parseEdgeCurve(String rest) {
        String[] parts = splitArgs(extractParen(rest));
        Vertex v1 = get(parseRef(parts[1]), Vertex.class);
        Vertex v2 = get(parseRef(parts[2]), Vertex.class);
        Curve curve = get(parseRef(parts[3]), Curve.class);
        return gf.edge(v1, v2, curve);
    }

    private CoEdge parseOrientedEdge(String rest) {
        String[] parts = splitArgs(extractParen(rest));
        Edge edge = get(parseRef(parts[3]), Edge.class);
        boolean reversed = ".F.".equals(parts[4].trim());
        return new CoEdge(edge, reversed);
    }

    private Loop parseEdgeLoop(String rest) {
        String inner = extractParen(rest);
        String[] parts = splitArgs(inner);
        Loop loop = new Loop(gf.nextLoopId(), false);
        for (String part : parts) {
            int oeId = parseRef(part.trim());
            CoEdge oe = get(oeId, CoEdge.class);
            if (oe != null) loop.addCoEdge(oe);
        }
        return loop;
    }

    private Loop parseFaceBound(String rest, boolean isOuter) {
        String[] parts = splitArgs(extractParen(rest));
        int loopId = parseRef(parts[1]);
        // isOuter 是 final，需创建新 Loop 并复制 CoEdge
        List<CoEdge> coEdges = getCoEdgesFromLoop(loopId);
        Loop loop = new Loop(gf.nextLoopId(), isOuter);
        if (coEdges != null) {
            for (CoEdge ce : coEdges) loop.addCoEdge(ce);
        }
        entityMap.put(loopId, loop);
        return loop;
    }

    private List<CoEdge> getCoEdgesFromLoop(int loopId) {
        Object obj = entityMap.get(loopId);
        if (obj instanceof Loop loop) {
            return new ArrayList<>(loop.getCoEdges());
        }
        return null;
    }

    private Face parseAdvancedFace(String rest) {
        String inner = extractParen(rest);
        String[] parts = splitArgs(inner);

        // 解析面约束引用
        int boundsListEnd = findClosingParen(rest, rest.indexOf('(') + 1);
        String boundsInner = extractNthParen(rest, 1);
        String[] boundRefs = splitArgs(boundsInner);

        // 曲面引用
        int surfaceId = parseRef(parts[parts.length - 2].trim());
        Surface surface = get(surfaceId, Surface.class);

        // sameSense
        boolean sameSense = ".T.".equals(parts[parts.length - 1].trim());

        Face face = new Face(gf.nextFaceId(), surface, sameSense);

        for (String bref : boundRefs) {
            int loopId = parseRef(bref.trim());
            Loop loop = get(loopId, Loop.class);
            if (loop != null) {
                face.addLoop(loop);
            }
        }

        return face;
    }

    private Shell parseClosedShell(String rest) {
        String inner = extractParen(rest);
        String[] parts = splitArgs(inner);
        Shell shell = new Shell();
        for (String part : parts) {
            int faceId = parseRef(part.trim());
            Face face = get(faceId, Face.class);
            if (face != null) shell.addFace(face);
        }
        return shell;
    }

    private Shell parseManifoldSolid(String rest) {
        String[] parts = splitArgs(extractParen(rest));
        int shellId = parseRef(parts[1]);
        return get(shellId, Shell.class);
    }

    private Shell findAndBuildShell() {
        for (Object obj : entityMap.values()) {
            if (obj instanceof Shell shell && !shell.getFaces().isEmpty()) {
                return shell;
            }
        }
        // 尝试从 CLOSED_SHELL 重建
        for (var entry : entityRaw.entrySet()) {
            String raw = entry.getValue();
            if (raw.startsWith("CLOSED_SHELL")) {
                try {
                    return parseClosedShell(raw);
                } catch (Exception e) {
                    logger.warn("Failed to parse CLOSED_SHELL: {}", e.getMessage());
                }
            }
        }
        return null;
    }

    // ======================== 解析辅助 ========================

    /** 提取第一个括号内的内容 */
    private static String extractParen(String s) {
        int start = s.indexOf('(');
        int end = findClosingParen(s, start);
        return s.substring(start + 1, end).trim();
    }

    /** 提取第 N 个括号组内的内容（0-indexed） */
    private static String extractNthParen(String s, int n) {
        int start = -1;
        for (int i = 0; i <= n; i++) {
            start = s.indexOf('(', start + 1);
            if (start < 0) return "";
        }
        int end = findClosingParen(s, start);
        return s.substring(start + 1, end).trim();
    }

    private static int findClosingParen(String s, int start) {
        int depth = 1;
        for (int i = start + 1; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '(') depth++;
            else if (c == ')') {
                depth--;
                if (depth == 0) return i;
            }
        }
        return s.length() - 1;
    }

    /** 分割逗号分隔的参数（处理嵌套括号） */
    private static String[] splitArgs(String s) {
        List<String> result = new ArrayList<>();
        int depth = 0;
        StringBuilder current = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '(') depth++;
            else if (c == ')') depth--;
            if (c == ',' && depth == 0) {
                result.add(current.toString().trim());
                current = new StringBuilder();
            } else {
                current.append(c);
            }
        }
        if (!current.isEmpty()) result.add(current.toString().trim());
        return result.toArray(new String[0]);
    }

    /** 解析引用 #N */
    private static int parseRef(String s) {
        if (s.startsWith("#")) return Integer.parseInt(s.substring(1));
        return -1;
    }

    /** 解析浮点数 */
    private static double parseReal(String s) {
        return Double.parseDouble(s.trim());
    }

    /** 解析 (x,y,z) 格式的坐标 */
    private static double[] parseReals(String s) {
        String p = s.replace("(", "").replace(")", "").trim();
        if (p.isEmpty()) return new double[]{0, 0, 0};
        String[] parts = p.split(",");
        double[] r = new double[parts.length];
        for (int i = 0; i < parts.length; i++) {
            r[i] = Double.parseDouble(parts[i].trim());
        }
        return r;
    }

    /** 类型安全地从 entityMap 获取 */
    @SuppressWarnings("unchecked")
    private <T> T get(int id, Class<T> type) {
        Object obj = entityMap.get(id);
        if (obj == null) return null;
        if (type.isInstance(obj)) return (T) obj;
        return null;
    }

    // ======================== 内部数据类型 ========================

    /** AXIS2_PLACEMENT_3D 中间表示 */
    static class Axis2Placement {
        final Vec3 origin;
        final Vec3 direction;
        final Vec3 refDir;

        Axis2Placement(Vec3 origin, Vec3 direction, Vec3 refDir) {
            this.origin = origin;
            this.direction = direction;
            this.refDir = refDir;
        }
    }
}
