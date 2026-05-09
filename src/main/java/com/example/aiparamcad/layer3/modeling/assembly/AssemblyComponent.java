package com.example.aiparamcad.layer3.modeling.assembly;

import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.Shell;

/** 装配体中的单个组件：Shell + 位置 + 旋转变换 */
public class AssemblyComponent {
    public final String name;
    public final Shell shell;
    public final Vec3 position;
    public final Vec3 rotationAxis;
    public final double rotationAngle;

    public AssemblyComponent(String name, Shell shell, Vec3 position,
                              Vec3 rotationAxis, double rotationAngle) {
        this.name = name;
        this.shell = shell;
        this.position = position;
        this.rotationAxis = rotationAxis.normalize();
        this.rotationAngle = rotationAngle;
    }

    @Override
    public String toString() {
        return String.format("Component[%s, pos=%s, angle=%.1f]",
                name, position, Math.toDegrees(rotationAngle));
    }
}
