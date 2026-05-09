package com.example.aiparamcad.layer3.modeling.assembly;

import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.Shell;

import java.util.*;

/**
 * 装配体支持：组件、变换、装配结构。
 *
 * 每个组件包含一个 Shell 和一个 4x4 变换矩阵（位置 + 方向）。
 */
public class Assembly {

    private final String name;
    private final List<AssemblyComponent> components = new ArrayList<>();

    public Assembly(String name) {
        this.name = name;
    }

    public Assembly addComponent(String name, Shell shell, Vec3 position) {
        components.add(new AssemblyComponent(name, shell, position, Vec3.UNIT_Z, 0));
        return this;
    }

    public Assembly addComponent(String name, Shell shell, Vec3 position, Vec3 axis, double angle) {
        components.add(new AssemblyComponent(name, shell, position, axis, angle));
        return this;
    }

    public List<AssemblyComponent> getComponents() { return Collections.unmodifiableList(components); }
    public String getName() { return name; }
    public int componentCount() { return components.size(); }

    @Override
    public String toString() {
        return String.format("Assembly[%s, components=%d]", name, components.size());
    }
}
