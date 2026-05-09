package com.example.aiparamcad.layer4.simulation;

import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.Shell;
import com.example.aiparamcad.layer4.simulation.fea.*;
import com.example.aiparamcad.layer4.simulation.mesh.Mesh;
import com.example.aiparamcad.layer4.simulation.mesh.Node;

import java.util.*;

/**
 * Linear-elastic FEA orchestrator for HEX8 structured meshes.
 *
 * Pipeline: Shell → mesh → assemble K → apply BCs + loads → CG solve → stress → result.
 */
public class PhysicsSimulator {

    private final MeshGenerator meshGenerator;

    public PhysicsSimulator() {
        this.meshGenerator = new StructuredHexMeshGenerator();
    }

    public PhysicsSimulator(MeshGenerator meshGenerator) {
        this.meshGenerator = meshGenerator;
    }

    public FEAResult simulate(Shell shell, Material material,
                              List<LoadCase> loadCases, SimulationConfig config) {
        long t0 = System.currentTimeMillis();

        // ── 1. Mesh generation ──
        Mesh mesh = meshGenerator.generate(shell, config.elementSize);
        int nNodes = mesh.nodeCount();
        int nDofs = nNodes * 3;

        for (int i = 0; i < nNodes; i++) {
            mesh.nodes.get(i).dofIndices[0] = i * 3;
            mesh.nodes.get(i).dofIndices[1] = i * 3 + 1;
            mesh.nodes.get(i).dofIndices[2] = i * 3 + 2;
        }

        // ── 2. Identify fixed face ──
        Set<Integer> fixedNodes = new HashSet<>();
        Set<Integer> s = mesh.boundaryNodeSets.get(config.fixedFace);
        if (s != null) fixedNodes.addAll(s);
        // Fallback: try "bottom" then "left"
        if (fixedNodes.isEmpty()) {
            for (String fb : List.of("bottom", "left")) {
                Set<Integer> fbSet = mesh.boundaryNodeSets.get(fb);
                if (fbSet != null && !fbSet.isEmpty()) { fixedNodes.addAll(fbSet); break; }
            }
        }

        // ── 3. Assemble global stiffness (parallel element computation) ──
        final double E = material.elasticModulus, nu = material.poissonRatio;
        SparseMatrix K = ElementAssembler.assembleSingleParallel(
                mesh, nDofs, 3, mesh.allElements(),
                (nodeIds, en, mats) -> mats[0] = (nodeIds.length == 8)
                        ? Hex8Stiffness.stiffness(en, E, nu)
                        : Tet4Stiffness.stiffness(en, E, nu));

        // ── 4. Compute penalty & build RHS ──
        double maxDiag = 0;
        for (int i = 0; i < nDofs; i++) {
            double d = K.get(i, i);
            if (d > maxDiag) maxDiag = d;
        }
        double penalty = maxDiag * 1e6;

        double[] f = new double[nDofs];

        Set<Integer> constrainedDofs = new HashSet<>();
        for (int nid : fixedNodes) {
            int[] dofs = mesh.nodes.get(nid).dofIndices;
            for (int d : dofs) constrainedDofs.add(d);
        }

        // ── 5. Apply loads ──
        for (LoadCase lc : loadCases) {
            Set<Integer> faceNodes = mesh.boundaryNodeSets.get(lc.targetFace);
            if (faceNodes == null || faceNodes.isEmpty()) {
                faceNodes = findClosestFace(mesh, lc.vector);
            }
            if (faceNodes == null || faceNodes.isEmpty()) continue;

            switch (lc.type) {
                case FORCE -> applyForceLoad(f, mesh, faceNodes, lc);
                case PRESSURE -> applyPressureLoad(f, mesh, faceNodes, lc);
                case TORQUE -> applyTorqueLoad(f, mesh, faceNodes, lc);
                case DISPLACEMENT -> {
                    for (int nid : faceNodes) {
                        int[] dofs = mesh.nodes.get(nid).dofIndices;
                        Vec3 disp = lc.displacementValue != null ? lc.displacementValue : lc.vector;
                        for (int d = 0; d < 3; d++) {
                            double comp = (d == 0) ? disp.x : (d == 1) ? disp.y : disp.z;
                            if (Math.abs(comp) > 1e-12) {
                                constrainedDofs.add(dofs[d]);
                                f[dofs[d]] = penalty * comp; // enforce via penalty RHS
                            }
                        }
                    }
                }
            }
        }

        // ── 6. Apply penalty BCs ──
        for (int cd : constrainedDofs) {
            K.add(cd, cd, penalty);
            f[cd] = 0;
        }

        // ── 7. Solve ──
        SparseMatrix.CSR Kcsr = K.toCSR();
        double[] u = CGSolver.solve(Kcsr, f, config.solverTolerance, config.maxSolverIterations);

        for (int cd : constrainedDofs) u[cd] = 0;

        // ── 8. Compute element stresses → extrapolate to nodes ──
        double[] nodalVM = new double[nNodes];
        int[] nodalCount = new int[nNodes];
        double maxVM = 0;
        int maxVMNode = 0;

        for (Mesh.ElementRef elem : mesh.allElements()) {
            int nn = elem.nodeCount();
            int[] nids = elem.nodeIds();
            int nDofsElem = nn * 3;

            double[][] enStress = new double[nn][3];
            for (int a = 0; a < nn; a++) {
                Node nd = mesh.nodes.get(nids[a]);
                enStress[a][0] = nd.x;
                enStress[a][1] = nd.y;
                enStress[a][2] = nd.z;
            }

            double[] uElem = new double[nDofsElem];
            for (int a = 0; a < nn; a++) {
                int base = mesh.nodes.get(nids[a]).dofIndices[0];
                uElem[a * 3]     = u[base];
                uElem[a * 3 + 1] = u[base + 1];
                uElem[a * 3 + 2] = u[base + 2];
            }

            double[] nodeVM;
            if (nn == 8) {
                double[][] gpStress = Hex8Stiffness.elementStress(enStress, uElem,
                        material.elasticModulus, material.poissonRatio);
                nodeVM = Hex8Stiffness.nodalVonMises(gpStress);
            } else {
                double[] elemStress = Tet4Stiffness.elementStress(enStress, uElem,
                        material.elasticModulus, material.poissonRatio);
                nodeVM = Tet4Stiffness.nodalVonMises(elemStress);
            }

            for (int a = 0; a < nn; a++) {
                int nid = nids[a];
                nodalVM[nid] += nodeVM[a];
                nodalCount[nid]++;
            }
        }

        for (int i = 0; i < nNodes; i++) {
            if (nodalCount[i] > 0) {
                nodalVM[i] /= nodalCount[i];
                if (nodalVM[i] > maxVM) {
                    maxVM = nodalVM[i];
                    maxVMNode = i;
                }
            }
        }

        // ── 9. Result metrics ──
        double maxDisp = 0;
        for (int i = 0; i < nNodes; i++) {
            double ux = u[i * 3], uy = u[i * 3 + 1], uz = u[i * 3 + 2];
            double mag = Math.sqrt(ux * ux + uy * uy + uz * uz);
            if (mag > maxDisp) maxDisp = mag;
        }

        double safetyFactor = maxVM > 1e-6 ? material.yieldStrength / maxVM : 999;
        long solveTime = System.currentTimeMillis() - t0;

        Node maxStressNode = mesh.nodes.get(maxVMNode);

        FEAResult result = new FEAResult();
        result.maxDisplacement = maxDisp;
        result.maxVonMisesStress = maxVM;
        result.safetyFactor = safetyFactor;
        result.maxStressLocation = Vec3.of(maxStressNode.x, maxStressNode.y, maxStressNode.z);
        result.nodeCount = nNodes;
        result.elementCount = mesh.elementCount();
        result.solveTimeMs = solveTime;
        result.displacementField = u;
        result.nodalStress = nodalVM;
        result.passed = safetyFactor >= config.minSafetyFactor;

        return result;
    }

