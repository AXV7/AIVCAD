package com.example.aiparamcad.layer3.modeling.parametric.feature;

import com.example.aiparamcad.layer3.modeling.operations.*;
import com.example.aiparamcad.layer3.modeling.parametric.*;
import com.example.aiparamcad.layer3.modeling.topology.*;

/**
 * 参数化圆角特征。
 * 绑定：目标实体 + 圆角半径参数。
 */
public class ParametricFillet extends ParametricFeature {

    private final Shell target;
    private final String radiusParamName;
    private final DimensionTable dimensions;
    private final GeometryFactory gf;

    public ParametricFillet(String name, Shell target, String radiusParamName,
                            DimensionTable dimensions, GeometryFactory gf) {
        super(name);
        this.target = target;
        this.radiusParamName = radiusParamName;
        this.dimensions = dimensions;
        this.gf = gf;
    }

    @Override
    public Shell rebuild() {
        double r = dimensions.getValue(radiusParamName);
        FilletOperation op = new FilletOperation(gf);
        cachedShell = op.fillet(target, r);
        return cachedShell;
    }

    /** 设置新的目标实体（例如上游特征重建后）。 */
    public ParametricFillet withTarget(Shell newTarget) {
        return new ParametricFillet(name, newTarget, radiusParamName, dimensions, gf);
    }
}
