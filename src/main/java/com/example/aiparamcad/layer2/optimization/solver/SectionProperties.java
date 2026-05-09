package com.example.aiparamcad.layer2.optimization.solver;

/**
 * 截面几何属性：面积、形心、惯性矩、抗弯模量、回转半径。
 * 从 2D 多边形顶点计算，用于梁/柱求解器。
 * 不可变。
 */
public class SectionProperties {

    public final double area;
    public final double centroidX, centroidY;
    public final double Ixx, Iyy, Ixy;      // 关于形心轴
    public final double Ixx0, Iyy0;          // 关于原点
    public final double SxTop, SxBot;        // 抗弯模量 (上下边缘)
    public final double SyLeft, SyRight;
    public final double rx, ry;              // 回转半径
    public final double yMin, yMax;

    private SectionProperties(double area, double cx, double cy,
                              double Ixx, double Iyy, double Ixy,
                              double Ixx0, double Iyy0,
                              double SxTop, double SxBot, double SyLeft, double SyRight,
                              double yMin, double yMax) {
        this.area = area; this.centroidX = cx; this.centroidY = cy;
        this.Ixx = Ixx; this.Iyy = Iyy; this.Ixy = Ixy;
        this.Ixx0 = Ixx0; this.Iyy0 = Iyy0;
        this.SxTop = SxTop; this.SxBot = SxBot;
        this.SyLeft = SyLeft; this.SyRight = SyRight;
        this.rx = area > 1e-15 ? Math.sqrt(Ixx / area) : 0;
        this.ry = area > 1e-15 ? Math.sqrt(Iyy / area) : 0;
        this.yMin = yMin; this.yMax = yMax;
    }

    /** 从多边形顶点计算截面属性（顶点按逆时针排列） */
    public static SectionProperties fromPolygon(double[][] polygon) {
        int n = polygon.length;
        if (n < 3) return empty();

        double A = 0, cx = 0, cy = 0;
        double Ixx0 = 0, Iyy0 = 0, Ixy0 = 0;
        double yMin = Double.POSITIVE_INFINITY, yMax = Double.NEGATIVE_INFINITY;

        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            double xi = polygon[i][0], yi = polygon[i][1];
            double xj = polygon[j][0], yj = polygon[j][1];
            double cross = xi * yj - xj * yi;
            A += cross;
            cx += (xi + xj) * cross;
            cy += (yi + yj) * cross;
            Ixx0 += cross * (yi * yi + yi * yj + yj * yj);
            Iyy0 += cross * (xi * xi + xi * xj + xj * xj);
            Ixy0 += cross * (xi * yj + 2 * xi * yi + 2 * xj * yj + xj * yi);
            if (yi < yMin) yMin = yi;
            if (yi > yMax) yMax = yi;
        }

        A *= 0.5;
        if (Math.abs(A) < 1e-15) return empty();

        cx /= (6.0 * A);
        cy /= (6.0 * A);
        Ixx0 /= 12.0;
        Iyy0 /= 12.0;
        Ixy0 /= 24.0;

        // 平移到形心轴
        double Ixx = Ixx0 - A * cy * cy;
        double Iyy = Iyy0 - A * cx * cx;
        double Ixy = Ixy0 - A * cx * cy;

        // 抗弯模量
        double distTop = yMax - cy;
        double distBot = cy - yMin;
        double SxTop = distTop > 1e-12 ? Ixx / distTop : 0;
        double SxBot = distBot > 1e-12 ? Ixx / distBot : 0;

        // 侧向抗弯模量 (简化：用形心到最远 x 距离)
        double xMax = Double.NEGATIVE_INFINITY, xMin = Double.POSITIVE_INFINITY;
        for (double[] p : polygon) {
            if (p[0] > xMax) xMax = p[0];
            if (p[0] < xMin) xMin = p[0];
        }
        double distRight = xMax - cx;
        double distLeft = cx - xMin;
        double SyRight = distRight > 1e-12 ? Iyy / distRight : 0;
        double SyLeft = distLeft > 1e-12 ? Iyy / distLeft : 0;

        return new SectionProperties(Math.abs(A), cx, cy, Ixx, Iyy, Ixy,
                Ixx0, Iyy0, SxTop, SxBot, SyLeft, SyRight, yMin, yMax);
    }

    /** 矩形截面 */
    public static SectionProperties rectangle(double width, double height) {
        double A = width * height;
        double Ixx = width * height * height * height / 12.0;
        double Iyy = height * width * width * width / 12.0;
        double Sx = width * height * height / 6.0;
        double Sy = height * width * width / 6.0;
        return new SectionProperties(A, 0, 0, Ixx, Iyy, 0, Ixx, Iyy,
                Sx, Sx, Sy, Sy, -height / 2, height / 2);
    }

    /** 实心圆截面 */
    public static SectionProperties circle(double radius) {
        double A = Math.PI * radius * radius;
        double I = Math.PI * radius * radius * radius * radius / 4.0;
        double S = Math.PI * radius * radius * radius / 4.0;
        return new SectionProperties(A, 0, 0, I, I, 0, I, I,
                S, S, S, S, -radius, radius);
    }

    /** 圆管截面 */
    public static SectionProperties tube(double outerR, double innerR) {
        double A = Math.PI * (outerR * outerR - innerR * innerR);
        double I = Math.PI * (Math.pow(outerR, 4) - Math.pow(innerR, 4)) / 4.0;
        double S = I / outerR;
        return new SectionProperties(A, 0, 0, I, I, 0, I, I,
                S, S, S, S, -outerR, outerR);
    }

    /** 工字钢近似 */
    public static SectionProperties iBeam(double h, double b, double tf, double tw) {
        // h = 总高, b = 翼缘宽, tf = 翼缘厚, tw = 腹板厚
        double hw = h - 2 * tf; // 腹板高度
        double A = 2 * b * tf + hw * tw;
        double Ixx = (b * h * h * h - (b - tw) * hw * hw * hw) / 12.0;
        double Iyy = (2 * tf * b * b * b + hw * tw * tw * tw) / 12.0;
        double Sx = 2 * Ixx / h;
        double Sy = 2 * Iyy / b;
        return new SectionProperties(A, 0, 0, Ixx, Iyy, 0, Ixx, Iyy,
                Sx, Sx, Sy, Sy, -h / 2, h / 2);
    }

    private static SectionProperties empty() {
        return new SectionProperties(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    @Override
    public String toString() {
        return String.format("Section[A=%.3f, Ixx=%.3e, Iyy=%.3e, Sx=%.3e]",
                area, Ixx, Iyy, SxTop);
    }
}