    private void applyForceLoad(double[] f, Mesh mesh, Set<Integer> faceNodes, LoadCase lc) {
        double forcePerNode = lc.magnitude() / faceNodes.size();
        Vec3 dir = lc.vector.normalize();
        for (int nid : faceNodes) {
            int[] dofs = mesh.nodes.get(nid).dofIndices;
            f[dofs[0]] += forcePerNode * dir.x;
            f[dofs[1]] += forcePerNode * dir.y;
            f[dofs[2]] += forcePerNode * dir.z;
        }
    }

    private void applyPressureLoad(double[] f, Mesh mesh, Set<Integer> faceNodes, LoadCase lc) {
        double pressure = lc.scalarMagnitude; // MPa = N/mm²
        List<Node> fn = nodesFromIds(mesh, faceNodes);
        double totalArea = Hex8Utils.estimateFaceArea(fn);
        double areaPerNode = totalArea / faceNodes.size();
        Vec3 normal = Hex8Utils.estimateFaceNormal(fn);
        double forcePerNode = pressure * areaPerNode;

        for (int nid : faceNodes) {
            int[] dofs = mesh.nodes.get(nid).dofIndices;
            f[dofs[0]] += forcePerNode * normal.x;
            f[dofs[1]] += forcePerNode * normal.y;
            f[dofs[2]] += forcePerNode * normal.z;
        }
    }

