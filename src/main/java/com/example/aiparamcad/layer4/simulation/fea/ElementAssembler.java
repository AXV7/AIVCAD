package com.example.aiparamcad.layer4.simulation.fea;

import com.example.aiparamcad.layer4.simulation.mesh.Mesh;
import com.example.aiparamcad.layer4.simulation.mesh.Node;

import java.util.*;

/**
 * Centralized element-to-global matrix assembly for FEA solvers.
 *
 * Eliminates the duplicated 4-deep nested loop pattern (for a→for b→for r→for c)
 * that was copied across 6 solver classes. Supports both 3-DOF (structural) and
 * 1-DOF (thermal) formulations, free-DOF reduction, parallel element computation,
 * per-element scaling, and mixed hex/tet element types via {@link Mesh.ElementRef}.
 */
public final class ElementAssembler {

    private ElementAssembler() {}

    /** Callback that computes one or more element-level matrices. */
    @FunctionalInterface
    public interface ElementMatrixFunction {
        /**
         * @param nodeIds corner node indices (length = nodesPerElement)
         * @param en      node coordinates [nodeIdx][x/y/z]
         * @param matsOut output matrices: matsOut[matIdx][row][col], matIdx in [0, nMats-1]
         */
        void compute(int[] nodeIds, double[][] en, double[][][] matsOut);
    }

    /** Callback with element index for cases needing precomputed per-element data. */
    @FunctionalInterface
    public interface IndexedElementMatrixFunction {
        void compute(int[] nodeIds, double[][] en, double[][][] matsOut, int elemIndex);
    }

    /**
     * Core assembly method accepting any element type via wildcard.
     *
     * @param dofsPerNode  3 for structural (u_x,u_y,u_z), 1 for thermal (T)
     * @param freeDofMap   null → full assembly; otherwise maps global DOF index → free DOF index (-1 = skip)
     * @param nMats        number of global matrices to populate
     * @param scalePerElem per-element multiplier (null → 1.0 for all)
     * @param parallel     use parallelStream for element matrix computation
     */
    public static SparseMatrix[] assemble(
            Mesh mesh,
            int nDofs,
            int dofsPerNode,
            List<? extends Mesh.ElementRef> elements,
            int[] freeDofMap,
            ElementMatrixFunction computer,
            int nMats,
            double[] scalePerElem,
            boolean parallel) {

        SparseMatrix[] targets = new SparseMatrix[nMats];
        for (int m = 0; m < nMats; m++)
            targets[m] = new SparseMatrix(freeDofMap != null ? maxFreeIndex(freeDofMap) + 1 : nDofs);

        // Phase 1 — compute element matrices (parallel or sequential)
        record ElemContrib(int[] nodeIds, double[][][] localMats) {}

        var stream = parallel ? elements.parallelStream() : elements.stream();
        List<ElemContrib> contribs = stream.map(elem -> {
            int[] nids = elem.nodeIds();
            int nn = nids.length;
            double[][] en = new double[nn][3];
            for (int a = 0; a < nn; a++) {
                Node nd = mesh.nodes.get(nids[a]);
                en[a][0] = nd.x;
                en[a][1] = nd.y;
                en[a][2] = nd.z;
            }
            double[][][] mats = new double[nMats][][];
            computer.compute(nids, en, mats);
            return new ElemContrib(nids, mats);
        }).toList();

        // Phase 2 — assemble into global sparse matrices (always sequential)
        for (int ei = 0; ei < contribs.size(); ei++) {
            ElemContrib ec = contribs.get(ei);
            int nn = ec.nodeIds.length;
            double scale = (scalePerElem != null) ? scalePerElem[ei] : 1.0;

            if (dofsPerNode == 1) {
                assemble1Dof(targets, ec.nodeIds, ec.localMats, freeDofMap, scale);
            } else {
                int[] bases = new int[nn];
                for (int a = 0; a < nn; a++)
                    bases[a] = mesh.nodes.get(ec.nodeIds[a]).dofIndices[0];
                assemble3Dof(targets, bases, nn, dofsPerNode, ec.localMats, freeDofMap, scale);
            }
        }

        return targets;
    }

