package com.dibao3d.app;

import android.opengl.Matrix;

import java.util.ArrayList;

/** 场景状态与相机矩阵，UI 线程与 GL 线程共享（用 lock 同步）。 */
public class Scene {
    public final Object lock = new Object();
    public final ArrayList<Object3D> objects = new ArrayList<Object3D>();
    public Object3D selected;
    public int mode = 0; // 0 视角 1 移动 2 旋转 3 缩放

    public int width = 1;
    public int height = 1;

    public float targetX = 0f, targetY = 0.5f, targetZ = 0f;
    public float dist = 11.5f;
    public float azimuth = 0.65f; // 绕 Y 轴
    public float polar = 0.95f;   // 与 +Y 轴夹角

    public final float[] proj = new float[16];
    public final float[] view = new float[16];
    public final float[] vp = new float[16];
    public final float[] invVP = new float[16];
    public final float[] camPos = new float[3];

    public void updateCamera() {
        synchronized (lock) {
            float sinP = (float) Math.sin(polar);
            float cosP = (float) Math.cos(polar);
            camPos[0] = targetX + dist * sinP * (float) Math.sin(azimuth);
            camPos[1] = targetY + dist * cosP;
            camPos[2] = targetZ + dist * sinP * (float) Math.cos(azimuth);

            float aspect = (float) width / Math.max(1, height);
            Matrix.perspectiveM(proj, 0, 50f, aspect, 0.05f, 200f);
            Matrix.setLookAtM(view, 0, camPos[0], camPos[1], camPos[2],
                    targetX, targetY, targetZ, 0f, 1f, 0f);
            Matrix.multiplyMM(vp, 0, proj, 0, view, 0);
            Matrix.invertM(invVP, 0, vp, 0);
        }
    }

    /** 屏幕像素坐标 → 世界射线。 */
    public void screenRay(float sx, float sy, float[] outOrigin, float[] outDir) {
        synchronized (lock) {
            float nx = 2f * sx / Math.max(1, width) - 1f;
            float ny = 1f - 2f * sy / Math.max(1, height);
            float[] near = new float[4];
            float[] far = new float[4];
            Matrix.multiplyMV(near, 0, invVP, 0, new float[]{nx, ny, -1f, 1f}, 0);
            Matrix.multiplyMV(far, 0, invVP, 0, new float[]{nx, ny, 1f, 1f}, 0);
            for (int i = 0; i < 3; i++) {
                near[i] /= near[3];
                far[i] /= far[3];
            }
            outOrigin[0] = near[0];
            outOrigin[1] = near[1];
            outOrigin[2] = near[2];
            float dx = far[0] - near[0];
            float dy = far[1] - near[1];
            float dz = far[2] - near[2];
            float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (len < 1e-6f) len = 1f;
            outDir[0] = dx / len;
            outDir[1] = dy / len;
            outDir[2] = dz / len;
        }
    }

    /** gizmo 世界尺寸：随相机距离变化保持屏幕大小大致恒定。 */
    public float gizmoScale(Object3D o) {
        float dx = o.px - camPos[0];
        float dy = o.py - camPos[1];
        float dz = o.pz - camPos[2];
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz) * 0.16f;
    }
}
