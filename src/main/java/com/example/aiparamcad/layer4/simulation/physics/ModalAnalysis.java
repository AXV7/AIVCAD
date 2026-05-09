package com.example.aiparamcad.layer4.simulation.physics;

import com.example.aiparamcad.layer3.modeling.topology.Shell;
import com.example.aiparamcad.layer4.simulation.*;
import com.example.aiparamcad.layer4.simulation.fea.*;
import com.example.aiparamcad.layer4.simulation.mesh.Mesh;
import com.example.aiparamcad.layer4.simulation.mesh.Node;

import java.util.*;

/**
 * Modal analysis via inverse iteration with Gram-Schmidt orthogonalization.
 * Solves generalized eigenvalue problem: K·φ = ω²·M·φ.
 */
public class ModalAnalysis extends PhysicsSolver<ModalResult> {

    @Override
    public PhysicsType getType() { return PhysicsType.MODAL; }

    @Override
    public ModalResult solve(Shell shell, List<LoadCase> loadCases) {
        long t0 = System.currentTimeMillis();
        int nDofs = nNodes * 3;
        int nModes = Math.min(config.numModes, 10);
        double E = material.elasticModulus, nu = material.poissonRatio;

        // Assign DOFs
        for (int i = 0; i < nNodes; i++) {
            Node nd = mesh.nodes.get(i);
            nd.dofIndices[0] = i * 3;
            nd.dofIndices[1] = i * 3 + 1;
            nd.dofIndices[2] = i * 3 + 2;
        }

        // Find fixed nodes
        Set<Integer> fixedNodes = new HashSet<>();
        for (String fb : List.of("bottom", config.fixedFace)) {
            Set<Integer> s = mesh.boundaryNodeSets.get(fb);
            if (s != null) fixedNodes.addAll(s);
        }
        Set<Integer> constrainedDofs = new HashSet<>();
        for (int nid : fixedNodes) {
            int[] dofs = mesh.nodes.get(nid).dofIndices;
            for (int d : dofs) constrainedDofs.add(d);
        }

        // Build DOF map (free DOFs only)
        List<Integer> freeDofs = new ArrayList<>();
        int[] dofMap = new int[nDofs];
        Arrays.fill(dofMap, -1);
        for (int i = 0; i < nDofs; i++) {
            if (!constrainedDofs.contains(i)) {
                dofMap[i] = freeDofs.size();
                freeDofs.add(i);
            }
        }
        int nFree = freeDofs.size();
        if (nFree == 0) { ModalResult r = new ModalResult(); r.frequencies = new double[0]; return r; }

        // Assemble K and M for free DOFs
        SparseMatrix[] KM = ElementAssembler.assembleTwoReduced(
                mesh, nDofs, 3, mesh.allElements(), dofMap,
                (nodeIds, en, mats) -> {
                    if (nodeIds.length == 8) {
                        mats[0] = Hex8Stiffness.stiffness(en, E, nu);
                        mats[1] = MassMatrix.consistent(en, material.density);
                    } else {
                        mats[0] = Tet4Stiffness.stiffness(en, E, nu);
                        mats[1] = Tet4MassMatrix.consistent(en, material.density);
                    }
                });
        SparseMatrix Kfree = KM[0];
        SparseMatrix Mfree = KM[1];

        SparseMatrix.CSR Kcsr = Kfree.toCSR();

        // Inverse iteration: find eigenvectors by repeatedly solving K·x_new = M·x_old
        double[] freq = new double[nModes];
        double[][] modes = new double[nModes][nFree];

        // Initial random vectors
        Random rng = new Random(42);
        double[][] X = new double[nModes][nFree];
        for (int m = 0; m < nModes; m++)
            for (int i = 0; i < nFree; i++)
                X[m][i] = rng.nextDouble() * 2 - 1;

        for (int iter = 0; iter < 15; iter++) {
            // Solve K·X_new = M·X for each vector
            for (int m = 0; m < nModes; m++) {
                // Compute M·X[m]
                double[] MX = new double[nFree];
                // Sparse mat-vec via CSR format
                double[] rhs = mvMul(Mfree, X[m], nFree);
                double[] xNew = CGSolver.solve(Kcsr, rhs, 1e-8, 1000);
                System.arraycopy(xNew, 0, X[m], 0, nFree);
            }

            // Gram-Schmidt M-orthogonalization
            for (int m = 0; m < nModes; m++) {
                for (int p = 0; p < m; p++) {
                    // Projection: α = x_m^T·M·x_p / x_p^T·M·x_p
                    double[] Mxp = mvMul(Mfree, X[p], nFree);
                    double num = dot(X[m], Mxp);
                    double den = dot(X[p], Mxp);
                    double alpha = den > 1e-30 ? num / den : 0;
                    for (int i = 0; i < nFree; i++)
                        X[m][i] -= alpha * X[p][i];
                }
                // Normalize: x = x / sqrt(x^T·M·x)
                double[] Mxm = mvMul(Mfree, X[m], nFree);
                double norm = Math.sqrt(Math.abs(dot(X[m], Mxm)));
                if (norm > 1e-30)
                    for (int i = 0; i < nFree; i++)
                        X[m][i] /= norm;
            }
        }

        // Compute Rayleigh quotient for each mode: ω² = (φ^T·K·φ) / (φ^T·M·φ)
        for (int m = 0; m < nModes; m++) {
            double[] Kx = mvMul(Kfree, X[m], nFree);
            double[] Mx = mvMul(Mfree, X[m], nFree);
            double kRay = dot(X[m], Kx);
            double mRay = dot(X[m], Mx);
            double omega2 = mRay > 1e-30 ? Math.abs(kRay / mRay) : 1e-6;
            freq[m] = Math.sqrt(omega2) / (2 * Math.PI); // Hz
            modes[m] = X[m].clone();
        }

        // Expand to full DOF
        double[][] fullModes = new double[nModes][nDofs];
        for (int m = 0; m < nModes; m++)
            for (int i = 0; i < nFree; i++)
                fullModes[m][freeDofs.get(i)] = modes[m][i];

        // Sort by frequency
        Integer[] order = new Integer[nModes];
        for (int i = 0; i < nModes; i++) order[i] = i;
        Arrays.sort(order, Comparator.comparingDouble(i -> freq[i]));

        double[] sortedFreq = new double[nModes];
        double[][] sortedModes = new double[nModes][nDofs];
        for (int i = 0; i < nModes; i++) {
            sortedFreq[i] = freq[order[i]];
            sortedModes[i] = fullModes[order[i]];
        }

        double maxDisp = 0;
        for (double[] m : sortedModes)
            for (double v : m)
                if (Math.abs(v) > maxDisp) maxDisp = Math.abs(v);

        ModalResult r = new ModalResult();
        r.frequencies = sortedFreq;
        r.modeShapes = sortedModes;
        r.maxDisplacement = maxDisp;
        r.passed = true;
        r.solveTimeMs = System.currentTimeMillis() - t0;
        return r;
    }

    private double[] mvMul(SparseMatrix M, double[] x, int n) {
        double[] y = new double[n];
        // Iterate DOK structure: M.data is Map<Integer, Map<Integer, Double>>
        for (var rowEntry : M.getData().entrySet()) {
            int i = rowEntry.getKey();
            double sum = 0;
            for (var colEntry : rowEntry.getValue().entrySet()) {
                sum += colEntry.getValue() * x[colEntry.getKey()];
            }
            y[i] = sum;
        }
        return y;
    }

    private double dot(double[] a, double[] b) {
        double sum = 0;
        for (int i = 0; i < a.length; i++) sum += a[i] * b[i];
        return sum;
    }
}
