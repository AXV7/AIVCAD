package com.example.aiparamcad.layer4.simulation.fea;

import com.example.aiparamcad.layer3.modeling.primitives.PrimBuilder;
import com.example.aiparamcad.layer3.modeling.topology.GeometryFactory;
import com.example.aiparamcad.layer3.modeling.topology.Shell;
import com.example.aiparamcad.layer4.simulation.mesh.Mesh;
import com.example.aiparamcad.layer4.simulation.mesh.Node;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

class CylindricalHexMeshGeneratorTest {

    private GeometryFactory gf;
    private PrimBuilder builder;
    private CylindricalHexMeshGenerator generator;

    @BeforeEach
    void setUp() {
        gf = new GeometryFactory();
        builder = new PrimBuilder(gf);
        generator = new CylindricalHexMeshGenerator();
    }

    @Test
    void generatesMeshForSolidCylinder() {
        Shell cylinder = builder.solidCylinder(50, 200, 0);

        Mesh mesh = generator.generate(cylinder, 30.0);

        assertThat(mesh.nodeCount()).isGreaterThan(50);
        assertThat(mesh.hexElements).isNotEmpty();
        assertThat(mesh.tetElements).isEmpty();
        assertThat(mesh.elementSize).isCloseTo(30.0, within(1e-9));
    }

    @Test
    void boundarySetsAreCreated() {
        Shell cylinder = builder.solidCylinder(50, 200, 0);

        Mesh mesh = generator.generate(cylinder, 40.0);

        assertThat(mesh.boundaryNodeSets).containsKeys("bottom", "top", "outer", "inner");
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
    void nodesAreWithinCylinderBounds() {
        double radius = 50, height = 200;
        Shell cylinder = builder.solidCylinder(radius, height, 0);

        Mesh mesh = generator.generate(cylinder, 25.0);

        for (Node n : mesh.nodes) {
            double r = Math.sqrt(n.x * n.x + n.y * n.y);
            assertThat(r).isLessThanOrEqualTo(radius + 1e-6);
            assertThat(r).isGreaterThanOrEqualTo(0);
            assertThat(n.z).isBetween(-1e-6, height + 1e-6);
        }
    }

    @Test
    void hexElementsHaveEightUniqueNodes() {
        Shell cylinder = builder.solidCylinder(50, 200, 0);

        Mesh mesh = generator.generate(cylinder, 40.0);

        for (Mesh.HexElementRef elem : mesh.hexElements) {
            assertThat(elem.nodeIds).hasSize(8);
            // Check all node ids are unique within element
            long uniqueCount = java.util.Arrays.stream(elem.nodeIds).distinct().count();
            assertThat(uniqueCount).isEqualTo(8);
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
