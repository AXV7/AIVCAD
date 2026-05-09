package com.example.aiparamcad.layer4.simulation.fea;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

class Tet4MassMatrixTest {

    private static final double DENSITY = 7850.0;

    private double[][] unitTet() {
        return new double[][]{
                {0, 0, 0}, {2, 0, 0}, {0, 2, 0}, {0, 0, 2}
        };
    }

    @Test
    void consistentMassMatrixDimensions() {
        double[][] M = Tet4MassMatrix.consistent(unitTet(), DENSITY);
        assertThat(M).hasDimensions(12, 12);
    }

    @Test
    void consistentMassMatrixIsSymmetric() {
        double[][] M = Tet4MassMatrix.consistent(unitTet(), DENSITY);
        for (int i = 0; i < 12; i++)
            for (int j = i + 1; j < 12; j++)
                assertThat(M[i][j]).isCloseTo(M[j][i], within(1e-10));
    }

    @Test
    void consistentMassMatrixPositiveDefinite() {
        double[][] M = Tet4MassMatrix.consistent(unitTet(), DENSITY);
        java.util.Random rng = new java.util.Random(42);
        for (int t = 0; t < 10; t++) {
            double[] v = new double[12];
            for (int i = 0; i < 12; i++) v[i] = rng.nextDouble() * 2 - 1;
            double sum = 0;
            for (int i = 0; i < 12; i++)
                for (int j = 0; j < 12; j++)
                    sum += v[i] * M[i][j] * v[j];
            assertThat(sum).isGreaterThan(0);
        }
    }

    @Test
    void consistentTotalMassEqualsDensityTimesVolume() {
        double[][] M = Tet4MassMatrix.consistent(unitTet(), DENSITY);
        double vol = Tet4Utils.tetVolume(unitTet()); // 8/6 = 1.333...
        double totalMass = 0;
        for (int a = 0; a < 4; a++)
            for (int b = 0; b < 4; b++)
                for (int i = 0; i < 3; i++)
                    totalMass += M[a * 3 + i][b * 3 + i];
        // Sum over all 3 DOF directions: 3 * density * volume
        assertThat(totalMass).isCloseTo(3 * DENSITY * vol, within(1e-10));
    }

    @Test
    void lumpedDiagonalDimensions() {
        double[] lumped = Tet4MassMatrix.lumpedDiagonal(unitTet(), DENSITY);
        assertThat(lumped).hasSize(12);
    }

    @Test
    void lumpedTotalMassEqualsDensityTimesVolume() {
        double[] lumped = Tet4MassMatrix.lumpedDiagonal(unitTet(), DENSITY);
        double vol = Tet4Utils.tetVolume(unitTet());
        double totalMass = 0;
        for (double v : lumped) totalMass += v;
        assertThat(totalMass / 3.0).isCloseTo(DENSITY * vol, within(1e-10));
    }

    @Test
    void lumpedMassSamePerNodePerDirection() {
        double[] lumped = Tet4MassMatrix.lumpedDiagonal(unitTet(), DENSITY);
        double mPerNode = lumped[0];
        for (int a = 0; a < 4; a++) {
            assertThat(lumped[a * 3]).isCloseTo(mPerNode, within(1e-12));
            assertThat(lumped[a * 3 + 1]).isCloseTo(mPerNode, within(1e-12));
            assertThat(lumped[a * 3 + 2]).isCloseTo(mPerNode, within(1e-12));
        }
    }
}
