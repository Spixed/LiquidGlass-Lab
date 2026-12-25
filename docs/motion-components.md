# Motion 控件与交互指南

`atelier`（包名 `dev.spixed.atelier`，`minSdk 31`）使用 Android Canvas 绘制圆角表面与形变，运行时零第三方依赖。下面列出的全部交互控件均同时编译进 `prism`（包名 `dev.spixed.prism`），交互手势与 `ComponentTheme` 接口保持一致。

> 完整默认数值、范围、单位与弹簧参数表请查阅：[设计规范 DESIGN.md](../DESIGN.md)。

## 1. 基础表面与按钮

| 组件 | 核心能力 | 常用方法 |
| --- | --- | --- |
| `Pane` | 圆角表面，支持透明底、半透明填充和描边 | `colors(normal, pressed, border)`、`stroke(color, widthDp)`、`corners(dp)`、`applyTheme(theme)` |
| `LensButton` | 可拖动、带弹性回弹的按钮容器，可放文字或图标子视图 | `travel(xDp, yDp)`（阻尼微移，默认 22 dp）、`dragWithin(xDp, yDp)`（直接跟手松手回弹）、`animateDrag(x, y, holdMs)`、`releaseDrag()` |

Motion 的 `colors` 接受 ARGB。两种底色都不透明时沿用抬升底边，任一底色带透明度时使用内描边。例子 `button.colors(0, 0x183267c5, 0x403267c5)` 会在按下时显出浅蓝色。显式调用 `stroke(color, widthDp)` 可覆盖默认边缘，宽度为 0 时隐藏。

`LensButton` 自动抬高自身和所在行，回弹结束后恢复原有 Z 和裁剪设置。业务端可以移除按触摸事件设置 `translationZ` 和延时复位的代码。`setEnabled(false)` 会终止跟手和点击，`disabledColors(surface, text, border)` 设置不透明底色、文字色和 ARGB 描边。启用后恢复原有文字色表。为 `ChoiceRail` 的父容器调用 `setClipChildren(false)` 可避免浮层膨胀被裁切。

### 折叠内容（`CollapsiblePane`）

把触发行和容器依次放入纵向布局。容器默认收起，按完整高度布局子控件，使用 `EXPAND` 和 `COLLAPSE` 弹簧改变可见高度。箭头从 0° 转到 180°。中途调用 `toggle()` 会保留当前高度和速度。

```java
CollapsiblePane details = new CollapsiblePane(context);
details.applyTheme(theme);
details.addView(options, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
details.bind(headerRow, arrow);
details.setExpanded(initiallyOpen, false);
column.addView(details, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
```

`bind(row, arrow)` 接管触发行点击监听，箭头可传 `null`。`bind(null, null)` 解除绑定。也可用自己的监听调用 `setExpanded(boolean)` 或 `toggle()`，`isExpanded()` 返回目标状态。

## 2. 选择栏、滑杆与液滴

### `ChoiceRail`（分段选择器 / 导航栏）

至少传入两个选项，支持横排与竖排侧栏，浮层移动时按轮廓对文字与图标分段换色：

- **分段与导航切换**：调用 `icon(index, drawable)` 即切入导航布局（上方图标、下方标签）。
- **药丸形态**　`capsule(true)` 按实际短边和内边距计算同心圆角，横竖切换和主题更新时自动重算。`capsule(false)` 恢复主题圆角。Motion 使用 1 dp 细描边，优先取 `colors` 的边缘色，边缘透明时自动选用明暗对比色。可用 `stroke(0x30152538, 1f)` 自定义。
- **纵向侧栏**：`setVertical(true)` 切为纵向排列，图标与文字保持直立；此时 `RAIL_HEIGHT` 控制侧栏宽度，`ITEM_WIDTH` 控制每项期望高度。
- **状态与回调**：`selected()`（0 起）、`select(index, animate)`、`onChange(IntConsumer)`（仅在用户确认变化时触发）。
- **高度与 XML**：`wrap_content` 使用主题 `RAIL_HEIGHT`（默认 52 dp），精确 `LayoutParams.height` 优先。支持 XML 属性 `android:entries` 与 `app:railHeight`。

```xml
<dev.spixed.atelier.ChoiceRail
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
| `FormSheet` | 基于 `Dock` 的单档滚动分组表单，自带返回按钮 | `group(name [, cmd, action])`、`optionCards(enabled)`、`option(label, Kind, checked, action)`、`content()`、`fitContent(true)`、`show()`、`dismiss()` |
| `InputPrompt` | 跟随输入法升降的单行输入浮层，可附加前置复选行 | `input()`、`field()`、`surface()`、`option(label, checked)`、`onConfirm((text, checked) -> …)`、`show()`、`dismiss()` |
| `OptionRow` | 整行触控选项，支持 `ACTION`、`RADIO`、`CHECK`、`SWITCH` 四种模式，可组成分组卡片 | `palette(fg, accent)`、`icon(drawable)`、`card(enabled)`、`card(normal, selected, pressed, cornerDp)`、`setChecked(boolean)`、`applyTheme(theme)` |
| `EntryField` | 带清空按钮和焦点描边的单行输入框 | `input()` 返回 `EditText`、`search(true)` 开启搜索图标与 IME 搜索动作、`palette(surface, fg, accent)`、`applyTheme(theme)` |
| `CodeField` | 固定长度的分段控制码 / OTP 输入格，默认 6 位并在第 3 位后留组间距 | `new CodeField(context [, length, breaks...])`、`setCode(text)`、`clear()`、`code()`、`onComplete(listener)`、`setNumeric(boolean)`、`palette(...)`、`applyTheme(theme)` |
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

### 分段控制码与验证码（`CodeField`）

`CodeField` 继承 `EditText`。默认显示 6 格，按 3 + 3 分组。点任意格子或间隙即可从末尾继续输入。读屏将它识别为一个可编辑的输入框，可以逐字符浏览、选择、粘贴和替换。用 `setHint(...)` 指定读屏名称，系统节点还包含实际文本、容量、当前进度和错误信息。

```java
CodeField code = new CodeField(context);
code.applyTheme(theme);
code.setHint("控制码");
code.setImeOptions(EditorInfo.IME_ACTION_GO);
code.palette(
        new CodeField.Palette(0xfff1f4f6, 0xffbbc8d0, 0xff376d88, 0xffb73540, 0xff1c2d3b),
        new CodeField.Palette(0xff2c3844, 0xff566674, 0xff82b7c4, 0xffff9096, 0xffeef4f8));
