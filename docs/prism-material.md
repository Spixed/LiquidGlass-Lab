# Prism 材质与渲染指南

`prism`（包名 `dev.spixed.prism`，`minSdk 33`）在共享交互控制器之上，基于 Android 13+ `RenderNode`、`RenderEffect` 与 AGSL 着色器实现实时折射、漫射模糊、按压光斑与自适应明暗取色。

> 完整数学模型、曲线端点与默认数值请查阅唯一事实来源：[设计规范 DESIGN.md](../DESIGN.md)。

## 1. Prism 与 Motion 的结构边界

两套核心库共享 24 个交互与主题类，各自提供独立的渲染底座。`CodeField` 的分格和 `OptionRow` 的卡片在两套库中都使用实色绘制。每个库都是自包含 AAR，可在同一应用中共存。

| 渲染职责 | `prism`（`dev.spixed.prism`） | `atelier`（`dev.spixed.atelier`） |
| --- | --- | --- |
| 表面基类 `Pane` | 基于 `Stage` / 父 `Pane` 采样背景，走 AGSL 折射、模糊与边光；提供 `material(Optics)`、`picture(Bitmap)`、`sceneSnapshot(Bitmap)`、`underlay(TextView)`、`sourceTint(int)` | 实色 Canvas 绘制，提供 `colors(normal, active, border)` 与按压实色底边抬升（`EDGE_WIDTH` / `EDGE_LIFT`） |
| 选择栏底座 `RailBase` | 静置为半透明衬底，按压抬起后折射父表面；提供 `palette(normal, selected, Optics)`、`selectionColor(int)`、`onContentScrolled()` 流光 | 实色浮层胶囊；提供 `palette(normal, selected, capsule, raised)` |
| 液滴绘制 `DropPainter` | AGSL `prism_drops.agsl` 轮廓融合与光学混合 | Canvas 路径与渐变色过渡 |
| 专属组件 | `Stage`、`GlassStyle`、`Optics`、`GlassTuning`、`TopFade`、`BottomFade`、`BarTone` | 无额外光学类 |
| 专属主题键 | `ComponentTheme.Section.FADE`、`TONE` 及 `GLOW`/`TOP_*`/`BOTTOM_*`（`isPrismOnly() == true`） | `EDGE_WIDTH`、`EDGE_LIFT`（`isMotionOnly() == true`） |

---

## 2. 场景容器与光学表面

| 组件 | 职责与关键用法 |
| --- | --- |
| `Stage` | 第一个子视图提供背景像素，后续兄弟视图及其子控件自动取样该图层。复杂滚动页面可调用 `stage.cacheSource(true)` 复用合成层（会增加显存占用）。 |
| `Pane` | 玻璃表面基类。`corners(dp)` 设置圆角（上限为短边一半）；`picture(bitmap)` 切为居中裁切本地图，传 `null` 恢复实时场景；`sceneSnapshot(bitmap)` 替换冻结快照；`sourceTint(argb)` 在滤波前叠加底色以改善高反差区域可读性。内嵌玻璃自动取样最近的父 `Pane`。 |
| `Pane.underlay(label)` | 将同一父容器中先添加的 `TextView` 纳入当前玻璃的折射输入，适合可拖动圆钮经过下方说明文字的场景；传 `null` 解除。 |

### 浮层如何取样

