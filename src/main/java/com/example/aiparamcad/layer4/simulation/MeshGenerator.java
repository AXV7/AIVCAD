package com.example.aiparamcad.layer4.simulation;

import com.example.aiparamcad.layer4.simulation.mesh.Mesh;
import com.example.aiparamcad.layer3.modeling.topology.Shell;

public interface MeshGenerator {
    Mesh generate(Shell shell, double elementSize);
}
