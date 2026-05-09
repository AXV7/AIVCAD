package com.example.aiparamcad.demo;

import com.example.aiparamcad.layer3.modeling.api.CadKernel;
import com.example.aiparamcad.layer3.modeling.booleans.BooleanEngine;
import com.example.aiparamcad.layer3.modeling.booleans.BooleanOp;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.operations.*;
import com.example.aiparamcad.layer3.modeling.primitives.PrimBuilder;
import com.example.aiparamcad.layer3.modeling.topology.GeometryFactory;
import com.example.aiparamcad.layer3.modeling.topology.Shell;

import java.io.File;

/**
 * Electric motor rotor:
 *   shaft + laminated core with conductor slots + end rings
 */
public class MotorRotorDemo {

    public static void main(String[] args) throws Exception {
        CadKernel cad = new CadKernel();
        GeometryFactory gf = cad.getGeometryFactory();
        PrimBuilder pb = new PrimBuilder(gf);

        // ── Parameters ──
        double shaftR     = 12;    // 轴半径
        double rotorR     = 55;    // 转子铁芯外半径
        double coreLen    = 100;   // 铁芯长度
        int    slotCount  = 18;    // 槽数
        double slotW      = 5;     // 槽宽
        double slotH      = 18;    // 槽深（径向）
        double slotMargin = 4;     // 槽口到外圆的距离
        double ringR      = 62;    // 端环外半径
        double ringW      = 8;     // 端环宽度

        // ── 1. Shaft ──
        Shell shaft = pb.solidCylinder(shaftR, coreLen + 20, -10);
        System.out.println("Shaft: " + shaft.faceCount() + " faces");

        // ── 2. Rotor core: solid cylinder ──
        Shell core = pb.solidCylinder(rotorR, coreLen, 0);
        System.out.println("Core: " + core.faceCount() + " faces");

        // ── 3. Slot cutters ──
        // At angle 0 (+X axis): X=radial, Y=tangential, Z=axial
        // Box: X=slotH (depth), Y=slotW (width), Z=coreLen+4 (axial margin)
        double slotCenterR = rotorR - slotMargin - slotH / 2.0;
        Shell slotCutter = pb.box(slotH, slotW, coreLen + 4);
        slotCutter = TransformUtil.transformShell(slotCutter,
                new Vec3(slotCenterR, 0, 0), Vec3.UNIT_Z, 0, gf);

        // Circular pattern around Z axis
        Shell allSlots = new PatternOperation(gf).circular(
                slotCutter, Vec3.ZERO, Vec3.UNIT_Z, slotCount, 2 * Math.PI);
        System.out.println("All slots: " + allSlots.faceCount() + " faces");

        // ── 4. Subtract slots from core ──
        Shell slottedCore = BooleanEngine.compute(core, allSlots, BooleanOp.SUBTRACT, gf);
        System.out.println("Slotted core: " + slottedCore.faceCount() + " faces");

        // ── 5. Subtract shaft from slotted core (shaft bore) ──
        slottedCore = BooleanEngine.compute(slottedCore, shaft, BooleanOp.SUBTRACT, gf);

        // Add shaft as a separate body (it's already inside)
        Shell rotor = BooleanEngine.compute(slottedCore, shaft, BooleanOp.UNION, gf);
        System.out.println("Rotor with shaft: " + rotor.faceCount() + " faces");

        // ── 6. End rings (squirrel cage) ──
        // Top ring
        Shell topRing = pb.solidCylinder(ringR, ringW, 0);
        double topZ = coreLen / 2.0 - ringW / 2.0;
        topRing = TransformUtil.transformShell(topRing,
                new Vec3(0, 0, topZ), Vec3.UNIT_Z, 0, gf);

        // Subtract ring bore
        Shell ringBore = pb.solidCylinder(rotorR, ringW + 2, -1);
        ringBore = TransformUtil.transformShell(ringBore,
                new Vec3(0, 0, topZ), Vec3.UNIT_Z, 0, gf);
        topRing = BooleanEngine.compute(topRing, ringBore, BooleanOp.SUBTRACT, gf);

        rotor = BooleanEngine.compute(rotor, topRing, BooleanOp.UNION, gf);

        // Bottom ring
        Shell bottomRing = pb.solidCylinder(ringR, ringW, 0);
        double botZ = -coreLen / 2.0 + ringW / 2.0;
        bottomRing = TransformUtil.transformShell(bottomRing,
                new Vec3(0, 0, botZ), Vec3.UNIT_Z, 0, gf);
        ringBore = pb.solidCylinder(rotorR, ringW + 2, -1);
        ringBore = TransformUtil.transformShell(ringBore,
                new Vec3(0, 0, botZ), Vec3.UNIT_Z, 0, gf);
        bottomRing = BooleanEngine.compute(bottomRing, ringBore, BooleanOp.SUBTRACT, gf);

        rotor = BooleanEngine.compute(rotor, bottomRing, BooleanOp.UNION, gf);
        System.out.println("Rotor + end rings: " + rotor.faceCount() + " faces");

        // ── 7. Export ──
        String path = "E:/java/AI-ParamCAD/output_parts/motor_rotor.step";
        new File(path).getParentFile().mkdirs();
        cad.saveStep(rotor, path);
        System.out.println("\nExported: " + path);
        System.out.println("Volume: " + String.format("%.0f", cad.getVolume(rotor)) + " mm³");
        System.out.println("Faces: " + rotor.faceCount());
    }
}
