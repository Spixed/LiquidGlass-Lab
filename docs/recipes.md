# 实用组合示例（Recipes）

本页汇总常见界面的代码组合模式，完整运行效果可参考 [StudioActivity.java](../studio/src/main/java/dev/spixed/lakestudio/StudioActivity.java) 与 [AtelierActivity.java](../atelier-lab/src/main/java/dev/spixed/atelier/lab/AtelierActivity.java)。

---

## 1. 滚动页面上叠放自适应底栏与顶栏（Prism）

要让栏外区域和玻璃透镜内部看到同一层渐隐，需要两层嵌套 `Stage`：

1. **内层 `Stage`** 按顺序放入：滚动页面（原始背景）、`BottomFade`（对齐底部）、`TopFade`（对齐顶部）；
2. **外层 `Stage`** 第一个子视图放内层 `Stage`，其后再放标题栏与 `ChoiceRail`；
3. 滚动页面延伸到窗口底边，并给内容底部留出「导航栏 + 系统手势区 + 渐隐余量」的 padding（示例采用栏顶上方 `42 dp` 至窗口底边）。

在布局完成、滚动或背景变化时，对**未叠渐变层的原始页面**取样：

```java
ComponentTheme edges = ComponentTheme.builder()
        .set(ComponentTheme.Key.TOP_BLUR, 6)
        .set(ComponentTheme.Key.BOTTOM_RAMP, .7f)
        .set(ComponentTheme.Key.LUMA_MIX, .4f)
        .color(ComponentTheme.Color.TOP_DAY, 0x70d5fafa)
        .color(ComponentTheme.Color.TOP_NIGHT, 0x88213441)
        .toneEase(new ComponentTheme.Ease(.25f, .4f, .6f, 1f))
        .build();

TopFade topFade = new TopFade(this);
BottomFade bottomFade = new BottomFade(this);
topFade.applyTheme(edges);
bottomFade.applyTheme(edges);

BarTone bottomTone = new BarTone(
        isNight,
        () -> bottomFade.style(immersive, bottomTone.surfaceFraction()),
        () -> {
            float fraction = bottomTone.contentFraction();
            tabs.material(glass.forRole(GlassStyle.Role.NAVIGATION, fraction, tuning));
            tabs.palette(
                    bottomTone.contentColor(0xff202329, 0xfff4f6fb),
                    bottomTone.contentColor(0xff007f98, 0xff89e5fa),
                    glass.raised(true, fraction, tuning));
        });
bottomTone.applyTheme(edges);

// 滚动或布局变化时取样（对不含渐隐层的原始页面取样）
Rect region = new Rect();
bottomFade.getHitRect(region);
bottomTone.sample(rawPageStage, region);
tabs.onContentScrolled();
```

> [!TIP]
> 初始化时主动执行一次表面和内容绘制回调，保证首帧状态一致；在 `Activity.onPause()` 中调用 `topTone.finish()` 与 `bottomTone.finish()` 结束过渡动画。

---

## 2. 玻璃圆钮拖过说明文字（`Pane.underlay`）

将说明文字作为同一 `FrameLayout` 中先添加的子视图，再调用 `button.underlay(caption)`，文字就会进入玻璃折射输入并随位置实时变形：

```java
FrameLayout group = new FrameLayout(this);
group.setClipChildren(false);

TextView caption = new TextView(this);
caption.setText("暂停");
caption.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
FrameLayout.LayoutParams below = new FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
below.topMargin = Math.round(62 * dp);
group.addView(caption, below);

LensButton button = new LensButton(this);
button.travel(22, 38);
group.addView(button, new FrameLayout.LayoutParams(Math.round(50 * dp), Math.round(50 * dp), Gravity.CENTER_HORIZONTAL));
button.underlay(caption);
```

---

## 3. 打开三档停靠面板并使用 `PixelCopy` 快照（Prism）

模态面板升起时背景通常暂停动画。提前捕获一张 1/4 分辨率窗口快照并传给 `dock.surface().sceneSnapshot(bitmap)`，既降低每帧重绘开销，又允许触发按钮在面板背后平滑完成松手回弹：

```java
Bitmap frame = Bitmap.createBitmap((root.getWidth() + 3) / 4, (root.getHeight() + 3) / 4, Bitmap.Config.ARGB_8888);
PixelCopy.request(getWindow(), viewportRect, frame, result -> {
    dock.surface().sceneSnapshot(result == PixelCopy.SUCCESS ? frame : null);
    root.addView(dock, new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
}, root.getHandler());
```

面板内的子控件会自动取样面板表面；传入 `sceneSnapshot(null)` 可恢复实时背景采样。

---

## 4. 锚点菜单衔接分组表单（`Flyout` → `FormSheet`）

通过 `menu.onClosed(...)` 等待菜单收回后再弹出表单，同时在 Activity 的返回处理中先调用 `Overlay.dismissTop(root)`：

```java
Flyout menu = new Flyout(root, theme, surfaceColor, textColor, accentColor);
menu.item("演示选项", icon, false, () -> menu.onClosed(() -> {
    FormSheet form = new FormSheet(root, theme, "演示选项", surfaceColor, textColor, accentColor);
    form.group("背景与纹理");
    form.option("湖景", OptionRow.Kind.RADIO, true, () -> selectScene(0));
    form.option("网格", OptionRow.Kind.RADIO, false, () -> selectScene(1));
    form.group("控制");
    form.option("播放背景", OptionRow.Kind.SWITCH, playing, this::togglePlay);
    form.show();
}));
menu.show(anchorButton);
```

---

## 5. 定向微调 `GlassTuning` 光学曲线

### 仅调整光源方向

```java
GlassTuning sideLight = GlassTuning.builder()
        .override(GlassTuning.Param.LIGHT_ANGLE, 210f)
        .build();
button.material(glass.forRole(GlassStyle.Role.BUTTON, sideLight));
```

### 按倍率柔化整组模糊半径

```java
GlassTuning soft = GlassTuning.builder()
        .scale(GlassTuning.Group.RADIUS, 1.2f)
        .build();
button.material(glass.forRole(GlassStyle.Role.BUTTON, soft));
```

### 组合指数、单曲线端点、进度 `warp` 与末端 `scale`

```java
GlassTuning custom = GlassTuning.builder()
        .exponent(1.8)
        .curve(GlassTuning.CurveId.RADIUS_SMALL_LIQUID, 6f, 2f, .4f)
        .warp(GlassTuning.Group.RADIUS, t -> t * t)
        .scale(GlassTuning.Group.ALPHA, (t, base) -> base * (1f - .12f * t))
        .scale(GlassTuning.CurveId.RADIUS_SMALL_LIQUID, (t, base) -> base + t * t)
        .color(GlassTuning.Color.PRIMARY, 0xffd2f5f9)
        .build();
button.material(glass.forRole(GlassStyle.Role.BUTTON, custom));
```
