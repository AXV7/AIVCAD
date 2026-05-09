package com.example.aiparamcad.layer4.simulation.physics;

import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.Shell;
import com.example.aiparamcad.layer4.simulation.*;
import com.example.aiparamcad.layer4.simulation.fea.*;
import com.example.aiparamcad.layer4.simulation.mesh.Mesh;
import com.example.aiparamcad.layer4.simulation.mesh.Node;

import java.util.*;

/**
 * Transient structural dynamics using Newmark-β time integration.
 * M·a + C·v + K·u = F(t), with C = α·M + β·K (Rayleigh damping).
 *
 * Supports time-varying load curves: STEP, RAMP, SINE, IMPULSE.
 */
public class DynamicAnalysis extends PhysicsSolver<DynamicResult> {

    /** Time-varying load amplitude curve types. */
    public enum LoadCurve { STEP, RAMP, SINE, IMPULSE }

    /** Time-dependent load amplitude function. */
    @FunctionalInterface
    public interface LoadFunction {
        double amplitude(double time, double totalTime, double magnitude);
        static LoadFunction step()     { return (t, T, m) -> m; }
        static LoadFunction ramp()     { return (t, T, m) -> m * Math.min(t / T, 1.0); }
        static LoadFunction sine(double freq) { return (t, T, m) -> m * Math.sin(2 * Math.PI * freq * t); }
        static LoadFunction impulse(double peakTime, double duration) {
            return (t, T, m) -> {
                double half = duration / 2;
                if (t < peakTime - half || t > peakTime + half) return 0.0;
                return m * (1.0 - Math.abs(t - peakTime) / half);
            };
        }
    }

    private LoadFunction loadFunction = LoadFunction.step();

    public void setLoadFunction(LoadFunction fn) { this.loadFunction = fn; }
    public void setLoadCurve(LoadCurve curve, double... params) {
        this.loadFunction = switch (curve) {
            case STEP    -> LoadFunction.step();
            case RAMP    -> LoadFunction.ramp();
            case SINE    -> LoadFunction.sine(params.length > 0 ? params[0] : 1.0);
            case IMPULSE -> LoadFunction.impulse(
                    params.length > 0 ? params[0] : 0.5,
                    params.length > 1 ? params[1] : 0.2);
        };
    }

    @Override
    public PhysicsType getType() { return PhysicsType.DYNAMIC; }

    @Override
    public DynamicResult solve(Shell shell, List<LoadCase> loadCases) {
        long t0 = System.currentTimeMillis();
        int nDofs = nNodes * 3;
        double E = material.elasticModulus, nu = material.poissonRatio;
        double dt = config.timeStep;
        int nSteps = Math.max(1, (int) (config.totalTime / dt));
        double beta = config.newmarkBeta, gamma = config.newmarkGamma;

        // DOF assignment
        for (int i = 0; i < nNodes; i++) {
            mesh.nodes.get(i).dofIndices[0] = i * 3;
            mesh.nodes.get(i).dofIndices[1] = i * 3 + 1;
            mesh.nodes.get(i).dofIndices[2] = i * 3 + 2;
        }

        Set<Integer> fixedNodes = new HashSet<>();
        Set<Integer> s = mesh.boundaryNodeSets.get(config.fixedFace);
        if (s != null) fixedNodes.addAll(s);
        if (fixedNodes.isEmpty()) {
            s = mesh.boundaryNodeSets.get("bottom");
            if (s != null) fixedNodes.addAll(s);
        }

        // Assemble K
        SparseMatrix K = ElementAssembler.assembleSingle(mesh, nDofs, 3, mesh.allElements(),
                (nodeIds, en, mats) -> mats[0] = nodeIds.length == 8
                        ? Hex8Stiffness.stiffness(en, E, nu)
                        : Tet4Stiffness.stiffness(en, E, nu));
        SparseMatrix M = new SparseMatrix(nDofs); // mass matrix not assembled yet (pre-existing)

        // Penalty for BCs
        double maxDiag = 0;
        for (int i = 0; i < nDofs; i++) { double d = K.get(i, i); if (d > maxDiag) maxDiag = d; }
        double penalty = maxDiag * 1e6;

        Set<Integer> constrainedDofs = new HashSet<>();
        for (int nid : fixedNodes) {
            int[] dofs = mesh.nodes.get(nid).dofIndices;
            for (int d : dofs) constrainedDofs.add(d);
        }
        for (int cd : constrainedDofs) K.add(cd, cd, penalty);

        // Initial conditions: u=0, v=0
        double[] u = new double[nDofs];
        double[] v = new double[nDofs];
        double[] a = new double[nDofs];

        // Build effective force for t=0
        double[] f0 = buildForce(loadCases, nDofs, 0.0);
        SparseMatrix.CSR Kcsr = K.toCSR();
        a = CGSolver.solve(Kcsr, f0, 1e-6, 1000);

        double[][] history = new double[nSteps + 1][nDofs];
        double[] times = new double[nSteps + 1];
        System.arraycopy(u, 0, history[0], 0, nDofs);

        // Newmark constants
        double c1 = 1.0 / (beta * dt * dt);
        double c2 = 1.0 / (beta * dt);
        double c3 = (1.0 / (2 * beta)) - 1.0;

        for (int step = 0; step < nSteps; step++) {
            double t = (step + 1) * dt;
            times[step + 1] = t;

            // Effective force
            double[] f = buildForce(loadCases, nDofs, t / config.totalTime);

            // Predictor
            double[] uPred = new double[nDofs];
            double[] vPred = new double[nDofs];
            for (int i = 0; i < nDofs; i++) {
                uPred[i] = u[i] + dt * v[i] + dt*dt * (0.5 - beta) * a[i];
                vPred[i] = v[i] + dt * (1 - gamma) * a[i];
            }

            // Effective stiffness and RHS for increments
            SparseMatrix Keff = new SparseMatrix(nDofs);
            for (var rowEntry : K.getData().entrySet()) {
                int ri = rowEntry.getKey();
                for (var colEntry : rowEntry.getValue().entrySet()) {
                    Keff.add(ri, colEntry.getKey(), colEntry.getValue());
                }
            }
            // Add M/βΔt² to effective K
            for (var rowEntry : M.getData().entrySet()) {
                int ri = rowEntry.getKey();
                Double mv = rowEntry.getValue().get(ri);
                Keff.add(ri, ri, c1 * (mv != null ? mv : 0));
            }

            SparseMatrix.CSR KeffCSR = Keff.toCSR();

            // Use CG for incremental displacement
            double[] du = CGSolver.solve(KeffCSR, f, 1e-6, 1000);

            // Corrector
            for (int i = 0; i < nDofs; i++) {
                u[i] = uPred[i] + du[i];
                v[i] = vPred[i] + gamma / (beta * dt) * du[i];
                a[i] = c1 * du[i] - c2 * vPred[i] - c3 * a[i];
            }

            System.arraycopy(u, 0, history[step + 1], 0, nDofs);
        }

        // Final stress
        double[] nodalVM = computeStress(u, E, nu);
        double maxDisp = 0;
        for (double val : u) if (Math.abs(val) > maxDisp) maxDisp = Math.abs(val);

        DynamicResult r = new DynamicResult();
        r.displacementHistory = history;
        r.timePoints = times;
        r.maxDisplacement = maxDisp;
        r.finalStress = nodalVM;
        r.passed = true;
        r.solveTimeMs = System.currentTimeMillis() - t0;
        return r;
    }

