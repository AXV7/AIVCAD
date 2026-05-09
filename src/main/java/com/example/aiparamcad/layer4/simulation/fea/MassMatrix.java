package com.example.aiparamcad.layer4.simulation.fea;

/**
 * Consistent and lumped mass matrix for HEX8 elements.
 * Uses 2×2×2 Gauss quadrature (same points as Hex8Stiffness).
 */
public final class MassMatrix {

    private MassMatrix() {}

    /** 24×24 consistent mass matrix: me[a*3+r][b*3+c] = ∫ ρ·N_a·N_b·δ_rc dV */
    public static double[][] consistent(double[][] nodes, double density) {
        double[][] me = new double[24][24];
        int[] gpOrder = {0, 1, 4, 5, 2, 3, 6, 7}; // 2×2×2 ordering

        for (int gi = 0; gi < 8; gi++) {
            int idx = gpOrder[gi];
            double xi = (idx & 1) == 0 ? -Hex8Utils.GP : Hex8Utils.GP;
            double eta = (idx & 2) == 0 ? -Hex8Utils.GP : Hex8Utils.GP;
            double zeta = (idx & 4) == 0 ? -Hex8Utils.GP : Hex8Utils.GP;

            double[] N = Hex8Utils.shapeValues(xi, eta, zeta);
            double[][] dN = Hex8Utils.shapeDerivatives(xi, eta, zeta);
            double[][] J0 = Hex8Utils.jacobian(dN, nodes);
            double detJ = Hex8Utils.determinant3(J0);
            double w = density * Math.abs(detJ);

            for (int a = 0; a < 8; a++) {
                for (int b = 0; b < 8; b++) {
                    double mAB = w * N[a] * N[b];
                    for (int i = 0; i < 3; i++) {
                        me[a * 3 + i][b * 3 + i] += mAB;
                    }
                }
            }
        }
        return me;
    }

    /** Lumped mass: diagonal 24×24, total mass/8 per node per direction */
    public static double[] lumpedDiagonal(double[][] nodes, double density) {
        double volume = 0;
        int[] gpOrder = {0, 1, 4, 5, 2, 3, 6, 7};
        for (int gi = 0; gi < 8; gi++) {
            int idx = gpOrder[gi];
            double xi = (idx & 1) == 0 ? -Hex8Utils.GP : Hex8Utils.GP;
            double eta = (idx & 2) == 0 ? -Hex8Utils.GP : Hex8Utils.GP;
            double zeta = (idx & 4) == 0 ? -Hex8Utils.GP : Hex8Utils.GP;
            double[][] dN = Hex8Utils.shapeDerivatives(xi, eta, zeta);
            double[][] J0 = Hex8Utils.jacobian(dN, nodes);
            volume += Math.abs(Hex8Utils.determinant3(J0));
        }
        double mPerNode = density * volume / 8.0;
        double[] lumped = new double[24];
        for (int i = 0; i < 8; i++) {
            lumped[i * 3] = mPerNode;
            lumped[i * 3 + 1] = mPerNode;
            lumped[i * 3 + 2] = mPerNode;
        }
        return lumped;
    }
}
