package com.example.aiparamcad.layer4.simulation.fea;

import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.topology.*;
import com.example.aiparamcad.layer4.simulation.MeshGenerator;
import com.example.aiparamcad.layer4.simulation.mesh.Mesh;
import com.example.aiparamcad.layer4.simulation.mesh.Node;

import java.util.*;

/**
 * Structured hexahedral mesh generator for cylindrical geometry.
 * Extracts radius, axis, and height from the Shell's CylindricalSurface faces.
 */
public class CylindricalHexMeshGenerator implements MeshGenerator {

    private static final double CORE_RATIO = 0.15;

    @Override
    public Mesh generate(Shell shell, double elementSize) {
        // Extract cylinder params from shell faces
        CylParams p = extractCylParams(shell);
        if (p == null) {
            throw new IllegalArgumentException("Shell has no cylindrical face for mesh generation");
        }

        double outerR = p.radius;
        double zMin = p.zMin, zMax = p.zMax;
        double length = zMax - zMin;

        double coreR = Math.max(outerR * CORE_RATIO, elementSize * 0.3);
        int nr = Math.max(2, (int) Math.ceil((outerR - coreR) / elementSize));
        int na = Math.max(6, (int) Math.ceil(2 * Math.PI * outerR / elementSize));
        int nz = Math.max(1, (int) Math.ceil(length / elementSize));

        double dr = (outerR - coreR) / nr;
        double da = 2 * Math.PI / na;
        double dz = length / nz;

        Mesh mesh = new Mesh();
        mesh.elementSize = elementSize;

        // Node grid: [r_idx][a_idx][z_idx]
        Node[][][] grid = new Node[nr + 1][na][nz + 1];
        int nid = 0;

        for (int k = 0; k <= nz; k++) {
            double z = zMin + k * dz;
            for (int j = 0; j < na; j++) {
                double angle = j * da;
                double cosA = Math.cos(angle), sinA = Math.sin(angle);
                for (int i = 0; i <= nr; i++) {
                    double r = coreR + i * dr;
                    double x = r * cosA;
                    double y = r * sinA;
                    mesh.nodes.add(new Node(nid++, x, y, z));
                    grid[i][j][k] = mesh.nodes.get(mesh.nodes.size() - 1);
                }
            }
        }

        // HEX8 elements
        int eid = 0;
        for (int k = 0; k < nz; k++) {
            for (int j = 0; j < na; j++) {
                int jp1 = (j + 1) % na;
                for (int i = 0; i < nr; i++) {
                    int[] nids = {
                            grid[i][j][k].id,       grid[i+1][j][k].id,
                            grid[i+1][jp1][k].id,   grid[i][jp1][k].id,
                            grid[i][j][k+1].id,     grid[i+1][j][k+1].id,
                            grid[i+1][jp1][k+1].id, grid[i][jp1][k+1].id
                    };
                    mesh.hexElements.add(new Mesh.HexElementRef(eid++, nids));
                }
            }
        }

        // Boundary sets
        double eps = elementSize * 0.01;
        Set<Integer> bottomS = new HashSet<>(), topS = new HashSet<>();
        Set<Integer> outerS = new HashSet<>(), innerS = new HashSet<>();
        Set<Integer> leftS  = new HashSet<>(), rightS = new HashSet<>();

        for (Node n : mesh.nodes) {
            if (Math.abs(n.z - zMin) < eps) bottomS.add(n.id);
            if (Math.abs(n.z - zMax) < eps) topS.add(n.id);
            double r = Math.sqrt(n.x * n.x + n.y * n.y);
            if (Math.abs(r - outerR) < eps) outerS.add(n.id);
            if (Math.abs(r - coreR) < eps) innerS.add(n.id);
            if (Math.abs(n.x - (-outerR)) < eps) leftS.add(n.id);
            if (Math.abs(n.x - outerR) < eps) rightS.add(n.id);
        }

        mesh.boundaryNodeSets.put("bottom", bottomS);
        mesh.boundaryNodeSets.put("top", topS);
        mesh.boundaryNodeSets.put("outer", outerS);
        mesh.boundaryNodeSets.put("inner", innerS);
        mesh.boundaryNodeSets.put("left", leftS);
        mesh.boundaryNodeSets.put("right", rightS);
        mesh.boundaryNodeSets.put("end", rightS);

        return mesh;
    }

    /** Find the first CylindricalSurface in the Shell and extract its geometric parameters. */
    private CylParams extractCylParams(Shell shell) {
        for (Face face : shell.getFaces()) {
            if (face.surface instanceof CylindricalSurface cs) {
                return new CylParams(cs.radius, cs.zMin, cs.zMax);
            }
        }
        return null;
    }

    private record CylParams(double radius, double zMin, double zMax) {}
}
