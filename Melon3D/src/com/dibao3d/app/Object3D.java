package com.dibao3d.app;

import android.opengl.Matrix;

/** 场景中的一个模型对象，旋转存为 4x4 矩阵，缩放按轴分开。 */
public class Object3D {
    public String kind;
    public String label;
    public String name;
    public MeshData mesh;
    public float[] color;
    public float px, py, pz;
    public final float[] rot = new float[16];
    public float sx = 1f, sy = 1f, sz = 1f;

    public Object3D() {
        Matrix.setIdentityM(rot, 0);
    }

    /** out = T * R * S */
    public void buildModelMatrix(float[] out) {
        float[] tmp = new float[16];
        float[] sc = new float[16];
        Matrix.setIdentityM(out, 0);
        Matrix.translateM(out, 0, px, py, pz);
        Matrix.multiplyMM(tmp, 0, out, 0, rot, 0);
        Matrix.setIdentityM(sc, 0);
        sc[0] = sx;
        sc[5] = sy;
        sc[10] = sz;
        Matrix.multiplyMM(out, 0, tmp, 0, sc, 0);
    }
}
