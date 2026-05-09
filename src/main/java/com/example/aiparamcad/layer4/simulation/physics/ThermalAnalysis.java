package com.example.aiparamcad.layer4.simulation.physics;

import com.example.aiparamcad.layer3.modeling.topology.Shell;
import com.example.aiparamcad.layer4.simulation.*;
import com.example.aiparamcad.layer4.simulation.fea.*;
import com.example.aiparamcad.layer4.simulation.load.*;
import com.example.aiparamcad.layer4.simulation.mesh.Mesh;
import com.example.aiparamcad.layer4.simulation.mesh.Node;

import java.util.*;

/**
 * Steady-state heat conduction FEA.
 * 1 DOF (temperature) per node. Element thermal stiffness ke (8×8).
 */
public class ThermalAnalysis extends PhysicsSolver<ThermalResult> {

    @Override
    public PhysicsType getType() { return PhysicsType.THERMAL; }

    /** Typed API: solve with domain-specific thermal boundary conditions. */
    public ThermalResult solveThermal(Shell shell, List<ThermalLoad> thermalLoads) {
        return solveInternal(shell, thermalLoads);
    }

    @Override
    public ThermalResult solve(Shell shell, List<LoadCase> loadCases) {
        List<ThermalLoad> thermalLoads = new ArrayList<>();
        for (LoadCase lc : loadCases) thermalLoads.add(lc.toThermal());
        return solveInternal(shell, thermalLoads);
    }

    private ThermalResult solveInternal(Shell shell, List<ThermalLoad> thermalLoads) {
        long t0 = System.currentTimeMillis();
        int nDofs = nNodes;
        double k = material.thermalConductivity;

        SparseMatrix K = new SparseMatrix(nDofs);
        double[] f = new double[nDofs];

        // Assemble thermal stiffness
        K = ElementAssembler.assembleSingle(mesh, nDofs, 1, mesh.allElements(),
                (nodeIds, en, mats) -> mats[0] = nodeIds.length == 8
                        ? thermalKe(k, en) : tetThermalKe(k, en));

        // Apply boundary conditions
        Set<Integer> fixedTempNodes = new HashSet<>();
        double penalty = 1e12;

        for (ThermalLoad tl : thermalLoads) {
            Set<Integer> faceNodes = mesh.boundaryNodeSets.get(tl.targetFace());
            if (faceNodes == null || faceNodes.isEmpty()) continue;

            switch (tl) {
                case ConvectionBC c -> {
                    List<Node> fn = nodesFromIds(faceNodes);
                    double totalArea = Hex8Utils.estimateFaceArea(fn);
                    double areaPerNode = totalArea / faceNodes.size();
                    double hA = c.heatTransferCoeff_W_mm2K() * areaPerNode;
                    for (int nid : faceNodes) {
                        K.add(nid, nid, hA);
                        f[nid] += hA * c.ambientTemp_C();
                    }
                }
                case FixedTemperatureBC ft -> {
                    for (int nid : faceNodes) {
                        fixedTempNodes.add(nid);
                        f[nid] = penalty * ft.temperature_C();
                    }
                }
            }
        }

        // Penalty for fixed temperature nodes
        for (int nid : fixedTempNodes) {
            K.add(nid, nid, penalty);
        }

        // If no fixed temperatures, fix "bottom" face at ambient
        if (fixedTempNodes.isEmpty()) {
            Set<Integer> botNodes = mesh.boundaryNodeSets.get("bottom");
            if (botNodes != null) {
                double tFixed = config.ambientTemperature;
                for (int nid : botNodes) {
                    K.add(nid, nid, penalty);
                    f[nid] = penalty * tFixed;
                }
            }
        }

        // Solve
        SparseMatrix.CSR Kcsr = K.toCSR();
        double[] T = CGSolver.solve(Kcsr, f, config.solverTolerance, config.maxSolverIterations);

        // Compute heat flux per node
        double[] flux = new double[nNodes];
        int[] fluxCount = new int[nNodes];
        for (Mesh.ElementRef elem : mesh.allElements()) {
            loadElemNodes(elem);
            int nn = elem.nodeCount();
            int[] nids = elem.nodeIds();
            double[] Te = new double[nn];
            for (int a = 0; a < nn; a++) Te[a] = T[nids[a]];
            double[] grad = (nn == 8) ? temperatureGradient(Te) : tetTemperatureGradient(Te);
            double mag = Math.sqrt(grad[0]*grad[0] + grad[1]*grad[1] + grad[2]*grad[2]);
            for (int a = 0; a < nn; a++) {
                int nid = nids[a];
                flux[nid] += mag * k;
                fluxCount[nid]++;
            }
        }
        for (int i = 0; i < nNodes; i++)
            if (fluxCount[i] > 0) flux[i] /= fluxCount[i];

        double maxT = -1e9, minT = 1e9;
        for (double t : T) {
            if (t > maxT) maxT = t;
            if (t < minT) minT = t;
        }

        ThermalResult r = new ThermalResult();
        r.temperatures = T;
        r.heatFlux = flux;
        r.maxTemperature = maxT;
        r.minTemperature = minT;
        r.passed = true;
        r.solveTimeMs = System.currentTimeMillis() - t0;
        return r;
    }

