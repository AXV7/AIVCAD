package com.example.aiparamcad.layer4.simulation.fea;

import com.example.aiparamcad.layer3.modeling.analysis.Analysis;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.Shell;
import com.example.aiparamcad.layer4.simulation.MeshGenerator;
import com.example.aiparamcad.layer4.simulation.mesh.Mesh;
import com.example.aiparamcad.layer4.simulation.mesh.Node;

import java.util.*;

/**
 * Generates a structured hexahedral mesh by filling the bounding box of a Shell.
 * Identifies 6 boundary face sets by coordinate extrema.
 */
public class StructuredHexMeshGenerator implements MeshGenerator {

    @Override
    public Mesh generate(Shell shell, double elementSize) {
        Analysis.BoundingBox bbox = Analysis.getBoundingBox(shell);
        Vec3 size = bbox.size();
        Vec3 min = bbox.min;

        if (size.x < 1e-9 || size.y < 1e-9 || size.z < 1e-9) {
            throw new IllegalArgumentException("Shell bounding box is degenerate: " + size);
        }

        int nx = Math.max(1, (int) Math.ceil(size.x / elementSize));
        int ny = Math.max(1, (int) Math.ceil(size.y / elementSize));
        int nz = Math.max(1, (int) Math.ceil(size.z / elementSize));

        double dx = size.x / nx;
        double dy = size.y / ny;
        double dz = size.z / nz;

        Mesh mesh = new Mesh();
        mesh.elementSize = elementSize;

        // Build node grid: (nx+1) × (ny+1) × (nz+1)
        Node[][][] grid = new Node[nx + 1][ny + 1][nz + 1];
        int nid = 0;
        for (int k = 0; k <= nz; k++) {
            double z = min.z + k * dz;
            for (int j = 0; j <= ny; j++) {
                double y = min.y + j * dy;
                for (int i = 0; i <= nx; i++) {
                    double x = min.x + i * dx;
                    Node node = new Node(nid++, x, y, z);
                    grid[i][j][k] = node;
                    mesh.nodes.add(node);
                }
            }
        }

        // Build HEX8 elements (VTK ordering)
        int eid = 0;
        for (int k = 0; k < nz; k++) {
            for (int j = 0; j < ny; j++) {
                for (int i = 0; i < nx; i++) {
                    int[] nids = {
                            grid[i][j][k].id,           // 0: i,   j,   k
                            grid[i + 1][j][k].id,       // 1: i+1, j,   k
                            grid[i + 1][j + 1][k].id,   // 2: i+1, j+1, k
                            grid[i][j + 1][k].id,       // 3: i,   j+1, k
                            grid[i][j][k + 1].id,       // 4: i,   j,   k+1
                            grid[i + 1][j][k + 1].id,   // 5: i+1, j,   k+1
                            grid[i + 1][j + 1][k + 1].id, // 6: i+1, j+1, k+1
                            grid[i][j + 1][k + 1].id    // 7: i,   j+1, k+1
                    };
                    mesh.hexElements.add(new Mesh.HexElementRef(eid++, nids));
                }
            }
        }

        // Identify boundary node sets by coordinate proximity
        double eps = Math.max(elementSize * 0.01, 1e-6);
        double maxX = min.x + size.x;
        double maxY = min.y + size.y;
        double maxZ = min.z + size.z;

        Set<Integer> bottom = new HashSet<>();
        Set<Integer> top    = new HashSet<>();
        Set<Integer> front  = new HashSet<>();
        Set<Integer> back   = new HashSet<>();
        Set<Integer> left   = new HashSet<>();
        Set<Integer> right  = new HashSet<>();

        for (Node n : mesh.nodes) {
            if (Math.abs(n.z - min.z) < eps) bottom.add(n.id);
            if (Math.abs(n.z - maxZ)  < eps) top.add(n.id);
            if (Math.abs(n.y - min.y) < eps) front.add(n.id);
            if (Math.abs(n.y - maxY)  < eps) back.add(n.id);
            if (Math.abs(n.x - min.x) < eps) left.add(n.id);
            if (Math.abs(n.x - maxX)  < eps) right.add(n.id);
        }

        mesh.boundaryNodeSets.put("bottom", bottom);
        mesh.boundaryNodeSets.put("top", top);
        mesh.boundaryNodeSets.put("front", front);
        mesh.boundaryNodeSets.put("back", back);
        mesh.boundaryNodeSets.put("left", left);
        mesh.boundaryNodeSets.put("right", right);
        mesh.boundaryNodeSets.put("end", right);  // alias for beam "end" face
        mesh.boundaryNodeSets.put("side", front); // alias for beam "side" face

        return mesh;
    }
}
