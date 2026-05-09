package com.example.aiparamcad.layer4.simulation.fea;

import com.example.aiparamcad.layer3.modeling.geometry.surface.CylindricalSurface;
import com.example.aiparamcad.layer3.modeling.topology.*;
import com.example.aiparamcad.layer4.simulation.MeshGenerator;
import com.example.aiparamcad.layer4.simulation.mesh.Mesh;
import com.example.aiparamcad.layer4.simulation.mesh.Node;

import java.util.*;

/**
 * Multi-segment cylindrical hex mesh generator.
 * Each segment uses its own radial grid for exact outer radius.
 * Segments connect through shared core nodes at interfaces.
 * Step faces are detected where outer radii differ at shared z-planes.
 */
public class SteppedShaftHexMeshGenerator implements MeshGenerator {

    private static final double CORE_RATIO = 0.12;

    @Override
    public Mesh generate(Shell shell, double elementSize) {
        List<Segment> segments = extractSegments(shell);
        if (segments.isEmpty())
            throw new IllegalArgumentException("No cylindrical faces found in shell");

        double globalMaxR = segments.stream().mapToDouble(s -> s.radius).max().orElse(10);
        double coreR = Math.max(globalMaxR * CORE_RATIO, elementSize * 0.2);

        int nTheta = maxAngular(segments, elementSize);
        double da = 2 * Math.PI / nTheta;

        Mesh mesh = new Mesh();
        mesh.elementSize = elementSize;

        int nextNodeId = 0;
        Map<String, Integer> allNodes = new LinkedHashMap<>();
        double eps = elementSize * 0.001; // very tight tolerance — only exact matches

        List<SegmentGrid> grids = new ArrayList<>();

        for (int si = 0; si < segments.size(); si++) {
            Segment seg = segments.get(si);
            int localNR = Math.max(2, (int) Math.ceil((seg.radius - coreR) / elementSize));
            double dr = (seg.radius - coreR) / localNR;
            int nR = localNR + 1;
            int nz = Math.max(1, (int) Math.ceil((seg.zEnd - seg.zStart) / elementSize));
            int nZ = nz + 1;
            double dz = (seg.zEnd - seg.zStart) / nz;

            int[][][] fullGrid = new int[nR][nTheta][nZ];

            for (int k = 0; k < nZ; k++) {
                double z = seg.zStart + k * dz;
                for (int j = 0; j < nTheta; j++) {
                    double angle = j * da;
                    double cosA = Math.cos(angle), sinA = Math.sin(angle);
                    for (int i = 0; i < nR; i++) {
                        double r = coreR + i * dr;
                        double x = r * cosA, y = r * sinA;

                        String key = hash3D(x, y, z, eps);
                        Integer existingId = allNodes.get(key);
                        if (existingId != null) {
                            fullGrid[i][j][k] = existingId;
                        } else {
                            Node nd = new Node(nextNodeId, x, y, z);
                            mesh.nodes.add(nd);
                            fullGrid[i][j][k] = nextNodeId;
                            allNodes.put(key, nextNodeId);
                            nextNodeId++;
                        }
                    }
                }
            }

            grids.add(new SegmentGrid(seg, fullGrid, localNR, nz, nTheta));
        }

        // Generate HEX8 elements
        int eid = 0;
        for (SegmentGrid sg : grids) {
            int[][][] g = sg.fullGrid;
            for (int k = 0; k < sg.nz; k++) {
                for (int j = 0; j < nTheta; j++) {
                    int jp1 = (j + 1) % nTheta;
                    for (int i = 0; i < sg.localNR; i++) {
                        int[] nids = {
                                g[i][j][k],       g[i+1][j][k],
                                g[i+1][jp1][k],   g[i][jp1][k],
                                g[i][j][k+1],     g[i+1][j][k+1],
                                g[i+1][jp1][k+1], g[i][jp1][k+1]
                        };
                        mesh.hexElements.add(new Mesh.HexElementRef(eid++, nids));
                    }
                }
            }
        }

        // Boundary node sets
        double zMin = segments.get(0).zStart;
        double zMax = segments.get(segments.size() - 1).zEnd;
        double bEps = elementSize * 0.05;

        Set<Integer> bottomS = new LinkedHashSet<>(), topS = new LinkedHashSet<>();
        Set<Integer> outerS = new LinkedHashSet<>(), innerS = new LinkedHashSet<>();
        Map<Integer, Set<Integer>> outerSeg = new LinkedHashMap<>();
        Map<Integer, Set<Integer>> stepFaces = new LinkedHashMap<>();
        for (int si = 0; si < segments.size(); si++) outerSeg.put(si, new LinkedHashSet<>());

        for (Node n : mesh.nodes) {
            if (Math.abs(n.z - zMin) < bEps) bottomS.add(n.id);
            if (Math.abs(n.z - zMax) < bEps) topS.add(n.id);
            double r = Math.sqrt(n.x * n.x + n.y * n.y);
            if (Math.abs(r - coreR) < bEps) innerS.add(n.id);

            // Assign to segment by z-range (no break — interface nodes belong to both segments)
            for (int si = 0; si < segments.size(); si++) {
                Segment seg = segments.get(si);
                if (n.z >= seg.zStart - bEps && n.z <= seg.zEnd + bEps) {
                    if (Math.abs(r - seg.radius) < bEps) {
                        outerS.add(n.id);
                        outerSeg.get(si).add(n.id);
                    }
                    // Step face: at segment end, r between current and next radius
                    if (si < segments.size() - 1 && Math.abs(n.z - seg.zEnd) < bEps) {
                        double nextR = segments.get(si + 1).radius;
                        double minR = Math.min(seg.radius, nextR);
                        double maxR = Math.max(seg.radius, nextR);
                        if (r > minR - bEps && r < maxR + bEps) {
                            stepFaces.computeIfAbsent(si, k -> new LinkedHashSet<>()).add(n.id);
                        }
                    }
                }
            }
        }

        mesh.boundaryNodeSets.put("bottom", bottomS);
        mesh.boundaryNodeSets.put("top", topS);
        mesh.boundaryNodeSets.put("outer", outerS);
        mesh.boundaryNodeSets.put("inner", innerS);
        mesh.boundaryNodeSets.put("end", topS);
        for (var e : outerSeg.entrySet())
            mesh.boundaryNodeSets.put("outer_seg" + e.getKey(), e.getValue());
        for (var e : stepFaces.entrySet())
            mesh.boundaryNodeSets.put("step_" + e.getKey(), e.getValue());

        return mesh;
    }

