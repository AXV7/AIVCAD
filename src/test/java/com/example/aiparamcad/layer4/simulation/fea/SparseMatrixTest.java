package com.example.aiparamcad.layer4.simulation.fea;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

class SparseMatrixTest {

    @Test
    void addAndGet() {
        SparseMatrix m = new SparseMatrix(5);
        m.add(1, 2, 3.0);
        m.add(1, 2, 2.0); // duplicate
        assertThat(m.get(1, 2)).isCloseTo(5.0, within(1e-12));
        assertThat(m.get(0, 0)).isCloseTo(0.0, within(1e-12));
    }

    @Test
    void addZeroValueIgnored() {
        SparseMatrix m = new SparseMatrix(5);
        m.add(1, 2, 1e-40); // below threshold
        assertThat(m.get(1, 2)).isCloseTo(0.0, within(1e-12));
    }

    @Test
    void setOverwrites() {
        SparseMatrix m = new SparseMatrix(5);
        m.set(1, 2, 3.0);
        m.set(1, 2, 7.0);
        assertThat(m.get(1, 2)).isCloseTo(7.0, within(1e-12));
    }

    @Test
    void toCSRProducesCorrectMultiply() {
        SparseMatrix m = new SparseMatrix(3);
        m.set(0, 0, 1.0); m.set(0, 2, 2.0);
        m.set(1, 1, 3.0);
        m.set(2, 0, 4.0); m.set(2, 2, 5.0);
        SparseMatrix.CSR csr = m.toCSR();

        double[] x = {1, 2, 3};
        double[] y = csr.mul(x);
        assertThat(y[0]).isCloseTo(1*1 + 0*2 + 2*3, within(1e-12)); // 7
        assertThat(y[1]).isCloseTo(0*1 + 3*2 + 0*3, within(1e-12)); // 6
        assertThat(y[2]).isCloseTo(4*1 + 0*2 + 5*3, within(1e-12)); // 19
    }

    @Test
    void csrDiagonal() {
        SparseMatrix m = new SparseMatrix(3);
        m.set(0, 0, 1.0); m.set(0, 2, 2.0);
        m.set(1, 1, 3.0);
        m.set(2, 0, 4.0); m.set(2, 2, 5.0);
        SparseMatrix.CSR csr = m.toCSR();

        assertThat(csr.diag(0)).isCloseTo(1.0, within(1e-12));
        assertThat(csr.diag(1)).isCloseTo(3.0, within(1e-12));
        assertThat(csr.diag(2)).isCloseTo(5.0, within(1e-12));
    }

    @Test
    void csrForwardSubstitution() {
        // L = [2 0 0; 1 3 0; 2 1 4]
        SparseMatrix L = new SparseMatrix(3);
        L.set(0, 0, 2.0);
        L.set(1, 0, 1.0); L.set(1, 1, 3.0);
        L.set(2, 0, 2.0); L.set(2, 1, 1.0); L.set(2, 2, 4.0);
        SparseMatrix.CSR Lcsr = L.toCSR();

        double[] b = {4, 5, 15};
        double[] x = Lcsr.forwardSub(b);
        // 2*x0 = 4 → x0=2
        // 1*2 + 3*x1 = 5 → x1=1
        // 2*2 + 1*1 + 4*x2 = 15 → x2=(15-5)/4=2.5
        assertThat(x[0]).isCloseTo(2.0, within(1e-10));
        assertThat(x[1]).isCloseTo(1.0, within(1e-10));
        assertThat(x[2]).isCloseTo(2.5, within(1e-10));
    }

    @Test
    void csrBackSubstitution() {
        // U = L^T, where L is from forward sub test
        SparseMatrix U = new SparseMatrix(3);
        U.set(0, 0, 2.0); U.set(0, 1, 1.0); U.set(0, 2, 2.0);
        U.set(1, 1, 3.0); U.set(1, 2, 1.0);
        U.set(2, 2, 4.0);
        SparseMatrix.CSR Ucsr = U.toCSR();

        double[] b = {4, 5, 15};
        double[] x = Ucsr.backSub(b);
        // 4*x2 = 15 → x2=3.75
        // 3*x1 + 1*3.75 = 5 → x1≈0.4167
        // 2*x0 + 1*x1 + 2*x2 = 4 → x0≈-1.7083
        assertThat(x[2]).isCloseTo(3.75, within(1e-8));
        assertThat(x[1]).isCloseTo(0.4166666667, within(1e-4));
        assertThat(x[0]).isCloseTo(-1.958333333, within(1e-4));
    }

    @Test
    void cooBuilderParallelAssembly() {
        int n = 100;
        SparseMatrix.COOBuilder coo = new SparseMatrix.COOBuilder(n);
        // Simulate parallel assembly: many threads adding to same coo
        java.util.stream.IntStream.range(0, n).parallel().forEach(i -> {
            coo.add(i, i, 1.0);
            if (i > 0) coo.add(i, i - 1, -0.5);
            if (i < n - 1) coo.add(i, i + 1, -0.5);
        });
        SparseMatrix.CSR csr = coo.toCSR();

        // Check tridiagonal structure
        for (int i = 0; i < n; i++) {
            assertThat(csr.diag(i)).isCloseTo(1.0, within(1e-12));
        }
        // Verify sparsity pattern: at most 3 non-zeros per row
        for (int i = 0; i < n; i++) {
            int nnz = csr.rowPtr()[i + 1] - csr.rowPtr()[i];
            assertThat(nnz).isLessThanOrEqualTo(3);
        }
    }

    @Test
    void cooBuilderMergesDuplicates() {
        SparseMatrix.COOBuilder coo = new SparseMatrix.COOBuilder(3);
        coo.add(1, 1, 1.0);
        coo.add(1, 1, 2.0);
        coo.add(1, 1, 3.0);
        SparseMatrix.CSR csr = coo.toCSR();
        assertThat(csr.diag(1)).isCloseTo(6.0, within(1e-12));
        // Only one entry per unique (i,j) after merge
        assertThat(csr.rowPtr()[2] - csr.rowPtr()[1]).isEqualTo(1);
    }
}
