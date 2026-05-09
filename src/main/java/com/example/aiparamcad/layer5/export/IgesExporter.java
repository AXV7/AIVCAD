package com.example.aiparamcad.layer5.export;

import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.geometry.curve.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * IGES 5.3 导出器。
 * 支持实体 B-Rep（类型 186：Manifold Solid B-Rep Object）。
 */
public class IgesExporter {

    private static final Logger logger = LoggerFactory.getLogger(IgesExporter.class);

    private final List<String> directoryEntries = new ArrayList<>();
    private final List<String> parameterData = new ArrayList<>();
    private int nextDE = 1;

    public void export(Shell shell, File file) throws IOException {
        directoryEntries.clear();
        parameterData.clear();
        nextDE = 1;

        // Build IGES entities
        int shellDE = buildShell(shell);

        writeFile(file, shellDE);
        logger.info("IGES exported: {} ({} entities)", file.getPath(), nextDE - 1);
    }

    private int buildShell(Shell shell) {
        // Manifold Solid B-Rep (Type 186)
        // Structure: Shell → Faces → Loops → Edges → Vertices
        Map<String, Integer> vertexMap = new HashMap<>();
        Map<String, Integer> edgeMap = new HashMap<>();
        List<Integer> faceDEs = new ArrayList<>();

        // Build all vertices first
        for (Face face : shell.getFaces())
            for (Loop loop : face.getLoops())
                for (CoEdge ce : loop.getCoEdges()) {
                    String key = vertexKey(ce.edge.start);
                    if (!vertexMap.containsKey(key))
                        vertexMap.put(key, buildVertex(ce.edge.start));
                    key = vertexKey(ce.edge.end);
                    if (!vertexMap.containsKey(key))
                        vertexMap.put(key, buildVertex(ce.edge.end));
                }

        // Build edges
        for (Face face : shell.getFaces())
            for (Loop loop : face.getLoops())
                for (CoEdge ce : loop.getCoEdges()) {
                    String key = edgeKey(ce.edge);
                    if (!edgeMap.containsKey(key))
                        edgeMap.put(key, buildEdge(ce.edge, vertexMap));
                }

        // Build faces
        for (Face face : shell.getFaces()) {
            faceDEs.add(buildFace(face, edgeMap, vertexMap));
        }

        // Shell (Type 514: Shell)
        int shellDE = addEntity(514, 0, 0, 0, 0);
        StringBuilder sb = new StringBuilder();
        sb.append(faceDEs.size()).append(",");
        for (int i = 0; i < faceDEs.size(); i++)
            sb.append(faceDEs.get(i)).append(i < faceDEs.size() - 1 ? "," : ";");
        parameterData.add(sb.toString());

        // Manifold Solid B-Rep (Type 186)
        int brepDE = addEntity(186, 0, 0, 0, 0);
        parameterData.add(shellDE + ",1,0;");  // shell DE, orientation flag, shell flag
        return brepDE;
    }

    private int buildVertex(Vertex v) {
        int de = addEntity(116, 0, 0, 0, 0); // Point
        parameterData.add(String.format("%.8e,%.8e,%.8e;", v.point.x, v.point.y, v.point.z));
        return de;
    }

    private int buildEdge(Edge edge, Map<String, Integer> vertexMap) {
        String vk0 = vertexKey(edge.start);
        String vk1 = vertexKey(edge.end);

        if (edge.curve instanceof LineCurve lc) {
            // Line (Type 110)
            int de = addEntity(110, 0, 0, 0, 0);
            parameterData.add(String.format("%.8e,%.8e,%.8e,%.8e,%.8e,%.8e,%d,%d,0,0;",
                    lc.getStart().x, lc.getStart().y, lc.getStart().z,
                    lc.getEnd().x, lc.getEnd().y, lc.getEnd().z,
                    vertexMap.get(vk0), vertexMap.get(vk1)));
            return de;
        } else if (edge.curve instanceof CircleCurve cc) {
            // Circular Arc (Type 100)
            int de = addEntity(100, 0, 0, 0, 0);
            Vec3 start = edge.start.point;
            Vec3 end = edge.end.point;
            parameterData.add(String.format("0.0,%.8e,%.8e,%.8e,%.8e,%.8e,%.8e,%.8e,%.8e,%.8e,%d,%d,0,0;",
                    cc.center.x, cc.center.y, cc.center.z,
                    start.x, start.y, start.z,
                    end.x, end.y, end.z,
                    vertexMap.get(vk0), vertexMap.get(vk1)));
            return de;
        } else {
            // Composite Curve (Type 102) as fallback — approximate with 2-point polyline
            int de = addEntity(102, 0, 0, 0, 0);
            parameterData.add("2," + vertexMap.get(vk0) + "," + vertexMap.get(vk1) + ",0,0;");
            return de;
        }
    }

