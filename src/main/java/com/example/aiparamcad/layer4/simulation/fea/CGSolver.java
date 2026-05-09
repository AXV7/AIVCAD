package com.example.aiparamcad.layer4.simulation.fea;

/**
 * Preconditioned conjugate gradient solver for K·u = f.
 * Supports Jacobi (diagonal) and Incomplete Cholesky IC(0) preconditioners.
 */
public final class CGSolver {

    private CGSolver() {}

    /** Solve K·u = f using Jacobi (diagonal) preconditioner. */
    public static double[] solve(SparseMatrix.CSR K, double[] f, double tol, int maxIter) {
        return solveWithPrecond(K, f, tol, maxIter, null);
    }

    /** Solve K·u = f with user-provided IC factorization as preconditioner. */
    public static double[] solveIC(SparseMatrix.CSR K, double[] f, double tol, int maxIter,
                                    SparseMatrix.CSR L) {
        return solveWithPrecond(K, f, tol, maxIter, L);
    }

    private static double[] solveWithPrecond(SparseMatrix.CSR K, double[] f, double tol, int maxIter,
                                              SparseMatrix.CSR L) {
        int n = K.size();
        double[] u = new double[n];
        double[] r = f.clone();
        double[] z = new double[n];
        double[] p = new double[n];

        applyPreconditioner(K, r, z, L);
        System.arraycopy(z, 0, p, 0, n);

        double rzOld = dot(r, z);
        double rhsNorm = Math.sqrt(dot(f, f));
        if (rhsNorm < 1e-30) return u;

        for (int iter = 0; iter < maxIter; iter++) {
            double[] Ap = K.mul(p);
            double pAp = dot(p, Ap);
            if (Math.abs(pAp) < 1e-30) break;

            double alpha = rzOld / pAp;
            for (int i = 0; i < n; i++) u[i] += alpha * p[i];
            for (int i = 0; i < n; i++) r[i] -= alpha * Ap[i];

            double rNorm = Math.sqrt(dot(r, r));
            if (rNorm / rhsNorm < tol) break;

            applyPreconditioner(K, r, z, L);

            double rzNew = dot(r, z);
            double beta = rzNew / rzOld;
            for (int i = 0; i < n; i++) p[i] = z[i] + beta * p[i];
            rzOld = rzNew;
        }
        return u;
    }

    private static void applyPreconditioner(SparseMatrix.CSR K, double[] r, double[] z,
                                            SparseMatrix.CSR L) {
        if (L != null) {
            // IC(0): M = L * L^T, solve M * z = r via L * y = r, L^T * z = y
            double[] y = L.forwardSub(r);
            double[] zz = L.backSub(y);
            System.arraycopy(zz, 0, z, 0, zz.length);
        } else {
            // Jacobi: M = diag(K)
            for (int i = 0; i < r.length; i++) {
                double d = K.diag(i);
                z[i] = (Math.abs(d) > 1e-30) ? r[i] / d : r[i];
            }
        }
    }

    /**
     * Incomplete Cholesky factorization IC(0) for SPD matrices.
     * Produces lower-triangular L such that A ≈ L * L^T.
     * IC(0) keeps the same sparsity pattern as the lower triangle of A.
     * For singular systems (zero pivots), falls back to adding a small shift.
     */
    public static SparseMatrix.CSR incompleteCholesky(SparseMatrix.CSR A) {
        int n = A.size();
        SparseMatrix L = new SparseMatrix(n);

        for (int i = 0; i < n; i++) {
            for (int k = A.rowPtr()[i]; k < A.rowPtr()[i + 1]; k++) {
                int j = A.columns()[k];
                if (j > i) break;

                double sum = A.values()[k];
                int ka = A.rowPtr()[i];
                int kb = A.rowPtr()[j];
                while (ka < k && kb < A.rowPtr()[j + 1]) {
                    int ja = A.columns()[ka];
                    int jb = A.columns()[kb];
                    if (ja < jb) { ka++; }
                    else if (ja > jb) { kb++; }
                    else {
                        if (ja < j) {
                            sum -= L.get(i, ja) * L.get(j, jb);
                        }
                        ka++; kb++;
                    }
                }

                if (i == j) {
                    if (sum <= 0) sum = Math.abs(sum) + 1e-10;
                    L.set(i, i, Math.sqrt(sum));
                } else {
                    L.set(i, j, sum / L.get(j, j));
                    L.set(j, i, 0);
                }
            }
        }
        return L.toCSR();
    }

    private static double dot(double[] a, double[] b) {
        double sum = 0;
        for (int i = 0; i < a.length; i++) sum += a[i] * b[i];
        return sum;
    }
}
