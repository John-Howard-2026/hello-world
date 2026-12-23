package com.dibao3d.app;

import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/** 原生 OpenGL ES 2.0 渲染：网格地面、坐标轴、对象、选中包围盒与 XYZ 轴操控器。 */
public class SceneRenderer implements GLSurfaceView.Renderer {
    private final Scene scene;

    private int meshProg, lineProg;
    private int meshPos, meshNor, meshMVP, meshModel, meshNormal, meshColor, meshCam;
    private int linePos, lineMVP, lineColor;

    private FloatBuffer gridBuf;
    private int gridCount;
    private FloatBuffer axisXBuf;
    private int axisXCount;
    private FloatBuffer axisZBuf;
    private int axisZCount;
    private FloatBuffer selBuf;
    private FloatBuffer shaftBuf;
    private FloatBuffer ringX, ringY, ringZ;

    private MeshData arrowMesh;
    private MeshData cubeHandle;

    private final float[] model = new float[16];
    private final float[] mvp = new float[16];
    private final float[] nmTmp = new float[16];
    private final float[] normalMat = new float[16];
    private final float[] pointIn = new float[4];
    private final float[] pointOut = new float[4];
    private final float[] gizmoA = new float[16];
    private final float[] gizmoB = new float[16];

    private static final int[] EDGE_BITS = {1, 2, 4};
    private static final float[][] AXIS_COLORS = {
            {1.0f, 0.30f, 0.30f}, {0.35f, 0.90f, 0.45f}, {0.35f, 0.60f, 1.0f}
    };
    private static final int RING_SEG = 48;

    public SceneRenderer(Scene scene) {
        this.scene = scene;
    }

    private static FloatBuffer buf(float[] data) {
        ByteBuffer bb = ByteBuffer.allocateDirect(data.length * 4).order(ByteOrder.nativeOrder());
        FloatBuffer fb = bb.asFloatBuffer();
        fb.put(data);
        fb.position(0);
        return fb;
    }

    private static void postScale(float[] m, float s) {
        for (int i = 0; i < 4; i++) {
            m[i] *= s;
            m[4 + i] *= s;
            m[8 + i] *= s;
        }
    }

    @Override
    public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        GLES20.glClearColor(0.043f, 0.059f, 0.09f, 1f);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        GLES20.glDisable(GLES20.GL_CULL_FACE);

        meshProg = linkProgram(MESH_VS, MESH_FS);
        meshPos = GLES20.glGetAttribLocation(meshProg, "aPos");
        meshNor = GLES20.glGetAttribLocation(meshProg, "aNor");
        meshMVP = GLES20.glGetUniformLocation(meshProg, "uMVP");
        meshModel = GLES20.glGetUniformLocation(meshProg, "uModel");
        meshNormal = GLES20.glGetUniformLocation(meshProg, "uNormalMat");
        meshColor = GLES20.glGetUniformLocation(meshProg, "uColor");
        meshCam = GLES20.glGetUniformLocation(meshProg, "uCam");

        lineProg = linkProgram(LINE_VS, LINE_FS);
        linePos = GLES20.glGetAttribLocation(lineProg, "aPos");
        lineMVP = GLES20.glGetUniformLocation(lineProg, "uMVP");
        lineColor = GLES20.glGetUniformLocation(lineProg, "uColor");

        arrowMesh = Shapes.arrow();
        cubeHandle = Shapes.box(0.14f, 0.14f, 0.14f);
        ringX = buildRing(0);
        ringY = buildRing(1);
        ringZ = buildRing(2);
        shaftBuf = buf(new float[6]);
        selBuf = buf(new float[72]);

