package com.example.aiparamcad;

import com.example.aiparamcad.layer3.modeling.primitives.PrimBuilder;
import com.example.aiparamcad.layer3.modeling.topology.GeometryFactory;
import com.example.aiparamcad.layer5.export.StepExporter;
import com.example.aiparamcad.layer3.modeling.topology.Shell;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import static org.assertj.core.api.Assertions.*;

class KernelTest {

    private GeometryFactory gf;
    private PrimBuilder builder;

    @BeforeEach
    void setUp() {
        gf = new GeometryFactory();
        builder = new PrimBuilder(gf);
    }

    @Test
    void solidCylinder() throws Exception {
        Shell cyl = builder.solidCylinder(20, 10, 0);
        StepExporter.export(cyl, "test-output/cylinder.step");
        assertThat(cyl.faceCount()).isEqualTo(3);
        assertThat(cyl.isClosed()).isTrue();
    }

    @Test
    void hollowCylinder() throws Exception {
        Shell hollow = builder.hollowCylinder(30, 15, 20, 0);
        StepExporter.export(hollow, "test-output/hollow_cylinder.step");
        assertThat(hollow.faceCount()).isEqualTo(4);
        assertThat(hollow.getFaces()).isNotEmpty();
    }

    @Test
    void box() throws Exception {
        Shell box = builder.box(10, 20, 10);
        StepExporter.export(box, "test-output/box.step");
        assertThat(box.faceCount()).isEqualTo(6);
        assertThat(box.getFaces()).isNotEmpty();
    }

    @Test
    void steppedShaft() {
        double[][] segments = {
                {20, 0, 10},
                {15, 10, 25},
                {25, 25, 40}
        };
        Shell shaft = builder.steppedShaft(segments);
        assertThat(shaft.getFaces()).isNotEmpty();
    }

    @Test
    void solidCone() {
        Shell cone = builder.solidCone(10, 5, 20, 0);
        assertThat(cone.faceCount()).isEqualTo(3);
        assertThat(cone.getFaces()).isNotEmpty();
    }

    @Test
    void pointedCone() {
        Shell cone = builder.solidCone(10, 0, 20, 0);
        assertThat(cone.faceCount()).isEqualTo(2);
        assertThat(cone.getFaces()).isNotEmpty();
    }

    @Test
    void wedge() {
        Shell wedge = builder.wedge(10, 8, 6);
        assertThat(wedge.faceCount()).isEqualTo(5);
        assertThat(wedge.getFaces()).isNotEmpty();
    }
}
