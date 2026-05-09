package com.example.aiparamcad.layer4.simulation.mesh;

public enum ElementType {
    TET4(4, 12),
    TET10(10, 30),
    HEX8(8, 24);

    public final int nodesPerElement;
    public final int dofPerElement;

    ElementType(int nodes, int dof) {
        this.nodesPerElement = nodes;
        this.dofPerElement = dof;
    }
}