    private static void assemble3Dof(SparseMatrix[] targets, int[] bases, int nn, int dpn,
                                      double[][][] localMats, int[] freeDofMap, double scale) {
        for (int m = 0; m < targets.length; m++) {
            double[][] lm = localMats[m];
            if (lm == null) continue;
            for (int a = 0; a < nn; a++) {
                int ba = bases[a];
                for (int b = 0; b < nn; b++) {
                    int bb = bases[b];
                    for (int r = 0; r < dpn; r++) {
                        int gi = freeDofMap != null ? freeDofMap[ba + r] : ba + r;
                        if (gi < 0) continue;
                        for (int c = 0; c < dpn; c++) {
                            int gj = freeDofMap != null ? freeDofMap[bb + c] : bb + c;
                            if (gj < 0) continue;
                            double val = scale * lm[a * dpn + r][b * dpn + c];
                            targets[m].add(gi, gj, val);
                        }
                    }
                }
            }
        }
    }

    private static void assemble1Dof(SparseMatrix[] targets, int[] nodeIds,
                                      double[][][] localMats, int[] freeDofMap, double scale) {
        for (int m = 0; m < targets.length; m++) {
            double[][] lm = localMats[m];
            if (lm == null) continue;
            for (int a = 0; a < nodeIds.length; a++) {
                int gi = freeDofMap != null ? freeDofMap[nodeIds[a]] : nodeIds[a];
                if (gi < 0) continue;
                for (int b = 0; b < nodeIds.length; b++) {
                    int gj = freeDofMap != null ? freeDofMap[nodeIds[b]] : nodeIds[b];
                    if (gj < 0) continue;
                    targets[m].add(gi, gj, scale * lm[a][b]);
                }
            }
        }
    }

    private static int maxFreeIndex(int[] dofMap) {
        int max = -1;
        for (int v : dofMap) if (v > max) max = v;
        return max;
    }

    // ── Convenience overloads ──

    public static SparseMatrix assembleSingle(Mesh mesh, int nDofs, int dofsPerNode,
                                               List<? extends Mesh.ElementRef> elements,
                                               ElementMatrixFunction computer) {
        return assemble(mesh, nDofs, dofsPerNode, elements, null, computer, 1, null, false)[0];
    }

    public static SparseMatrix assembleSingleParallel(Mesh mesh, int nDofs, int dofsPerNode,
                                                       List<? extends Mesh.ElementRef> elements,
                                                       ElementMatrixFunction computer) {
        return assemble(mesh, nDofs, dofsPerNode, elements, null, computer, 1, null, true)[0];
    }

    public static SparseMatrix[] assembleTwoReduced(Mesh mesh, int nDofs, int dofsPerNode,
                                                     List<? extends Mesh.ElementRef> elements,
                                                     int[] freeDofMap,
                                                     ElementMatrixFunction computer) {
        return assemble(mesh, nDofs, dofsPerNode, elements, freeDofMap, computer, 2, null, false);
    }

    public static SparseMatrix assembleScaled(Mesh mesh, int nDofs, int dofsPerNode,
                                               List<? extends Mesh.ElementRef> elements,
                                               ElementMatrixFunction computer,
                                               double[] scalePerElem) {
        return assemble(mesh, nDofs, dofsPerNode, elements, null, computer, 1, scalePerElem, false)[0];
    }

    public static SparseMatrix assembleScaledIndexed(Mesh mesh, int nDofs, int dofsPerNode,
                                                      List<? extends Mesh.ElementRef> elements,
                                                      IndexedElementMatrixFunction computer,
                                                      double[] scalePerElem) {
        SparseMatrix target = new SparseMatrix(nDofs);

        for (int ei = 0; ei < elements.size(); ei++) {
            Mesh.ElementRef elem = elements.get(ei);
            int[] nids = elem.nodeIds();
            int nn = nids.length;
            double[][] en = new double[nn][3];
            for (int a = 0; a < nn; a++) {
                Node nd = mesh.nodes.get(nids[a]);
                en[a][0] = nd.x;
                en[a][1] = nd.y;
                en[a][2] = nd.z;
            }
            double[][][] mats = new double[1][][];
            computer.compute(nids, en, mats, ei);
            double scale = scalePerElem != null ? scalePerElem[ei] : 1.0;

            if (dofsPerNode == 1) {
                assemble1Dof(new SparseMatrix[]{target}, nids, mats, null, scale);
            } else {
                int[] bases = new int[nn];
                for (int a = 0; a < nn; a++)
                    bases[a] = mesh.nodes.get(nids[a]).dofIndices[0];
                assemble3Dof(new SparseMatrix[]{target}, bases, nn, dofsPerNode, mats, null, scale);
            }
        }
        return target;
    }
}