    private int buildFace(Face face, Map<String, Integer> edgeMap, Map<String, Integer> vertexMap) {
        // Build edge loops
        List<Integer> loopDEs = new ArrayList<>();
        for (Loop loop : face.getLoops()) {
            loopDEs.add(buildLoop(loop, edgeMap, face, vertexMap));
        }

        // Build surface
        int surfaceDE = buildSurface(face.surface);

        // Face (Type 510)
        int de = addEntity(510, 0, 0, 0, 0);
        StringBuilder sb = new StringBuilder();
        sb.append(surfaceDE).append(",").append(face.isSameSense() ? 1 : 0).append(",");
        sb.append(loopDEs.size()).append(",");
        for (int i = 0; i < loopDEs.size(); i++)
            sb.append(loopDEs.get(i)).append(i < loopDEs.size() - 1 ? "," : ";");
        parameterData.add(sb.toString());
        return de;
    }

    private int buildLoop(Loop loop, Map<String, Integer> edgeMap, Face face,
                          Map<String, Integer> vertexMap) {
        // Edge Loop (Type 508)
        int de = addEntity(508, 0, 0, 0, 0);
        List<CoEdge> coEdges = loop.getCoEdges();
        StringBuilder sb = new StringBuilder();
        sb.append(coEdges.size()).append(",");
        for (int i = 0; i < coEdges.size(); i++) {
            CoEdge ce = coEdges.get(i);
            String ek = edgeKey(ce.edge);
            Integer edgeDE = edgeMap.get(ek);
            if (edgeDE == null) edgeDE = 1;
            int orient = ce.reversed ? 1 : 0;
            sb.append(edgeDE).append(",").append(orient).append(",");
            sb.append(vertexMap.get(vertexKey(ce.edge.start))).append(",");
            sb.append(vertexMap.get(vertexKey(ce.edge.end)));
            sb.append(i < coEdges.size() - 1 ? "," : ";");
        }
        parameterData.add(sb.toString());
        return de;
    }

    private int buildSurface(Surface surface) {
        if (surface instanceof PlaneSurface ps) {
            int de = addEntity(108, 0, 0, 0, 0); // Plane
            parameterData.add(String.format("%.8e,%.8e,%.8e,%.8e,%.8e,%.8e,%.8e,%.8e,%.8e;",
                    ps.origin.x, ps.origin.y, ps.origin.z,
                    ps.normal.x, ps.normal.y, ps.normal.z,
                    ps.uDir.x, ps.uDir.y, ps.uDir.z));
            return de;
        } else if (surface instanceof CylindricalSurface cs) {
            int de = addEntity(120, 0, 0, 0, 0); // Surface of Revolution (approximation)
            // Simplified: export as ruled surface or generic
            int planeDE = addEntity(108, 0, 0, 0, 0);
            parameterData.add(String.format("%.8e,%.8e,%.8e,%.8e,%.8e,%.8e,0,0,0;",
                    cs.axisOrigin.x, cs.axisOrigin.y, cs.axisOrigin.z,
                    cs.axisDirection.x, cs.axisDirection.y, cs.axisDirection.z));
            return planeDE;
        } else {
            // Generic surface fallback — use Plane as placeholder
            int de = addEntity(108, 0, 0, 0, 0);
            parameterData.add("0,0,0,0,0,1,1,0,0;");
            return de;
        }
    }

    // ---- Write IGES file ----
    private void writeFile(File file, int shellDE) throws IOException {
        try (PrintWriter w = new PrintWriter(new OutputStreamWriter(
                new FileOutputStream(file), StandardCharsets.US_ASCII))) {
            // Start section
            w.println("IGES generated by AI-ParamCAD                            S      1");
            // Global section
            w.println(",,,AI-ParamCAD,1,,,,,,,,,,,;                              G      1");
            // Directory Entry section
            for (int i = 0; i < directoryEntries.size(); i++) {
                w.println(directoryEntries.get(i));
            }
            // Parameter Data section
            for (int i = 0; i < parameterData.size(); i++) {
                int deNum = i + 1;
                String pd = parameterData.get(i);
                w.printf("%-64s%8dP%7d%n", pd, deNum, deNum);
            }
            // Terminate section
            int totalDE = directoryEntries.size();
            w.printf("S%7dG%7dD%7dP%7d                                        T      1%n",
                    1, 1, totalDE, parameterData.size());
        }
    }

    private int addEntity(int type, int lineFont, int level, int view, int xform) {
        int de = nextDE++;
        String entry = String.format("%8d%8d%8d%8d%8d%8d%8d%8d%8d",
                type, 0, 0, lineFont, level, view, xform, 0, 0);
        // Pad to 72 characters for directory entry
        while (entry.length() < 72) entry += " ";
        entry += String.format("%8d", de);
        directoryEntries.add(entry);
        return de;
    }

    private static String vertexKey(Vertex v) { return v.key(); }
    private static String edgeKey(Edge e) { return e.key(); }
}
