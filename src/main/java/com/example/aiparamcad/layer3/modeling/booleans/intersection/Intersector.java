package com.example.aiparamcad.layer3.modeling.booleans.intersection;

import com.example.aiparamcad.layer3.modeling.topology.Face;
import java.util.List;

/**
 * 曲面-曲面求交器接口。
 * 每个实现类处理一种特定的曲面组合，返回交线列表。
 */
public interface Intersector {
    /**
     * 计算两个面的交线。
     * @param faceA 第一个面
     * @param faceB 第二个面
     * @return 交线列表（可能为空，表示无有效交线）
     */
    List<IntersectionCurve> intersect(Face faceA, Face faceB);
}