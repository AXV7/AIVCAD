package com.example.aiparamcad.layer4.simulation.mesh;

import com.example.aiparamcad.layer4.simulation.MeshGenerator;
import com.example.aiparamcad.layer3.modeling.topology.Shell;

import java.util.*;

public class Mesh {
    public List<Node> nodes = new ArrayList<>();
    public List<HexElementRef> hexElements = new ArrayList<>();
    public List<TetElementRef> tetElements = new ArrayList<>();
    /** boundarySet name → node ids */
    public Map<String, Set<Integer>> boundaryNodeSets = new LinkedHashMap<>();
    public double elementSize;

    /** Polymorphic element interface for unified hex/tet iteration. */
    public sealed interface ElementRef permits HexElementRef, TetElementRef {
        int id();
        int[] nodeIds();
        int nodeCount();
    }

    public static final class HexElementRef implements ElementRef {
        public int id;
        public int[] nodeIds = new int[8];

        public HexElementRef(int id, int[] nodeIds) {
            this.id = id;
            this.nodeIds = nodeIds.clone();
        }

        @Override public int id() { return id; }
        @Override public int[] nodeIds() { return nodeIds; }
        @Override public int nodeCount() { return 8; }
    }

    public static final class TetElementRef implements ElementRef {
        public int id;
        public int[] nodeIds = new int[4];

        public TetElementRef(int id, int[] nodeIds) {
            this.id = id;
            this.nodeIds = nodeIds.clone();
        }

        @Override public int id() { return id; }
        @Override public int[] nodeIds() { return nodeIds; }
        @Override public int nodeCount() { return 4; }
    }

    public int nodeCount() { return nodes.size(); }
    public int elementCount() { return hexElements.size() + tetElements.size(); }

    /** Unified element list for iteration over both hex and tet elements. */
    public List<ElementRef> allElements() {
        List<ElementRef> all = new ArrayList<>(hexElements.size() + tetElements.size());
        all.addAll(hexElements);
        all.addAll(tetElements);
        return all;
    }

    /** Convenience: mesh a shell using the given generator */
    public static Mesh generate(Shell shell, double elementSize, MeshGenerator generator) {
        return generator.generate(shell, elementSize);
    }

    @Override
    public String toString() {
        return String.format("Mesh[nodes=%d, hex=%d, tet=%d, boundaries=%s]",
                nodes.size(), hexElements.size(), tetElements.size(), boundaryNodeSets.keySet());
    }
}
