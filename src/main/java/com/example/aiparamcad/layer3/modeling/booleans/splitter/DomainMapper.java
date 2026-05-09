package com.example.aiparamcad.layer3.modeling.booleans.splitter;

import com.example.aiparamcad.layer3.modeling.geometry.surface.Surface;
import com.example.aiparamcad.layer3.modeling.math.Vec3;
import com.example.aiparamcad.layer3.modeling.topology.Loop;
import com.example.aiparamcad.layer3.modeling.topology.CoEdge;
import com.example.aiparamcad.layer3.modeling.topology.Edge;
import com.example.aiparamcad.layer3.modeling.topology.Vertex;
import com.example.aiparamcad.layer3.modeling.booleans.intersection.Pcurve2D;

import java.util.List;
import java.util.ArrayList;

/**
 * 将三维面映射到二维参数域的接口。
 * 每个曲面类型提供一个实现，用于提取面的边界多边形和投影点。
 */
public interface DomainMapper {

    /** 将三维点投影到面的参数域 (u,v) */
    double[] toParams(Vec3 point);

    /** 将参数域 (u,v) 映射回三维点 */
    Vec3 to3D(double u, double v);

    /** 将一个三维边界环（Loop）转换为参数域上的二维多边形点列表（按顺序） */
    List<double[]> loopToPolygon(Loop loop);

    /** 将一根三维边离散为一组二维点（用于形成pcurve） */
    List<double[]> edgeToPcurve(Edge edge, boolean reversed);
}