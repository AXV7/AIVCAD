package com.example.aiparamcad.layer4.simulation.fea;

import com.example.aiparamcad.layer3.modeling.analysis.Analysis;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.Shell;
import com.example.aiparamcad.layer4.simulation.MeshGenerator;
import com.example.aiparamcad.layer4.simulation.mesh.Mesh;
import com.example.aiparamcad.layer4.simulation.mesh.Node;

import java.util.*;

/**
 * Generates a structured tetrahedral mesh by decomposing a hexahedral grid
 * into 5 tetrahedra per hex cell using the minimal alternating decomposition
 * to ensure conforming faces between adjacent cells.
 *
 * Each hex cell is split into 5 tets using the standard scheme:
 *   Tet0: (0,1,2,5), Tet1: (0,2,3,7), Tet2: (0,2,7,5),
 *   Tet3: (0,5,7,4), Tet4: (2,5,7,6)
 * Pattern alternates by parity of (ix+iy+iz) for face conformity.
 */
public class StructuredTetMeshGenerator implements MeshGenerator {

    @Override
    public Mesh generate(Shell shell, double elementSize) {
        Analysis.BoundingBox bbox = Analysis.getBoundingBox(shell);
        Vec3 size = bbox.size();
        double xMin = bbox.min.x, xMax = bbox.max.x;
        double yMin = bbox.min.y, yMax = bbox.max.y;
        double zMin = bbox.min.z, zMax = bbox.max.z;

        double padding = elementSize * 0.5;
        xMin -= padding; xMax += padding;
        yMin -= padding; yMax += padding;
        zMin -= padding; zMax += padding;

        int nx = Math.max(2, (int) Math.ceil((xMax - xMin) / elementSize));
        int ny = Math.max(2, (int) Math.ceil((yMax - yMin) / elementSize));
        int nz = Math.max(2, (int) Math.ceil((zMax - zMin) / elementSize));

        double dx = (xMax - xMin) / nx;
        double dy = (yMax - yMin) / ny;
        double dz = (zMax - zMin) / nz;

        Mesh mesh = new Mesh();
        mesh.elementSize = elementSize;

        // Generate hex grid nodes
        int npx = nx + 1, npy = ny + 1, npz = nz + 1;
        for (int k = 0; k < npz; k++) {
            for (int j = 0; j < npy; j++) {
                for (int i = 0; i < npx; i++) {
                    mesh.nodes.add(new Node(
                            mesh.nodes.size(),
                            xMin + i * dx,
                            yMin + j * dy,
                            zMin + k * dz));
                }
            }
        }

        int tetId = 0;

        for (int k = 0; k < nz; k++) {
            for (int j = 0; j < ny; j++) {
                for (int i = 0; i < nx; i++) {
                    // Hex corner node indices (VTK ordering)
                    int n0 = k * npy * npx + j * npx + i;
                    int n1 = k * npy * npx + j * npx + (i + 1);
                    int n2 = k * npy * npx + (j + 1) * npx + (i + 1);
                    int n3 = k * npy * npx + (j + 1) * npx + i;
                    int n4 = (k + 1) * npy * npx + j * npx + i;
                    int n5 = (k + 1) * npy * npx + j * npx + (i + 1);
                    int n6 = (k + 1) * npy * npx + (j + 1) * npx + (i + 1);
                    int n7 = (k + 1) * npy * npx + (j + 1) * npx + i;

                    // Decompose into 5 tets (alternating pattern)
                    boolean alt = ((i + j + k) & 1) == 0;
                    int[][] tetDefs;
                    if (alt) {
                        tetDefs = new int[][]{
                                {n0, n1, n2, n5}, {n0, n2, n3, n7}, {n0, n2, n7, n5},
                                {n0, n5, n7, n4}, {n2, n5, n7, n6}
                        };
                    } else {
                        tetDefs = new int[][]{
                                {n0, n1, n3, n4}, {n1, n2, n3, n6}, {n1, n3, n4, n6},
                                {n1, n4, n6, n5}, {n3, n4, n6, n7}
                        };
                    }
                    for (int[] td : tetDefs) {
                        mesh.tetElements.add(new Mesh.TetElementRef(tetId++, td));
                    }
                }
            }
        }

        // Boundary node sets
        Map<String, Set<Integer>> bnd = mesh.boundaryNodeSets;
        bnd.put("bottom", new HashSet<>());
        bnd.put("top",    new HashSet<>());
        bnd.put("left",   new HashSet<>());
        bnd.put("right",  new HashSet<>());
        bnd.put("front",  new HashSet<>());
        bnd.put("back",   new HashSet<>());

        Set<Integer> bottom = bnd.get("bottom"), top = bnd.get("top");
        Set<Integer> left = bnd.get("left"), right = bnd.get("right");
        Set<Integer> front = bnd.get("front"), back = bnd.get("back");

        for (int k = 0; k < npz; k++) {
            for (int j = 0; j < npy; j++) {
                for (int i = 0; i < npx; i++) {
                    int nid = k * npy * npx + j * npx + i;
                    if (k == 0)    bottom.add(nid);
                    if (k == npz-1) top.add(nid);
                    if (i == 0)    left.add(nid);
                    if (i == npx-1) right.add(nid);
                    if (j == 0)    front.add(nid);
                    if (j == npy-1) back.add(nid);
                }
            }
        }

        return mesh;
    }
}
