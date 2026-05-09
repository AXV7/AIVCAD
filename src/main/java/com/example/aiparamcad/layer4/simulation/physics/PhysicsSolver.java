package com.example.aiparamcad.layer4.simulation.physics;

import com.example.aiparamcad.layer3.modeling.topology.Shell;
import com.example.aiparamcad.layer4.simulation.*;
import com.example.aiparamcad.layer4.simulation.mesh.Mesh;
import com.example.aiparamcad.layer4.simulation.mesh.Node;

import java.util.*;

public abstract class PhysicsSolver<T extends PhysicsResult> {

    protected Mesh mesh;
    protected int nNodes;
    protected Material material;
    protected SimulationConfig config;
    protected double[][] elemNodes = new double[8][3]; // work buffer (resized as needed)

    public void initialize(Mesh mesh, Material material, SimulationConfig config) {
        this.mesh = mesh;
        this.nNodes = mesh.nodeCount();
        this.material = material;
        this.config = config;
    }

    public abstract PhysicsType getType();

    public abstract T solve(Shell shell, List<LoadCase> loadCases);

    /** Copy element node coordinates into work buffer (handles hex and tet). */
    protected void loadElemNodes(Mesh.ElementRef elem) {
        int[] nids = elem.nodeIds();
        int nn = nids.length;
        if (elemNodes.length < nn) elemNodes = new double[nn][3];
        for (int a = 0; a < nn; a++) {
            Node nd = mesh.nodes.get(nids[a]);
            elemNodes[a][0] = nd.x;
            elemNodes[a][1] = nd.y;
            elemNodes[a][2] = nd.z;
        }
    }
}
