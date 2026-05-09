package com.example.aiparamcad.layer4.simulation.fea;

import com.example.aiparamcad.layer3.modeling.primitives.PrimBuilder;
import com.example.aiparamcad.layer3.modeling.topology.GeometryFactory;
import com.example.aiparamcad.layer3.modeling.topology.Shell;
import com.example.aiparamcad.layer4.simulation.mesh.Mesh;
import com.example.aiparamcad.layer4.simulation.mesh.Node;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

class SteppedShaftHexMeshGeneratorTest {

    private GeometryFactory gf;
    private PrimBuilder builder;
    private SteppedShaftHexMeshGenerator generator;

    @BeforeEach
    void setUp() {
        gf = new GeometryFactory();
        builder = new PrimBuilder(gf);
        generator = new SteppedShaftHexMeshGenerator();
    }

    @Test
    void generatesMeshForSingleCylinder() {
        Shell cylinder = builder.solidCylinder(50, 200, 0);

        Mesh mesh = generator.generate(cylinder, 40.0);

        assertThat(mesh.nodeCount()).isGreaterThan(50);
        assertThat(mesh.hexElements).isNotEmpty();
        assertThat(mesh.boundaryNodeSets).containsKeys("bottom", "top", "outer", "inner");
    }

    @Test
    void boundarySetsNotEmpty() {
        Shell cylinder = builder.solidCylinder(50, 200, 0);

        Mesh mesh = generator.generate(cylinder, 40.0);

        assertThat(mesh.boundaryNodeSets.get("bottom")).isNotEmpty();
        assertThat(mesh.boundaryNodeSets.get("top")).isNotEmpty();
        assertThat(mesh.boundaryNodeSets.get("outer")).isNotEmpty();
    }

    @Test
    void allNodesHaveFiniteCoordinates() {
        Shell cylinder = builder.solidCylinder(50, 200, 0);

        Mesh mesh = generator.generate(cylinder, 30.0);

        for (Node n : mesh.nodes) {
            assertThat(Double.isFinite(n.x)).isTrue();
            assertThat(Double.isFinite(n.y)).isTrue();
            assertThat(Double.isFinite(n.z)).isTrue();
        }
    }

    @Test
    void noDegenerateElements() {
        Shell cylinder = builder.solidCylinder(50, 200, 0);

        Mesh mesh = generator.generate(cylinder, 40.0);

        double eps = 1e-9;
        for (Mesh.HexElementRef elem : mesh.hexElements) {
            assertThat(elem.nodeIds).hasSize(8);
            // Check all nodes are unique (no collapsed edges)
            long uniqueCount = java.util.Arrays.stream(elem.nodeIds).distinct().count();
            assertThat(uniqueCount).isEqualTo(8);

            // Check element has non-zero volume (simple bounding box check)
            double minX = 1e9, maxX = -1e9;
            double minY = 1e9, maxY = -1e9;
            double minZ = 1e9, maxZ = -1e9;
            for (int nid : elem.nodeIds) {
                Node nd = mesh.nodes.get(nid);
                if (nd.x < minX) minX = nd.x; if (nd.x > maxX) maxX = nd.x;
                if (nd.y < minY) minY = nd.y; if (nd.y > maxY) maxY = nd.y;
                if (nd.z < minZ) minZ = nd.z; if (nd.z > maxZ) maxZ = nd.z;
            }
            assertThat(maxX - minX + maxY - minY + maxZ - minZ).isGreaterThan(eps);
        }
    }

    @Test
    void finerMeshHasMoreElements() {
        Shell cylinder = builder.solidCylinder(50, 200, 0);

        Mesh coarse = generator.generate(cylinder, 50.0);
        Mesh fine = generator.generate(cylinder, 25.0);

        assertThat(fine.nodeCount()).isGreaterThan(coarse.nodeCount());
        assertThat(fine.elementCount()).isGreaterThan(coarse.elementCount());
    }
}
