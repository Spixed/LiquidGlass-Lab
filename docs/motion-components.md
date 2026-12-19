# Motion 控件与交互指南

`motion`（包名 `dev.spixed.motion`，`minSdk 31`）使用 Android Canvas 绘制实色表面与形变，运行时零第三方依赖。下面列出的全部交互控件均同时编译进 `prism`（包名 `dev.spixed.prism`），交互手势与 `ComponentTheme` 接口保持一致。

> 完整默认数值、范围、单位与弹簧参数表请查阅：[设计规范 DESIGN.md](../DESIGN.md)。

## 1. 基础表面与按钮

| 组件 | 核心能力 | 常用方法 |
| --- | --- | --- |
| `Pane` | 圆角实色表面（Motion 专属实色底边抬升） | `colors(normal, pressed, border)`（`border = 0` 隐藏底边）、`corners(dp)`、`applyTheme(theme)` |
| `LensButton` | 可拖动、带弹性回弹的按钮容器，可放文字或图标子视图 | `travel(xDp, yDp)`（阻尼微移，默认 22 dp）、`dragWithin(xDp, yDp)`（直接跟手松手回弹）、`animateDrag(x, y, holdMs)`、`releaseDrag()` |

> [!TIP]
> 为 `LensButton` 与 `ChoiceRail` 的父容器调用 `setClipChildren(false)`，避免弹性回弹与浮层膨胀被裁切。

## 2. 选择栏、滑杆与液滴

### `ChoiceRail`（分段选择器 / 导航栏）

至少传入两个选项，支持横排与竖排侧栏，浮层移动时按轮廓对文字与图标分段换色：

- **分段与导航切换**：调用 `icon(index, drawable)` 即切入导航布局（上方图标、下方标签）。
- **纵向侧栏**：`setVertical(true)` 切为纵向排列，图标与文字保持直立；此时 `RAIL_HEIGHT` 控制侧栏宽度，`ITEM_WIDTH` 控制每项期望高度。
- **状态与回调**：`selected()`（0 起）、`select(index, animate)`、`onChange(IntConsumer)`（仅在用户确认变化时触发）。
- **高度与 XML**：`wrap_content` 使用主题 `RAIL_HEIGHT`（默认 52 dp），精确 `LayoutParams.height` 优先。支持 XML 属性 `android:entries` 与 `app:railHeight`。

```xml
<dev.spixed.motion.ChoiceRail
    xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:app="http://schemas.android.com/apk/res-auto"
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    android:entries="@array/scenes"
    app:railHeight="60dp" />
```

### `Level`（弹性滑杆）

继承 `SeekBar`，默认范围 `0..100`：

- `palette(accent, trough)` 设置填充色与轨道色；
- `detent(60)` 设置吸附参考点与轻触觉反馈，`clearDetent()` 关闭吸附和标记；
- `deferToScroll(true)` 用于滚动表单中：竖滑交还父容器，横拖编辑，轻点在抬手时生效；
- `animateDragTo(value, millis)` / `stopGlide()` 用于演示动画，触摸自动接管。

### `DropRail`（液滴停靠选择器）

`new DropRail(context, 5)` 创建 5 个停靠点，支持点按、拖动、方向键与无障碍步进：

- `palette(active, idle)`、`selected()`、`select(index, animate)`、`onChange(IntConsumer)`；
- `glideTo(index, millis)` / `stopGlide()` 在靠近停靠点时按接触带减速以展现黏连效果。
- `glideToNext(millis)` 每次前进一格，到达端点后自动反向。

## 3. 面板、菜单、表单与反馈组件

