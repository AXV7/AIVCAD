package com.example.aiparamcad.layer4.simulation.physics;

import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.Shell;
import com.example.aiparamcad.layer4.simulation.*;
import com.example.aiparamcad.layer4.simulation.fea.*;
import com.example.aiparamcad.layer4.simulation.mesh.Mesh;
import com.example.aiparamcad.layer4.simulation.mesh.Node;

import java.util.*;

/**
 * SIMP (Solid Isotropic Material with Penalization) topology optimization.
 * Minimizes compliance subject to volume fraction constraint using
 * Optimality Criteria (OC) update with sensitivity filtering.
 */
public class TopologyOptimization extends PhysicsSolver<TopologyResult> {

    @Override
    public PhysicsType getType() { return PhysicsType.TOPOLOGY; }

    @Override
    public TopologyResult solve(Shell shell, List<LoadCase> loadCases) {
        long t0 = System.currentTimeMillis();
        int nElems = mesh.elementCount();
        int nDofs = nNodes * 3;
        double E = material.elasticModulus, nu = material.poissonRatio;
        double targetVol = config.targetVolumeFraction;
        double penalty = config.simpPenalty;
        double filterR = config.topologyFilterRadius * config.elementSize;
        int maxIter = config.maxTopologyIterations;

        // Flat list of all elements for indexed access
        List<Mesh.ElementRef> allElems = mesh.allElements();

        // DOF assignment
        for (int i = 0; i < nNodes; i++) {
            mesh.nodes.get(i).dofIndices[0] = i * 3;
            mesh.nodes.get(i).dofIndices[1] = i * 3 + 1;
            mesh.nodes.get(i).dofIndices[2] = i * 3 + 2;
        }

        // Identify fixed nodes
        Set<Integer> fixedNodes = new HashSet<>();
        Set<Integer> s = mesh.boundaryNodeSets.get(config.fixedFace);
        if (s != null) fixedNodes.addAll(s);
        if (fixedNodes.isEmpty()) {
            s = mesh.boundaryNodeSets.get("bottom");
            if (s != null) fixedNodes.addAll(s);
        }

        Set<Integer> constrainedDofs = new HashSet<>();
        for (int nid : fixedNodes)
            for (int d : mesh.nodes.get(nid).dofIndices) constrainedDofs.add(d);

        // Penalty for BCs
        double penaltyBC = 1e12;

        // Initialize densities
        double[] rho = new double[nElems];
        double[] rhoNew = new double[nElems];
        Arrays.fill(rho, targetVol);

        // Compute element volumes and per-element stiffness (unit density)
        double[] elemVol = new double[nElems];
        double[][][] elemKe = new double[nElems][][];

        for (int ei = 0; ei < nElems; ei++) {
            Mesh.ElementRef elem = allElems.get(ei);
            loadElemNodes(elem);
            int nn = elem.nodeCount();
            double[][] en = new double[nn][3];
            for (int a = 0; a < nn; a++) System.arraycopy(elemNodes[a], 0, en[a], 0, 3);
            if (nn == 8) {
                elemKe[ei] = Hex8Stiffness.stiffness(en, E, nu);
                elemVol[ei] = Hex8Utils.hexVolume(en);
            } else {
                elemKe[ei] = Tet4Stiffness.stiffness(en, E, nu);
                elemVol[ei] = Tet4Utils.tetVolume(en);
            }
        }

        // Build neighbor map for sensitivity filter
        double[][] elemCenters = new double[nElems][3];
        for (int ei = 0; ei < nElems; ei++) {
            Mesh.ElementRef elem = allElems.get(ei);
            int nn = elem.nodeCount();
            int[] nids = elem.nodeIds();
            double cx = 0, cy = 0, cz = 0;
            for (int a = 0; a < nn; a++) {
                Node nd = mesh.nodes.get(nids[a]);
                cx += nd.x; cy += nd.y; cz += nd.z;
            }
            elemCenters[ei][0] = cx / nn;
            elemCenters[ei][1] = cy / nn;
            elemCenters[ei][2] = cz / nn;
        }

        // Precompute filter weights H[i][j] for all element pairs within filterR
        double[] sumH = new double[nElems];
        List<List<Integer>> neighbors = new ArrayList<>(nElems);
        List<List<Double>> neighborWeights = new ArrayList<>(nElems);

        for (int i = 0; i < nElems; i++) {
            List<Integer> nbrs = new ArrayList<>();
            List<Double> wgts = new ArrayList<>();
            double sh = 0;
            for (int j = 0; j < nElems; j++) {
                double dx = elemCenters[i][0] - elemCenters[j][0];
                double dy = elemCenters[i][1] - elemCenters[j][1];
                double dz = elemCenters[i][2] - elemCenters[j][2];
                double dist = Math.sqrt(dx*dx + dy*dy + dz*dz);
                double w = Math.max(0, filterR - dist);
                if (w > 0) {
                    nbrs.add(j);
                    wgts.add(w);
                    sh += w;
                }
            }
            sumH[i] = sh;
            neighbors.add(nbrs);
            neighborWeights.add(wgts);
        }

        // Build load vector (constant throughout optimization)
        double[] F = new double[nDofs];
        for (LoadCase lc : loadCases) {
            Set<Integer> faceNodes = mesh.boundaryNodeSets.get(lc.targetFace);
            if (faceNodes == null || faceNodes.isEmpty()) continue;

            switch (lc.type) {
                case FORCE -> {
                    double fpn = lc.magnitude() / faceNodes.size();
                    Vec3 dir = lc.vector.normalize();
                    for (int nid : faceNodes) {
                        int[] dofs = mesh.nodes.get(nid).dofIndices;
                        F[dofs[0]] += fpn * dir.x;
                        F[dofs[1]] += fpn * dir.y;
                        F[dofs[2]] += fpn * dir.z;
                    }
                }
                case TORQUE -> {
                    double torque = lc.scalarMagnitude;
                    Vec3 axis = lc.axis != null ? lc.axis.normalize() : Vec3.UNIT_Z;
                    double sumR2 = 0;
                    double[] rvals = new double[faceNodes.size()];
                    int ri = 0;
                    for (int nid : faceNodes) {
                        Node nd = mesh.nodes.get(nid);
                        Vec3 pos = Vec3.of(nd.x, nd.y, nd.z);
                        double axComp = pos.dot(axis);
                        double r = Math.sqrt(pos.x*pos.x + pos.y*pos.y + pos.z*pos.z
                                - axComp*axComp);
                        rvals[ri] = r > 1e-9 ? r : 0;
                        sumR2 += rvals[ri] * rvals[ri];
                        ri++;
                    }
                    if (sumR2 < 1e-12) break;
                    ri = 0;
                    for (int nid : faceNodes) {
                        if (rvals[ri] < 1e-9) { ri++; continue; }
                        Node nd = mesh.nodes.get(nid);
                        Vec3 pos = Vec3.of(nd.x, nd.y, nd.z);
                        double axComp = pos.dot(axis);
                        Vec3 axVec = Vec3.of(axis.x * axComp, axis.y * axComp, axis.z * axComp);
                        Vec3 rad = Vec3.of(pos.x - axVec.x, pos.y - axVec.y, pos.z - axVec.z);
                        Vec3 tang = cross(axis, rad);
                        double tLen = Math.sqrt(tang.x*tang.x + tang.y*tang.y + tang.z*tang.z);
                        if (tLen < 1e-12) { ri++; continue; }
                        tang = Vec3.of(tang.x/tLen, tang.y/tLen, tang.z/tLen);
                        double fpn = torque * rvals[ri] / sumR2;
                        int[] dofs = nd.dofIndices;
                        F[dofs[0]] += fpn * tang.x;
                        F[dofs[1]] += fpn * tang.y;
                        F[dofs[2]] += fpn * tang.z;
                        ri++;
                    }
                }
                case PRESSURE -> {
                    double pressure = lc.scalarMagnitude;
                    List<Node> nl = new ArrayList<>();
                    for (int nid : faceNodes) nl.add(mesh.nodes.get(nid));
                    double cx = 0, cy = 0, cz = 0;
                    for (Node n : nl) { cx += n.x; cy += n.y; cz += n.z; }
                    cx /= nl.size(); cy /= nl.size(); cz /= nl.size();
                    double area = 0;
                    Vec3 norm = Vec3.ZERO;
                    for (int i = 0; i < nl.size(); i++) {
                        int j = (i + 1) % nl.size();
                        Node a = nl.get(i), b = nl.get(j);
                        double ax = a.x-cx, ay = a.y-cy, az = a.z-cz;
                        double bx = b.x-cx, by = b.y-cy, bz = b.z-cz;
                        area += 0.5 * Math.sqrt(
                                (ay*bz-az*by)*(ay*bz-az*by) +
                                (az*bx-ax*bz)*(az*bx-ax*bz) +
                                (ax*by-ay*bx)*(ax*by-ay*bx));
                        norm = Vec3.of(norm.x + ay*bz-az*by,
                                      norm.y + az*bx-ax*bz,
                                      norm.z + ax*by-ay*bx);
                    }
                    double nlLen = Math.sqrt(norm.x*norm.x + norm.y*norm.y + norm.z*norm.z);
                    if (nlLen > 1e-12) norm = Vec3.of(norm.x/nlLen, norm.y/nlLen, norm.z/nlLen);
                    double fpn = pressure * area / faceNodes.size();
                    for (int nid : faceNodes) {
                        int[] dofs = mesh.nodes.get(nid).dofIndices;
                        F[dofs[0]] += fpn * norm.x;
                        F[dofs[1]] += fpn * norm.y;
                        F[dofs[2]] += fpn * norm.z;
                    }
                }
            }
        }

        double compliance = 0;
        int iter;
        double move = 0.2;

        for (iter = 0; iter < maxIter; iter++) {
            // Precompute per-element scaling for this iteration
            double[] scalePerElem = new double[nElems];
            for (int ei = 0; ei < nElems; ei++)
                scalePerElem[ei] = Math.pow(Math.max(rho[ei], 1e-6), penalty);

            // Assemble K with current densities
            SparseMatrix K = ElementAssembler.assembleScaledIndexed(
                    mesh, nDofs, 3, allElems,
                    (nodeIds, en, mats, ei) -> mats[0] = elemKe[ei],
                    scalePerElem);

            for (int cd : constrainedDofs) K.add(cd, cd, penaltyBC);

            // Solve
            SparseMatrix.CSR Kcsr = K.toCSR();
            double[] U = CGSolver.solve(Kcsr, F, 1e-6, 5000);

            // Compute compliance
            compliance = 0;
            for (int i = 0; i < nDofs; i++) compliance += F[i] * U[i];

            // Compute sensitivities
            double[] sens = new double[nElems];
            for (int ei = 0; ei < nElems; ei++) {
                Mesh.ElementRef elem = allElems.get(ei);
                int nn = elem.nodeCount();
                int ndf = nn * 3;
                int[] nids = elem.nodeIds();
                double[] ue = new double[ndf];
                for (int a = 0; a < nn; a++) {
                    int base = mesh.nodes.get(nids[a]).dofIndices[0];
                    for (int r = 0; r < 3; r++) ue[a*3+r] = U[base+r];
                }
                double uKu = 0;
                double[][] ke = elemKe[ei];
                for (int a = 0; a < ndf; a++)
                    for (int b = 0; b < ndf; b++)
                        uKu += ue[a] * ke[a][b] * ue[b];
                double pScale = penalty * Math.pow(Math.max(rho[ei], 1e-6), penalty - 1);
                sens[ei] = -pScale * uKu;
            }

            // Filter sensitivities
            double[] sensFilt = new double[nElems];
            for (int i = 0; i < nElems; i++) {
                double sum = 0;
                for (int n = 0; n < neighbors.get(i).size(); n++) {
                    int j = neighbors.get(i).get(n);
                    double w = neighborWeights.get(i).get(n);
                    sum += w * rho[j] * sens[j];
                }
                sensFilt[i] = sumH[i] > 1e-30 ? sum / (sumH[i] * Math.max(rho[i], 1e-6)) : 0;
            }

            // OC update with bisection for Lagrange multiplier
            double l1 = 0, l2 = 1e9;
            double volSum;
            for (int bisect = 0; bisect < 50; bisect++) {
                double lm = (l1 + l2) / 2;
                volSum = 0;
                for (int i = 0; i < nElems; i++) {
                    double B = -sensFilt[i] / Math.max(lm, 1e-30);
                    double rhoNew_i = rho[i] * Math.pow(Math.max(B, 1e-12), 0.5);
                    rhoNew_i = Math.max(1e-6, Math.min(1.0, Math.max(rho[i] - move,
                            Math.min(rho[i] + move, rhoNew_i))));
                    rhoNew[i] = rhoNew_i;
                    volSum += rhoNew_i * elemVol[i];
                }

                double totalVol = 0;
                for (int i = 0; i < nElems; i++) totalVol += elemVol[i];
                double volFrac = volSum / totalVol;

                if (Math.abs(volFrac - targetVol) < 0.001) break;
                if (volFrac > targetVol) l1 = lm;
                else l2 = lm;
            }

            // Update and check convergence
            double change = 0;
            for (int i = 0; i < nElems; i++) {
                change += Math.abs(rhoNew[i] - rho[i]);
                rho[i] = rhoNew[i];
            }
            change /= nElems;

            if (change < 0.005 && iter > 5) break;
        }

        // Final volume fraction
        double totalVol = 0, usedVol = 0;
        for (int i = 0; i < nElems; i++) {
            totalVol += elemVol[i];
            usedVol += rho[i] * elemVol[i];
        }

        TopologyResult r = new TopologyResult();
        r.densities = rho;
        r.finalCompliance = compliance;
        r.finalVolumeFraction = usedVol / Math.max(totalVol, 1e-12);
        r.iterations = iter + 1;
        r.passed = r.finalVolumeFraction <= targetVol * 1.05;
        r.solveTimeMs = System.currentTimeMillis() - t0;
        return r;
    }

    private Vec3 cross(Vec3 a, Vec3 b) {
        return Vec3.of(a.y*b.z - a.z*b.y,
                       a.z*b.x - a.x*b.z,
                       a.x*b.y - a.y*b.x);
    }
}