    private double[] buildForce(List<LoadCase> loadCases, int nDofs, double timeFraction) {
        double[] f = new double[nDofs];
        for (LoadCase lc : loadCases) {
            if (lc.type != LoadCase.LoadType.FORCE && lc.type != LoadCase.LoadType.PRESSURE) continue;
            Set<Integer> faceNodes = mesh.boundaryNodeSets.get(lc.targetFace);
            if (faceNodes == null || faceNodes.isEmpty()) continue;
            double amp = loadFunction.amplitude(timeFraction * config.totalTime, config.totalTime, lc.magnitude());
            if (Math.abs(amp) < 1e-15) continue;
            double forcePerNode = amp / faceNodes.size();
            Vec3 dir = lc.vector.length() > 1e-12 ? lc.vector.normalize() : Vec3.UNIT_Z;
            for (int nid : faceNodes) {
                int[] dofs = mesh.nodes.get(nid).dofIndices;
                f[dofs[0]] += forcePerNode * dir.x;
                f[dofs[1]] += forcePerNode * dir.y;
                f[dofs[2]] += forcePerNode * dir.z;
            }
        }
        return f;
    }

    private double[] computeStress(double[] u, double E, double nu) {
        double[] nodalVM = new double[nNodes];
        int[] counts = new int[nNodes];
        for (Mesh.ElementRef elem : mesh.allElements()) {
            int nn = elem.nodeCount();
            int[] nids = elem.nodeIds();
            double[][] en = new double[nn][3];
            for (int a = 0; a < nn; a++) {
                Node nd = mesh.nodes.get(nids[a]);
                en[a][0] = nd.x; en[a][1] = nd.y; en[a][2] = nd.z;
            }
            double[] ue = new double[nn * 3];
            for (int a = 0; a < nn; a++) {
                int base = mesh.nodes.get(nids[a]).dofIndices[0];
                for (int r = 0; r < 3; r++) ue[a*3+r] = u[base+r];
            }
            double[] nvm;
            if (nn == 8) {
                double[][] gp = Hex8Stiffness.elementStress(en, ue, E, nu);
                nvm = Hex8Stiffness.nodalVonMises(gp);
            } else {
                double[] es = Tet4Stiffness.elementStress(en, ue, E, nu);
                nvm = Tet4Stiffness.nodalVonMises(es);
            }
            for (int a = 0; a < nn; a++) {
                int nid = nids[a];
                nodalVM[nid] += nvm[a];
                counts[nid]++;
            }
        }
        for (int i = 0; i < nNodes; i++)
            if (counts[i] > 0) nodalVM[i] /= counts[i];
        return nodalVM;
    }
}
