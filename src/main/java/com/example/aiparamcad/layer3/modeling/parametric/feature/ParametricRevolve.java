package com.example.aiparamcad.layer3.modeling.parametric.feature;

import com.example.aiparamcad.layer3.modeling.operations.*;
import com.example.aiparamcad.layer3.modeling.parametric.*;
import com.example.aiparamcad.layer3.modeling.parametric.sketch.*;
import com.example.aiparamcad.layer3.modeling.topology.*;
import java.util.List;

/**
 * 参数化旋转特征。
 * 绑定：草图轮廓 + 角度参数 + 分段数。
 */
public class ParametricRevolve extends ParametricFeature {

    private final Sketch sketch;
    private final String angleParamName;
    private final int segments;
    private final DimensionTable dimensions;
    private final GeometryFactory gf;

    public ParametricRevolve(String name, Sketch sketch, String angleParamName,
                             int segments, DimensionTable dimensions, GeometryFactory gf) {
        super(name);
        this.sketch = sketch;
        this.angleParamName = angleParamName;
        this.segments = segments;
        this.dimensions = dimensions;
        this.gf = gf;
    }

    @Override
    public Shell rebuild() {
        double angle = dimensions.getValue(angleParamName);
        List<double[]> profile = sketch.exportProfile();
        if (profile.size() < 3) {
            cachedShell = null;
            return null;
        }
        Profile2D p = new Profile2D(profile);
        RevolveOperation op = new RevolveOperation(gf);
        cachedShell = op.revolve(p, angle, segments);
        return cachedShell;
    }
}