    private void applyTorqueLoad(double[] f, Mesh mesh, Set<Integer> faceNodes, LoadCase lc) {
        double torque = lc.scalarMagnitude; // N·mm
        Vec3 axis = lc.axis != null ? lc.axis.normalize() : Vec3.UNIT_Z;

        // Tangential force distribution: F_t = T * r_i / Σ r_j²
        double sumR2 = 0;
        double[] radii = new double[faceNodes.size()];
        int idx = 0;
        for (int nid : faceNodes) {
            Node nd = mesh.nodes.get(nid);
            Vec3 pos = Vec3.of(nd.x, nd.y, nd.z);
            // Project onto plane perpendicular to axis
            Vec3 axialComp = axis.mul(pos.dot(axis));
            Vec3 radial = pos.sub(axialComp);
            double r = radial.length();
            radii[idx] = r;
            sumR2 += r * r;
            idx++;
        }
        if (sumR2 < 1e-12) return;

        idx = 0;
        for (int nid : faceNodes) {
            Node nd = mesh.nodes.get(nid);
            Vec3 pos = Vec3.of(nd.x, nd.y, nd.z);
            Vec3 axialComp = axis.mul(pos.dot(axis));
            Vec3 radial = pos.sub(axialComp);
            if (radial.length() < 1e-9) { idx++; continue; }
            Vec3 tangential = axis.cross(radial).normalize();
            double forcePerNode = torque * radii[idx] / sumR2;
            int[] dofs = nd.dofIndices;
            f[dofs[0]] += forcePerNode * tangential.x;
            f[dofs[1]] += forcePerNode * tangential.y;
            f[dofs[2]] += forcePerNode * tangential.z;
            idx++;
        }
    }

    private List<Node> nodesFromIds(Mesh mesh, Set<Integer> faceNodes) {
        List<Node> result = new ArrayList<>();
        for (int nid : faceNodes) result.add(mesh.nodes.get(nid));
        return result;
    }

    private Set<Integer> findClosestFace(Mesh mesh, Vec3 loadVector) {
        Vec3 dir = loadVector.normalize();
        String best = null;
        double bestDot = -2;

        Map<String, Vec3> faceNormals = Map.of(
                "right",  Vec3.UNIT_X,
                "left",   Vec3.UNIT_X.negate(),
                "front",  Vec3.UNIT_Y,
                "back",   Vec3.UNIT_Y.negate(),
                "top",    Vec3.UNIT_Z,
                "bottom", Vec3.UNIT_Z.negate()
        );

        for (var e : faceNormals.entrySet()) {
            double d = e.getValue().dot(dir);
            if (d > bestDot) {
                bestDot = d;
                best = e.getKey();
            }
        }
        return best != null ? mesh.boundaryNodeSets.get(best) : null;
    }
}
