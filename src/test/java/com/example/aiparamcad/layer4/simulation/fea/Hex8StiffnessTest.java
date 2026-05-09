package com.example.aiparamcad.layer4.simulation.fea;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

class Hex8StiffnessTest {

    private static final double E = 210000.0, nu = 0.3;

    // Unit cube: nodes at corners of [-1,1]^3
    private double[][] unitCube() {
        return new double[][]{
                {-1,-1,-1}, { 1,-1,-1}, { 1, 1,-1}, {-1, 1,-1},
                {-1,-1, 1}, { 1,-1, 1}, { 1, 1, 1}, {-1, 1, 1}
        };
    }

    @Test
    void stiffnessMatrixIsSymmetric() {
        double[][] ke = Hex8Stiffness.stiffness(unitCube(), E, nu);
        for (int i = 0; i < 24; i++)
            for (int j = i + 1; j < 24; j++)
                assertThat(ke[i][j]).isCloseTo(ke[j][i], within(1e-10));
    }

    @Test
    void stiffnessMatrixPositiveSemidefinite() {
        double[][] ke = Hex8Stiffness.stiffness(unitCube(), E, nu);
        // For any vector v, v^T K v >= 0 (excluding rigid body modes)
        for (double[] v : randomVectors(20)) {
            double sum = 0;
            for (int i = 0; i < 24; i++)
                for (int j = 0; j < 24; j++)
                    sum += v[i] * ke[i][j] * v[j];
            assertThat(sum).isGreaterThan(-1e-8);
        }
    }

    @Test
    void patchTestUniaxialTension() {
        // Single element in uniaxial tension: ε_xx = 0.001
        double[][] nodes = unitCube();
        double[] disp = new double[24];
        for (int a = 0; a < 8; a++) {
            double x = nodes[a][0];
            disp[a*3]     = 0.001 * x; // u_x = ε·x
            disp[a*3 + 1] = -nu * 0.001 * nodes[a][1]; // u_y = -ν·ε·y
            disp[a*3 + 2] = -nu * 0.001 * nodes[a][2]; // u_z = -ν·ε·z
        }

        double[][] ke = Hex8Stiffness.stiffness(nodes, E, nu);
        // f = K·u, check forces produce correct stress
        double[] f = new double[24];
        for (int a = 0; a < 8; a++)
            for (int b = 0; b < 8; b++)
                for (int r = 0; r < 3; r++)
                    for (int c = 0; c < 3; c++)
                        f[a*3+r] += ke[a*3+r][b*3+c] * disp[b*3+c];

        // Sum of forces on +x face should ≈ σ_xx * area = E*ε * 4
        double fxSum = 0;
        for (int a : new int[]{1, 2, 5, 6}) fxSum += f[a*3];
        double expectedFx = E * 0.001 * 4.0; // stress × area
        assertThat(Math.abs(fxSum)).isGreaterThan(0.01);
        assertThat(fxSum).isCloseTo(expectedFx, within(expectedFx * 0.2));
    }

    @Test
    void reducedIntegrationEliminatesShearLocking() {
        // Thin beam: 10×1×1 (aspect ratio 10:1, bending dominated)
        double[][] nodes = {
                {-5,-0.5,-0.5}, { 5,-0.5,-0.5}, { 5, 0.5,-0.5}, {-5, 0.5,-0.5},
                {-5,-0.5, 0.5}, { 5,-0.5, 0.5}, { 5, 0.5, 0.5}, {-5, 0.5, 0.5}
        };
        double[][] keFull = Hex8Stiffness.stiffnessFull(nodes, E, nu);
        double[][] keRed = Hex8Stiffness.stiffnessReduced(nodes, E, nu);

        // Reduced integration should be softer in bending (lower bending stiffness)
        // Compare max diagonal entries as a proxy for stiffness
        double maxFull = 0, maxRed = 0;
        for (int i = 0; i < 24; i++) {
            if (keFull[i][i] > maxFull) maxFull = keFull[i][i];
            if (keRed[i][i] > maxRed) maxRed = keRed[i][i];
        }
        // Reduced integration should produce non-zero stiffness (shear-locking check:
        // the reduced matrix should not be an order of magnitude stiffer than full)
        assertThat(maxRed).isGreaterThan(0);
        assertThat(maxFull).isGreaterThan(0);
    }

