package com.example.aiparamcad;

import com.example.aiparamcad.layer3.modeling.booleans.*;
import com.example.aiparamcad.layer5.export.StepExporter;
import com.example.aiparamcad.layer3.modeling.primitives.PrimBuilder;
import com.example.aiparamcad.layer3.modeling.topology.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class BooleanTest {

    @Test
    void subtractBoxFromBox() throws Exception {
        GeometryFactory gf = new GeometryFactory();
        PrimBuilder builder = new PrimBuilder(gf);

        Shell bigBox = builder.box(10, 10, 10);
        Shell toolBox = builder.box(4, 4, 20);

        Shell result = BooleanEngine.compute(bigBox, toolBox, BooleanOp.SUBTRACT, gf);

        assertThat(result.faceCount()).isGreaterThan(0);
        StepExporter.export(result, "test-output/box_minus_box.step");
    }

    @Test
    void unionBoxes() throws Exception {
        GeometryFactory gf = new GeometryFactory();
        PrimBuilder builder = new PrimBuilder(gf);

        Shell box1 = builder.box(10, 10, 10);
        Shell box2 = builder.box(6, 6, 6);

        Shell result = BooleanEngine.compute(box1, box2, BooleanOp.UNION, gf);
        StepExporter.export(result, "test-output/union_tool.step");
        assertThat(result.faceCount()).isGreaterThan(0);
    }

    @Test
    void subtractOffsetBox() throws Exception {
        GeometryFactory gf = new GeometryFactory();
        PrimBuilder builder = new PrimBuilder(gf);

        Shell bigBox = builder.box(10, 10, 10);
        Shell toolBox = builder.box(4, 4, 4);

        Shell result = BooleanEngine.compute(bigBox, toolBox, BooleanOp.SUBTRACT, gf);
        StepExporter.export(result, "test-output/subtract_offset.step");
        assertThat(result.faceCount()).isGreaterThan(0);
    }
}
