package com.example.aiparamcad.layer4.simulation.fea;

import com.example.aiparamcad.layer4.simulation.FEAResult;
import com.example.aiparamcad.layer4.simulation.mesh.Mesh;
import com.example.aiparamcad.layer4.simulation.mesh.Node;

import java.io.*;
import java.nio.charset.StandardCharsets;

/**
 * Exports FEA mesh and results to VTK legacy format for Paraview visualization.
 *
 * Supports: unstructured grid with HEX8 cells, point data for displacement
 * magnitude and von Mises stress.
 */
public final class VtkExporter {

    private VtkExporter() {}

    /**
     * Export FEA results to a .vtk file.
     * @param mesh         the finite element mesh
     * @param result       FEA results (displacement field + stress)
     * @param displacement full DOF solution vector (3×nodeCount)
     * @param nodalStress  von Mises stress per node (length = nodeCount)
     * @param filePath     output file path (e.g. "result.vtk")
     */
    public static void exportResult(Mesh mesh, FEAResult result,
                                    double[] displacement, double[] nodalStress,
                                    String filePath) throws IOException {
        try (PrintWriter w = new PrintWriter(
                new OutputStreamWriter(new FileOutputStream(filePath), StandardCharsets.UTF_8))) {

            w.println("# vtk DataFile Version 2.0");
            w.println("AI-ParamCAD FEA Result");
            w.println("ASCII");
            w.println("DATASET UNSTRUCTURED_GRID");

            // Points
            w.printf("POINTS %d float%n", mesh.nodeCount());
            for (Node n : mesh.nodes) {
                w.printf("%.6f %.6f %.6f%n", n.x, n.y, n.z);
            }

            // Cells
            int cellDataSize = 0;
            for (Mesh.ElementRef elem : mesh.allElements()) {
                int nn = elem.nodeCount();
                cellDataSize += nn + 1; // nn node ids + 1 count
            }
            w.printf("CELLS %d %d%n", mesh.elementCount(), cellDataSize);
            for (Mesh.ElementRef elem : mesh.allElements()) {
                int nn = elem.nodeCount();
                int[] nids = elem.nodeIds();
                w.print(nn);
                for (int i = 0; i < nn; i++) {
                    w.printf(" %d", nids[i]);
                }
                w.println();
            }

            // Cell types: 12 = VTK_HEXAHEDRON, 10 = VTK_TETRA
            w.printf("CELL_TYPES %d%n", mesh.elementCount());
            for (Mesh.ElementRef elem : mesh.allElements()) {
                w.println(elem.nodeCount() == 8 ? "12" : "10");
            }

            // Point data
            int nNodes = mesh.nodeCount();
            w.printf("POINT_DATA %d%n", nNodes);

            // Displacement magnitude
            w.println("SCALARS displacement float 1");
            w.println("LOOKUP_TABLE default");
            for (int i = 0; i < nNodes; i++) {
                double ux = displacement[i * 3];
                double uy = displacement[i * 3 + 1];
                double uz = displacement[i * 3 + 2];
                w.printf("%.6f%n", Math.sqrt(ux * ux + uy * uy + uz * uz));
            }

            // Von Mises stress
            w.println("SCALARS von_mises_stress float 1");
            w.println("LOOKUP_TABLE default");
            for (int i = 0; i < nNodes; i++) {
                w.printf("%.3f%n", nodalStress[i]);
            }
        }
    }
}