code.onComplete(value -> {
    if (!"123456".equals(value)) code.setError("控制码有误，请重试");
});
sheet.content().addView(code, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
```

- `CodeField(Context, int length, int... breaks)` 的长度须为正数。分隔位置是从左起累计的字符数，必须严格递增且小于总长度。例如 `new CodeField(context, 8, 2, 5)` 显示 2 + 3 + 3，`new CodeField(context, 4)` 显示等间距的 4 格。非法配置会抛出 `IllegalArgumentException`。
- 默认使用数字键盘，十进制数字转为 `0–9`，保留前导零。`setNumeric(false)` 额外接受 `A–Z` 和 `a–z`，保留大小写。输入和粘贴都先过滤再截断。整段粘贴有效字符达到容量时替换全码，较短片段按编辑器当前选区插入。
- `code()` 返回当前字符串。`setCode(CharSequence)` 经过同一过滤流程，`clear()` 同时清空输入和错误。`onComplete(Consumer<String>)` 在键入、粘贴或程序回填至完整值时触发。重复设置同一值、按完成或前往、恢复已填满的界面均会去重。删除后重新填满可再次提交。传 `null` 移除监听。
- 默认键盘动作为 `IME_ACTION_DONE`。按完成或前往时，缺位会提示补齐，完整且无错误会收起键盘。`setError(message)` 和 `setError(message, icon)` 均使用控件内提示，忽略图标。全部数字格同步高亮，文案在下方淡入展开，使用 `wrap_content` 高度可容纳多行。实际修改内容、调用 `clearError()` 或 `setError(null)` 后平滑收起。`setEnabled(false)` 降低字符与描边对比度。
- `palette(int surface, int outline, int accent, int error, int text)` 固定使用一套实色。`palette(CodeField.Palette light, CodeField.Palette dark)` 跟随系统日夜模式，两套参数顺序相同。显式色板优先于后续 `applyTheme`。默认取主题输入框底色、文字色和强调色，自动推导描边与错误色。

### 分组卡片（`OptionRow`、`OptionRow.Group`）

在 `FormSheet` 中调用 `optionCards(true)` 后，每组相邻选项共用一张圆角卡片。示例的「内容来源」为互斥单选，「文件类型」为独立复选。两组的标题和操作按钮位于卡片上方。

```java
sheet.optionCards(true);
sheet.group("内容来源", "恢复默认", this::resetSources);
sheet.option("所有内容", OptionRow.Kind.RADIO, true, this::showAll).icon(allIcon);
sheet.option("部分内容", OptionRow.Kind.RADIO, false, this::showSome).icon(albumIcon);
sheet.group("文件类型", "恢复默认", this::resetTypes);
sheet.option("图片", OptionRow.Kind.CHECK, true, this::togglePhotos).icon(photoIcon);
sheet.option("视频", OptionRow.Kind.CHECK, true, this::toggleVideos).icon(videoIcon);
sheet.optionCards(false);
```

`FormSheet.optionCards(boolean)` 控制**随后添加**的选项，初始值为 `false`。组内行上下紧贴，首行只圆上角，末行只圆下角，单行组四角全圆。细分隔线从下一行的文字起点开始，随图标、内边距和 RTL 方向调整。标题、普通行和其他内容会分开卡片，`group(...)` 同时划分单选范围。重置按钮的回调可通过 `option(...)` 返回的行调用 `setChecked(...)` 恢复各项。

在普通页面上，可将多行 `new OptionRow(...).card(true)` 直接添加到 `new OptionRow.Group(context)`。这个竖向容器处理相邻行的外轮廓和分隔线，选择逻辑由调用方管理。在其他容器中，每个开启卡片的行独立绘制四个圆角。

- 四种 `Kind` 都可调用 `row.card(true)`。默认底色根据 `palette(foreground, accent)` 推导，圆角取 `OPTION_CORNER`。默认选中时轻染强调色，按下时只加深当前行。再次调用 `palette` 会更新自动配色。
- `row.card(int normal, int selected, int pressed, float cornerDp)` 直接开启卡片，指定常规、选中、按压三种实色与非负有限圆角。自定义值优先于后续主题与前景色变化。
- 两个 `card` 重载都返回原行，可与 `icon(...)` 链式调用。`card(false)` 恢复普通行，`card(true)` 恢复自动配色。`isCard()` 查询开关，`setChecked(...)` 同步驱动底色和指示器。
