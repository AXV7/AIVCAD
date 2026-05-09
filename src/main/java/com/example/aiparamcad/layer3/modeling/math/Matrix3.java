package com.example.aiparamcad.layer3.modeling.math;

/**
 * 不可变 3×3 矩阵，用于 CAD 内核中的坐标变换、旋转、缩放等运算。
 * 矩阵元素按行优先存储：m00, m01, m02; m10, m11, m12; m20, m21, m22。
 */
public class Matrix3 {

    public static final Matrix3 IDENTITY = new Matrix3(1,0,0, 0,1,0, 0,0,1);
    public static final Matrix3 ZERO = new Matrix3(0,0,0, 0,0,0, 0,0,0);

    public final double m00, m01, m02;
    public final double m10, m11, m12;
    public final double m20, m21, m22;

    public Matrix3(double m00, double m01, double m02,
                   double m10, double m11, double m12,
                   double m20, double m21, double m22) {
        this.m00 = m00; this.m01 = m01; this.m02 = m02;
        this.m10 = m10; this.m11 = m11; this.m12 = m12;
        this.m20 = m20; this.m21 = m21; this.m22 = m22;
    }

    // ========== 基本运算 ==========
    /** 矩阵乘法 */
    public Matrix3 multiply(Matrix3 other) {
        return new Matrix3(
                m00*other.m00 + m01*other.m10 + m02*other.m20,
                m00*other.m01 + m01*other.m11 + m02*other.m21,
                m00*other.m02 + m01*other.m12 + m02*other.m22,

                m10*other.m00 + m11*other.m10 + m12*other.m20,
                m10*other.m01 + m11*other.m11 + m12*other.m21,
                m10*other.m02 + m11*other.m12 + m12*other.m22,

                m20*other.m00 + m21*other.m10 + m22*other.m20,
                m20*other.m01 + m21*other.m11 + m22*other.m21,
                m20*other.m02 + m21*other.m12 + m22*other.m22
        );
    }

    /** 向量变换（矩阵 × 向量） */
    public Vec3 transform(Vec3 v) {
        return new Vec3(
                m00*v.x + m01*v.y + m02*v.z,
                m10*v.x + m11*v.y + m12*v.z,
                m20*v.x + m21*v.y + m22*v.z
        );
    }

    /** 标量乘法 */
    public Matrix3 scale(double s) {
        return new Matrix3(
                m00*s, m01*s, m02*s,
                m10*s, m11*s, m12*s,
                m20*s, m21*s, m22*s
        );
    }

    /** 矩阵加法 */
    public Matrix3 add(Matrix3 other) {
        return new Matrix3(
                m00+other.m00, m01+other.m01, m02+other.m02,
                m10+other.m10, m11+other.m11, m12+other.m12,
                m20+other.m20, m21+other.m21, m22+other.m22
        );
    }

    // ========== 特性 ==========
    /** 转置 */
    public Matrix3 transpose() {
        return new Matrix3(
                m00, m10, m20,
                m01, m11, m21,
                m02, m12, m22
        );
    }

    /** 行列式 */
    public double determinant() {
        return m00 * (m11*m22 - m12*m21)
                - m01 * (m10*m22 - m12*m20)
                + m02 * (m10*m21 - m11*m20);
    }

    /** 逆矩阵（若行列式接近零则抛出异常） */
    public Matrix3 inverse() {
        double det = determinant();
        if (Math.abs(det) < 1e-15) throw new ArithmeticException("Matrix is singular");
        double invDet = 1.0 / det;
        return new Matrix3(
                (m11*m22 - m12*m21) * invDet,
                (m02*m21 - m01*m22) * invDet,
                (m01*m12 - m02*m11) * invDet,
                (m12*m20 - m10*m22) * invDet,
                (m00*m22 - m02*m20) * invDet,
                (m02*m10 - m00*m12) * invDet,
                (m10*m21 - m11*m20) * invDet,
                (m01*m20 - m00*m21) * invDet,
                (m00*m11 - m01*m10) * invDet
        );
    }

    // ========== 常用构造 ==========
    /** 构建绕任意轴的旋转矩阵（右手定则，角度为弧度） */
    public static Matrix3 rotation(Vec3 axis, double angle) {
        Vec3 u = axis.normalize();
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        double oneMinusCos = 1 - cos;
        double ux = u.x, uy = u.y, uz = u.z;
        return new Matrix3(
                cos + ux*ux*oneMinusCos,       ux*uy*oneMinusCos - uz*sin,  ux*uz*oneMinusCos + uy*sin,
                uy*ux*oneMinusCos + uz*sin,    cos + uy*uy*oneMinusCos,      uy*uz*oneMinusCos - ux*sin,
                uz*ux*oneMinusCos - uy*sin,    uz*uy*oneMinusCos + ux*sin,   cos + uz*uz*oneMinusCos
        );
    }

    /** 绕 X 轴旋转 */
    public static Matrix3 rotationX(double angle) {
        double c = Math.cos(angle), s = Math.sin(angle);
        return new Matrix3(1,0,0, 0,c,-s, 0,s,c);
    }

    /** 绕 Y 轴旋转 */
    public static Matrix3 rotationY(double angle) {
        double c = Math.cos(angle), s = Math.sin(angle);
        return new Matrix3(c,0,s, 0,1,0, -s,0,c);
    }

    /** 绕 Z 轴旋转 */
    public static Matrix3 rotationZ(double angle) {
        double c = Math.cos(angle), s = Math.sin(angle);
        return new Matrix3(c,-s,0, s,c,0, 0,0,1);
    }

    /** 缩放矩阵 */
    public static Matrix3 scaling(double sx, double sy, double sz) {
        return new Matrix3(sx,0,0, 0,sy,0, 0,0,sz);
    }

    /** 均匀缩放 */
    public static Matrix3 scaling(double s) {
        return scaling(s, s, s);
    }

    /** 以给定向量为列构建矩阵 */
    public static Matrix3 fromColumns(Vec3 col0, Vec3 col1, Vec3 col2) {
        return new Matrix3(
                col0.x, col1.x, col2.x,
                col0.y, col1.y, col2.y,
                col0.z, col1.z, col2.z
        );
    }

    /** 以给定向量为行构建矩阵 */
    public static Matrix3 fromRows(Vec3 row0, Vec3 row1, Vec3 row2) {
        return new Matrix3(
                row0.x, row0.y, row0.z,
                row1.x, row1.y, row1.z,
                row2.x, row2.y, row2.z
        );
    }

    // ========== 等式与哈希 ==========
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Matrix3)) return false;
        Matrix3 m = (Matrix3) o;
        return Double.compare(m.m00, m00)==0 && Double.compare(m.m01, m01)==0 &&
                Double.compare(m.m02, m02)==0 && Double.compare(m.m10, m10)==0 &&
                Double.compare(m.m11, m11)==0 && Double.compare(m.m12, m12)==0 &&
                Double.compare(m.m20, m20)==0 && Double.compare(m.m21, m21)==0 &&
                Double.compare(m.m22, m22)==0;
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(m00,m01,m02,m10,m11,m12,m20,m21,m22);
    }

    @Override
    public String toString() {
        return String.format("[%.6f %.6f %.6f; %.6f %.6f %.6f; %.6f %.6f %.6f]",
                m00,m01,m02,m10,m11,m12,m20,m21,m22);
    }
}