package com.dibao3d.app;

import java.util.Arrays;

/** 程序化生成基础几何体，以及 gizmo 用的箭头网格。 */
public final class Shapes {
    private Shapes() {}

    private static class Builder {
        private float[] pos = new float[3 * 256];
        private float[] nor = new float[3 * 256];
        private int count = 0;

        void v(float x, float y, float z, float nx, float ny, float nz) {
            if ((count + 1) * 3 > pos.length) {
                int cap = pos.length * 2;
                pos = Arrays.copyOf(pos, cap);
                nor = Arrays.copyOf(nor, cap);
            }
            int i = count * 3;
            pos[i] = x; pos[i + 1] = y; pos[i + 2] = z;
            nor[i] = nx; nor[i + 1] = ny; nor[i + 2] = nz;
            count++;
        }

        void pv(float[] d) { v(d[0], d[1], d[2], d[3], d[4], d[5]); }

        void tri(float[] a, float[] b, float[] c) { pv(a); pv(b); pv(c); }

        void flatQuad(float x0, float y0, float z0, float x1, float y1, float z1,
                      float x2, float y2, float z2, float x3, float y3, float z3,
                      float nx, float ny, float nz) {
            v(x0, y0, z0, nx, ny, nz); v(x1, y1, z1, nx, ny, nz); v(x2, y2, z2, nx, ny, nz);
            v(x0, y0, z0, nx, ny, nz); v(x2, y2, z2, nx, ny, nz); v(x3, y3, z3, nx, ny, nz);
        }

        MeshData build() {
            return new MeshData(Arrays.copyOf(pos, count * 3), Arrays.copyOf(nor, count * 3));
        }
    }

    public static MeshData box(float sx, float sy, float sz) {
        float x = sx / 2f, y = sy / 2f, z = sz / 2f;
        Builder b = new Builder();
        b.flatQuad(x, -y, -z, x, y, -z, x, y, z, x, -y, z, 1, 0, 0);
        b.flatQuad(-x, -y, z, -x, y, z, -x, y, -z, -x, -y, -z, -1, 0, 0);
        b.flatQuad(-x, y, z, x, y, z, x, y, -z, -x, y, -z, 0, 1, 0);
        b.flatQuad(-x, -y, -z, x, -y, -z, x, -y, z, -x, -y, z, 0, -1, 0);
        b.flatQuad(-x, -y, z, x, -y, z, x, y, z, -x, y, z, 0, 0, 1);
        b.flatQuad(x, -y, -z, -x, -y, -z, -x, y, -z, x, y, -z, 0, 0, -1);
        return b.build();
    }

    private static float[] sph(float r, float theta, float phi) {
        float st = (float) Math.sin(theta);
        float x = st * (float) Math.cos(phi);
        float y = (float) Math.cos(theta);
        float z = st * (float) Math.sin(phi);
        return new float[]{r * x, r * y, r * z, x, y, z};
    }

    public static MeshData sphere(float r, int lat, int lon) {
        Builder b = new Builder();
        for (int i = 0; i < lat; i++) {
            float t0 = (float) Math.PI * i / lat;
            float t1 = (float) Math.PI * (i + 1) / lat;
            for (int j = 0; j < lon; j++) {
                float p0 = (float) (2.0 * Math.PI * j / lon);
                float p1 = (float) (2.0 * Math.PI * (j + 1) / lon);
                float[] a = sph(r, t0, p0);
                float[] bb = sph(r, t0, p1);
                float[] c = sph(r, t1, p1);
                float[] d = sph(r, t1, p0);
                b.tri(a, d, c);
                b.tri(a, c, bb);
            }
        }
        return b.build();
    }

    public static MeshData cylinder(float r, float h, int seg) {
        Builder b = new Builder();
        float y0 = -h / 2f, y1 = h / 2f;
        for (int i = 0; i < seg; i++) {
            double a0 = 2.0 * Math.PI * i / seg;
            double a1 = 2.0 * Math.PI * (i + 1) / seg;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float[] p00 = {r * c0, y0, r * s0, c0, 0, s0};
            float[] p01 = {r * c0, y1, r * s0, c0, 0, s0};
            float[] p10 = {r * c1, y0, r * s1, c1, 0, s1};
            float[] p11 = {r * c1, y1, r * s1, c1, 0, s1};
            b.tri(p00, p10, p11);
            b.tri(p00, p11, p01);

            float[] topC = {0, y1, 0, 0, 1, 0};
            float[] top0 = {r * c0, y1, r * s0, 0, 1, 0};
            float[] top1 = {r * c1, y1, r * s1, 0, 1, 0};
            b.tri(topC, top0, top1);

            float[] botC = {0, y0, 0, 0, -1, 0};
            float[] bot0 = {r * c0, y0, r * s0, 0, -1, 0};
            float[] bot1 = {r * c1, y0, r * s1, 0, -1, 0};
            b.tri(botC, bot1, bot0);
        }
        return b.build();
    }