- `FormSheet` 和 `InputPrompt` 可直接挂在最外层 `Stage` 上。把需要透过玻璃显示的内容放进第一个子视图。使用默认材质时，浮层提前按展开终点对齐背景，玻璃纹理随浮层移动。键盘改变终点时重新对齐。背景内容变化时 `Stage` 会更新场景。
- 两种面板的默认材质使用宽高各为窗口 1/4 的场景图。高分辨率面板再根据实际面积缩小折射层，文字、光标和按钮内容按视图原尺寸绘制。输入框和按钮复用父面板的模糊与调色结果，单独计算各自的折射和边光。各层参数见 [设计规范 §4.4](../DESIGN.md#44-表单与输入浮层的渲染预算)。
- 页面层级较深且浮层打开后背景暂停时，可用 `surface().sceneSnapshot(bitmap)` 隔离底层渲染树。澄湖 Lab 在首帧前先传入透明占位图，随后换成 `PixelCopy` 取得的窗口快照，避免复制期间的首帧仍遍历整页。表单和输入浮层按展开终点取样，三档 `Dock` 按拖动位置取样。传入 `null` 恢复实时场景。参见 [StudioActivity](../studio/src/main/java/dev/spixed/lakestudio/StudioActivity.java) 和 [StudioDockHelper](../studio/src/main/java/dev/spixed/lakestudio/StudioDockHelper.java)。
- 按住 `ChoiceRail` 时，分段与导航胶囊沿用 Snell 边缘折射。分段默认采用较宽的折射带，液态导航额外混入一部分原场景细节。使用 `glass.raised(false)` 生成分段材质，`glass.raised(true)` 生成导航材质。默认参数见 [设计规范 §5.4](../DESIGN.md#54-各部位默认光学参数)。

### 渲染边界与硬件要求

- 完整折射、模糊与边光需要**硬件加速**；软件画布与预览模式自动降级为基础圆角蒙色（带本地图时先画图再叠蒙色）。
- 玻璃背景仅来自调用方提供的同窗口视图树或图片；独立表面视频（`SurfaceView`）、系统窗口、桌面及其他应用的画面不在采样范围内。
- 视图外投影与弹性形变需要父容器保持 `clipChildren = false`（`Stage` 与 `Pane` 默认已开启）。
- 不同 GPU 的滤波精度与屏幕色域会影响最终观感，实机验收建议参考 [设计规范第 10.3 节](../DESIGN.md#103-视觉回归与实机验收边界)。

---

## 3. `GlassStyle`、`Optics` 与 `GlassTuning`

### `GlassStyle` 角色预设

`new GlassStyle(percent, dark, immersive, frosted)` 将 `0..100` 的透明度百分比与环境状态解析为角色化 `Optics`：

```text
forRole(Role role [, float nightAmount] [, GlassTuning tuning])
raised(boolean navigation [, float nightAmount] [, GlassTuning tuning])
swatch(float density [, GlassTuning tuning])
graduated([GlassTuning tuning])
```

- `Role`：`BUTTON`、`CIRCLE`、`ACCENT`、`SEGMENTS`、`NAVIGATION`（小面），`CARD`、`SHEET`（大面）。
- `nightAmount`：0（日间）到 1（夜间）的连续过渡进度，配合 `BarTone.contentFraction()` 实现平滑切换。
- `Optics` 还提供自定义快捷工厂：`Optics.clear(argb)`、`Optics.frost(argb, radiusDp)`、`Optics.graduated(reachDp)`（三者不附带 `Profile`，`profile()` 返回 `null`）。

### `GlassTuning` 调参管线

推荐调参顺序：先调整整组倍率（`Group.RADIUS` / `Group.ALPHA`），再微调单条曲线（`CurveId`），最后在需要锁定固定值时使用单通道 `override(Param, value)`。

**执行优先级**（详见 [DESIGN.md 第 9.1 节](../DESIGN.md#91-材质调参管线与执行顺序)）：

1. 同一键重复配置时以**最后一次**为准；
2. 命中单通道 `override` 时直接返回覆写值；
3. 否则依次经过 **本组 → 预览组（仅预览曲线）→ 单条曲线** 的 `warp`（映射进度 `t`），计算基础曲线值，再按相同顺序执行 `scale` 并钳制到通道 `[0, max]`。

```java
GlassTuning tuning = GlassTuning.builder()
        .exponent(1.8)
        .curve(GlassTuning.CurveId.RADIUS_SMALL_LIQUID, 6f, 2f, .4f)
        .warp(GlassTuning.Group.RADIUS, t -> t * t)
        .scale(GlassTuning.Group.ALPHA, (t, base) -> base * (1f - .12f * t))
        .override(GlassTuning.Param.LIGHT_ANGLE, 210f)
        .color(GlassTuning.Color.PRIMARY, 0xffd2f5f9)
        .build();
button.material(glass.forRole(GlassStyle.Role.BUTTON, tuning));
```

---

## 4. 边缘渐隐与自适应明暗取色

| 组件 | 用法摘要 |
| --- | --- |
| `TopFade` | 顶部全宽双通道模糊与渐隐蒙色层。高度通常比标题栏多留约 `26 dp`，随滚动设置 `alpha`。`tone(0..1)` 混合昼夜主题色，`tint(argb)` 临时覆写顶部颜色，`radius(0..48 dp)` 控制最大模糊（默认 4 dp）。 |
| `BottomFade` | 底部全宽渐隐层。`style(immersive, darkness)` 切换沉浸/通用渐隐曲线与夜间比例，`radius(dp)` 默认 3 dp（设为 0 时仅绘渐变色）。 |
| `BarTone` | 每个悬浮栏单独持有一个实例。`sample(scene, rect)` 以软件绘制取样下方区域（默认 20 × 5 网格），仅在状态变化时返回 `true`。通过滞回阈值（默认 60 / 46 / 76）防闪烁，带双回调的构造函数可分别驱动渐变层（`surfaceFraction()`）与文字/栏体（`contentFraction()`）。页面暂停时调用 `finish()` 结束过渡。 |

完整滚动底栏组合代码见 [实用组合示例](recipes.md#1-滚动页面上叠放自适应底栏与顶栏prism)。
