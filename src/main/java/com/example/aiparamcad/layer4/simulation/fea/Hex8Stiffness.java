package com.example.aiparamcad.layer4.simulation.fea;

import java.util.List;

/**
 * HEX8 (8-node hexahedral) element formulation for linear elastic FEA.
 *
 * Trilinear shape functions, 2×2×2 Gauss quadrature (8 integration points),
 * isotropic linear-elastic constitutive model.
 *
 * Utility constants and math are delegated to {@link Hex8Utils}.
 */
public final class Hex8Stiffness {

    private Hex8Stiffness() {}

    private static final double HG_STAB_FACTOR = 0.10;

    /** Compute the 24×24 element stiffness matrix for a HEX8 element. */
    public static double[][] stiffness(double[][] nodes, double E, double nu) {
        return stiffnessReduced(nodes, E, nu);
    }

    /** Reduced integration (1 Gauss point) with Flanagan-Belytschko hourglass control. */
    public static double[][] stiffnessReduced(double[][] nodes, double E, double nu) {
        double[][] ke = new double[24][24];
        double[][] D = Hex8Utils.constitutiveMatrix(E, nu);

        double[][] dN0 = Hex8Utils.shapeDerivatives(0, 0, 0);
        double[][] J0 = Hex8Utils.jacobian(dN0, nodes);
        double detJ0 = Hex8Utils.determinant3(J0);
        double[][] invJ0 = Hex8Utils.inverse3(J0, detJ0);
        double[][] dNPhys = Hex8Utils.physicalDerivatives(dN0, invJ0);

        double w0 = detJ0 * 8.0;

        for (int a = 0; a < 8; a++) {
            double dNx = dNPhys[a][0], dNy = dNPhys[a][1], dNz = dNPhys[a][2];
            for (int b = 0; b < 8; b++) {
                double dMx = dNPhys[b][0], dMy = dNPhys[b][1], dMz = dNPhys[b][2];
                for (int r = 0; r < 3; r++) {
                    for (int c = 0; c < 3; c++) {
                        double sum = 0;
                        for (int k = 0; k < 6; k++)
                            sum += Hex8Utils.BdotD(dNx, dNy, dNz, r, k, D) * Hex8Utils.Bcol(dMx, dMy, dMz, c, k);
                        ke[a * 3 + r][b * 3 + c] += sum * w0;
                    }
                }
            }
        }

        // Hourglass stabilization
        double G = E / (2 * (1 + nu));
        double V = Math.abs(detJ0) * 8.0;
        double stabK = HG_STAB_FACTOR * G * V;

        for (int h = 0; h < 4; h++) {
            double[] q = new double[3];
            for (int a = 0; a < 8; a++)
                for (int i = 0; i < 3; i++)
                    q[i] += Hex8Utils.HG[h][a] * nodes[a][i];

            for (int a = 0; a < 8; a++) {
                for (int b = 0; b < 8; b++) {
                    double h_ab = Hex8Utils.HG[h][a] * Hex8Utils.HG[h][b];
                    for (int i = 0; i < 3; i++) {
                        ke[a * 3 + i][b * 3 + i] += stabK * h_ab;
                    }
                }
            }
        }

        return ke;
    }

    /** Full integration (2×2×2 Gauss) — prone to shear locking for bending. */
    public static double[][] stiffnessFull(double[][] nodes, double E, double nu) {
        double[][] ke = new double[24][24];
        double[][] D = Hex8Utils.constitutiveMatrix(E, nu);

        for (int gp = 0; gp < Hex8Utils.NUM_GP; gp++) {
            double xi   = Hex8Utils.GAUSS_POINTS[gp][0];
            double eta  = Hex8Utils.GAUSS_POINTS[gp][1];
            double zeta = Hex8Utils.GAUSS_POINTS[gp][2];

            double[][] dN = Hex8Utils.shapeDerivatives(xi, eta, zeta);
            double[][] J = Hex8Utils.jacobian(dN, nodes);
            double detJ = Hex8Utils.determinant3(J);
            double[][] invJ = Hex8Utils.inverse3(J, detJ);
            double[][] dNPhys = Hex8Utils.physicalDerivatives(dN, invJ);

            double w = detJ;

            for (int a = 0; a < 8; a++) {
                double dNx = dNPhys[a][0], dNy = dNPhys[a][1], dNz = dNPhys[a][2];
                for (int b = 0; b < 8; b++) {
                    double dMx = dNPhys[b][0], dMy = dNPhys[b][1], dMz = dNPhys[b][2];
                    for (int r = 0; r < 3; r++) {
                        for (int c = 0; c < 3; c++) {
                            double sum = 0;
                            for (int k = 0; k < 6; k++)
                                sum += Hex8Utils.BdotD(dNx, dNy, dNz, r, k, D) * Hex8Utils.Bcol(dMx, dMy, dMz, c, k);
                            ke[a * 3 + r][b * 3 + c] += sum * w;
                        }
                    }
                }
            }
        }
        return ke;
    }