    public static MeshData cone(float r, float h, int seg) {
        Builder b = new Builder();
        float y0 = -h / 2f, y1 = h / 2f;
        for (int i = 0; i < seg; i++) {
            double a0 = 2.0 * Math.PI * i / seg;
            double a1 = 2.0 * Math.PI * (i + 1) / seg;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float n0x = h * c0, n0y = r, n0z = h * s0;
            float l0 = (float) Math.sqrt(n0x * n0x + n0y * n0y + n0z * n0z);
            float n1x = h * c1, n1y = r, n1z = h * s1;
            float l1 = (float) Math.sqrt(n1x * n1x + n1y * n1y + n1z * n1z);
            float nax = n0x / l0 + n1x / l1;
            float nay = n0y / l0 + n1y / l1;
            float naz = n0z / l0 + n1z / l1;
            float la = (float) Math.sqrt(nax * nax + nay * nay + naz * naz);
            float[] v0 = {r * c0, y0, r * s0, n0x / l0, n0y / l0, n0z / l0};
            float[] v1 = {r * c1, y0, r * s1, n1x / l1, n1y / l1, n1z / l1};
            float[] apex = {0, y1, 0, nax / la, nay / la, naz / la};
            b.tri(v0, apex, v1);

            float[] baseC = {0, y0, 0, 0, -1, 0};
            float[] b0 = {r * c0, y0, r * s0, 0, -1, 0};
            float[] b1 = {r * c1, y0, r * s1, 0, -1, 0};
            b.tri(baseC, b1, b0);
        }
        return b.build();
    }

    public static MeshData torus(float R, float r, int segU, int segV) {
        Builder b = new Builder();
        for (int i = 0; i < segU; i++) {
            float u0 = (float) (2.0 * Math.PI * i / segU);
            float u1 = (float) (2.0 * Math.PI * (i + 1) / segU);
            for (int j = 0; j < segV; j++) {
                float v0 = (float) (2.0 * Math.PI * j / segV);
                float v1 = (float) (2.0 * Math.PI * (j + 1) / segV);
                float[] a = torusPoint(R, r, u0, v0);
                float[] bb = torusPoint(R, r, u1, v0);
                float[] c = torusPoint(R, r, u1, v1);
                float[] d = torusPoint(R, r, u0, v1);
                b.tri(a, bb, c);
                b.tri(a, c, d);
            }
        }
        return b.build();
    }

    private static float[] torusPoint(float R, float r, float u, float v) {
        float cu = (float) Math.cos(u), su = (float) Math.sin(u);
        float cv = (float) Math.cos(v), sv = (float) Math.sin(v);
        float x = (R + r * cv) * cu;
        float y = r * sv;
        float z = (R + r * cv) * su;
        float nx = cv * cu, ny = sv, nz = cv * su;
        return new float[]{x, y, z, nx, ny, nz};
    }

    /** 沿 +Y 的箭头：杆 0..0.95，锥头 0.95..1.21（单位长度，厚度按 gizmo 比例缩放）。 */
    public static MeshData arrow() {
        Builder b = new Builder();
        float shaftR = 0.028f;
        float shaftLen = 0.95f;
        float headR = 0.085f;
        float headLen = 0.26f;
        int seg = 14;
        for (int i = 0; i < seg; i++) {
            double a0 = 2.0 * Math.PI * i / seg;
            double a1 = 2.0 * Math.PI * (i + 1) / seg;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);

            float[] p00 = {shaftR * c0, 0f, shaftR * s0, c0, 0, s0};
            float[] p01 = {shaftR * c0, shaftLen, shaftR * s0, c0, 0, s0};
            float[] p10 = {shaftR * c1, 0f, shaftR * s1, c1, 0, s1};
            float[] p11 = {shaftR * c1, shaftLen, shaftR * s1, c1, 0, s1};
            b.tri(p00, p10, p11);
            b.tri(p00, p11, p01);

            float y0 = shaftLen, y1 = shaftLen + headLen;
            float n0x = headLen * c0, n0y = headR, n0z = headLen * s0;
            float l0 = (float) Math.sqrt(n0x * n0x + n0y * n0y + n0z * n0z);
            float n1x = headLen * c1, n1y = headR, n1z = headLen * s1;
            float l1 = (float) Math.sqrt(n1x * n1x + n1y * n1y + n1z * n1z);
            float[] v0 = {headR * c0, y0, headR * s0, n0x / l0, n0y / l0, n0z / l0};
            float[] v1 = {headR * c1, y0, headR * s1, n1x / l1, n1y / l1, n1z / l1};
            float[] apex = {0, y1, 0, 0, 1, 0};
            b.tri(v0, apex, v1);
        }
        return b.build();
    }
}
