package com.example.aiparamcad.layer4.simulation.fea;

/**
 * TET4 (4-node linear tetrahedron) mass matrix formulations.
 */
public final class Tet4MassMatrix {

    private Tet4MassMatrix() {}

    /** 12×12 consistent mass matrix. M_ab = ρ·V/20 · (2 if a==b else 1) · I_{3×3}. */
    public static double[][] consistent(double[][] nodes, double density) {
        double[][] me = new double[12][12];
        double[][] dN = Tet4Utils.shapeDerivatives();
        double[][] J = Tet4Utils.jacobian(nodes);
        double detJ = Hex8Utils.determinant3(J);
        double vol = Math.abs(detJ) / 6.0;
        double m = density * vol / 20.0;

        for (int a = 0; a < 4; a++) {
            for (int b = 0; b < 4; b++) {
                double factor = (a == b) ? 2.0 * m : m;
                for (int i = 0; i < 3; i++)
                    me[a * 3 + i][b * 3 + i] = factor;
            }
        }
        return me;
    }

    /** Lumped mass: total mass / 4 per node per DOF direction. */
    public static double[] lumpedDiagonal(double[][] nodes, double density) {
        double[][] J = Tet4Utils.jacobian(nodes);
        double detJ = Hex8Utils.determinant3(J);
        double totalMass = density * Math.abs(detJ) / 6.0;
        double mPerNode = totalMass / 4.0;
        double[] lumped = new double[12];
        for (int i = 0; i < 4; i++) {
            lumped[i * 3] = mPerNode;
            lumped[i * 3 + 1] = mPerNode;
            lumped[i * 3 + 2] = mPerNode;
        }
        return lumped;
    }
}
