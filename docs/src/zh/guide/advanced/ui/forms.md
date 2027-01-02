# 表单

`Form` 在一个对话框里收集几项内容，玩家一次提交。模块和[外部插件](../external-plugin-api)的用法相同，`UiService` 怎样取得见[获取服务](../ui-service#obtaining-the-service)。

提交后还要等数据库、再告诉玩家成功与否时，把表单放进[连续页面](./pages#async)。要自己排版表单，见[表单排版](../layout-forms)。[较长的表单](../layout-forms#long-forms)在 26.4 客户端上样子不同。

## 收集并检查内容 {#form}

<<< @/../examples/src/main/java/com/ultikits/docs/ui/HomeForm.java#form

- 玩家提交的内容不符合要求时，表单留在屏幕上，显示第一条错误，已填的内容保留。全部通过后，`result()` 才完成。
- 读取时用同一个输入对象，例如 `answer.get(name)`。用另一个表单里的输入对象去读，抛出 `IllegalArgumentException`，即使键相同。所以不要在回调里重新创建输入。
- 玩家取消时结果是 `Closed`，先检查 `isCompleted()`。

## 输入类型 {#inputs}

| 输入 | 得到的值 | 创建方式 |
|---|---|---|
| 文字 | `String`，可以为空 | `TextInput.builder(键, 名称)`，可加 `maxLength`（默认 32）、`maxLines`（默认 1）、`initial` |
| 开关 | `Boolean` | `ToggleInput.of(键, 名称, 初始值)` |
| 单选 | 选项的值 | `ChoiceInput.of(键, 名称, 选项, 初始值)`，初始值可以不写 |
| 滑块 | `Double` | `SliderInput.builder(键, 名称, 最小, 最大)`，可加 `step`（默认 1）、`initial`（默认最小值） |

键由小写字母、数字和下划线组成，最长 32 个字符，在一个表单里不能重复。一个表单至少要有一个输入。

单选的选项不显示提示文字。需要提示时，用 [`Choice`](../ui-service#choice) 单独问。

## 检查内容 {#validation}

<Badge type="info" text="7.15+" /> 检查按添加的顺序运行：

| 方法 | 检查什么 |
|---|---|
| `required(文字输入, 错误)` | 不能为空，也不能只有空格 |
| `range(滑块, 最小, 最大, 错误)` | 滑块的值在范围内，包括两端 |
| `check(输入, 条件, 错误)` | 一项内容 |
| `check(条件, 错误)` | 几项内容一起看，条件收到整个 `FormResponse` |

检查在服务器线程上运行，要快，也不要修改数据。需要查数据库的检查放到[连续页面](./pages#async)里。

检查抛出异常时，单独的表单以 `UNSUPPORTED` 结束，`UiPage` 里的表单以 `INTERRUPTED` 结束。

重新显示后的 0.3 秒内，提交不生效。每次重新显示都重新计算超时。

## 密码和敏感内容 {#sensitive}

::: warning 输入框不会遮住密码
原版客户端没有密码输入框，玩家输入的字符会显示在屏幕上。
:::

密码这类内容用 `sensitive()` <Badge type="info" text="7.16+" />。检查失败后，这一项清空，不会重新显示：

```java
TextInput password = TextInput.builder("password", Text.plain("Password"))
        .maxLength(64)
        .sensitive()
        .build();
```

- 不能同时设置 `initial(...)`，空字符串也不行，否则 `build()` 抛出 `IllegalArgumentException`。
- 不要把 `answer.get(password)` 写进日志、异常信息或错误提示。框架不会替你遮住。
- 不要让玩家填写自己的 Minecraft 账号或邮箱的密码。

### 26.4 客户端的邮箱警告 {#email-warning}

玩家输入的内容像邮箱地址时，Java 版 26.4 的客户端会把文字变成红色，并显示一条提示，提醒玩家不要填写登录信息。玩家改掉文字以后它们也不消失，重新打开对话框才恢复。

这是客户端自己的行为，有没有资源包都一样，UltiTools 关不掉它。内容仍然可以提交。确实需要邮箱地址时，在表单里告诉玩家可能会看到这条警告。

## 长文本 {#long-text}

<Badge type="info" text="7.10+" /> 一个输入框最多 8192 个字符，可以用来写邮件或举报：

```java
TextInput report = TextInput.builder("report", Text.plain("Report"))
        .maxLength(2000)
        .maxLines(100)
        .build();
```

- 只要有一个输入框超过 256 个字符，所有文字输入的上限加起来就不能超过 8192，否则 `build()` 抛出 `IllegalArgumentException`。有多个文字输入时写具体的数字，不要用 `TextInput.MAX_LENGTH`。
- 提交时按换行符计算行数。`maxLines(3)` 允许两个换行符，超过时提示玩家修改。
- 初始文字也要符合这两个上限。
- 数据库的列也要放得下这么长的文字。
- 表单默认 10 分钟后超时，写了一半的文字会丢失。请[放长时限](../ui-service#timeouts)。

## 滑块 {#slider}

- 最大值减最小值必须是步长的整数倍，否则 `build()` 抛出异常。
- 步长是小数时，值可能带有误差。例如 0 到 10、步长 0.1 的滑块，第 73 步得到 `7.300000000000001`。显示或比较之前先取整。
- 客户端只显示名称和当前值，不显示范围。请把范围写进名称，例如 `Radius (1-10)`。
- 数值很大而步长很小时，客户端表示不了，整个表单以 `UNSUPPORTED` 结束。例如 0 到 100,000,000、步长 1。请改用文字输入。