| 组件 | 宿主与用途 | 关键方法 |
| --- | --- | --- |
| `Dock` | 放在最外层 `FrameLayout` / `Stage` 末尾的全屏三档停靠面板（`LOW` / `MIDDLE` / `HIGH`） | 向 `surface()` 添加内容；`show(Dock.Stop.MIDDLE)`、`close()`、`onClosed`、`onSlide(remainingPx)`、`bottomInset(px)`、`maxWidth(dp)`、`scrim(argb)` |
| `Overlay` | 窗口内浮层基类，自动管理焦点、底层读屏隐藏与 Esc/返回键 | 在 Activity 返回键回调中优先调用 `Overlay.dismissTop(host)`，返回 `true` 表示已消费 |
| `Flyout` | 从触发控件可逆展开的锚点菜单 | `new Flyout(host, theme, bg, fg, accent)`、`item(label, icon, selected, action)`、`show(anchor)`、`dismiss()`、`onClosed` |
| `FormSheet` | 基于 `Dock` 的单档滚动分组表单，自带返回按钮 | `group(name [, cmd, action])`、`option(label, Kind, checked, action)`、`content()`、`fitContent(true)`、`show()`、`dismiss()` |
| `InputPrompt` | 跟随输入法升降的单行输入浮层，可附加前置复选行 | `input()`、`field()`、`surface()`、`option(label, checked)`、`onConfirm((text, checked) -> …)`、`show()`、`dismiss()` |
| `OptionRow` | 整行触控选项，支持 `ACTION`、`RADIO`、`CHECK`、`SWITCH` 四种模式 | `palette(fg, accent)`、`icon(drawable)`、`setChecked(boolean)`、`applyTheme(theme)` |
| `EntryField` | 带清空按钮和焦点描边的单行输入框 | `input()` 返回 `EditText`、`search(true)` 开启搜索图标与 IME 搜索动作、`palette(surface, fg, accent)`、`applyTheme(theme)` |
| `CardStack` | 支持横滑、方向键与无障碍步进的卡片堆叠（仅当前卡暴露给读屏） | 直接 `addView` 添加卡片、`select(index, animate)`、`selected()`、`onChange`、`applyTheme(theme)` |
| `CollapsingTitle` | 双行滚动折叠标题（依次添加主标题、副标题两个子视图） | `collapse(progress)` 返回平滑过渡进度，可直接驱动顶部背景 `alpha` |
| `ProgressRing` | 可嵌入文字旁的内联环形进度 `Drawable` | `new ProgressRing(diameterPx, color)`，通过 `setLevel(0..10000)` 控制进度 |
| `Notice` | 窗口底部非模态短提示，停留时长自动遵循系统无障碍建议 | `palette(surface, text)`、`applyTheme(theme)`、`show(host, message, bottomSpacePx)`、`dismiss()` |

> [!NOTE]
> `FormSheet` 返回键与 `EntryField` 清空键的无障碍描述分别使用共享资源 `liquidglass_form_back` 与 `liquidglass_field_clear`（内置英文与中文），应用可在自身 `values-*` 目录覆盖翻译。

### 表单、输入浮层与键盘

用 `FormSheet` 展示分组选项或多字段表单。调用 `fitContent(true)` 后，短表单按内容收紧，长表单在标题下滚动。向 `content()` 添加 `EntryField` 后，可用 `field.input().requestFocus()` 指定初始焦点。

单行命名用 `InputPrompt`。它会自动聚焦、全选初始文字并请求键盘。可选的复选行使用前置圆形勾选标记，点整行都可切换。确认按钮和键盘完成键都会去除首尾空白，空名称会显示错误。取消、点外部或返回只关闭浮层。

```java
InputPrompt prompt = new InputPrompt(root, theme, "新建相册", surfaceColor, textColor, accentColor);
prompt.input().setText("新建相册");
prompt.option("添加到常用相册", false);
prompt.onConfirm((name, favorite) -> label.setText(favorite ? "★ " + name : name));
prompt.show();
```

宿主应将系统栏和输入法的 `WindowInsets` 继续分发给浮层。系统提供动画进度时，面板随键盘逐帧平移。在空间较小的窗口中，内容区会缩短并允许滚动。需要接着打开另一个浮层时，在 `onClosed` 回调里调用下一次 `show()`。
