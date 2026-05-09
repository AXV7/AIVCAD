package com.example.aiparamcad.layer4.simulation.physics;

import com.example.aiparamcad.layer3.modeling.topology.Shell;
import com.example.aiparamcad.layer4.simulation.*;
import com.example.aiparamcad.layer4.simulation.fea.*;
import com.example.aiparamcad.layer4.simulation.mesh.Mesh;
import com.example.aiparamcad.layer4.simulation.mesh.Node;

import java.util.*;

/**
 * Linear buckling analysis via geometric stiffness K_σ.
 * Solves (K + λ·K_σ)·φ = 0 for buckling load multipliers λ.
 */
public class BucklingAnalysis extends PhysicsSolver<BucklingResult> {

    @Override
    public PhysicsType getType() { return PhysicsType.BUCKLING; }

    @Override
    public BucklingResult solve(Shell shell, List<LoadCase> loadCases) {
        long t0 = System.currentTimeMillis();
        int nDofs = nNodes * 3;
        double E = material.elasticModulus, nu = material.poissonRatio;
        int nModes = config.numBucklingModes;

        // DOF assignment
        for (int i = 0; i < nNodes; i++) {
            mesh.nodes.get(i).dofIndices[0] = i * 3;
            mesh.nodes.get(i).dofIndices[1] = i * 3 + 1;
            mesh.nodes.get(i).dofIndices[2] = i * 3 + 2;
        }

        // 1. Run static analysis to get element stresses
        PhysicsSimulator sim = new PhysicsSimulator(new StructuredHexMeshGenerator());
        FEAResult staticResult = sim.simulate(shell, material, loadCases, config);
        double[] u = staticResult.displacementField;

        // 2. Assemble K and K_σ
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

        List<Integer> freeDofs = new ArrayList<>();
        int[] dofMap = new int[nDofs];
        Arrays.fill(dofMap, -1);
        for (int i = 0; i < nDofs; i++)
            if (!constrainedDofs.contains(i)) {
                dofMap[i] = freeDofs.size();
                freeDofs.add(i);
            }
        int nFree = freeDofs.size();

        // Assemble K and K_σ with free-DOF reduction
        SparseMatrix[] KGeo = ElementAssembler.assembleTwoReduced(
                mesh, nDofs, 3, mesh.allElements(), dofMap,
                (nodeIds, en, mats) -> {
                    int nn = nodeIds.length;
                    if (nn == 8) {
                        mats[0] = Hex8Stiffness.stiffness(en, E, nu);
                        double[] ue = new double[24];
                        for (int a = 0; a < 8; a++) {
                            int base = mesh.nodes.get(nodeIds[a]).dofIndices[0];
                            for (int r = 0; r < 3; r++) ue[a*3+r] = u[base+r];
                        }
                        double[][] gpStress = Hex8Stiffness.elementStress(en, ue, E, nu);
                        double sxx=0, syy=0, szz=0, sxy=0, syz=0, szx=0;
                        for (double[] gp : gpStress) {
                            sxx += gp[0]; syy += gp[1]; szz += gp[2];
                            sxy += gp[3]; syz += gp[4]; szx += gp[5];
                        }
                        sxx /= 8; syy /= 8; szz /= 8; sxy /= 8; syz /= 8; szx /= 8;
                        mats[1] = geometricStiffness(en, sxx, syy, szz, sxy, syz, szx);
                    } else {
                        mats[0] = Tet4Stiffness.stiffness(en, E, nu);
                        double[] ue = new double[12];
                        for (int a = 0; a < 4; a++) {
                            int base = mesh.nodes.get(nodeIds[a]).dofIndices[0];
                            for (int r = 0; r < 3; r++) ue[a*3+r] = u[base+r];
                        }
                        double[] es = Tet4Stiffness.elementStress(en, ue, E, nu);
                        mats[1] = tetGeometricStiffness(en, es[0], es[1], es[2], es[3], es[4], es[5]);
                    }
                });
        SparseMatrix Kfree = KGeo[0];
        SparseMatrix KgFree = KGeo[1];

        // Get K matrix to compute eigenvalues
        double[] multipliers = new double[nModes];

        // Use Rayleigh quotient approximation from inverse iteration
        SparseMatrix.CSR Kcsr = Kfree.toCSR();
        Random rng = new Random(42);

        for (int m = 0; m < nModes; m++) {
            double[] x = new double[nFree];
            for (int i = 0; i < nFree; i++) x[i] = rng.nextDouble() * 2 - 1;

            for (int iter = 0; iter < 10; iter++) {
                double[] Kx = new double[nFree];
                for (var rowEntry : Kfree.getData().entrySet()) {
                    int ri = rowEntry.getKey();
                    double sum = 0;
                    for (var col : rowEntry.getValue().entrySet())
                        sum += col.getValue() * x[col.getKey()];
                    Kx[ri] = sum;
                }

                double[] xNew = CGSolver.solve(Kcsr, Kx, 1e-8, 500);
                double norm = Math.sqrt(dot(xNew, xNew));
                if (norm > 1e-30)
                    for (int i = 0; i < nFree; i++) xNew[i] /= norm;
                System.arraycopy(xNew, 0, x, 0, nFree);
            }

            // Rayleigh quotient: λ = - (x^T·K·x) / (x^T·K_σ·x)
            double[] Kx = new double[nFree];
            double[] Kgx = new double[nFree];
            for (var rowEntry : Kfree.getData().entrySet()) {
                int ri = rowEntry.getKey();
                double sumK=0, sumKg=0;
                for (var col : rowEntry.getValue().entrySet()) {
                    sumK += col.getValue() * x[col.getKey()];
                }
                Kx[ri] = sumK;
            }
            for (var rowEntry : KgFree.getData().entrySet()) {
                int ri = rowEntry.getKey();
                double sum = 0;
                for (var col : rowEntry.getValue().entrySet())
                    sum += col.getValue() * x[col.getKey()];
                Kgx[ri] = sum;
            }

            double kRay = dot(x, Kx);
            double kgRay = dot(x, Kgx);
            multipliers[m] = kgRay != 0 ? -kRay / kgRay : 1e6;
        }

        Arrays.sort(multipliers);

        BucklingResult r = new BucklingResult();
        r.loadMultipliers = multipliers;
        r.modeShapes = new double[nModes][nDofs];
        r.passed = multipliers[0] > 1.0;
        r.solveTimeMs = System.currentTimeMillis() - t0;
        r.metadata.put("staticResult", staticResult);
        return r;
    }

