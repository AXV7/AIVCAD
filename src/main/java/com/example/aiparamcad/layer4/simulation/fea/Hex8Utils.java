package com.example.aiparamcad.layer4.simulation.fea;

import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer4.simulation.mesh.Node;

import java.util.List;
import java.util.Set;

/**
 * Shared HEX8 element utilities — shape functions, Gauss quadrature, matrix ops,
 * face geometry estimation. Single source of truth for element-level math.
 */
public final class Hex8Utils {

    private Hex8Utils() {}

    /** Natural coordinates (±1) for the 8 corner nodes */
    public static final double[][] NODE_XI = {
            {-1, -1, -1}, { 1, -1, -1}, { 1,  1, -1}, {-1,  1, -1},
            {-1, -1,  1}, { 1, -1,  1}, { 1,  1,  1}, {-1,  1,  1}
    };

    /** 2×2×2 Gauss points: ξ,η,ζ = ±1/√3, weight = 1 */
    public static final double GP = 1.0 / Math.sqrt(3.0);
    public static final double[][] GAUSS_POINTS = {
            {-GP, -GP, -GP}, { GP, -GP, -GP}, { GP,  GP, -GP}, {-GP,  GP, -GP},
            {-GP, -GP,  GP}, { GP, -GP,  GP}, { GP,  GP,  GP}, {-GP,  GP,  GP}
    };
    public static final int NUM_GP = 8;

    /** Hourglass base vectors for Flanagan-Belytschko stabilization */
    public static final double[][] HG = {
            { 1, -1,  1, -1,  1, -1,  1, -1},
            { 1,  1, -1, -1, -1, -1,  1,  1},
            { 1, -1, -1,  1, -1,  1,  1, -1},
            {-1,  1, -1,  1,  1, -1,  1, -1}
    };

    // ── Shape functions ──

    public static double[][] shapeDerivatives(double xi, double eta, double zeta) {
        double[][] dN = new double[8][3];
        for (int i = 0; i < 8; i++) {
            double a = NODE_XI[i][0], b = NODE_XI[i][1], c = NODE_XI[i][2];
            dN[i][0] = 0.125 * a * (1 + b * eta) * (1 + c * zeta);
            dN[i][1] = 0.125 * b * (1 + a * xi)  * (1 + c * zeta);
            dN[i][2] = 0.125 * c * (1 + a * xi)  * (1 + b * eta);
        }
        return dN;
    }

    public static double[] shapeValues(double xi, double eta, double zeta) {
        double[] N = new double[8];
        for (int i = 0; i < 8; i++) {
            N[i] = 0.125 * (1 + NODE_XI[i][0] * xi)
                    * (1 + NODE_XI[i][1] * eta)
                    * (1 + NODE_XI[i][2] * zeta);
        }
        return N;
    }

    // ── 3×3 matrix helpers ──

    public static double determinant3(double[][] m) {
        return m[0][0] * (m[1][1] * m[2][2] - m[1][2] * m[2][1])
             - m[0][1] * (m[1][0] * m[2][2] - m[1][2] * m[2][0])
             + m[0][2] * (m[1][0] * m[2][1] - m[1][1] * m[2][0]);
    }

    public static double[][] inverse3(double[][] m, double det) {
        double invDet = 1.0 / det;
        double[][] inv = new double[3][3];
        inv[0][0] = (m[1][1] * m[2][2] - m[1][2] * m[2][1]) * invDet;
        inv[0][1] = (m[0][2] * m[2][1] - m[0][1] * m[2][2]) * invDet;
        inv[0][2] = (m[0][1] * m[1][2] - m[0][2] * m[1][1]) * invDet;
        inv[1][0] = (m[1][2] * m[2][0] - m[1][0] * m[2][2]) * invDet;
        inv[1][1] = (m[0][0] * m[2][2] - m[0][2] * m[2][0]) * invDet;
        inv[1][2] = (m[0][2] * m[1][0] - m[0][0] * m[1][2]) * invDet;
        inv[2][0] = (m[1][0] * m[2][1] - m[1][1] * m[2][0]) * invDet;
        inv[2][1] = (m[0][1] * m[2][0] - m[0][0] * m[2][1]) * invDet;
        inv[2][2] = (m[0][0] * m[1][1] - m[0][1] * m[1][0]) * invDet;
        return inv;
    }

    // ── Jacobian / physical derivatives ──

    /** J_ij = Σ_a dN[a][j] * nodes[a][i] */
    public static double[][] jacobian(double[][] dN, double[][] nodes) {
        double[][] J = new double[3][3];
        for (int a = 0; a < 8; a++)
            for (int i = 0; i < 3; i++)
                for (int j = 0; j < 3; j++)
                    J[i][j] += dN[a][j] * nodes[a][i];
        return J;
    }

    /** dNPhys[a][i] = Σ_j invJ[i][j] * dN[a][j] */
    public static double[][] physicalDerivatives(double[][] dN, double[][] invJ) {
        int nNodes = dN.length;
        double[][] dNPhys = new double[nNodes][3];
        for (int a = 0; a < nNodes; a++)
            for (int i = 0; i < 3; i++)
                for (int j = 0; j < 3; j++)
                    dNPhys[a][i] += invJ[i][j] * dN[a][j];
        return dNPhys;
    }

