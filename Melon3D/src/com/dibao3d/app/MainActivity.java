package com.dibao3d.app;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.HashMap;
import java.util.Map;

/** 地堡3D 主界面：GL 视口 + 基础体 + XYZ 轴操控器（移动/旋转/缩放）。 */
public class MainActivity extends Activity {
    private static final int MODE_VIEW = 0;
    private static final int MODE_MOVE = 1;
    private static final int MODE_ROTATE = 2;
    private static final int MODE_SCALE = 3;

    private static final float[][] AXES = {{1f, 0f, 0f}, {0f, 1f, 0f}, {0f, 0f, 1f}};

    private final Scene scene = new Scene();
    private final SceneRenderer renderer = new SceneRenderer(scene);
    private GLSurfaceView glView;
    private TextView stats;
    private final Button[] modeButtons = new Button[4];

    private int mode = MODE_VIEW;
    private final Map<String, MeshData> meshCache = new HashMap<String, MeshData>();
    private int colorIndex = 0;
    private final float[][] palette = {
            {0.31f, 0.61f, 1.00f}, {1.00f, 0.48f, 0.35f}, {0.21f, 0.81f, 0.79f}, {1.00f, 0.77f, 0.24f},
            {0.70f, 0.50f, 0.92f}, {0.29f, 0.87f, 0.50f}, {0.96f, 0.45f, 0.71f}, {0.38f, 0.65f, 0.98f}
    };
    private static final String[] KINDS = {"box", "sphere", "cylinder", "cone", "torus", "plane"};
    private static final String[] LABELS = {"立方体", "球体", "圆柱", "圆锥", "圆环", "平面"};

    // 触摸状态
    private float downX, downY, lastX, lastY, lastDist, lastMidX, lastMidY;
    private long downTime;
    private boolean moved, twoFinger;