    private double[][] thermalKe(double k, double[][] en) {
        double[][] ke = new double[8][8];

        for (double[] g : Hex8Utils.GAUSS_POINTS) {
            double xi = g[0], eta = g[1], zeta = g[2];
            double[][] dN = Hex8Utils.shapeDerivatives(xi, eta, zeta);
            double[][] J = Hex8Utils.jacobian(dN, en);
            double detJ = Hex8Utils.determinant3(J);
            double[][] invJ = Hex8Utils.inverse3(J, detJ);
            double[][] dNp = Hex8Utils.physicalDerivatives(dN, invJ);

            double w = Math.abs(detJ);
            for (int a = 0; a < 8; a++)
                for (int b = 0; b < 8; b++)
                    ke[a][b] += k * (dNp[a][0]*dNp[b][0] + dNp[a][1]*dNp[b][1] + dNp[a][2]*dNp[b][2]) * w;
        }
        return ke;
    }

    private double[][] tetThermalKe(double k, double[][] en) {
        double[][] ke = new double[4][4];

        double[][] dN = Tet4Utils.shapeDerivatives();
        double[][] J = Tet4Utils.jacobian(en);
        double detJ = Hex8Utils.determinant3(J);
        double[][] invJ = Hex8Utils.inverse3(J, detJ);
        double[][] dNp = Hex8Utils.physicalDerivatives(dN, invJ);

        double vol = Math.abs(detJ) / 6.0;
        for (int a = 0; a < 4; a++)
            for (int b = 0; b < 4; b++)
                ke[a][b] = k * (dNp[a][0]*dNp[b][0] + dNp[a][1]*dNp[b][1] + dNp[a][2]*dNp[b][2]) * vol;
        return ke;
    }

    /** Compute TET4 temperature gradient. Returns {dT/dx, dT/dy, dT/dz}. */
    private double[] tetTemperatureGradient(double[] Te) {
        double[][] dN = Tet4Utils.shapeDerivatives();
        double[][] J = Tet4Utils.jacobian(elemNodes);
        double detJ = Hex8Utils.determinant3(J);
        double[][] invJ = Hex8Utils.inverse3(J, detJ);

        double[] grad = new double[3];
        for (int a = 0; a < 4; a++) {
            double dNx = invJ[0][0]*dN[a][0] + invJ[0][1]*dN[a][1] + invJ[0][2]*dN[a][2];
            double dNy = invJ[1][0]*dN[a][0] + invJ[1][1]*dN[a][1] + invJ[1][2]*dN[a][2];
            double dNz = invJ[2][0]*dN[a][0] + invJ[2][1]*dN[a][1] + invJ[2][2]*dN[a][2];
            grad[0] += dNx * Te[a];
            grad[1] += dNy * Te[a];
            grad[2] += dNz * Te[a];
        }
        return grad;
    }

    /** Compute temperature gradient at element center. Returns {dT/dx, dT/dy, dT/dz}. */
    private double[] temperatureGradient(double[] Te) {
        double[][] dN = Hex8Utils.shapeDerivatives(0, 0, 0);
        double[][] J = Hex8Utils.jacobian(dN, elemNodes);
        double detJ = Hex8Utils.determinant3(J);
        double[][] invJ = Hex8Utils.inverse3(J, detJ);

        double[] grad = new double[3]; // {dT/dx, dT/dy, dT/dz}
        for (int a = 0; a < 8; a++) {
            double dNx = invJ[0][0]*dN[a][0] + invJ[0][1]*dN[a][1] + invJ[0][2]*dN[a][2];
            double dNy = invJ[1][0]*dN[a][0] + invJ[1][1]*dN[a][1] + invJ[1][2]*dN[a][2];
            double dNz = invJ[2][0]*dN[a][0] + invJ[2][1]*dN[a][1] + invJ[2][2]*dN[a][2];
            grad[0] += dNx * Te[a];
            grad[1] += dNy * Te[a];
            grad[2] += dNz * Te[a];
        }
        return grad;
    }

    private List<Node> nodesFromIds(Set<Integer> faceNodes) {
        List<Node> result = new ArrayList<>();
        for (int nid : faceNodes) result.add(mesh.nodes.get(nid));
        return result;
    }
}
