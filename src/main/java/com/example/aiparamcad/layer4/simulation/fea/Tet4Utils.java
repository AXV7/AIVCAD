package com.example.aiparamcad.layer4.simulation.fea;

/**
 * TET4 (4-node linear tetrahedron) element utilities.
 *
 * Shape functions: N0 = 1-ξ-η-ζ, N1 = ξ, N2 = η, N3 = ζ.
 * Shape derivatives are constant per element (no dependence on parametric position).
 *
 * Reuses general 3×3 matrix operations and constitutive model from {@link Hex8Utils}.
 */
public final class Tet4Utils {

    private Tet4Utils() {}

    /** Natural coordinates for the 4 nodes (barycentric). */
    public static final double[][] NODE_XI = {
            {0, 0, 0},  // node 0
            {1, 0, 0},  // node 1
            {0, 1, 0},  // node 2
            {0, 0, 1}   // node 3
    };

    /** Shape function values at natural coordinates (ξ, η, ζ). */
    public static double[] shapeValues(double xi, double eta, double zeta) {
        return new double[]{
                1 - xi - eta - zeta,  // N0
                xi,                    // N1
                eta,                   // N2
                zeta                   // N3
        };
    }

    /** Shape function derivatives ∂N/∂(ξ,η,ζ) — constant for TET4. */
    public static double[][] shapeDerivatives() {
        return new double[][]{
                {-1, -1, -1},  // ∂N0/∂ξ, ∂N0/∂η, ∂N0/∂ζ
                { 1,  0,  0},  // ∂N1/∂...
                { 0,  1,  0},  // ∂N2/∂...
                { 0,  0,  1}   // ∂N3/∂...
        };
    }

    /** Jacobian matrix J (3×3), constant per element. */
    public static double[][] jacobian(double[][] nodes) {
        double[][] dN = shapeDerivatives();
        double[][] J = new double[3][3];
        for (int a = 0; a < 4; a++)
            for (int i = 0; i < 3; i++)
                for (int j = 0; j < 3; j++)
                    J[i][j] += dN[a][j] * nodes[a][i];
        return J;
    }

    /** Tetrahedron volume = |det(J)| / 6. */
    public static double tetVolume(double[][] nodes) {
        double[][] J = jacobian(nodes);
        return Math.abs(Hex8Utils.determinant3(J)) / 6.0;
    }
}
