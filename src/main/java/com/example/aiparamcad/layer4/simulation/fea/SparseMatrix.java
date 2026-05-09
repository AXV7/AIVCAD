package com.example.aiparamcad.layer4.simulation.fea;

import java.util.*;

/**
 * Sparse matrix in DOK (dictionary of keys) format for efficient FEM assembly.
 * Converts to CSR arrays for the solver.
 */
public class SparseMatrix {

    private final Map<Integer, Map<Integer, Double>> rows = new HashMap<>();
    private final int size;

    public SparseMatrix(int size) {
        this.size = size;
    }

    public int size() { return size; }

    public void add(int i, int j, double val) {
        if (Math.abs(val) < 1e-30) return;
        rows.computeIfAbsent(i, k -> new HashMap<>()).merge(j, val, Double::sum);
    }

    public void set(int i, int j, double val) {
        rows.computeIfAbsent(i, k -> new HashMap<>()).put(j, val);
    }

    public double get(int i, int j) {
        Map<Integer, Double> row = rows.get(i);
        return row != null ? row.getOrDefault(j, 0.0) : 0.0;
    }

    /** Access underlying DOK data for direct iteration. */
    public Map<Integer, Map<Integer, Double>> getData() {
        return rows;
    }

    /** Convert to CSR format for efficient SpMV (sparse matrix-vector multiply). */
    public CSR toCSR() {
        List<Double> vals = new ArrayList<>();
        List<Integer> cols = new ArrayList<>();
        int[] rowPtr = new int[size + 1];

        for (int i = 0; i < size; i++) {
            rowPtr[i] = vals.size();
            Map<Integer, Double> row = rows.get(i);
            if (row != null) {
                // Sort by column for cache-friendly access
                List<Map.Entry<Integer, Double>> sorted = new ArrayList<>(row.entrySet());
                sorted.sort(Map.Entry.comparingByKey());
                for (var e : sorted) {
                    vals.add(e.getValue());
                    cols.add(e.getKey());
                }
            }
        }
        rowPtr[size] = vals.size();

        double[] va = new double[vals.size()];
        int[]    co = new int[vals.size()];
        for (int i = 0; i < vals.size(); i++) {
            va[i] = vals.get(i);
            co[i] = cols.get(i);
        }
        return new CSR(va, co, rowPtr, size);
    }

    /**
     * Thread-safe COO (Coordinate) accumulation buffer for parallel assembly.
     * Collects (i,j,val) triplets, then merges duplicates into CSR.
     */
    public static class COOBuilder {
        private final int size;
        private final List<Double> vals = new ArrayList<>();
        private final List<Integer> rows = new ArrayList<>();
        private final List<Integer> cols = new ArrayList<>();

        public COOBuilder(int size) { this.size = size; }

        public synchronized void add(int i, int j, double val) {
            if (Math.abs(val) < 1e-30) return;
            vals.add(val);
            rows.add(i);
            cols.add(j);
        }

        public CSR toCSR() {
            int nnz = vals.size();
            int[] counts = new int[size];
            for (int r : rows) counts[r]++;

            int[] rowPtr = new int[size + 1];
            for (int i = 0; i < size; i++) rowPtr[i + 1] = rowPtr[i] + counts[i];

            double[] va = new double[nnz];
            int[] co = new int[nnz];
            int[] pos = new int[size];
            System.arraycopy(rowPtr, 0, pos, 0, size);

            for (int k = 0; k < nnz; k++) {
                int r = rows.get(k);
                int p = pos[r]++;
                va[p] = vals.get(k);
                co[p] = cols.get(k);
            }

            // Sort each row by column and merge duplicates
            double[] mergedV = new double[nnz];
            int[] mergedC = new int[nnz];
            int[] mergedRp = new int[size + 1];
            int write = 0;
            for (int i = 0; i < size; i++) {
                mergedRp[i] = write;
                int start = rowPtr[i], end = rowPtr[i + 1];
                if (start == end) continue;

                // Insertion sort by column
                for (int a = start; a < end; a++) {
                    double v = va[a];
                    int c = co[a];
                    int b = a - 1;
                    while (b >= start && co[b] > c) {
                        va[b + 1] = va[b]; co[b + 1] = co[b]; b--;
                    }
                    va[b + 1] = v; co[b + 1] = c;
                }

                // Merge duplicates
                int rd = start;
                while (rd < end) {
                    double sum = va[rd];
                    int c = co[rd];
                    int nr = rd + 1;
                    while (nr < end && co[nr] == c) { sum += va[nr]; nr++; }
                    mergedV[write] = sum;
                    mergedC[write] = c;
                    write++;
                    rd = nr;
                }
            }
            mergedRp[size] = write;

            double[] fVals = java.util.Arrays.copyOf(mergedV, write);
            int[] fCols = java.util.Arrays.copyOf(mergedC, write);
            return new CSR(fVals, fCols, mergedRp, size);
        }
    }

    /** Simple CSR representation for matrix-vector multiply. */
    public record CSR(double[] values, int[] columns, int[] rowPtr, int size) {
        /** y = A * x */
        public double[] mul(double[] x) {
            double[] y = new double[size];
            for (int i = 0; i < size; i++) {
                double sum = 0;
                for (int k = rowPtr[i]; k < rowPtr[i + 1]; k++) {
                    sum += values[k] * x[columns[k]];
                }
                y[i] = sum;
            }
            return y;
        }

        /** Diagonal entry at row i */
        public double diag(int i) {
            for (int k = rowPtr[i]; k < rowPtr[i + 1]; k++) {
                if (columns[k] == i) return values[k];
            }
            return 0;
        }

        /** Lower-triangular solve: L * x = b (forward substitution).
         *  L is stored in CSR with diagonal on the diagonal. */
        public double[] forwardSub(double[] b) {
            double[] x = new double[size];
            for (int i = 0; i < size; i++) {
                double sum = b[i];
                for (int k = rowPtr[i]; k < rowPtr[i + 1]; k++) {
                    int j = columns[k];
                    if (j >= i) break;
                    sum -= values[k] * x[j];
                }
                x[i] = sum / diag(i);
            }
            return x;
        }

        /** Upper-triangular solve: U * x = b, where U = L^T.
         *  U is stored with the same sparsity pattern (diagonal on diagonal). */
        public double[] backSub(double[] b) {
            double[] x = new double[size];
            for (int i = size - 1; i >= 0; i--) {
                double sum = b[i];
                for (int k = rowPtr[i]; k < rowPtr[i + 1]; k++) {
                    int j = columns[k];
                    if (j <= i) continue;
                    sum -= values[k] * x[j];
                }
                x[i] = sum / diag(i);
            }
            return x;
        }
    }
}
