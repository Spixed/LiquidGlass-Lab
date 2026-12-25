# 主题与调参指南

本项目通过三套**不可变快照对象**分离关注点，均在 `build()` 时冻结并校验，可安全跨线程读取；UI 控件的 `applyTheme` / `material` 调用必须在主线程进行。

| 主题类 | 所属库 | 负责内容 | 变换求值时机 |
| --- | --- | --- | --- |
| `MotionTheme` | `atelier`、`prism` | 13 个交互角色的二阶弹簧（角频率 $\omega$、阻尼比 $\zeta$）与初速度力度 `strength` | 构建时一次性求值 |
| `ComponentTheme` | `atelier`、`prism` | 组件尺寸、间距、圆角、时长、贝塞尔曲线与配件颜色，内嵌一份 `MotionTheme` | 构建时校验并冻结 |
| `GlassTuning` | 仅 `prism` | 光学曲线端点/增益、进度 `warp`、组/曲线 `scale`、单通道 `override` 与玻璃色板 | `GlassStyle` 采样求值时执行（请传入线程安全纯函数） |

> 全部默认值、合法范围、单位、公式与设计推导请查阅唯一完整参考：[DESIGN.md 第 8–9 节](../DESIGN.md#8-二阶弹簧动力学与交互惯性模型)。

---

## 1. 配置动效主题（`MotionTheme`）

- 全局 `scale` 先作用于所有非覆写角色的 $\omega$，随后单角色 `scale(role, fn)` 再微调，显式 `override(role, ...)` 具有最高优先级。
- `MotionSpec(omega, zeta)` 要求 $\omega \in (0, 1000]$ rad/s、 $\zeta \in (0, 1]$；`strength` 范围为 `[0, 2]`。
- 提高 $\omega$ 缩短响应时间，提高 $\zeta$ 减少过冲回摆。

```java
MotionTheme feel = MotionTheme.builder()
        .scale(1.15)
        .strength(.9)
        .scale(MotionTheme.Role.DRAG, omega -> Math.min(34, omega))
        .override(MotionTheme.Role.SELECT, 20, .75)
        .override(MotionTheme.Role.EXPAND, new MotionSpec(17, .88))
        .build();
```

`ChoiceRail`、`Level`、`DropRail`、`LensButton` 与 `Dock` 同时支持 `applyTheme(componentTheme)` 和独立的 `setMotionTheme(motionTheme)`，以后调用者为准。

---

## 2. 配置组件主题（`ComponentTheme`）

### 分组归属与库区分

`ComponentTheme.Section` 提供元数据帮助调用方区分适用范围，避免在 Motion 中配置无效果的 Prism 专有键：

| 范围 | Section / 键 / 颜色 | 元数据查询方法 |
| --- | --- | --- |
| 两库共用 | `RAIL`、`SLIDER`、`DROPS`、`BUTTON`（除实色底边）、`DOCK`、`MENU`、`FORM`、`OPTION`、`FIELD`、`FEEDBACK`、`CARD` | `section.isPrismOnly() == false` |
| 仅 Prism 生效 | `Section.FADE`、`Section.TONE`；`Color.GLOW`、`TOP_DAY`、`TOP_NIGHT`、`BOTTOM_DAY`、`BOTTOM_NIGHT` | `section.isPrismOnly()` / `ComponentTheme.isPrismOnly(section)` / `key.isPrismOnly()` / `color.isPrismOnly()` |
| 仅 Motion 生效 | `Key.EDGE_WIDTH`、`Key.EDGE_LIFT`（实色底边静置与按压厚度） | `key.isMotionOnly()` |

### 增量复制与生效时机

使用 `existing.toBuilder()`（或在 Kotlin KTX 中用 `existing.with { ... }`）基于现有快照创建新主题，互不影响：

```java
ComponentTheme ui = ComponentTheme.defaults().toBuilder()
        .motion(feel)
        .set(ComponentTheme.Key.RAIL_HEIGHT, 60)
        .set(ComponentTheme.Key.OUTER_CORNER, 20)
        .set(ComponentTheme.Key.LENS_CORNER, 16)
        .color(ComponentTheme.Color.GRIP, 0xaa46657a)
        .pressEase(new ComponentTheme.Ease(.3f, 0, .2f, 1))
        .build();
```

各组件生效规则：
- `Flyout`、`FormSheet`、`InputPrompt` 在构造时接收主题快照、底色、前景与强调色。组件创建的 `OptionRow` 继承该快照。`InputPrompt` 的输入框和按钮也使用同一主题，可通过 `field()` 调整输入框配色。
- `EntryField`、`Notice`：调用过 `palette(...)` 后，显式配色优先于后续 `applyTheme`。`Notice` 的边距与基础超时在 `show(...)` 时读取，并按系统无障碍建议调整。
- `ProgressRing`：构造时以 **px** 指定直径与颜色，内部线宽比例固定。`Notice.show` 的 `bottomSpace` 参数单位同样为 **px**。
- `Level`：有效轨道边距为 `max(TRACK_INSET, THUMB_RADIUS + THUMB_GROWTH)`，换算为 px 后限制不超过可用宽度减 1 px 的一半。

### 构造期约束（非法配置即刻抛 `IllegalArgumentException`）

1. 单键范围与类型：`count`、`switch`、`steps`、`%`、`alpha`、`ms` 仅接受整数；`dp` / `sp` / `ratio` / `s` / `dp/s` 支持有限小数。
2. 停靠档位顺序：`LOW < MIDDLE < HIGH` 且 `MIN_HEIGHT <= HIGH`。
3. 自适应取色阈值：`INK_ENTER <= SHADE_ENTER < LIGHT_RETURN`。
4. 卡片缩放区间：`CARD_SCALE - CARD_STEP > 0`（默认与全范围内均保持正比例）。
5. 表单顶部内边距：`FORM_TOP_PADDING` 位于 `Dock` 的 `TOP_PADDING` 合法区间内。

---

## 3. Kotlin DSL（可选 KTX）

需要更简洁的声明式写法时，使用 `:atelier-ktx` 或 `:prism-ktx`：

```kotlin
val ui = componentTheme {
    set(ComponentTheme.Key.RAIL_HEIGHT, 60f)
    motion(motionTheme {
        scale(1.1)
        override(MotionTheme.Role.SELECT, 18.0, .8)
    })
}
val compact = ui.with { set(ComponentTheme.Key.RAIL_HEIGHT, 48f) }
```

详见 [Atelier KTX](../atelier-ktx/README.md) · [Prism KTX](../prism-ktx/README.md)。
