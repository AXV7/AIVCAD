package com.example.aiparamcad.layer3.modeling.math;

/**
 * 不可变三维向量，提供 CAD 内核所需的所有向量运算。
 * 所有运算均返回新对象，原对象不变。
 */
public class Vec3 {

    public static final Vec3 ZERO = new Vec3(0, 0, 0);
    public static final Vec3 UNIT_X = new Vec3(1, 0, 0);
    public static final Vec3 UNIT_Y = new Vec3(0, 1, 0);
    public static final Vec3 UNIT_Z = new Vec3(0, 0, 1);

    public final double x, y, z;

    public Vec3(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    // ========== 基本运算 ==========
    public Vec3 add(Vec3 v) {
        return new Vec3(x + v.x, y + v.y, z + v.z);
    }

    public Vec3 sub(Vec3 v) {
        return new Vec3(x - v.x, y - v.y, z - v.z);
    }

    public Vec3 mul(double s) {
        return new Vec3(x * s, y * s, z * s);
    }

    public Vec3 div(double s) {
        if (Math.abs(s) < 1e-12) throw new ArithmeticException("Division by near-zero scalar");
        return this.mul(1.0 / s);
    }

    public double dot(Vec3 v) {
        return x * v.x + y * v.y + z * v.z;
    }

    public Vec3 cross(Vec3 v) {
        return new Vec3(
                y * v.z - z * v.y,
                z * v.x - x * v.z,
                x * v.y - y * v.x
        );
    }

    // ========== 模长与归一化 ==========
    public double length() {
        return Math.sqrt(x * x + y * y + z * z);
    }

    public double lengthSquared() {
        return x * x + y * y + z * z;
    }

    /**
     * 归一化，零向量返回自身（避免 NaN），也可返回 ZERO 或抛出异常，这里选择返回 ZERO。
     */
    public Vec3 normalize() {
        double len = length();
        if (len < 1e-12) return ZERO;
        return this.div(len);
    }

    /**
     * 安全归一化，若长度小于容差则返回零向量。
     */
    public Vec3 normalize(double tolerance) {
        double len = length();
        if (len < tolerance) return ZERO;
        return this.div(len);
    }

    // ========== 距离与中点 ==========
    public double distanceTo(Vec3 v) {
        return this.sub(v).length();
    }

    public Vec3 midpoint(Vec3 v) {
        return new Vec3((x + v.x) * 0.5, (y + v.y) * 0.5, (z + v.z) * 0.5);
    }

    // ========== 投影与分量 ==========
    /**
     * 将本向量投影到另一个向量上
     */
    public Vec3 projectOnto(Vec3 onto) {
        double dot = this.dot(onto);
        double lenSq = onto.lengthSquared();
        if (lenSq < 1e-12) return ZERO;
        return onto.mul(dot / lenSq);
    }

    /**
     * 将本向量分解为平行和垂直于给定方向的两个分量
     * @return [平行分量, 垂直分量]
     */
    public Vec3[] decompose(Vec3 direction) {
        Vec3 parallel = this.projectOnto(direction);
        Vec3 perpendicular = this.sub(parallel);
        return new Vec3[]{parallel, perpendicular};
    }

    // ========== 旋转（绕任意轴，使用罗德里格公式） ==========
    /**
     * 绕单位轴向量旋转 angle 弧度（右手定则）
     */
    public Vec3 rotate(Vec3 axis, double angle) {
        Vec3 unitAxis = axis.normalize();
        if (unitAxis.equals(ZERO)) return this;
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        return this.mul(cos)
                .add(unitAxis.cross(this).mul(sin))
                .add(unitAxis.mul(unitAxis.dot(this) * (1 - cos)));
    }

    // ========== 夹角与垂直判定 ==========
    /**
     * 返回两个向量之间的夹角（弧度），范围 [0, PI]
     */
    public double angleTo(Vec3 v) {
        double dot = this.dot(v) / (this.length() * v.length());
        if (dot > 1.0) dot = 1.0;
        if (dot < -1.0) dot = -1.0;
        return Math.acos(dot);
    }

    public boolean isPerpendicularTo(Vec3 v, double tolerance) {
        return Math.abs(this.dot(v)) < tolerance;
    }

    public boolean isParallelTo(Vec3 v, double tolerance) {
        double crossLen = this.cross(v).length();
        return crossLen < tolerance;
    }

    // ========== 插值 ==========
    public static Vec3 lerp(Vec3 a, Vec3 b, double t) {
        return a.add(b.sub(a).mul(t));
    }

    // ========== 容差相等 ==========
    /**
     * 使用绝对容差比较两个向量是否相等
     */
    public boolean epsilonEquals(Vec3 other, double tolerance) {
        return Math.abs(x - other.x) < tolerance &&
                Math.abs(y - other.y) < tolerance &&
                Math.abs(z - other.z) < tolerance;
    }

    // 默认的 equals 基于精确值，用于 HashMap 等
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Vec3)) return false;
        Vec3 v = (Vec3) o;
        return Double.compare(v.x, x) == 0 &&
                Double.compare(v.y, y) == 0 &&
                Double.compare(v.z, z) == 0;
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(x, y, z);
    }

    // ========== 实用方法 ==========
    /**
     * 返回 -v
     */
    public Vec3 negate() {
        return new Vec3(-x, -y, -z);
    }

    /**
     * 返回各分量最大值对应的值
     */
    public double maxComponent() {
        return Math.max(x, Math.max(y, z));
    }

    /**
     * 返回给定两个向量中对应分量较小者组成的新向量
     */
    public static Vec3 minComponents(Vec3 a, Vec3 b) {
        return new Vec3(Math.min(a.x, b.x), Math.min(a.y, b.y), Math.min(a.z, b.z));
    }

    public static Vec3 maxComponents(Vec3 a, Vec3 b) {
        return new Vec3(Math.max(a.x, b.x), Math.max(a.y, b.y), Math.max(a.z, b.z));
    }

    /**
     * 判断是否为零向量
     */
    public boolean isZero(double tolerance) {
        return length() < tolerance;
    }

    // 方便构造的三轴坐标
    public static Vec3 of(double x, double y, double z) {
        return new Vec3(x, y, z);
    }

    @Override
    public String toString() {
        return String.format("(%.7f, %.7f, %.7f)", x, y, z);
    }
}