    private List<Segment> extractSegments(Shell shell) {
        List<Segment> segs = new ArrayList<>();
        for (Face face : shell.getFaces()) {
            if (face.surface instanceof CylindricalSurface cs) {
                double globalZStart = cs.axisOrigin.z + cs.axisDirection.z * cs.zMin;
                double globalZEnd   = cs.axisOrigin.z + cs.axisDirection.z * cs.zMax;
                segs.add(new Segment(cs.radius, globalZStart, globalZEnd));
            }
        }
        segs.sort(Comparator.comparingDouble(s -> s.zStart));
        return segs;
    }

    private int maxAngular(List<Segment> segments, double elementSize) {
        int maxNa = 6;
        for (Segment s : segments) {
            int na = Math.max(6, (int) Math.ceil(2 * Math.PI * s.radius / elementSize));
            if (na > maxNa) maxNa = na;
        }
        if (maxNa % 2 != 0) maxNa++;
        return maxNa;
    }

    private String hash3D(double x, double y, double z, double eps) {
        long xi = Math.round(x / eps);
        long yi = Math.round(y / eps);
        long zi = Math.round(z / eps);
        return xi + "_" + yi + "_" + zi;
    }

    private record Segment(double radius, double zStart, double zEnd) {}

    private static class SegmentGrid {
        final int[][][] fullGrid;
        final int localNR, nz, nTheta;
        SegmentGrid(Segment seg, int[][][] fullGrid, int localNR, int nz, int nTheta) {
            this.fullGrid = fullGrid;
            this.localNR = localNR;
            this.nz = nz;
            this.nTheta = nTheta;
        }
    }
}