    private double[][] geometricStiffness(double[][] nodes, double sxx, double syy, double szz,
                                          double sxy, double syz, double szx) {
        double[][] kg = new double[24][24];

        for (double[] g : Hex8Utils.GAUSS_POINTS) {
            double xi=g[0], eta=g[1], zeta=g[2];
            double[][] dN = Hex8Utils.shapeDerivatives(xi, eta, zeta);
            double[][] J = Hex8Utils.jacobian(dN, nodes);
            double detJ = Hex8Utils.determinant3(J);
            double[][] invJ = Hex8Utils.inverse3(J, detJ);
            double[][] dNp = Hex8Utils.physicalDerivatives(dN, invJ);

            double w = Math.abs(detJ);
            // [dN/dx, dN/dy, dN/dz]^T · [σ] · [dN/dx, dN/dy, dN/dz]
            for (int a=0;a<8;a++) {
                for (int b=0;b<8;b++) {
                    double dNax=dNp[a][0], dNay=dNp[a][1], dNaz=dNp[a][2];
                    double dNbx=dNp[b][0], dNby=dNp[b][1], dNbz=dNp[b][2];
                    double gab = (dNax*sxx*dNbx + dNay*sxy*dNbx + dNaz*szx*dNbx
                            + dNax*sxy*dNby + dNay*syy*dNby + dNaz*syz*dNby
                            + dNax*szx*dNbz + dNay*syz*dNbz + dNaz*szz*dNbz) * w;
                    for (int i=0;i<3;i++) kg[a*3+i][b*3+i] += gab;
                }
            }
        }
        return kg;
    }

    private double[][] tetGeometricStiffness(double[][] nodes, double sxx, double syy, double szz,
                                              double sxy, double syz, double szx) {
        double[][] kg = new double[12][12];

        double[][] dN = Tet4Utils.shapeDerivatives();
        double[][] J = Tet4Utils.jacobian(nodes);
        double detJ = Hex8Utils.determinant3(J);
        double[][] invJ = Hex8Utils.inverse3(J, detJ);
        double[][] dNp = Hex8Utils.physicalDerivatives(dN, invJ);

        double vol = Math.abs(detJ) / 6.0;

        for (int a = 0; a < 4; a++) {
            for (int b = 0; b < 4; b++) {
                double dNax = dNp[a][0], dNay = dNp[a][1], dNaz = dNp[a][2];
                double dNbx = dNp[b][0], dNby = dNp[b][1], dNbz = dNp[b][2];
                double gab = (dNax*sxx*dNbx + dNay*sxy*dNbx + dNaz*szx*dNbx
                        + dNax*sxy*dNby + dNay*syy*dNby + dNaz*syz*dNby
                        + dNax*szx*dNbz + dNay*syz*dNbz + dNaz*szz*dNbz) * vol;
                for (int i = 0; i < 3; i++) kg[a*3+i][b*3+i] += gab;
            }
        }
        return kg;
    }

    private double dot(double[] a, double[] b) {
        double s=0; for(int i=0;i<a.length;i++) s+=a[i]*b[i]; return s;
    }

}
