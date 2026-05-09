package com.example.aiparamcad.layer4.simulation.fea;

import org.junit.jupiter.api.Test;

import java.util.*;

import static org.assertj.core.api.Assertions.*;

class Tet4StiffnessTest {

    private static final double E = 210000.0, nu = 0.3;

    private double[][] unitTet() {
        return new double[][]{
                {0, 0, 0}, {2, 0, 0}, {0, 2, 0}, {0, 0, 2}
        };
    }

    @Test
    void stiffnessMatrixDimensions() {
        double[][] ke = Tet4Stiffness.stiffness(unitTet(), E, nu);
        assertThat(ke).hasDimensions(12, 12);
    }

    @Test
    void stiffnessMatrixIsSymmetric() {
        double[][] ke = Tet4Stiffness.stiffness(unitTet(), E, nu);
        for (int i = 0; i < 12; i++)
            for (int j = i + 1; j < 12; j++)
                assertThat(ke[i][j]).isCloseTo(ke[j][i], within(1e-10));
    }

    @Test
    void stiffnessMatrixPositiveSemidefinite() {
        double[][] ke = Tet4Stiffness.stiffness(unitTet(), E, nu);
        List<double[]> vectors = randomVectors(20);
        for (double[] v : vectors) {
            double sum = 0;
            for (int i = 0; i < 12; i++)
                for (int j = 0; j < 12; j++)
                    sum += v[i] * ke[i][j] * v[j];
            assertThat(sum).isGreaterThan(-1e-8);
        }
    }

    @Test
    void rigidBodyModesProduceZeroEnergy() {
        double[][] ke = Tet4Stiffness.stiffness(unitTet(), E, nu);
        // Rigid body translation in X: all nodes move 1.0 in X
        double[] uTransX = new double[12];
        for (int a = 0; a < 4; a++) uTransX[a * 3] = 1.0;
        double[] fx = matVecMul(ke, uTransX);
        for (double f : fx) assertThat(Math.abs(f)).isLessThan(1e-6);

        // Rigid body translation in Y
        double[] uTransY = new double[12];
        for (int a = 0; a < 4; a++) uTransY[a * 3 + 1] = 1.0;
        double[] fy = matVecMul(ke, uTransY);
        for (double f : fy) assertThat(Math.abs(f)).isLessThan(1e-6);

        // Rigid body translation in Z
        double[] uTransZ = new double[12];
        for (int a = 0; a < 4; a++) uTransZ[a * 3 + 2] = 1.0;
        double[] fz = matVecMul(ke, uTransZ);
        for (double f : fz) assertThat(Math.abs(f)).isLessThan(1e-6);
    }

    private double[] matVecMul(double[][] ke, double[] v) {
        double[] r = new double[v.length];
        for (int i = 0; i < r.length; i++)
            for (int j = 0; j < v.length; j++)
                r[i] += ke[i][j] * v[j];
        return r;
    }

    @Test
    void patchTestUniaxialTension() {
        double[][] nodes = unitTet();
        double strain = 0.001;
        double[] disp = new double[12];
        for (int a = 0; a < 4; a++) {
            double x = nodes[a][0], y = nodes[a][1], z = nodes[a][2];
            disp[a * 3]     = strain * x;
            disp[a * 3 + 1] = -nu * strain * y;
            disp[a * 3 + 2] = -nu * strain * z;
        }

        double[] es = Tet4Stiffness.elementStress(nodes, disp, E, nu);
        // σ_xx ≈ E·ε
        assertThat(es[0]).isCloseTo(E * strain, within(E * strain * 0.15));
        // σ_yy, σ_zz should be near zero
        assertThat(Math.abs(es[1])).isLessThan(E * strain * 0.1);
        assertThat(Math.abs(es[2])).isLessThan(E * strain * 0.1);
        // von Mises ≈ E·ε for uniaxial
        assertThat(es[6]).isCloseTo(E * strain, within(E * strain * 0.15));
    }

    @Test
    void elementStressReturnsSevenComponents() {
        double[][] nodes = unitTet();
        double[] uElem = new double[12];
        for (int a = 0; a < 4; a++) uElem[a * 3] = 0.001 * nodes[a][0];
        double[] es = Tet4Stiffness.elementStress(nodes, uElem, E, nu);
        assertThat(es).hasSize(7);
    }

    @Test
    void nodalVonMisesConstantPerElement() {
        double[][] nodes = unitTet();
        double[] uElem = new double[12];
        for (int a = 0; a < 4; a++) uElem[a * 3] = 0.001 * nodes[a][0];
        double[] es = Tet4Stiffness.elementStress(nodes, uElem, E, nu);
        double[] nodalVM = Tet4Stiffness.nodalVonMises(es);
        assertThat(nodalVM).hasSize(4);
        for (double vm : nodalVM) assertThat(vm).isEqualTo(es[6]);
    }

    @Test
    void stiffnessNonzeroForDistortedTet() {
        // Sliver-like tet (still valid)
        double[][] nodes = {
                {0, 0, 0}, {1, 0.1, 0}, {0.1, 1, 0}, {0, 0.1, 1}
        };
        double[][] ke = Tet4Stiffness.stiffness(nodes, E, nu);
        double maxAbs = 0;
        for (int i = 0; i < 12; i++)
            for (int j = 0; j < 12; j++)
                if (Math.abs(ke[i][j]) > maxAbs) maxAbs = Math.abs(ke[i][j]);
        assertThat(maxAbs).isGreaterThan(0);
    }

    private List<double[]> randomVectors(int count) {
        List<double[]> result = new ArrayList<>();
        Random rng = new Random(42);
        for (int i = 0; i < count; i++) {
            double[] v = new double[12];
            for (int j = 0; j < 12; j++) v[j] = rng.nextDouble() * 2 - 1;
            result.add(v);
        }
        return result;
    }

}
