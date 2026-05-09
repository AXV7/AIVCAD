package com.example.aiparamcad.layer3.modeling.booleans.selection;


import com.example.aiparamcad.layer3.modeling.booleans.BooleanOp;

/**
 * 根据布尔操作类型和面片的内外分类结果，决定面片是保留、丢弃还是需要翻转。
 */
public class FaceSelector {

    public enum Action { KEEP, DISCARD, FLIP_AND_KEEP }

    /**
     * @param isInside  面片是否在另一实体内部
     * @param fromB     面片是否来自实体 B
     * @param op        布尔运算类型
     * @return 应执行的操作
     */
    public static Action select(boolean isInside, boolean fromB, BooleanOp op) {
        if (op == BooleanOp.UNION) {
            // 保留外部部分
            return isInside ? Action.DISCARD : Action.KEEP;
        } else if (op == BooleanOp.INTERSECT) {
            // 保留内部部分
            return isInside ? Action.KEEP : Action.DISCARD;
        } else if (op == BooleanOp.SUBTRACT) {
            if (!fromB) {
                // A 的面：保留外部
                return isInside ? Action.DISCARD : Action.KEEP;
            } else {
                // B 的面：保留内部，并翻转法向
                return isInside ? Action.FLIP_AND_KEEP : Action.DISCARD;
            }
        }
        return Action.DISCARD;
    }
}