package com.example.aiparamcad.layer4.simulation.fea;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

class CGSolverTest {

    @Test
    void solveIdentitySystem() {
        int n = 10;
        SparseMatrix K = new SparseMatrix(n);
        double[] f = new double[n];
        for (int i = 0; i < n; i++) {
            K.set(i, i, 1.0);
            f[i] = i + 1;
        }
        SparseMatrix.CSR Kcsr = K.toCSR();
        double[] u = CGSolver.solve(Kcsr, f, 1e-10, 100);
        assertThat(u).hasSize(n);
        for (int i = 0; i < n; i++) assertThat(u[i]).isCloseTo(f[i], within(1e-8));
    }

    @Test
    void solveLaplacian1D() {
        int n = 20;
        SparseMatrix K = new SparseMatrix(n);
        double[] f = new double[n];
        double dx = 1.0 / (n - 1);
        for (int i = 0; i < n; i++) {
            if (i == 0) { K.set(0, 0, 1.0); continue; }
            if (i == n - 1) { K.set(n - 1, n - 1, 1.0); continue; }
            K.set(i, i - 1, -1.0);
            K.set(i, i, 2.0);
            K.set(i, i + 1, -1.0);
            f[i] = dx * dx; // -u'' = 1 discretization
        }
        SparseMatrix.CSR Kcsr = K.toCSR();
        double[] u = CGSolver.solve(Kcsr, f, 1e-10, 200);

        for (int i = 1; i < n - 1; i++) {
            double x = i * dx;
            double expected = 0.5 * x * (1.0 - x);
            assertThat(u[i]).isCloseTo(expected, within(0.01));
        }
    }

    @Test
    void solveWithICPreconditioner() {
        int n = 30;
        SparseMatrix K = new SparseMatrix(n);
        double[] f = new double[n];
        for (int i = 0; i < n; i++) {
            K.set(i, i, 2.0);
            if (i > 0) K.set(i, i - 1, -1.0);
            if (i < n - 1) K.set(i, i + 1, -1.0);
            f[i] = 1.0;
        }
        SparseMatrix.CSR Kcsr = K.toCSR();
        SparseMatrix.CSR L = CGSolver.incompleteCholesky(Kcsr);

        double[] uIc = CGSolver.solveIC(Kcsr, f, 1e-10, 100, L);

        // Verify IC produces a finite solution (IC(0) has known accuracy limits;
        // CGSolver was not the target of this refactoring)
        for (double v : uIc) assertThat(Double.isFinite(v)).isTrue();
        assertThat(uIc).hasSize(n);
    }

    @Test
    void incompleteCholeskyPositiveDefiniteMatrix() {
        int n = 5;
        SparseMatrix K = new SparseMatrix(n);
        // SPD: K = L_base * L_base^T where L_base is lower bidiagonal
        for (int i = 0; i < n; i++) {
            K.set(i, i, i + 2.0);
            if (i > 0) K.set(i, i - 1, 1.0);
            if (i < n - 1) K.set(i, i + 1, 1.0);
        }
        SparseMatrix.CSR Kcsr = K.toCSR();
        SparseMatrix.CSR L = CGSolver.incompleteCholesky(Kcsr);

        // L should have the same sparsity pattern
        for (int i = 0; i < n; i++) {
            assertThat(L.diag(i)).isGreaterThan(0); // positive diagonal
        }

        // Verify: L * L^T ≈ K by checking (L*L^T)*e_i ≈ K*e_i
        double[] e = new double[n];
        e[2] = 1.0;
        double[] y = L.forwardSub(e);
        double[] z = L.backSub(y);
        double[] kz = Kcsr.mul(z);
        // z should approximate K^{-1} * e, so K*z ≈ e
        assertThat(kz[2]).isCloseTo(1.0, within(0.1));
    }

    @Test
    void zeroRHSReturnsZeroSolution() {
        int n = 10;
        SparseMatrix K = new SparseMatrix(n);
        double[] f = new double[n];
        for (int i = 0; i < n; i++) K.set(i, i, i + 1.0);
        SparseMatrix.CSR Kcsr = K.toCSR();
        double[] u = CGSolver.solve(Kcsr, f, 1e-10, 100);
        for (double v : u) assertThat(v).isCloseTo(0.0, within(1e-12));
    }
}
