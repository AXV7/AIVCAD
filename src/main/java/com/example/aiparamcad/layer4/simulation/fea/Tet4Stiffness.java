package com.example.aiparamcad.layer4.simulation.fea;

/**
 * TET4 (4-node linear tetrahedron) stiffness matrix and stress recovery.
 *
 * Linear tet: constant B-matrix, single integration point (1/4, 1/4, 1/4).
 * Stiffness: ke = B^T·D·B · vol  (exact with single-point quadrature).
 */
public final class Tet4Stiffness {

    private Tet4Stiffness() {}

    /** Compute 12×12 element stiffness matrix for a TET4 element. */
    public static double[][] stiffness(double[][] nodes, double E, double nu) {
        double[][] ke = new double[12][12];
        double[][] D = Hex8Utils.constitutiveMatrix(E, nu);

        double[][] dN = Tet4Utils.shapeDerivatives();
        double[][] J = Tet4Utils.jacobian(nodes);
        double detJ = Hex8Utils.determinant3(J);
        double[][] invJ = Hex8Utils.inverse3(J, detJ);
        double[][] dNPhys = Hex8Utils.physicalDerivatives(dN, invJ); // 4×3

        double vol = Math.abs(detJ) / 6.0;

        // ke = B^T·D·B · vol, where B is the standard 6×12 strain-displacement matrix
        for (int a = 0; a < 4; a++) {
            double bx = dNPhys[a][0], by = dNPhys[a][1], bz = dNPhys[a][2];
            for (int b = 0; b < 4; b++) {
                double cx = dNPhys[b][0], cy = dNPhys[b][1], cz = dNPhys[b][2];
                for (int r = 0; r < 3; r++) {
                    for (int c = 0; c < 3; c++) {
                        double sum = 0;
                        for (int k = 0; k < 6; k++)
                            sum += Hex8Utils.BdotD(bx, by, bz, r, k, D)
                                 * Hex8Utils.Bcol(cx, cy, cz, c, k);
                        ke[a * 3 + r][b * 3 + c] = sum * vol;
                    }
                }
            }
        }
        return ke;
    }

    /** Compute element stress at the single Gauss point. Returns [σxx,σyy,σzz,τxy,τyz,τzx,vm]. */
    public static double[] elementStress(double[][] nodes, double[] uElem, double E, double nu) {
        double[][] D = Hex8Utils.constitutiveMatrix(E, nu);
        double[][] dN = Tet4Utils.shapeDerivatives();
        double[][] J = Tet4Utils.jacobian(nodes);
        double detJ = Hex8Utils.determinant3(J);
        double[][] invJ = Hex8Utils.inverse3(J, detJ);
        double[][] dNPhys = Hex8Utils.physicalDerivatives(dN, invJ);

        double[] strain = new double[6];
        for (int a = 0; a < 4; a++) {
            double dNx = dNPhys[a][0], dNy = dNPhys[a][1], dNz = dNPhys[a][2];
            double ux = uElem[a * 3], uy = uElem[a * 3 + 1], uz = uElem[a * 3 + 2];
            strain[0] += dNx * ux;
            strain[1] += dNy * uy;
            strain[2] += dNz * uz;
            strain[3] += dNz * uy + dNy * uz;
            strain[4] += dNz * ux + dNx * uz;
            strain[5] += dNy * ux + dNx * uy;
        }

        double[] sigma = new double[7];
        for (int i = 0; i < 6; i++)
            for (int j = 0; j < 6; j++)
                sigma[i] += D[i][j] * strain[j];
        sigma[6] = Hex8Utils.vonMises(sigma);
        return sigma;
    }

    /** Extrapolate element stress to corner nodes (constant per element for TET4). */
    public static double[] nodalVonMises(double[] elemStress) {
        double vm = elemStress[6];
        return new double[]{vm, vm, vm, vm};
    }
}