    /** Isotropic linear-elastic constitutive matrix (6×6) */
    public static double[][] constitutiveMatrix(double E, double nu) {
        double f = E / ((1 + nu) * (1 - 2 * nu));
        double G = E / (2 * (1 + nu));
        return new double[][]{
                {f * (1 - nu), f * nu,       f * nu,       0, 0, 0},
                {f * nu,       f * (1 - nu), f * nu,       0, 0, 0},
                {f * nu,       f * nu,       f * (1 - nu), 0, 0, 0},
                {0, 0, 0, G, 0, 0},
                {0, 0, 0, 0, G, 0},
                {0, 0, 0, 0, 0, G}
        };
    }

    /** Von Mises stress from {sxx, syy, szz, txy, tyz, tzx} */
    public static double vonMises(double[] s) {
        double sxx = s[0], syy = s[1], szz = s[2];
        double txy = s[3], tyz = s[4], tzx = s[5];
        double dev = 0.5 * ((sxx - syy) * (sxx - syy)
                + (syy - szz) * (syy - szz)
                + (szz - sxx) * (szz - sxx))
                + 3 * (txy * txy + tyz * tyz + tzx * tzx);
        return Math.sqrt(Math.max(dev, 0));
    }

    /** Hex element volume via |det(J)| at element center × 8 */
    public static double hexVolume(double[][] nodes) {
        double[][] dN0 = shapeDerivatives(0, 0, 0);
        double[][] J0 = jacobian(dN0, nodes);
        return Math.abs(determinant3(J0)) * 8;
    }

    // ── Face geometry estimation ──

    /** Estimate surface area of a boundary node patch via centroid triangulation. */
    public static double estimateFaceArea(List<Node> faceNodes) {
        if (faceNodes.size() < 3) return 1.0;
        double cx = 0, cy = 0, cz = 0;
        for (Node n : faceNodes) { cx += n.x; cy += n.y; cz += n.z; }
        cx /= faceNodes.size(); cy /= faceNodes.size(); cz /= faceNodes.size();
        double area = 0;
        for (int i = 0; i < faceNodes.size(); i++) {
            int j = (i + 1) % faceNodes.size();
            Node a = faceNodes.get(i), b = faceNodes.get(j);
            double ax = a.x - cx, ay = a.y - cy, az = a.z - cz;
            double bx = b.x - cx, by = b.y - cy, bz = b.z - cz;
            double cxCross = ay * bz - az * by;
            double cyCross = az * bx - ax * bz;
            double czCross = ax * by - ay * bx;
            area += 0.5 * Math.sqrt(cxCross * cxCross + cyCross * cyCross + czCross * czCross);
        }
        return Math.max(area, 1e-6);
    }

    // ── B-matrix helpers (shared between HEX8 and TET4 stiffness) ──

    /** B^T·D contribution for row r of the B-matrix, column k of the D matrix. */
    public static double BdotD(double dNx, double dNy, double dNz, int r, int k, double[][] D) {
        return switch (r) {
            case 0 -> D[0][k] * dNx + D[4][k] * dNz + D[5][k] * dNy;
            case 1 -> D[1][k] * dNy + D[3][k] * dNz + D[5][k] * dNx;
            case 2 -> D[2][k] * dNz + D[3][k] * dNy + D[4][k] * dNx;
            default -> 0;
        };
    }

    /** B-matrix column multiplier for column c, Voigt index j. */
    public static double Bcol(double dMx, double dMy, double dMz, int c, int j) {
        return switch (j) {
            case 0 -> (c == 0) ? dMx : 0;
            case 1 -> (c == 1) ? dMy : 0;
            case 2 -> (c == 2) ? dMz : 0;
            case 3 -> (c == 1) ? dMz : ((c == 2) ? dMy : 0);
            case 4 -> (c == 0) ? dMz : ((c == 2) ? dMx : 0);
            case 5 -> (c == 0) ? dMy : ((c == 1) ? dMx : 0);
            default -> 0;
        };
    }

    /** Estimate outward normal of a boundary node patch. */
    public static Vec3 estimateFaceNormal(List<Node> faceNodes) {
        if (faceNodes.size() < 3) return Vec3.UNIT_Z;
        double cx = 0, cy = 0, cz = 0;
        for (Node n : faceNodes) { cx += n.x; cy += n.y; cz += n.z; }
        cx /= faceNodes.size(); cy /= faceNodes.size(); cz /= faceNodes.size();
        double nx = 0, ny = 0, nz = 0;
        for (int i = 0; i < faceNodes.size(); i++) {
            int j = (i + 1) % faceNodes.size();
            Node a = faceNodes.get(i), b = faceNodes.get(j);
            double ax = a.x - cx, ay = a.y - cy, az = a.z - cz;
            double bx = b.x - cx, by = b.y - cy, bz = b.z - cz;
            nx += ay * bz - az * by;
            ny += az * bx - ax * bz;
            nz += ax * by - ay * bx;
        }
        double len = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1e-12) return Vec3.UNIT_Z;
        return new Vec3(nx / len, ny / len, nz / len);
    }
}
