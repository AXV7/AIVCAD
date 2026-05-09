package com.example.aiparamcad.layer3.modeling.operations;

import com.example.aiparamcad.layer3.modeling.analysis.Analysis;
import com.example.aiparamcad.layer3.modeling.booleans.*;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.primitives.PrimBuilder;
import com.example.aiparamcad.layer3.modeling.topology.*;

/**
 * 拔模操作：对侧面施加拔模角度。
 * 通过构建锥形工具体并与原始体求交实现拔模。
 */
public class DraftOperation {

    private final GeometryFactory gf;

    public DraftOperation(GeometryFactory gf) {
        this.gf = gf;
    }

    /**
     * 对实体侧面施加拔模角度。
     * @param target 目标实体
     * @param angleRad 拔模角度（弧度，正值为向内收缩）
     * @return 拔模后的实体
     */
    public Shell draft(Shell target, double angleRad) {
        if (angleRad <= 0 || angleRad >= Math.PI / 2)
            throw new IllegalArgumentException("Draft angle must be in (0, π/2)");

        Analysis.BoundingBox bb = Analysis.getBoundingBox(target);
        double bw = bb.size().x, bd = bb.size().y, bh = bb.size().z;

        // 构建拔模锥形体：底大顶小，与原始体求交切除侧面
        double topInset = bh * Math.tan(angleRad);
        double baseR = Math.max(bw, bd) / 2 + topInset;
        double topR = Math.max(bw, bd) / 2;
        if (topR <= 0) return target;

        PrimBuilder pb = new PrimBuilder(gf);
        Shell cone = pb.solidCone(baseR, topR, bh, bb.min.z);

        return BooleanEngine.compute(target, cone, BooleanOp.INTERSECT, gf);
    }
}