    // 轴操控器拖拽状态
    private int activeAxis = -1;
    private Object3D dragObj;
    private float dragStartT;
    private float dragGizmoScale;
    private float dragStartScale;
    private final float[] dragStartPos = new float[3];
    private final float[] dragStartRot = new float[16];
    private final float[] tmpRot = new float[16];
    private final float[] newRot = new float[16];
    private float rotCenterX, rotCenterY;
    private float dragPrevPhi;
    private float dragTotalAngle;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN
                | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF0B0F17);

        glView = new GLSurfaceView(this);
        glView.setEGLContextClientVersion(2);
        glView.setRenderer(renderer);
        glView.setRenderMode(GLSurfaceView.RENDERMODE_WHEN_DIRTY);
        glView.setOnTouchListener(touchListener);
        root.addView(glView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // 顶部信息栏
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.VERTICAL);
        top.setPadding(dp(14), dp(10), dp(14), dp(6));

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText("地堡3D");
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        row1.addView(title);
        stats = new TextView(this);
        stats.setText("0 个对象");
        stats.setTextColor(0xFF8B9BB4);
        stats.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        stats.setGravity(Gravity.END);
        LinearLayout.LayoutParams statsLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        row1.addView(stats, statsLp);
        top.addView(row1);

        TextView hint = new TextView(this);
        hint.setText("点选对象 · 拖动彩色轴变换 · 空白处拖动转视角 · 双指缩放/平移");
        hint.setTextColor(0xFF6F8099);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        hint.setPadding(0, dp(3), 0, 0);
        top.addView(hint);

        FrameLayout.LayoutParams topLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP);
        root.addView(top, topLp);

        // 底部工具栏
        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setPadding(dp(10), dp(6), dp(10), dp(12));

        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout shapeRow = new LinearLayout(this);
        shapeRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < KINDS.length; i++) {
            final String kind = KINDS[i];
            Button b = makeButton("＋ " + LABELS[i], 0xFF15243B, 0xFFFFFFFF, 13);
            b.setPadding(dp(14), 0, dp(14), 0);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { addObject(kind); }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(42));
            lp.rightMargin = dp(8);
            shapeRow.addView(b, lp);
        }
        hs.addView(shapeRow);
        bottom.addView(hs);

        LinearLayout modeRow = new LinearLayout(this);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        modeRow.setPadding(0, dp(8), 0, 0);
        String[] modeNames = {"视角", "移动", "旋转", "缩放"};
        for (int i = 0; i < 4; i++) {
            final int m = i;
            Button b = makeButton(modeNames[i], 0xFF16233A, 0xFFC7D3E6, 12);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { setMode(m); }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(42), 1f);
            lp.rightMargin = dp(6);
            modeButtons[i] = b;
            modeRow.addView(b, lp);
        }
        Button copyBtn = makeButton("复制", 0xFF16233A, 0xFFC7D3E6, 12);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, dp(42), 1f);
        clp.rightMargin = dp(6);
        copyBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { duplicateSelected(); }
        });
        modeRow.addView(copyBtn, clp);
        Button delBtn = makeButton("删除", 0xFF2A1A20, 0xFFFF8A8A, 12);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(0, dp(42), 1f);
        delBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { deleteSelected(); }
        });
        modeRow.addView(delBtn, dlp);
        bottom.addView(modeRow);

        FrameLayout.LayoutParams botLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        root.addView(bottom, botLp);

        setContentView(root);
        setMode(MODE_VIEW);
        refreshHud();
    }

    // ---------- UI 工具 ----------

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private Button makeButton(String text, int bgColor, int textColor, int sp) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        b.setTextColor(textColor);
        b.setGravity(Gravity.CENTER);
        b.setSingleLine(true);
        b.setPadding(dp(6), 0, dp(6), 0);
        b.setMinimumWidth(0);
        b.setMinimumHeight(0);
        b.setBackground(rounded(bgColor, 12));
        return b;
    }

    private GradientDrawable rounded(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        g.setStroke(dp(1), 0x334A6B9A);
        return g;
    }

    private void setMode(int m) {
        mode = m;
        synchronized (scene.lock) {
            scene.mode = m;
        }
        activeAxis = -1;
        dragObj = null;
        for (int i = 0; i < 4; i++) {
            boolean on = i == m;
            modeButtons[i].setBackground(rounded(on ? 0xFF2563EB : 0xFF16233A, 12));
            modeButtons[i].setTextColor(on ? 0xFFFFFFFF : 0xFFC7D3E6);
        }
        glView.requestRender();
    }

    private void refreshHud() {
        runOnUiThread(new Runnable() {
            @Override public void run() {
                int n;
                String selName = null;
                synchronized (scene.lock) {
                    n = scene.objects.size();
                    if (scene.selected != null) selName = scene.selected.name;
                }
                stats.setText(n + " 个对象" + (selName != null ? " · 已选 " + selName : ""));
            }
        });
    }

    // ---------- 场景操作 ----------

    private MeshData meshFor(String kind) {
        MeshData m = meshCache.get(kind);
        if (m != null) return m;
        if ("box".equals(kind)) m = Shapes.box(1f, 1f, 1f);
        else if ("sphere".equals(kind)) m = Shapes.sphere(0.6f, 20, 28);
        else if ("cylinder".equals(kind)) m = Shapes.cylinder(0.5f, 1.2f, 28);
        else if ("cone".equals(kind)) m = Shapes.cone(0.6f, 1.2f, 28);
        else if ("torus".equals(kind)) m = Shapes.torus(0.55f, 0.2f, 20, 32);
        else m = Shapes.box(2f, 0.02f, 2f);
        meshCache.put(kind, m);
        return m;
    }

    private String uniqueName(String label) {
        int max = 0;
        for (int i = 0; i < scene.objects.size(); i++) {
            Object3D o = scene.objects.get(i);
            if (o.label.equals(label)) {
                String suffix = o.name.substring(label.length()).trim();
                try {
                    int v = Integer.parseInt(suffix);
                    if (v > max) max = v;
                } catch (Exception ignored) {
                }
            }
        }
        return label + " " + (max + 1);
    }

    private void addObject(String kind) {
        MeshData mesh = meshFor(kind);
        int li = 0;
        for (int i = 0; i < KINDS.length; i++) {
            if (KINDS[i].equals(kind)) li = i;
        }
        Object3D o = new Object3D();
        o.kind = kind;
        o.label = LABELS[li];
        o.mesh = mesh;
        o.color = palette[colorIndex % palette.length];
        colorIndex++;
        o.py = -mesh.minY + 0.002f;

        synchronized (scene.lock) {
            int idx = scene.objects.size();
            double radius = idx == 0 ? 0 : 1.05 * Math.sqrt(idx);
            double ang = idx * 2.39996;
            o.px = (float) (Math.cos(ang) * radius);
            o.pz = (float) (Math.sin(ang) * radius);
            o.name = uniqueName(o.label);
            scene.objects.add(o);
            scene.selected = o;
        }
        refreshHud();
        glView.requestRender();
    }

    private void duplicateSelected() {
        synchronized (scene.lock) {
            Object3D src = scene.selected;
            if (src == null) return;
            Object3D o = new Object3D();
            o.kind = src.kind;
            o.label = src.label;
            o.mesh = src.mesh;
            o.color = src.color;
            o.px = src.px + 0.8f;
            o.py = src.py;
            o.pz = src.pz;
            System.arraycopy(src.rot, 0, o.rot, 0, 16);
            o.sx = src.sx;
            o.sy = src.sy;
            o.sz = src.sz;
            o.name = uniqueName(src.label);
            scene.objects.add(o);
            scene.selected = o;
        }
        refreshHud();
        glView.requestRender();
    }

    private void deleteSelected() {
        synchronized (scene.lock) {
            Object3D sel = scene.selected;
            if (sel == null) return;
            scene.objects.remove(sel);
            scene.selected = null;
        }
        refreshHud();
        glView.requestRender();
    }

    // ---------- 点选（局部空间 AABB 精确拾取） ----------

    private void pickAt(float x, float y) {
        float[] o = new float[3];
        float[] d = new float[3];
        scene.screenRay(x, y, o, d);
        Object3D hit = null;
        float bestT = Float.MAX_VALUE;
        float[] model = new float[16];
        float[] inv = new float[16];
        float[] lo = new float[4];
        float[] ld = new float[4];
        float[] ow = {o[0], o[1], o[2], 1f};
        float[] dw = {d[0], d[1], d[2], 0f};
        synchronized (scene.lock) {
            for (int i = 0; i < scene.objects.size(); i++) {
                Object3D obj = scene.objects.get(i);
                obj.buildModelMatrix(model);
                if (!Matrix.invertM(inv, 0, model, 0)) continue;
                Matrix.multiplyMV(lo, 0, inv, 0, ow, 0);
                Matrix.multiplyMV(ld, 0, inv, 0, dw, 0);
                float[] tr = slab(lo, ld, obj.mesh);
                if (tr == null) continue;
                float t = tr[0] > 0f ? tr[0] : tr[1];
                if (t <= 0f) continue;
                if (t < bestT) {
                    bestT = t;
                    hit = obj;
                }
            }
            scene.selected = hit;
        }
        refreshHud();
        glView.requestRender();
    }

    private static float[] slab(float[] o, float[] d, MeshData m) {
        float[] mins = {m.minX, m.minY, m.minZ};
        float[] maxs = {m.maxX, m.maxY, m.maxZ};
        float tmin = -Float.MAX_VALUE;
        float tmax = Float.MAX_VALUE;
        for (int a = 0; a < 3; a++) {
            if (Math.abs(d[a]) < 1e-8f) {
                if (o[a] < mins[a] || o[a] > maxs[a]) return null;
            } else {
                float t1 = (mins[a] - o[a]) / d[a];
                float t2 = (maxs[a] - o[a]) / d[a];
                if (t1 > t2) {
                    float tmp = t1;
                    t1 = t2;
                    t2 = tmp;
                }
                if (t1 > tmin) tmin = t1;
                if (t2 < tmax) tmax = t2;
                if (tmin > tmax) return null;
            }
        }
        if (tmax < 0f) return null;
        return new float[]{tmin, tmax};
    }

    // ---------- 轴操控器命中测试 ----------

    private static float clamp(float v, float lo, float hi) {
        if (v < lo) return lo;
        if (v > hi) return hi;
        return v;
    }

    private static boolean project(float[] vp, int w, int h, float wx, float wy, float wz, float[] out) {
        float[] c = new float[4];
        Matrix.multiplyMV(c, 0, vp, 0, new float[]{wx, wy, wz, 1f}, 0);
        if (c[3] <= 1e-5f) return false;
        out[0] = (c[0] / c[3] + 1f) * 0.5f * w;
        out[1] = (1f - c[1] / c[3]) * 0.5f * h;
        return true;
    }

    private static float distSeg(float px, float py, float ax, float ay, float bx, float by) {
        float vx = bx - ax, vy = by - ay;
        float wx = px - ax, wy = py - ay;
        float len2 = vx * vx + vy * vy;
        float t = len2 < 1e-6f ? 0f : clamp((wx * vx + wy * vy) / len2, 0f, 1f);
        float qx = ax + vx * t, qy = ay + vy * t;
        return (float) Math.hypot(px - qx, py - qy);
    }

    /** 取某根轴的方向：缩放轴跟随对象旋转（本地轴），移动轴保持世界轴。 */
    private static void axisDir(Object3D sel, int a, float[] out) {
        if (a == 0) {
            out[0] = 1f; out[1] = 0f; out[2] = 0f;
        } else if (a == 1) {
            out[0] = 0f; out[1] = 1f; out[2] = 0f;
        } else {
            out[0] = 0f; out[1] = 0f; out[2] = 1f;
        }
    }

    private int hitTestGizmo(float x, float y, Object3D sel) {
        float[] vp = new float[16];
        int w, h;
        float gs;
        float[][] local = new float[3][3];
        synchronized (scene.lock) {
            System.arraycopy(scene.vp, 0, vp, 0, 16);
            w = scene.width;
            h = scene.height;
            gs = scene.gizmoScale(sel);
            for (int a = 0; a < 3; a++) {
                int col = a * 4;
                local[a][0] = sel.rot[col];
                local[a][1] = sel.rot[col + 1];
                local[a][2] = sel.rot[col + 2];
            }
        }
        float ox = sel.px, oy = sel.py, oz = sel.pz;
        float best = Float.MAX_VALUE;
        int bestAxis = -1;

        if (mode == MODE_ROTATE) {
            float thresh = dp(30);
            int steps = 40;
            float[][] pts = new float[steps + 1][2];
            float[] p = new float[2];
            for (int a = 0; a < 3; a++) {
                for (int s = 0; s <= steps; s++) {
                    double ang = 2.0 * Math.PI * s / steps;
                    float c = (float) Math.cos(ang);
                    float sn = (float) Math.sin(ang);
                    float wx, wy, wz;
                    if (a == 0) {
                        wx = ox; wy = oy + c * gs; wz = oz + sn * gs;
                    } else if (a == 1) {
                        wx = ox + c * gs; wy = oy; wz = oz + sn * gs;
                    } else {
                        wx = ox + c * gs; wy = oy + sn * gs; wz = oz;
                    }
                    if (!project(vp, w, h, wx, wy, wz, p)) pts[s][0] = Float.NaN;
                    else {
                        pts[s][0] = p[0];
                        pts[s][1] = p[1];
                    }
                }
                for (int s = 0; s < steps; s++) {
                    if (Float.isNaN(pts[s][0]) || Float.isNaN(pts[s + 1][0])) continue;
                    float d = distSeg(x, y, pts[s][0], pts[s][1], pts[s + 1][0], pts[s + 1][1]);
                    if (d <= thresh && d < best) {
                        best = d;
                        bestAxis = a;
                    }
                }
            }
        } else {
            float thresh = dp(40);
            float[] p0 = new float[2];
            float[] p1 = new float[2];
            float len = mode == MODE_SCALE ? 0.98f : 1.2f;
            for (int a = 0; a < 3; a++) {
                float ax, ay, az;
                if (mode == MODE_SCALE) {
                    ax = local[a][0]; ay = local[a][1]; az = local[a][2];
                } else {
                    ax = AXES[a][0]; ay = AXES[a][1]; az = AXES[a][2];
                }
                float tx = ox + ax * gs * len;
                float ty = oy + ay * gs * len;
                float tz = oz + az * gs * len;
                if (!project(vp, w, h, ox, oy, oz, p0)) continue;
                if (!project(vp, w, h, tx, ty, tz, p1)) continue;
                float d = distSeg(x, y, p0[0], p0[1], p1[0], p1[1]);
                if (d <= thresh && d < best) {
                    best = d;
                    bestAxis = a;
                }
            }
        }
        return bestAxis;
    }

    private float rayAxisParam(float sx, float sy, float[] axisDir, float[] linePoint) {
        float[] o = new float[3];
        float[] d = new float[3];
        scene.screenRay(sx, sy, o, d);
        float wx = linePoint[0] - o[0];
        float wy = linePoint[1] - o[1];
        float wz = linePoint[2] - o[2];
        float b = axisDir[0] * d[0] + axisDir[1] * d[1] + axisDir[2] * d[2];
        float denom = 1f - b * b;
        if (denom < 1e-4f) return Float.NaN;
        float dd = axisDir[0] * wx + axisDir[1] * wy + axisDir[2] * wz;
        float e0 = d[0] * wx + d[1] * wy + d[2] * wz;
        return (b * e0 - dd) / denom;
    }

    private void beginAxisDrag(int axis, Object3D sel, float x, float y) {
        activeAxis = axis;
        dragObj = sel;
        synchronized (scene.lock) {
            dragStartPos[0] = sel.px;
            dragStartPos[1] = sel.py;
            dragStartPos[2] = sel.pz;
            System.arraycopy(sel.rot, 0, dragStartRot, 0, 16);
            dragStartScale = axis == 0 ? sel.sx : (axis == 1 ? sel.sy : sel.sz);
            dragGizmoScale = scene.gizmoScale(sel);
        }
        dragTotalAngle = 0f;
        if (mode == MODE_ROTATE) {
            float[] vp = new float[16];
            int w, h;
            synchronized (scene.lock) {
                System.arraycopy(scene.vp, 0, vp, 0, 16);
                w = scene.width;
                h = scene.height;
            }
            float[] pc = new float[2];
            if (project(vp, w, h, sel.px, sel.py, sel.pz, pc)) {
                rotCenterX = pc[0];
                rotCenterY = pc[1];
            } else {
                rotCenterX = x;
                rotCenterY = y;
            }
            dragPrevPhi = (float) Math.atan2(-(y - rotCenterY), x - rotCenterX);
            dragStartT = 0f;
        } else {
            dragStartT = rayAxisParam(x, y, AXES[axis], dragStartPos);
        }
    }

    /** 取当前抓取轴的方向（缩放模式用对象旋转后的本地轴）。 */
    private void currentAxisDir(int axis, Object3D o, float[] out) {
        if (mode == MODE_SCALE) {
            int col = axis * 4;
            synchronized (scene.lock) {
                out[0] = o.rot[col];
                out[1] = o.rot[col + 1];
                out[2] = o.rot[col + 2];
            }
        } else {
            System.arraycopy(AXES[axis], 0, out, 0, 3);
        }
    }

    private void dragGizmo(int axis, float dx, float x, float y) {
        Object3D o = dragObj;
        if (o == null) return;
        if (mode == MODE_ROTATE) {
            float px = x - rotCenterX;
            float py = y - rotCenterY;
            if (Math.hypot(px, py) < dp(10)) return;
            float phi = (float) Math.atan2(-py, px);
            float dphi = phi - dragPrevPhi;
            while (dphi > Math.PI) dphi -= 2f * Math.PI;
            while (dphi < -Math.PI) dphi += 2f * Math.PI;
            dragPrevPhi = phi;

            float[] a = AXES[axis];
            float facing;
            synchronized (scene.lock) {
                facing = a[0] * (scene.camPos[0] - o.px)
                        + a[1] * (scene.camPos[1] - o.py)
                        + a[2] * (scene.camPos[2] - o.pz);
            }
            float sign = facing >= 0f ? 1f : -1f;
            dragTotalAngle += dphi * sign;

            float deg = (float) Math.toDegrees(dragTotalAngle);
            Matrix.setRotateM(tmpRot, 0, deg, a[0], a[1], a[2]);
            Matrix.multiplyMM(newRot, 0, tmpRot, 0, dragStartRot, 0);
            synchronized (scene.lock) {
                System.arraycopy(newRot, 0, o.rot, 0, 16);
            }
        } else {
            float[] axisDir = new float[3];
            currentAxisDir(axis, o, axisDir);
            float t = rayAxisParam(x, y, axisDir, dragStartPos);
            if (Float.isNaN(t) || Float.isNaN(dragStartT)) return;
            float dt = t - dragStartT;
            if (mode == MODE_MOVE) {
                synchronized (scene.lock) {
                    o.px = dragStartPos[0] + axisDir[0] * dt;
                    o.py = dragStartPos[1] + axisDir[1] * dt;
                    o.pz = dragStartPos[2] + axisDir[2] * dt;
                }
            } else if (mode == MODE_SCALE) {
                float factor = 1f + dt / Math.max(1e-4f, dragGizmoScale);
                float ns = clamp(dragStartScale * factor, 0.05f, 20f);
                synchronized (scene.lock) {
                    if (axis == 0) o.sx = ns;
                    else if (axis == 1) o.sy = ns;
                    else o.sz = ns;
                }
            }
        }
    }

    private void panCamera(float dx, float dy) {
        synchronized (scene.lock) {
            float fx = scene.targetX - scene.camPos[0];
            float fy = scene.targetY - scene.camPos[1];
            float fz = scene.targetZ - scene.camPos[2];
            float fl = (float) Math.sqrt(fx * fx + fy * fy + fz * fz);
            if (fl < 1e-5f) fl = 1f;
            fx /= fl; fy /= fl; fz /= fl;

            float rl = (float) Math.sqrt(fx * fx + fz * fz);
            if (rl < 1e-5f) rl = 1f;
            float rx = -fz / rl;
            float rz = fx / rl;
            float ux = -rz * fy;
            float uy = rz * fx - rx * fz;
            float uz = rx * fy;

            float k = scene.dist * 0.0016f;
            scene.targetX += (-rx * dx + ux * dy) * k;
            scene.targetY += (uy * dy) * k;
            scene.targetZ += (-rz * dx + uz * dy) * k;
        }
        scene.updateCamera();
    }

    private static float touchDist(MotionEvent e, int i, int j) {
        float dx = e.getX(i) - e.getX(j);
        float dy = e.getY(i) - e.getY(j);
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    private final View.OnTouchListener touchListener = new View.OnTouchListener() {
        @Override
        public boolean onTouch(View v, MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = lastX = e.getX();
                    downY = lastY = e.getY();
                    downTime = System.currentTimeMillis();
                    moved = false;
                    twoFinger = false;
                    activeAxis = -1;
                    dragObj = null;
                    if (mode != MODE_VIEW) {
                        Object3D sel;
                        synchronized (scene.lock) {
                            sel = scene.selected;
                        }
                        if (sel != null) {
                            int axis = hitTestGizmo(downX, downY, sel);
                            if (axis >= 0) beginAxisDrag(axis, sel, downX, downY);
                        }
                    }
                    break;
                case MotionEvent.ACTION_POINTER_DOWN:
                    activeAxis = -1;
                    dragObj = null;
                    if (e.getPointerCount() >= 2) {
                        twoFinger = true;
                        lastDist = touchDist(e, 0, 1);
                        lastMidX = (e.getX(0) + e.getX(1)) * 0.5f;
                        lastMidY = (e.getY(0) + e.getY(1)) * 0.5f;
                    }
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (twoFinger && e.getPointerCount() >= 2) {
                        float d = touchDist(e, 0, 1);
                        if (d > 1f && lastDist > 1f) {
                            synchronized (scene.lock) {
                                scene.dist = clamp(scene.dist * (lastDist / d), 0.8f, 45f);
                            }
                        }
                        lastDist = d;
                        float mx = (e.getX(0) + e.getX(1)) * 0.5f;
                        float my = (e.getY(0) + e.getY(1)) * 0.5f;
                        float dx = mx - lastMidX;
                        float dy = my - lastMidY;
                        if (Math.abs(dx) > 0.4f || Math.abs(dy) > 0.4f) {
                            moved = true;
                            panCamera(dx, dy);
                        }
                        lastMidX = mx;
                        lastMidY = my;
                        scene.updateCamera();
                        glView.requestRender();
                    } else {
                        float x = e.getX();
                        float y = e.getY();
                        float dx = x - lastX;
                        float dy = y - lastY;
                        lastX = x;
                        lastY = y;
                        if (Math.hypot(x - downX, y - downY) > dp(7)) moved = true;
                        if (activeAxis >= 0 && dragObj != null) {
                            dragGizmo(activeAxis, dx, x, y);
                        } else {
                            scene.azimuth -= dx * 0.008f;
                            scene.polar = clamp(scene.polar - dy * 0.008f, 0.08f, 1.52f);
                        }
                        scene.updateCamera();
                        glView.requestRender();
                    }
                    break;
                case MotionEvent.ACTION_POINTER_UP:
                    if (e.getPointerCount() <= 2) {
                        int upIdx = e.getActionIndex();
                        int keep = upIdx == 0 ? 1 : 0;
                        lastX = downX = e.getX(keep);
                        lastY = downY = e.getY(keep);
                        twoFinger = false;
                        moved = true;
                    }
                    break;
                case MotionEvent.ACTION_UP:
                    if (activeAxis < 0 && !moved && !twoFinger
                            && System.currentTimeMillis() - downTime < 600) {
                        pickAt(e.getX(), e.getY());
                    }
                    activeAxis = -1;
                    dragObj = null;
                    twoFinger = false;
                    break;
                case MotionEvent.ACTION_CANCEL:
                    activeAxis = -1;
                    dragObj = null;
                    twoFinger = false;
                    break;
            }
            return true;
        }
    };
}