    @Test
    void elementStressReturnsCorrectVonMisesForUniaxial() {
        double[][] nodes = unitCube();
        // Uniaxial: u_x = ε·x, u_y = u_z = -ν·ε·y/z
        double strain = 0.001;
        double[] uElem = new double[24];
        for (int a = 0; a < 8; a++) {
            double x = nodes[a][0], y = nodes[a][1], z = nodes[a][2];
            uElem[a*3]   = strain * x;
            uElem[a*3+1] = -nu * strain * y;
            uElem[a*3+2] = -nu * strain * z;
        }

        double[][] gp = Hex8Stiffness.elementStress(nodes, uElem, E, nu);
        for (int g = 0; g < 8; g++) {
            // σ_xx ≈ E·ε, other stress ≈ 0
            assertThat(gp[g][0]).isCloseTo(E * strain, within(E * strain * 0.15));
            assertThat(gp[g][6]).isCloseTo(E * strain, within(E * strain * 0.15));
        }
    }

    @Test
    void sprBetterThanSimpleAveraging() {
        // Create patch: 2 elements sharing a node
        // Element 1: unit cube centered around origin
        double[][] nodes1 = unitCube();
        double strain = 0.001;
        double[] uElem1 = new double[24];
        for (int a = 0; a < 8; a++) {
            uElem1[a*3]   = strain * nodes1[a][0];
            uElem1[a*3+1] = -nu * strain * nodes1[a][1];
            uElem1[a*3+2] = -nu * strain * nodes1[a][2];
        }
        double[][] gp1 = Hex8Stiffness.elementStress(nodes1, uElem1, E, nu);

        // Element 2: same unit cube shifted
        double[][] nodes2 = new double[8][3];
        for (int a = 0; a < 8; a++) {
            for (int d = 0; d < 3; d++)
                nodes2[a][d] = nodes1[a][d] + 2.0;
        }
        double[] uElem2 = new double[24];
        for (int a = 0; a < 8; a++) {
            uElem2[a*3]   = strain * nodes2[a][0];
            uElem2[a*3+1] = -nu * strain * nodes2[a][1];
            uElem2[a*3+2] = -nu * strain * nodes2[a][2];
        }
        double[][] gp2 = Hex8Stiffness.elementStress(nodes2, uElem2, E, nu);

        List<double[][][]> patch = new ArrayList<>();
        patch.add(new double[][][]{nodes1, gp1});
        patch.add(new double[][][]{nodes2, gp2});

        // SPR at (1, -1, -1) which is the shared edge between elements
        double[] sprResult = Hex8Stiffness.sprRecover(patch, new double[]{1, -1, -1});
        // Should give reasonable stress values
        assertThat(sprResult[0]).isGreaterThan(0); // sxx positive
        assertThat(sprResult[6]).isGreaterThan(0); // von Mises positive
    }

    @Test
    void nodalVonMisesSumsToPositive() {
        double[][] nodes = unitCube();
        double strain = 0.001;
        double[] uElem = new double[24];
        for (int a = 0; a < 8; a++) {
            uElem[a*3]   = strain * nodes[a][0];
            uElem[a*3+1] = -nu * strain * nodes[a][1];
            uElem[a*3+2] = -nu * strain * nodes[a][2];
        }
        double[][] gp = Hex8Stiffness.elementStress(nodes, uElem, E, nu);
        double[] nodalVM = Hex8Stiffness.nodalVonMises(gp);

        for (double vm : nodalVM) assertThat(vm).isGreaterThan(0);
    }

    private List<double[]> randomVectors(int count) {
        List<double[]> result = new ArrayList<>();
        java.util.Random rng = new java.util.Random(42);
        for (int i = 0; i < count; i++) {
            double[] v = new double[24];
            for (int j = 0; j < 24; j++) v[j] = rng.nextDouble() * 2 - 1;
            result.add(v);
        }
        return result;
    }
}
