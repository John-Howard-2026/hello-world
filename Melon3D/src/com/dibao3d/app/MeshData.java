package com.dibao3d.app;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

/** 不可变的网格数据：顶点、法线、本地包围盒与包围球半径。 */
public class MeshData {
    public final FloatBuffer positions;
    public final FloatBuffer normals;
    public final int vertexCount;
    public final float minX, minY, minZ, maxX, maxY, maxZ;
    public final float radius;

    public MeshData(float[] pos, float[] nor) {
        positions = toBuffer(pos);
        normals = toBuffer(nor);
        vertexCount = pos.length / 3;

        float lx = Float.MAX_VALUE, ly = Float.MAX_VALUE, lz = Float.MAX_VALUE;
        float hx = -Float.MAX_VALUE, hy = -Float.MAX_VALUE, hz = -Float.MAX_VALUE;
        for (int i = 0; i < pos.length; i += 3) {
            float x = pos[i], y = pos[i + 1], z = pos[i + 2];
            if (x < lx) lx = x;
            if (y < ly) ly = y;
            if (z < lz) lz = z;
            if (x > hx) hx = x;
            if (y > hy) hy = y;
            if (z > hz) hz = z;
        }
        minX = lx; minY = ly; minZ = lz;
        maxX = hx; maxY = hy; maxZ = hz;

        float r = 0f;
        for (int xi = 0; xi < 2; xi++) {
            for (int yi = 0; yi < 2; yi++) {
                for (int zi = 0; zi < 2; zi++) {
                    float x = xi == 0 ? lx : hx;
                    float y = yi == 0 ? ly : hy;
                    float z = zi == 0 ? lz : hz;
                    float d = (float) Math.sqrt(x * x + y * y + z * z);
                    if (d > r) r = d;
                }
            }
        }
        radius = r;
    }

    private static FloatBuffer toBuffer(float[] data) {
        ByteBuffer bb = ByteBuffer.allocateDirect(data.length * 4).order(ByteOrder.nativeOrder());
        FloatBuffer fb = bb.asFloatBuffer();
        fb.put(data);
        fb.position(0);
        return fb;
    }
}
