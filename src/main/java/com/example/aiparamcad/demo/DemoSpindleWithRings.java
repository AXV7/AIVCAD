package com.example.aiparamcad.demo;

import com.example.aiparamcad.layer3.modeling.booleans.BooleanEngine;
import com.example.aiparamcad.layer3.modeling.booleans.BooleanOp;
import com.example.aiparamcad.layer3.modeling.primitives.PrimBuilder;
import com.example.aiparamcad.layer3.modeling.topology.GeometryFactory;
import com.example.aiparamcad.layer3.modeling.topology.Shell;
import com.example.aiparamcad.layer5.export.StepExporter;

import java.io.File;

/**
 * 底座 + 细段轴 + 垂直双外环 + 粗段轴 + 环状凹槽
 *
 *   z=0..5    底座      r=45  φ90
 *   z=5..50   细段轴    r=15  φ30
 *   z=10..20  小外环    外φ42 内φ34 (间隙2mm)
 *   z=35..45  大外环    外φ60 内φ46 (间隙2mm)
 *             两环间距 15mm
 *   z=50..120 粗段轴    r=25  φ50
 *   z=85..95  环状凹槽  r=18  φ36 (粗段中间, 深7mm)
 */
public class DemoSpindleWithRings {

    public static void main(String[] args) throws Exception {
        GeometryFactory gf = new GeometryFactory();
        PrimBuilder pb = new PrimBuilder(gf);

        System.out.println("=== 底座 + 细段 + 双外环(垂直排列) + 粗段 + 凹槽 ===\n");

        // ═══════════════════════════════════════════════
        // 1. 轴体
        // ═══════════════════════════════════════════════
        double[][] shaftSegments = {
                {45, 0, 5},     // 底座 r=45 (φ90)
                {15, 5, 50},    // 细段 r=15 (φ30), z=5..50
                {25, 50, 85},   // 粗段 r=25 (φ50)
                {18, 85, 95},   // 环状凹槽 r=18 (φ36)
                {25, 95, 120},  // 粗段 r=25
        };
        Shell shaft = pb.steppedShaft(shaftSegments);
        System.out.printf("轴体: %d 个面 (底座φ90 + 细段φ30 + 粗段φ50 + 凹槽φ36)%n",
                shaft.faceCount());

        // ═══════════════════════════════════════════════
        // 2. 双外环 (垂直排列, 间距大)
        // ═══════════════════════════════════════════════
        System.out.println("\n--- 双外环 (垂直排列, 间距25mm) ---");

        // 小外环: z=10..20, 外φ42 内φ34
        Shell ringSmall = createRing(pb, gf, 21, 17, 10, 20);
        System.out.printf("  小外环: z=10..20, 外φ42 内φ34 (间隙2mm), %d 面%n",
                ringSmall.faceCount());

        // 大外环: z=35..45, 外φ60 内φ46
        Shell ringLarge = createRing(pb, gf, 30, 23, 35, 45);
        System.out.printf("  大外环: z=35..45, 外φ60 内φ46 (间隙2mm), %d 面%n",
                ringLarge.faceCount());

        System.out.println("  两环垂直间距: 25mm");

        // ═══════════════════════════════════════════════
        // 3. 导出
        // ═══════════════════════════════════════════════
        new File("output_parts").mkdirs();
        String stepPath = "output_parts/SpindleAssembly.step";
        StepExporter.exportMultiple(
                java.util.Arrays.asList(shaft, ringSmall, ringLarge), stepPath);
        System.out.println("\nSTEP: " + new File(stepPath).getAbsolutePath());

        System.out.println("\nDone.");
    }

    /**
     * 创建空心环: 外圆柱 − 内圆柱。
     * 内圆柱的上下各超出 1mm，避免顶底面与外圆柱共面导致布尔失效。
     */
    private static Shell createRing(PrimBuilder pb, GeometryFactory gf,
                                    double outerR, double innerR,
                                    double zStart, double zEnd) {
        double h = zEnd - zStart;
        Shell outer = pb.solidCylinder(outerR, h, zStart);
        // 内圆柱加长，上下各超出 1mm
        Shell inner = pb.solidCylinder(innerR, h + 2, zStart - 1);
        return BooleanEngine.compute(outer, inner, BooleanOp.SUBTRACT, gf);
    }
}
