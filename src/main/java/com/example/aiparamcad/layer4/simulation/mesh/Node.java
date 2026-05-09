package com.example.aiparamcad.layer4.simulation.mesh;

public class Node {
    public int id;
    public double x, y, z;
    public int[] dofIndices = new int[3]; // [ux, uy, uz]

    public Node(int id, double x, double y, double z) {
        this.id = id;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public double[] asArray() {
        return new double[]{x, y, z};
    }

    @Override
    public String toString() {
        return String.format("Node[%d](%.2f,%.2f,%.2f)", id, x, y, z);
    }
}
