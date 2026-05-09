package com.example.aiparamcad.layer4.simulation.fea;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

class Tet4UtilsTest {

    private double[][] unitTet() {
        // Right tetrahedron with right angle at origin
        return new double[][]{
                {0, 0, 0}, {2, 0, 0}, {0, 2, 0}, {0, 0, 2}
        };
    }

    @Test
    void shapeValuesSumToOne() {
        double[] N = Tet4Utils.shapeValues(0.25, 0.25, 0.25);
        double sum = 0;
        for (double v : N) sum += v;
        assertThat(sum).isCloseTo(1.0, within(1e-12));
    }

    @Test
    void shapeValuesAtNode0AreDelta() {
        double[] N = Tet4Utils.shapeValues(0, 0, 0);
        assertThat(N[0]).isCloseTo(1.0, within(1e-12));
        assertThat(N[1]).isCloseTo(0.0, within(1e-12));
        assertThat(N[2]).isCloseTo(0.0, within(1e-12));
        assertThat(N[3]).isCloseTo(0.0, within(1e-12));
    }

    @Test
    void shapeValuesAtNode1AreDelta() {
        double[] N = Tet4Utils.shapeValues(1, 0, 0);
        assertThat(N[0]).isCloseTo(0.0, within(1e-12));
        assertThat(N[1]).isCloseTo(1.0, within(1e-12));
    }

    @Test
    void shapeDerivativesAreConstant() {
        double[][] dN = Tet4Utils.shapeDerivatives();
        assertThat(dN).hasDimensions(4, 3);
        // Sum of derivatives should be zero (partition of unity)
        for (int j = 0; j < 3; j++) {
            double sum = 0;
            for (int i = 0; i < 4; i++) sum += dN[i][j];
            assertThat(sum).isCloseTo(0.0, within(1e-12));
        }
    }

    @Test
    void jacobianForUnitTet() {
        double[][] J = Tet4Utils.jacobian(unitTet());
        // For the right tet {0},{1,0,0},{0,1,0},{0,0,1}, J should be identity
        // But our tet has edges of length 2
        assertThat(J[0][0]).isCloseTo(2.0, within(1e-12));
        assertThat(J[1][1]).isCloseTo(2.0, within(1e-12));
        assertThat(J[2][2]).isCloseTo(2.0, within(1e-12));
    }

    @Test
    void tetVolumeForUnitTet() {
        // Volume of right tet with edges 2: V = (2*2*2)/6 = 1.333...
        double vol = Tet4Utils.tetVolume(unitTet());
        assertThat(vol).isCloseTo(8.0 / 6.0, within(1e-12));
    }

    @Test
    void tetVolumePositiveForAllOrientations() {
        // Try a tet with different node ordering (should still produce positive volume)
        double[][] nodes = {
                {1, 0, 0}, {0, 1, 0}, {0, 0, 1}, {0, 0, 0}
        };
        double vol = Tet4Utils.tetVolume(nodes);
        assertThat(vol).isGreaterThan(0);
    }

    @Test
    void nodeXiCoordinatesAreInStandardOrder() {
        assertThat(Tet4Utils.NODE_XI[0]).containsExactly(0.0, 0.0, 0.0);
        assertThat(Tet4Utils.NODE_XI[1]).containsExactly(1.0, 0.0, 0.0);
        assertThat(Tet4Utils.NODE_XI[2]).containsExactly(0.0, 1.0, 0.0);
        assertThat(Tet4Utils.NODE_XI[3]).containsExactly(0.0, 0.0, 1.0);
    }
}