    /** Compute von Mises stress at all 8 Gauss points for an element. */
    public static double[][] elementStress(double[][] nodes, double[] uElem,
                                           double E, double nu) {
        double[][] D = Hex8Utils.constitutiveMatrix(E, nu);
        double[][] result = new double[Hex8Utils.NUM_GP][7];

        for (int gp = 0; gp < Hex8Utils.NUM_GP; gp++) {
            double xi = Hex8Utils.GAUSS_POINTS[gp][0], eta = Hex8Utils.GAUSS_POINTS[gp][1];
            double zeta = Hex8Utils.GAUSS_POINTS[gp][2];

            double[][] dN = Hex8Utils.shapeDerivatives(xi, eta, zeta);
            double[][] J = Hex8Utils.jacobian(dN, nodes);
            double detJ = Hex8Utils.determinant3(J);
            double[][] invJ = Hex8Utils.inverse3(J, detJ);
            double[][] dNPhys = Hex8Utils.physicalDerivatives(dN, invJ);

            double[] strain = new double[6];
            for (int a = 0; a < 8; a++) {
                double dNx = dNPhys[a][0], dNy = dNPhys[a][1], dNz = dNPhys[a][2];
                double ux = uElem[a * 3], uy = uElem[a * 3 + 1], uz = uElem[a * 3 + 2];
                strain[0] += dNx * ux;
                strain[1] += dNy * uy;
                strain[2] += dNz * uz;
                strain[3] += dNz * uy + dNy * uz;
                strain[4] += dNz * ux + dNx * uz;
                strain[5] += dNy * ux + dNx * uy;
            }

            double[] sigma = new double[6];
            for (int i = 0; i < 6; i++)
                for (int j = 0; j < 6; j++)
                    sigma[i] += D[i][j] * strain[j];

            double vm = Hex8Utils.vonMises(sigma);
            result[gp] = new double[]{sigma[0], sigma[1], sigma[2], sigma[3], sigma[4], sigma[5], vm};
        }
        return result;
    }

