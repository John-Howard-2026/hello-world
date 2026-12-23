# 地堡3D (Dibao3D)

Android 原生 3D 建模应用（MVP 阶段），使用 Java + OpenGL ES 2.0 实现，无第三方引擎依赖。

## 当前功能（v0.2.2）

- 原生 GLES2 视口：24×24 网格地面、X/Z 坐标轴、三点光照
- 基础体添加：立方体、球体、圆柱、圆锥、圆环、平面（自动螺旋排布、落地放置、随机配色）
- 点选：局部空间 AABB 精确拾取（Ray-AABB slab），选中显示蓝色包围盒
- XYZ 轴操控器
  - 移动：三色箭头，沿世界轴 X/Y/Z 拖动，射线-轴线最近点解算
  - 旋转：三色圆环，按手指绕对象投影中心的屏幕角度旋转，随轴向朝向相机方向判定正负
  - 缩放：三色方块手柄，跟随对象旋转的本地轴，按轴分别缩放（sx/sy/sz，0.05–20）
- 视角：单指空白处拖动轨道旋转，双指捏合缩放，双指拖动平移
- 复制、删除、对象计数/选中状态 HUD
- 自适应启动图标（蓝底白盾 + 蓝色油画体「3D」）

## 目录结构

```
Melon3D/
  AndroidManifest.xml
  res/
    drawable/ic_launcher_background.xml
    drawable/ic_launcher_foreground.xml
    mipmap/ic_launcher.xml
    mipmap/ic_launcher_round.xml
    mipmap-anydpi-v26/ic_launcher.xml
    mipmap-anydpi-v26/ic_launcher_round.xml
    values/strings.xml
  src/com/dibao3d/app/
    MainActivity.java      # 原生 UI、触摸、gizmo 交互、射线拾取
    SceneRenderer.java     # GLES2 渲染器、着色器、gizmo/包围盒绘制
    Scene.java             # 场景状态、相机矩阵、屏幕射线
    Object3D.java          # 对象模型（位置/旋转矩阵/三轴缩放）
    MeshData.java          # 网格缓冲与包围盒
    Shapes.java            # 程序化几何体与箭头网格
```

## 图标字体

`3D` 字样轮廓取自站酷庆科黄油体（ZCOOL QingKe HuangYou），SIL Open Font License 1.1，免费可商用。

## 构建说明

在无 Android SDK 的设备上通过以下链路构建：

1. `javac -source 8 -target 8 -classpath android.jar -d classes src/com/dibao3d/app/*.java`
2. `d8 --release --min-api 24 --lib android.jar --output dex classes/**/*.class`
3. `aapt2 compile --dir res -o res.zip && aapt2 link -o base.apk --manifest AndroidManifest.xml -I framework-res.apk res.zip`
4. 将 `classes.dex` 打入 APK，`zipalign` 对齐后用自定义密钥 `apksigner sign` 签名安装

## 路线图

- 保存/加载场景、导出 OBJ/GLB
- 更多基础体、材质/颜色编辑、撤销重做
- 本地/世界坐标切换