        buildLines();
    }

    private static FloatBuffer buildRing(int axis) {
        float[] a = new float[RING_SEG * 3];
        for (int i = 0; i < RING_SEG; i++) {
            double t = 2.0 * Math.PI * i / RING_SEG;
            float c = (float) Math.cos(t);
            float s = (float) Math.sin(t);
            if (axis == 0) {
                a[i * 3] = 0f; a[i * 3 + 1] = c; a[i * 3 + 2] = s;
            } else if (axis == 1) {
                a[i * 3] = c; a[i * 3 + 1] = 0f; a[i * 3 + 2] = s;
            } else {
                a[i * 3] = c; a[i * 3 + 1] = s; a[i * 3 + 2] = 0f;
            }
        }
        return buf(a);
    }

    private void buildLines() {
        float half = 12f;
        int n = 25;
        float[] g = new float[n * 4 * 3];
        int k = 0;
        for (int i = 0; i < n; i++) {
            float p = -half + i;
            g[k++] = p; g[k++] = 0f; g[k++] = -half;
            g[k++] = p; g[k++] = 0f; g[k++] = half;
            g[k++] = -half; g[k++] = 0f; g[k++] = p;
            g[k++] = half; g[k++] = 0f; g[k++] = p;
        }
        gridBuf = buf(g);
        gridCount = g.length / 3;

        float[] ax = {-12f, 0.004f, 0f, 12f, 0.004f, 0f};
        axisXBuf = buf(ax);
        axisXCount = 2;
        float[] az = {0f, 0.004f, -12f, 0f, 0.004f, 12f};
        axisZBuf = buf(az);
        axisZCount = 2;
    }

    @Override
    public void onSurfaceChanged(GL10 gl, int width, int height) {
        GLES20.glViewport(0, 0, width, height);
        synchronized (scene.lock) {
            scene.width = width;
            scene.height = height;
        }
        scene.updateCamera();
    }

    @Override
    public void onDrawFrame(GL10 gl) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        synchronized (scene.lock) {
            drawLines(gridBuf, gridCount, 0.16f, 0.23f, 0.36f, scene.vp);
            drawLines(axisXBuf, axisXCount, 0.95f, 0.35f, 0.35f, scene.vp);
            drawLines(axisZBuf, axisZCount, 0.35f, 0.55f, 0.98f, scene.vp);
            for (int i = 0; i < scene.objects.size(); i++) {
                drawObject(scene.objects.get(i));
            }
            if (scene.selected != null) {
                drawSelectionBox(scene.selected);
                if (scene.mode != 0) {
                    GLES20.glDisable(GLES20.GL_DEPTH_TEST);
                    drawGizmo(scene.selected);
                    GLES20.glEnable(GLES20.GL_DEPTH_TEST);
                }
            }
        }
    }

    private void drawLines(FloatBuffer b, int count, float r, float g, float bl, float[] mvpMat) {
        GLES20.glUseProgram(lineProg);
        GLES20.glEnableVertexAttribArray(linePos);
        b.position(0);
        GLES20.glVertexAttribPointer(linePos, 3, GLES20.GL_FLOAT, false, 0, b);
        GLES20.glUniformMatrix4fv(lineMVP, 1, false, mvpMat, 0);
        GLES20.glUniform3f(lineColor, r, g, bl);
        GLES20.glDrawArrays(GLES20.GL_LINES, 0, count);
    }

    private void drawRing(FloatBuffer ring, float[] mvpMat, float r, float g, float bl) {
        GLES20.glUseProgram(lineProg);
        GLES20.glEnableVertexAttribArray(linePos);
        ring.position(0);
        GLES20.glVertexAttribPointer(linePos, 3, GLES20.GL_FLOAT, false, 0, ring);
        GLES20.glUniformMatrix4fv(lineMVP, 1, false, mvpMat, 0);
        GLES20.glUniform3f(lineColor, r, g, bl);
        GLES20.glDrawArrays(GLES20.GL_LINE_LOOP, 0, RING_SEG);
    }

    private void drawMesh(MeshData mesh, float[] modelMat, float r, float g, float bl) {
        Matrix.multiplyMM(mvp, 0, scene.vp, 0, modelMat, 0);
        Matrix.invertM(nmTmp, 0, modelMat, 0);
        Matrix.transposeM(normalMat, 0, nmTmp, 0);

        GLES20.glUseProgram(meshProg);
        GLES20.glEnableVertexAttribArray(meshPos);
        GLES20.glEnableVertexAttribArray(meshNor);
        mesh.positions.position(0);
        GLES20.glVertexAttribPointer(meshPos, 3, GLES20.GL_FLOAT, false, 0, mesh.positions);
        mesh.normals.position(0);
        GLES20.glVertexAttribPointer(meshNor, 3, GLES20.GL_FLOAT, false, 0, mesh.normals);

        GLES20.glUniformMatrix4fv(meshMVP, 1, false, mvp, 0);
        GLES20.glUniformMatrix4fv(meshModel, 1, false, modelMat, 0);
        GLES20.glUniformMatrix4fv(meshNormal, 1, false, normalMat, 0);
        GLES20.glUniform3f(meshColor, r, g, bl);
        GLES20.glUniform3f(meshCam, scene.camPos[0], scene.camPos[1], scene.camPos[2]);

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount);
    }

    private void drawObject(Object3D o) {
        o.buildModelMatrix(model);
        drawMesh(o.mesh, model, o.color[0], o.color[1], o.color[2]);
    }

    private void drawGizmo(Object3D o) {
        float gs = scene.gizmoScale(o);
        if (scene.mode == 1) {
            for (int a = 0; a < 3; a++) {
                Matrix.setIdentityM(gizmoA, 0);
                Matrix.translateM(gizmoA, 0, o.px, o.py, o.pz);
                if (a == 0) Matrix.rotateM(gizmoA, 0, -90f, 0f, 0f, 1f);
                else if (a == 2) Matrix.rotateM(gizmoA, 0, 90f, 1f, 0f, 0f);
                postScale(gizmoA, gs);
                drawMesh(arrowMesh, gizmoA, AXIS_COLORS[a][0], AXIS_COLORS[a][1], AXIS_COLORS[a][2]);
            }
        } else if (scene.mode == 2) {
            Matrix.setIdentityM(gizmoA, 0);
            Matrix.translateM(gizmoA, 0, o.px, o.py, o.pz);
            postScale(gizmoA, gs);
            Matrix.multiplyMM(gizmoB, 0, scene.vp, 0, gizmoA, 0);
            drawRing(ringX, gizmoB, 1f, 0.3f, 0.3f);
            drawRing(ringY, gizmoB, 0.35f, 0.9f, 0.45f);
            drawRing(ringZ, gizmoB, 0.35f, 0.6f, 1f);
        } else if (scene.mode == 3) {
            float len = gs * 0.98f;
            for (int a = 0; a < 3; a++) {
                int col = a * 4;
                float adx = o.rot[col], ady = o.rot[col + 1], adz = o.rot[col + 2];
                float ex = o.px + adx * len;
                float ey = o.py + ady * len;
                float ez = o.pz + adz * len;
                shaftBuf.position(0);
                shaftBuf.put(o.px); shaftBuf.put(o.py); shaftBuf.put(o.pz);
                shaftBuf.put(ex); shaftBuf.put(ey); shaftBuf.put(ez);
                shaftBuf.position(0);
                drawLines(shaftBuf, 2, AXIS_COLORS[a][0], AXIS_COLORS[a][1], AXIS_COLORS[a][2], scene.vp);

                Matrix.setIdentityM(gizmoA, 0);
                Matrix.translateM(gizmoA, 0, ex, ey, ez);
                Matrix.multiplyMM(gizmoB, 0, gizmoA, 0, o.rot, 0);
                postScale(gizmoB, gs);
                drawMesh(cubeHandle, gizmoB, AXIS_COLORS[a][0], AXIS_COLORS[a][1], AXIS_COLORS[a][2]);
            }
        }
    }

    private void drawSelectionBox(Object3D o) {
        o.buildModelMatrix(model);
        float[][] corners = new float[8][3];
        for (int i = 0; i < 8; i++) {
            pointIn[0] = (i & 1) == 0 ? o.mesh.minX : o.mesh.maxX;
            pointIn[1] = (i & 2) == 0 ? o.mesh.minY : o.mesh.maxY;
            pointIn[2] = (i & 4) == 0 ? o.mesh.minZ : o.mesh.maxZ;
            pointIn[3] = 1f;
            Matrix.multiplyMV(pointOut, 0, model, 0, pointIn, 0);
            corners[i][0] = pointOut[0];
            corners[i][1] = pointOut[1];
            corners[i][2] = pointOut[2];
        }
        selBuf.position(0);
        int edgeCount = 0;
        for (int i = 0; i < 8; i++) {
            for (int bit : EDGE_BITS) {
                int j = i | bit;
                if (j == i) continue;
                selBuf.put(corners[i][0]); selBuf.put(corners[i][1]); selBuf.put(corners[i][2]);
                selBuf.put(corners[j][0]); selBuf.put(corners[j][1]); selBuf.put(corners[j][2]);
                edgeCount++;
            }
        }
        selBuf.position(0);
        drawLines(selBuf, edgeCount * 2, 0.37f, 0.72f, 1f, scene.vp);
    }

    private static int loadShader(int type, String src) {
        int s = GLES20.glCreateShader(type);
        GLES20.glShaderSource(s, src);
        GLES20.glCompileShader(s);
        int[] ok = new int[1];
        GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0);
        if (ok[0] == 0) {
            String log = GLES20.glGetShaderInfoLog(s);
            GLES20.glDeleteShader(s);
            throw new RuntimeException("shader compile failed: " + log);
        }
        return s;
    }

    private static int linkProgram(String vs, String fs) {
        int v = loadShader(GLES20.GL_VERTEX_SHADER, vs);
        int f = loadShader(GLES20.GL_FRAGMENT_SHADER, fs);
        int p = GLES20.glCreateProgram();
        GLES20.glAttachShader(p, v);
        GLES20.glAttachShader(p, f);
        GLES20.glLinkProgram(p);
        int[] ok = new int[1];
        GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, ok, 0);
        if (ok[0] == 0) {
            String log = GLES20.glGetProgramInfoLog(p);
            GLES20.glDeleteProgram(p);
            throw new RuntimeException("program link failed: " + log);
        }
        return p;
    }

    private static final String MESH_VS =
            "uniform mat4 uMVP;\n" +
            "uniform mat4 uModel;\n" +
            "uniform mat4 uNormalMat;\n" +
            "attribute vec3 aPos;\n" +
            "attribute vec3 aNor;\n" +
            "varying vec3 vNor;\n" +
            "varying vec3 vWorld;\n" +
            "void main() {\n" +
            "  vec4 w = uModel * vec4(aPos, 1.0);\n" +
            "  vWorld = w.xyz;\n" +
            "  vNor = (uNormalMat * vec4(aNor, 0.0)).xyz;\n" +
            "  gl_Position = uMVP * vec4(aPos, 1.0);\n" +
            "}\n";

    private static final String MESH_FS =
            "precision mediump float;\n" +
            "uniform vec3 uColor;\n" +
            "uniform vec3 uCam;\n" +
            "varying vec3 vNor;\n" +
            "varying vec3 vWorld;\n" +
            "void main() {\n" +
            "  vec3 n = normalize(vNor);\n" +
            "  vec3 l1 = normalize(vec3(6.0, 12.0, 8.0));\n" +
            "  vec3 l2 = normalize(vec3(-6.0, 4.0, -8.0));\n" +
            "  float d1 = max(dot(n, l1), 0.0);\n" +
            "  float d2 = max(dot(n, l2), 0.0);\n" +
            "  vec3 v = normalize(uCam - vWorld);\n" +
            "  vec3 h = normalize(l1 + v);\n" +
            "  float spec = pow(max(dot(n, h), 0.0), 48.0) * 0.25;\n" +
            "  float sky = 0.22 + 0.12 * n.y;\n" +
            "  vec3 c = uColor * (sky + d1 * 0.80 + d2 * 0.22) + vec3(spec);\n" +
            "  gl_FragColor = vec4(c, 1.0);\n" +
            "}\n";

    private static final String LINE_VS =
            "uniform mat4 uMVP;\n" +
            "attribute vec3 aPos;\n" +
            "void main() {\n" +
            "  gl_Position = uMVP * vec4(aPos, 1.0);\n" +
            "}\n";

    private static final String LINE_FS =
            "precision mediump float;\n" +
            "uniform vec3 uColor;\n" +
            "void main() {\n" +
            "  gl_FragColor = vec4(uColor, 1.0);\n" +
            "}\n";
}