    /**
     * Superconvergent Patch Recovery (SPR) for improved nodal stress accuracy.
     */
    public static double[] sprRecover(List<double[][][]> patchGP, double[] nodeXyz) {
        int numGP = 0;
        for (var elem : patchGP) numGP += 8;
        if (numGP < 4) {
            double[] avg = new double[7];
            int count = 0;
            for (var elem : patchGP) {
                double[][] gp = elem[1];
                for (double[] s : gp) {
                    for (int i = 0; i < 7; i++) avg[i] += s[i];
                    count++;
                }
            }
            for (int i = 0; i < 7; i++) avg[i] /= Math.max(count, 1);
            return avg;
        }

        double[] sumB = new double[7];
        double[][] ATA = new double[4][4];
        double[][] ATb = new double[4][7];

        for (var elem : patchGP) {
            double[][] coords = elem[0];
            double[][] gp = elem[1];
            for (int gpIdx = 0; gpIdx < 8; gpIdx++) {
                double x = coords[gpIdx][0];
                double y = coords[gpIdx][1];
                double z = coords[gpIdx][2];
                double[] s = gp[gpIdx];

                ATA[0][0] += 1;
                ATA[0][1] += x;   ATA[0][2] += y;   ATA[0][3] += z;
                ATA[1][1] += x*x;  ATA[1][2] += x*y;  ATA[1][3] += x*z;
                ATA[2][2] += y*y;  ATA[2][3] += y*z;
                ATA[3][3] += z*z;

                for (int k = 0; k < 7; k++) {
                    double v = s[k];
                    ATb[0][k] += v;
                    ATb[1][k] += v * x;
                    ATb[2][k] += v * y;
                    ATb[3][k] += v * z;
                    sumB[k] += v;
                }
            }
        }
        ATA[1][0] = ATA[0][1]; ATA[2][0] = ATA[0][2]; ATA[3][0] = ATA[0][3];
        ATA[2][1] = ATA[1][2]; ATA[3][1] = ATA[1][3];
        ATA[3][2] = ATA[2][3];

        double[][] ATAInv = invert4(ATA);
        double[] result = new double[7];

        double x0 = nodeXyz[0], y0 = nodeXyz[1], z0 = nodeXyz[2];
        if (ATAInv != null) {
            for (int k = 0; k < 7; k++) {
                double c0 = ATAInv[0][0]*ATb[0][k] + ATAInv[0][1]*ATb[1][k] + ATAInv[0][2]*ATb[2][k] + ATAInv[0][3]*ATb[3][k];
                double c1 = ATAInv[1][0]*ATb[0][k] + ATAInv[1][1]*ATb[1][k] + ATAInv[1][2]*ATb[2][k] + ATAInv[1][3]*ATb[3][k];
                double c2 = ATAInv[2][0]*ATb[0][k] + ATAInv[2][1]*ATb[1][k] + ATAInv[2][2]*ATb[2][k] + ATAInv[2][3]*ATb[3][k];
                double c3 = ATAInv[3][0]*ATb[0][k] + ATAInv[3][1]*ATb[1][k] + ATAInv[3][2]*ATb[2][k] + ATAInv[3][3]*ATb[3][k];
                result[k] = c0 + c1 * x0 + c2 * y0 + c3 * z0;
            }
        } else {
            for (int k = 0; k < 7; k++) result[k] = sumB[k] / numGP;
        }
        return result;
    }

    private static double[][] invert4(double[][] A) {
        int n = 4;
        double[][] aug = new double[n][2*n];
        for (int i = 0; i < n; i++) {
            System.arraycopy(A[i], 0, aug[i], 0, n);
            aug[i][n + i] = 1;
        }
        for (int col = 0; col < n; col++) {
            int pivot = col;
            for (int row = col + 1; row < n; row++)
                if (Math.abs(aug[row][col]) > Math.abs(aug[pivot][col])) pivot = row;
            if (Math.abs(aug[pivot][col]) < 1e-15) return null;
            double[] tmp = aug[col]; aug[col] = aug[pivot]; aug[pivot] = tmp;
            double pv = aug[col][col];
            for (int j = 0; j < 2*n; j++) aug[col][j] /= pv;
            for (int row = 0; row < n; row++) {
                if (row == col) continue;
                double f = aug[row][col];
                for (int j = 0; j < 2*n; j++) aug[row][j] -= f * aug[col][j];
            }
        }
        double[][] inv = new double[n][n];
        for (int i = 0; i < n; i++) System.arraycopy(aug[i], n, inv[i], 0, n);
        return inv;
    }

    /** Extrapolate Gauss-point stresses to corner nodes using inverse-distance weighting. */
    public static double[] nodalVonMises(double[][] gpStresses) {
        double sf = Math.sqrt(3.0);
        double[] nodalVM = new double[8];
        for (int n = 0; n < 8; n++) {
            double xi = Hex8Utils.NODE_XI[n][0], eta = Hex8Utils.NODE_XI[n][1];
            double zeta = Hex8Utils.NODE_XI[n][2];
            double sum = 0, wSum = 0;
            for (int gp = 0; gp < Hex8Utils.NUM_GP; gp++) {
                double dxi   = xi   - Hex8Utils.GAUSS_POINTS[gp][0];
                double deta  = eta  - Hex8Utils.GAUSS_POINTS[gp][1];
                double dzeta = zeta - Hex8Utils.GAUSS_POINTS[gp][2];
                double dist = Math.sqrt(dxi * dxi + deta * deta + dzeta * dzeta);
                double w = 1.0 / Math.max(dist, 0.01);
                sum += w * gpStresses[gp][6];
                wSum += w;
            }
            nodalVM[n] = sum / wSum;
        }
        return nodalVM;
    }

}
