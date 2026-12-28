# UltiKits CLI

`@ultikits/cli` 是官方命令行工具，用于将 UltiTools 插件模块发布到 [UltiCloud](https://panel.ultikits.com/) 市场。开发者可以使用它进行身份验证、初始化项目元数据、上传 JAR 文件，以及管理已发布的模块和版本。

本页对应 `@ultikits/cli` 3.0.0 至 4.1.1。1.x 版本无法连接 UltiCloud，请用 `npm install -g @ultikits/cli@latest` 升级并重新运行 `ultikits login`。

::: info 模块模板（自 v7.0.0 起）
`ultikits create` 可以为任一 UltiTools-API 7.x 版本生成工程，使用 Paper 26.3 和 JDK 25。本页的 `create` 用法以 CLI 4.1.1 为准，更早版本的可用参数或生成的工程内容可能不同，请先升级。仍需 6.x 模板时，请使用 CLI `2.0.1`。
:::

如果要手工创建 7.14 模块，请按快速开始编写 [`pom.xml`](/zh/guide/quick-start#maven-构建配置) 和[模块描述文件](/zh/guide/quick-start#模块描述文件)，然后继续编写主类。

`ultikits create [directory]` 的可选参数指定输出目录。`--template <module|external-plugin>` 选择[模板](#模板选择)（默认 `module`）。`create` 还可以用[命令行参数](#命令行参数)接收项目信息。

::: tip 推荐：本地发布
将测试过的 JAR 附加到 GitHub Release，再用 CLI 将同一个文件发布到 UltiCloud。
[GitHub Actions](#ci-cd-github-actions) 是可选的手动工作流。
:::

## 安装

```bash
npm install -g @ultikits/cli
```

验证安装：

```bash
ultikits --version
```

::: info 环境要求

- Node.js 18 及以上
- npm 或其他 Node 包管理器
- JDK 25 及以上版本和 Maven，用于构建 `ultikits create` 生成的工程

:::

## 身份验证

在发布之前，需要先通过 UltiCloud 身份验证。CLI 支持两种方式。

### 浏览器登录（设备授权）

```bash
ultikits login
```

CLI 会显示用户码和确认链接并打开浏览器。在浏览器中确认用户码后，CLI 会自动轮询并完成登录。

CLI 凭据保存在 `~/.ultikits/credentials.json`。

### 开发者密钥

如果你需要非交互式登录（例如在远程服务器上），可以使用开发者密钥：

1. 访问 [panel.ultikits.com/developer](https://panel.ultikits.com/developer)
2. 复制你的开发者密钥（`ucd_…`）
3. 运行 `ultikits login --token` 并在提示时粘贴密钥，或直接运行 `ultikits login --token ucd_…`
4. CLI 会先向 UltiCloud 验证密钥，再保存

### 环境变量

在 CI/CD 流水线中，设置 `ULTIKITS_TOKEN` 环境变量即可，无需运行 `ultikits login`：

```bash
export ULTIKITS_TOKEN=ucd_...
```

该值必须是开发者密钥（`ucd_…`）或 CLI 凭据（`ucc_…`），旧版 Access Token 会被拒绝。设置后它优先于已保存的凭据。`--api-url` 或 `ULTIKITS_API_URL` 可选择其他 UltiCloud API（仅限 https），默认是 `https://api.ultikits.com`。

### 其他验证命令

```bash
ultikits whoami     # 查看当前身份验证状态
ultikits logout     # 删除已保存的凭据
```

## 创建新模块

`ultikits create` 支持每个 UltiTools-API 7.x 版本。模板以 Paper 26.3 和 Java 25 为目标。提示输入框架版本时，它会推荐 Maven Central 上有[测试包](./testing)的最新 7.x 正式版，直接按回车即可使用。

```bash
ultikits create
```

项目目录默认与模块同名。要指定其他目录名，可运行 `ultikits create my-plugin-dir`，也可以使用绝对路径。目标目录已存在时，命令不会改动它，并以状态码 2 退出。

### 模板选择

```bash
ultikits create --template external-plugin
```

`--template` 接受 `module`（默认）和 `external-plugin`。其他值会在任何提示之前以状态码 2 退出。两种模板都支持每个 7.x 版本。`external-plugin` 模板生成的是普通 Paper 插件，不是模块：它声明 `depend: [UltiTools]`，并调用 `UltiToolsAPI.connect(this)`。面向 7.1.0 及以上版本时，还会生成示例命令、消息目录、进程内和无客户端 Paper 的连接测试，以及 `AGENTS.md`。

第一个提示是 `Plugin name (e.g., MyPlugin):`。它遵循模块名规则，并且不接受 `JavaPlugin`、`UltiToolsAPI` 和不区分大小写的 `UltiTools`。其余提示与下文相同。两种模板都根据模块名或插件名在 `com.example` 下生成默认 Java 包名。

### 交互提示

| 提示原文 | 默认值 | 释义及输入要求 |
|----------|--------|----------------|
| `Module name (e.g., UltiHome):` | 无 | 模块名。至少两个 ASCII 字母或数字，首字符须为大写字母。不得使用 `UltiToolsPlugin` 或 `UltiToolsModule`。 |
| `Java package name:` | 根据模块名推导，例如 `UltiHome` 对应 `com.example.ultihome` | Java 包名，由点分隔的小写标识符组成。每段以 `a`–`z` 或 `_` 开头，后续字符只能是小写字母、数字或下划线。不得使用保留字。 |
| `Short description:` | 无 | 模块简介。去掉首尾空白后不能为空。 |
| `Author:` | `git config user.name` 的值（如有） | 作者名。去掉首尾空白后不能为空。 |
| `UltiTools-API version:` | Maven Central 上有测试包的最新 7.x 正式版；[读不到版本列表](#network-access)时为 `7.12.1` | 框架版本。填写 7.x 版本，格式为 `X.Y.Z` 或 `X.Y.Z-SNAPSHOT`，后缀须为大写。其他后缀、其他主版本（例如 `8.0.0`）和没有对应 API 级别的版本（例如 `7.1.10`）会被拒绝，并要求重新输入。 |

### 命令行参数

`create` 的每项项目信息都可以用参数传入，命令只提示输入缺少的项。五个参数都给出时不再提示，可以在脚本或 CI 中运行：

```bash
ultikits create --name MyModule --package-name com.example.mymodule \
  --description "Example module" --author "Example Team" --api-version 7.13.0
```

| 参数 | 代替的提示 |
|------|------------|
| `--name <name>` | `Module name` 或 `Plugin name` |
| `--package-name <package>` | `Java package name` |
| `--description <text>` | `Short description` |
| `--author <author>` | `Author` |
| `--api-version <version>` | `UltiTools-API version` |

两种模板都接受这些参数，输入要求与提示相同。值不符合要求时，命令以状态码 2 退出，不会提示，也不会写入文件。缺少任何一个参数而又没有终端时，命令无法完成。

### 联网情况 {#network-access}

`ultikits create` 在两种情况下从 Maven Central 读取测试包的版本列表：

- 没有给出 `--api-version`。CLI 需要用列表来推荐版本。3 秒内读不到时，它会给出提示并推荐 `7.12.1`。
- 选择了高于 7.12 版本线的正式版，例如 `7.13.0`。CLI 用列表来选择[测试包版本](#scaffold-tests)。

这两种情况下，即使无法联网也能生成工程。`--api-version` 是快照或不高于 7.12 版本线的正式版时，命令不使用网络。用 Maven 构建工程时仍然需要取得依赖。

### 生成的工程

以模块名 `UltiHome` 和默认 Java 包名为例，命令会生成以下文件。面向 7.1.0 及以上版本时，还会生成[示例与测试](#scaffold-tests)。

```text
UltiHome/
├── .gitignore
├── README.md
├── pom.xml
└── src/main/
    ├── java/com/example/ultihome/UltiHome.java
    └── resources/
        ├── plugin.yml
        └── messages/
            ├── en.yml
            └── zh.yml
```

CLI 还会尝试初始化 Git 仓库。面向 7.0.x 时不会创建 `src/test/java` 目录。

生成的 `pom.xml` 将 Java 包名用作 `groupId`，`plugin.yml` 的 `authors` 只列出你填写的作者。用 CLI 4.1.0 或更早版本创建的模块固定使用 `com.ultikits.plugins` 作为 `groupId`，作者列表中还包含 `UltiKits Team`。如果这些值不符合你的需要，请手动修改。

生成的 `pom.xml` 设置了编译参数 `--release 25`，并包含测试依赖。请安装 JDK 25 或更高版本，并用它运行 Maven。只有所选 UltiTools-API 版本以 `-SNAPSHOT` 结尾时，才会添加 Maven Central 快照仓库。

模块描述文件 `plugin.yml` 中的 `api-version` 是不带引号的整数，取所选版本线第一个正式版的 [API 级别](#模块的-api-级别)。例如 `7.13.0` 生成 `71300`，`7.12.1` 生成 `71200`（7.12.0），`7.1.2` 生成 `710`（7.1.0）。因此，运行该版本线较早补丁版的服务器也能加载模块。如果模块依赖某个补丁版中的修复，请将 `api-version` 提高到该版本的级别，例如 7.12.1 对应 `71201`。

`messages/en.yml` 和 `messages/zh.yml` 使用相同的示例消息键，值用 MiniMessage 编写。描述文件将源语言设为 `source-language: en`。用法见[消息与语言](/zh/guide/essentials/messages)。

生成的主类实现 `registerSelf()`，并提供 `onUnregister()` 和 `onReload()` 两个钩子。它不覆写 `final` 方法 `unregisterSelf()` 和 `reloadSelf()`。

```java
package com.example.ultihome;

import com.ultikits.ultitools.abstracts.UltiToolsPlugin;
import com.ultikits.ultitools.annotations.UltiToolsModule;

@UltiToolsModule(scanBasePackages = "com.example.ultihome")
public class UltiHome extends UltiToolsPlugin {

    @Override
    public boolean registerSelf() {
        return true;
    }

    @Override
    protected void onUnregister() {
        // Release any module-owned resources here.
    }

    @Override
    protected void onReload() {
        // Refresh any module-owned state after configuration reload.
    }
}
```

### 示例与测试 {#scaffold-tests}

面向 7.1.0 及以上版本时，模块模板还会生成问候命令 `ScaffoldExampleCommand`、使用该命令的进程内测试、检查模块加载的无客户端 Paper 测试（`*ServerIT`），以及可编辑或删除的 [`AGENTS.md`](./ai-agents)。输入 `7.0.0` 时生成 7.0 工程，不包含这些文件。

POM 中的 `ultitools.version` 指定编译时使用的框架（`provided`），`ultitools.testkit.version` 单独指定[实验性测试包](./testing)（`test`）。选择快照时，两者都使用所选版本。选择正式版时，测试包取同一版本线的第一个版本，例如 7.12.1 使用测试包 `7.12.0`。对于高于 7.12 的版本线，如果 Maven Central 上没有第一个版本，CLI 使用该版本线最新的测试包。一个都找不到或无法连接 Maven Central 时，它会给出警告并使用 `X.Y.0`，请在构建前核对 `ultitools.testkit.version`。

POM 使用 Maven 插件 `2.1.0`，并绑定了它的[文档与迁移目标](./maven-plugin#docs-and-migration) `docs` 和 `check-migration`。

使用 JDK 25 运行 `mvn verify` 会执行进程内测试；Failsafe 默认 `skipITs=true`，不会启动真服务器。只有你本人阅读并同意 [Mojang EULA](https://aka.ms/MinecraftEULA) 后，才运行 `mvn verify -Dultitools.test.acceptMojangEula=true -DskipITs=false`。也可自行设置 `ULTITOOLS_ACCEPT_MOJANG_EULA=true`，再运行 `mvn verify -DskipITs=false`。脚手架不会代为同意。

### 构建与测试

按命令输出的 `Next steps:`（下一步）操作。以示例中的默认目录为例，使用 JDK 25 或更高版本运行：

```bash
cd UltiHome
mvn package
```

`mvn package` 会运行 `src/test/java` 中除真服务器测试以外的测试，并将模块 JAR 写入 `target/`。要测试模块，把生成的 JAR 放入服务器的 `plugins/UltiTools/plugins/` 目录，然后重启服务器。服务器应运行 Paper 26.3、Java 25，以及 `Next steps:` 中列出的 UltiTools 版本或更高的 7.x 版本。

### 不启动服务器的模块测试 {#serverless-module-tests}

将 JUnit Jupiter 测试放在 `src/test/java` 下，与被测代码使用相同的 Java 包。脚手架已添加 Jupiter 和 Mockito 测试依赖；手写工程需要将两者添加为 `test` 依赖，并使用支持 Jupiter 的 Surefire 版本。运行 `mvn test`。下列示例使用 JUnit Jupiter 6.1.3（`org.junit.jupiter.api`，与脚手架一致）和 UltiTools 公开 API。模拟对象只记录或提供测试值，不运行 Paper。

#### 消息目录

自 v7.10.0 起，实验性的[测试包](./testing#语言文件核对)可以核对模块或外部插件的各个语言文件是否一致。工程里没有 `com.ultikits:ultitools-testkit` 时，先以 `test` 作用域添加它，再把自己的主类传给 `of`：

```java
package com.example.mymodule;

import org.junit.jupiter.api.Test;

import com.ultikits.ultitools.testkit.text.CatalogueAssertions;

class MessageFilesTest {
    @Test
    void messageFilesAgree() {
        CatalogueAssertions.of(MyModule.class).requireLocales("en", "zh")
                .sameKeysInEveryLocale().sameArgumentsInEveryLocale().everyValueParses();
    }
}
```

缺少语言文件、某个键或参数名只在一种语言中存在，或者某条文本无法解析时，测试失败。它不读取源代码，也不检查服务器的语言选择、覆盖文件或游戏内投递。

#### 表单与箱子回调

使用[界面意图与会话](./ui-service)中的两个类。构造 `FormResponse` 时使用捕获到的表单中的输入句柄，不要另建同名句柄。对箱子界面，从捕获到的 `Grid` 取出动作，传入模拟点击对象并调用它。测试执行器直接运行回调，只验证模块对此的处理；Paper 的调度、表单输入、布局和物品栏事件分发需在 Paper 服务器和客户端上确认。

```java
package com.example.mymodule.ui;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import com.ultikits.ultitools.scheduling.Scheduler;
import com.ultikits.ultitools.scheduling.TaskContext;
import com.ultikits.ultitools.ui.Form;
import com.ultikits.ultitools.ui.FormResponse;
import com.ultikits.ultitools.ui.Grid;
import com.ultikits.ultitools.ui.GridClick;
import com.ultikits.ultitools.ui.GridSession;
import com.ultikits.ultitools.ui.GridSlot;
import com.ultikits.ultitools.ui.UiResult;
import com.ultikits.ultitools.ui.UiService;
import com.ultikits.ultitools.ui.UiSession;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ModuleUiTest {
    @Test
    @SuppressWarnings("unchecked")
    void submittedValuesReachTheHomeCallback() {
        var ui = mock(UiService.class);
        var player = mock(Player.class);
        var scheduler = mock(Scheduler.class);
        var entity = mock(TaskContext.class);
        var createHome = mock(HomeFormExample.CreateHome.class);
        UiSession<FormResponse> session = mock(UiSession.class);
        var result = new CompletableFuture<UiResult<FormResponse>>();
        when(ui.show(eq(player), any(Form.class))).thenReturn(session);
        when(session.result()).thenReturn(result);
        when(scheduler.entity(player)).thenReturn(entity);
        doAnswer(call -> {
            call.getArgument(0, Runnable.class).run();
            return null;
        }).when(entity).execute(any(Runnable.class));

        var completion = HomeFormExample.show(ui, scheduler, player, createHome);
        var form = ArgumentCaptor.forClass(Form.class);
        verify(ui).show(eq(player), form.capture());
        var inputs = form.getValue().inputs();
        var response = FormResponse.of(form.getValue(), Map.of(
                inputs.get(0), "Cabin", inputs.get(1), true, inputs.get(2), 3.0));
        result.complete(new UiResult.Completed<>(response));
        completion.toCompletableFuture().join();

        verify(createHome).create(player, "Cabin", true, 3.0);
    }

    @Test
    void arenaIconPassesTheViewerAndClosesTheSession() {
        var ui = mock(UiService.class);
        var player = mock(Player.class);
        var joined = new AtomicReference<Player>();
        ArenaMenuExample.show(ui, player, joined::set);
        var grid = ArgumentCaptor.forClass(Grid.class);
        verify(ui).show(eq(player), grid.capture());
        var session = mock(GridSession.class);
        var click = mock(GridClick.class);
        when(click.viewer()).thenReturn(player);
        when(click.session()).thenReturn(session);

        grid.getValue().item(new GridSlot(0, 4)).orElseThrow().action().orElseThrow().onClick(click);

        assertSame(player, joined.get());
        verify(session).close();
    }
}
```

#### 配置绑定的调度

使用[绑定到配置项的时间](./scheduled-tasks#绑定到配置项的时间)中的两个类。检查方法是否指向预期的配置类和 YAML 键；任务的业务逻辑可另用测试依赖直接调用。两种测试都不验证配置注册、首次触发的 tick、重复间隔或 `/ul reload` 应用新值的行为；这些需在 Paper 上确认。

```java
package com.example.mymodule.scheduling;

import com.ultikits.ultitools.annotations.ConfigEntry;
import com.ultikits.ultitools.annotations.Scheduled;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BoundScheduleTest {
    @Test
    void bothTimingsUseTheSameConfigKey() throws ReflectiveOperationException {
        var method = BoundScheduleService.class.getMethod("distributeInterest");
        var schedule = method.getAnnotation(Scheduled.class);
        assertEquals(BoundScheduleConfig.class, schedule.config());
        var field = BoundScheduleConfig.class.getDeclaredField("interestInterval");
        String key = field.getAnnotation(ConfigEntry.class).path();
        assertEquals("interest.interval", key);
        assertEquals(key, schedule.delayKey());
        assertEquals(key, schedule.periodKey());
    }
}
```

#### 配置校验

把候选值交给 `validateProposedProperties`。它校验候选状态，失败时也会恢复原字段值。本例不读写 YAML，检查空值是否被拒绝。校验会尝试构造一个临时实例，所以测试中的嵌套配置类须声明为 `public static`，并提供可访问的 `(String)` 或无参构造器。要验证实际加载或重载的结果，请在 Paper 上使用真实 YAML 文件测试。

```java
package com.example.mymodule.config;

import com.google.gson.JsonObject;
import com.ultikits.ultitools.abstracts.AbstractConfigEntity;
import com.ultikits.ultitools.annotations.ConfigEntity;
import com.ultikits.ultitools.annotations.ConfigEntry;
import com.ultikits.ultitools.annotations.config.NotEmpty;
import com.ultikits.ultitools.exceptions.ConfigurationException;
import com.ultikits.ultitools.exceptions.ErrorCode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class ConfigValidationTest {
    @ConfigEntity("config/profile.yml")
    public static class ProfileConfig extends AbstractConfigEntity {
        @ConfigEntry(path = "display-name")
        @NotEmpty
        private String name = "Explorer";

        public ProfileConfig(String path) {
            super(path);
        }
    }

    @Test
    void checksProposedValuesWithoutChangingTheLoadedValue() {
        var config = new ProfileConfig("config/profile.yml");
        var changes = new JsonObject();
        changes.addProperty("display-name", "");
        var failure = assertThrows(ConfigurationException.class,
                () -> config.validateProposedProperties(changes));
        assertEquals(ErrorCode.CONFIG_VALIDATION_FAILED, failure.getErrorCode());

        changes.addProperty("display-name", "Ranger");
        assertDoesNotThrow(() -> config.validateProposedProperties(changes));
        assertEquals("Explorer", config.name);
    }
}
```

#### 数据实体

使用[数据存储](../essentials/data-storage)中的 `PlayerNote` 和 `PlayerNoteStore`。检查实体的映射声明，以及模块是否调用了预期的数据操作。模拟操作器给记录赋一个 ID，测试只检查调用端是否返回该 ID，不验证作用域注册、ID 生成或持久化。请在 Paper 上验证注册，并用模块支持的存储后端验证写入和读回。

```java
package com.example.mymodule.data;

import com.ultikits.ultitools.abstracts.UltiToolsPlugin;
import com.ultikits.ultitools.annotations.Table;
import com.ultikits.ultitools.interfaces.DataOperator;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PlayerNoteStoreTest {
    @Test
    @SuppressWarnings("unchecked")
    void addsTheNoteToTheExpectedEntityAndReturnsItsAssignedId() {
        var module = mock(UltiToolsPlugin.class);
        DataOperator<PlayerNote> operator = mock(DataOperator.class);
        when(module.getDataOperator(PlayerNote.class)).thenReturn(operator);
        doAnswer(call -> {
            call.getArgument(0, PlayerNote.class).setId("test-id");
            return null;
        }).when(operator).insert(any(PlayerNote.class));

        assertEquals("test-id", new PlayerNoteStore(module).addNote("Meet at spawn"));

        var inserted = ArgumentCaptor.forClass(PlayerNote.class);
        verify(operator).insert(inserted.capture());
        assertEquals("Meet at spawn", inserted.getValue().getText());
        assertEquals("my_module_player_notes", PlayerNote.class.getAnnotation(Table.class).value());
    }
}
```

#### 引导期内容

使用[声明自定义内容](./startup-phases#bootstrap-content)中的 `MyModuleBootstrap`。模拟引导上下文即可验证钩子提交了哪些声明，无需初始化注册表。要验证 Paper 是否接受声明，请装入打包好的模块完整启动服务器，确认附魔、标签和内嵌数据包可用。

```java
package com.example.mymodule;

import java.util.List;
import com.ultikits.ultitools.bootstrap.DatapackChannel;
import com.ultikits.ultitools.bootstrap.EnchantmentChannel;
import com.ultikits.ultitools.bootstrap.EnchantmentDefinition;
import com.ultikits.ultitools.bootstrap.ModuleBootstrapContext;
import com.ultikits.ultitools.bootstrap.TagChannel;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.key.Key;
import org.junit.jupiter.api.Test;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MyModuleBootstrapTest {
    @Test
    void declaresTheEnchantmentTagsAndEmbeddedPack() {
        var context = mock(ModuleBootstrapContext.class);
        var enchantments = mock(EnchantmentChannel.class);
        var packs = mock(DatapackChannel.class);
        when(context.enchantments()).thenReturn(enchantments);
        var tags = mock(TagChannel.class);
        when(context.tags()).thenReturn(tags);
        when(context.datapacks()).thenReturn(packs);

        new MyModuleBootstrap().bootstrap(context);

        verify(enchantments).register(eq(Key.key("mymodule:frost_edge")), any(EnchantmentDefinition.class));
        verify(tags).addToTag(RegistryKey.ENCHANTMENT, Key.key("minecraft:in_enchanting_table"),
                List.of(Key.key("mymodule:frost_edge")));
        verify(tags).setTag(RegistryKey.ITEM, Key.key("mymodule:frost_weapons"),
                List.of(Key.key("minecraft:diamond_sword")));
        verify(packs).embedded("frost");
    }
}
```

## 项目配置

### 初始化项目配置

在模块根目录下运行：

```bash
ultikits init
```

通过交互式提示创建 `ultikits.json` 文件：

```json
{
  "identifyString": "myplugin",
  "name": "MyPlugin",
  "shortDescription": "插件简介。",
  "categoryId": 1
}
```

| 字段 | 说明 |
|------|------|
| `identifyString` | UltiCloud 发布用的唯一模块标识符。长度为 1 至 64 个字符，以 ASCII 小写字母开头。每段只含 ASCII 小写字母和数字，非空段之间可用一个 `.` 或 `-` 分隔。 |
| `name` | 在市场中显示的名称。 |
| `shortDescription` | 简短描述，最多 200 个字符。 |
| `categoryId` | 模块分类（见下表）。 |

标识符须符合 `^[a-z][a-z0-9]*(?:[.-][a-z0-9]+)*$`。可用的示例有 `x`、`ab`、`my.plugin` 和 `my-module`；`my_plugin`、`a..b` 和 `a.b.` 均无效。Java 包名使用[交互提示](#交互提示)中的命名规则。

自 CLI 4.0.0 起，`ultikits init` 提示采用上述规则。CLI 3.0.0 和 3.1.0 的提示要求 3 至 64 个字符，接受下划线，但不接受连字符。使用该提示时，请填写同时符合 UltiCloud 规则的标识符，例如 `my.plugin`。如果标识符只有一两个字符或含连字符，请直接在 `ultikits.json` 中设置 `identifyString`，或通过 `ultikits publish --id` 指定。

### 分类

| ID | 分类 |
|----|------|
| 1 | 实用工具 (Utilities) |
| 2 | 经济 (Economy) |
| 3 | 世界管理 (World Management) |
| 4 | 社交聊天 (Social & Chat) |
| 5 | 权限安全 (Permissions & Security) |
| 6 | 游戏玩法 (Gameplay) |

## 发布

### 基本用法

先构建并测试模块，保留准备发布的 JAR。把这个文件附加到 GitHub Release，再用 CLI 发布相同字节的文件，不要在两次上传之间重新构建：

```bash
mvn clean verify
ultikits publish target/MyPlugin-1.2.0.jar \
  --module-version 1.2.0 \
  --changelog "CHANGELOG.md 中 1.2.0 节的正文"
```

未指定 JAR 路径时，CLI 在 `./target/` 中查找文件。[有多个 JAR 时须写明路径](#several-jars-in-target)。选定 JAR 后，CLI 自动完成以下操作：
1. 使用这个文件上传
2. 从 JAR 中读取 `plugin.yml` 获取名称和版本
3. 读取 `ultikits.json` 获取标识符、描述和分类
4. 如果模块在 UltiCloud 上不存在则自动创建，这需要 manage 凭据（`ultikits login`，或轮换为管理作用域的开发者密钥）
5. 创建新版本并上传 JAR

### 带参数发布

显式指定 JAR 路径，并通过命令行参数覆盖元数据。建议把已发布版本在 `CHANGELOG.md` 中对应一节的正文作为一个完整的 `--changelog` 参数，不要传整份文件或通用占位说明。下面的示例文本应替换为该节正文：

```bash
ultikits publish target/MyPlugin-1.2.0.jar \
  --module-version 1.2.0 \
  --changelog "CHANGELOG.md 中 1.2.0 节的正文"
```

可用参数：

| 参数 | 说明 |
|------|------|
| `--id <identifyString>` | 覆盖模块标识符 |
| `--name <名称>` | 显示名称，只在创建模块时使用 |
| `--module-version <版本>` | 覆盖版本号 |
| `--changelog <text>` | 版本更新日志 |
| `--short-description <text>` | 简短描述，只在创建模块时使用 |
| `--api-url <url>` | UltiCloud API 地址（默认 `ULTIKITS_API_URL`、登录时保存的地址或 `https://api.ultikits.com`） |
| `-y, --yes` | 跳过所有确认提示 |

### 非交互模式

在 CI/CD 中使用 `--yes` 跳过提示，配合 `ULTIKITS_TOKEN` 进行身份验证：

```bash
ULTIKITS_TOKEN=ucd_... ultikits publish target/MyPlugin-1.2.0.jar --yes \
  --module-version "1.2.0" \
  --changelog "CHANGELOG.md 中 1.2.0 节的正文"
```

### `target/` 中有多个 JAR {#several-jars-in-target}

只要 `target/` 中可能有多个可发布的 JAR，就要写明 JAR 路径，例如构建前没有 `clean` 而留下旧版本，或另外生成了 `-shaded` JAR：

```bash
ultikits publish target/MyPlugin-1.2.0.jar --yes
```

未指定路径时，CLI 4.0.0 会跳过 `original-*` 备份，以及以 `-original.jar`、`-tests.jar`、`-sources.jar` 或 `-javadoc.jar` 结尾的文件。如果仍有多个 JAR，它会列出这些文件并以状态码 1 退出，不发送请求，使用 `--yes` 时也是如此。CLI 3.x 会自行选择其中一个，可能选中旧的构建。

`publish` 只接受一个路径。`target/*.jar` 这样的通配符展开成多个路径时，CLI 4.0.0 以状态码 2 退出，CLI 3.x 只发布第一个。

### 元数据优先级

CLI 从多个来源解析元数据，优先级如下：

**CLI 参数** > **ultikits.json** > **JAR 中的 plugin.yml**

例如，如果你传入 `--module-version 1.2.0`，它会覆盖 `plugin.yml` 中的版本号。

自 CLI 4.0.0 起，`publish` 会检查以下各项，模块已存在时也是如此。任何一项不符合要求时，命令以状态码 2 退出，不发送请求：

- 名称和简介必须是文本。如果 `plugin.yml` 或 `ultikits.json` 中写的是数字，请加上引号，或用 `--name`、`--short-description` 覆盖。只写了键而没有值，或值为 `null` 时，请删除该字段。
- 名称不得超过 128 个字符。
- `ultikits.json` 中的 `categoryId` 必须是不带引号的正整数。
- `--id` 和 `identifyString` 必须填写 `ultikits modules list` 显示的模块标识符。CLI 3.x 还接受 26 位的模块 ID。

### 上传失败与重试

文件上传从未完成的版本不算已发布，不会出现在公开列表中，也不会被选为最新版本。上传失败或中断后，用**同一个 JAR** 再次执行相同的 `ultikits publish` 命令：CLI 会为待上传的版本重新申请上传票据，旧票据随之失效。待上传版本保留首次声明的大小与 SHA-256，要上传不同的文件，请在开发者中心删除该待上传版本，或发布更高的版本号。新版本号必须大于该模块已有的所有版本（包括仍在等待上传的版本）。

已发布版本不可覆盖。修改文件后应发布新版本。如果网络故障导致结果不明，先运行 [`ultikits versions list`](#列出版本)：列出的版本已发布，不能通过重试替换。

### 模块的 API 级别

自 v6.3.0 起，UltiCloud 从你发布的 JAR 根目录的 `plugin.yml` 中读取 `api-version`，与该版本一起保存。没有任何命令行参数或 `ultikits.json` 字段可以设置它，UltiCloud 只从 JAR 中读取。请以整数形式声明：

```yaml
api-version: 700
```

服务器请求使用 `minApiLevel=700`，`/upm install` 和 `/upm update` 只接受从 700 到框架自身级别的整数声明。

脚手架写入所选版本线第一个正式版的级别，换算方式与框架一致，见[模块版本规范](/zh/guide/advanced/module-versioning#按-api-级别选择版本)中的表格。服务器上的框架级别低于模块声明的级别时，框架会拒绝加载该模块。

根目录 `plugin.yml` 没有声明整数 `api-version` 的 JAR 无法发布。CLI 4.0.0 会在发送请求之前报告其中多数情况。如果是服务器拒绝上传，该版本仍以已声明的文件处于待上传状态。见[因 API 级别被拒绝上传](#因-api-级别被拒绝上传)。

## 模块管理

### 列出模块

```bash
ultikits modules list
```

输出：

```
  myplugin — MyPlugin (1.0.0)
  anotherplugin — AnotherPlugin (无已发布版本 / no versions)
共 2 个模块 / 2 module(s)
```

### 模块详情

```bash
ultikits modules info myplugin
```

输出：

```
  名称 / Name:          MyPlugin
  标识符 / Identifier:  myplugin
  简介 / Summary:       插件简介
  分类 / Category:      Utilities (#1)
  最新版本 / Latest:    1.0.0
  下载 / Downloads:     42
  更新 / Updated:       2026-11-07T12:00:00.000Z
```

### 删除模块

```bash
ultikits modules delete myplugin
```

::: danger 模块会立即消失
模块会立即从目录和下载中消失。30 天内可用 `ultikits modules restore myplugin` 恢复（网页面板没有恢复功能），之后永久清除。
:::

CLI 会要求你再输入一次标识符。使用 `-y` 或没有终端时需加 `--confirm myplugin`。

### 其他模块命令

以下命令需要 manage 凭据（`ultikits login`，或轮换为管理作用域的开发者密钥）：

```bash
ultikits modules create --id myplugin --name MyPlugin   # 默认值取自 ultikits.json
ultikits modules update myplugin --short-description "新的简介"
ultikits modules restore myplugin
```

## 版本管理

### 列出版本

```bash
ultikits versions list myplugin
```

该命令从公开的云端目录列出所有已发布和已撤回的版本及其大小和发布时间；不含待上传版本，也不发送凭据。

要核对上传的文件，读取该版本的元数据，将返回的 `sha256` 与 `sizeBytes` 与保留的 JAR 比对：

```bash
curl --fail-with-body 'https://api.ultikits.com/v1/catalogue/modules/myplugin/versions/1.2.0'
```

### 撤回版本

```bash
ultikits versions withdraw myplugin 1.2.0
```

该命令撤回已发布版本，需要 manage 凭据。撤回不可恢复，不影响已下载的副本。目录服务要求新上传的版本高于该模块的所有现存版本，包括已撤回的版本。使用 `-y` 或没有终端时需加 `--confirm myplugin@1.2.0`。`versions delete` 是同一命令的旧名称。

## CI/CD — GitHub Actions {#ci-cd-github-actions}

推荐使用本地发布。如果项目需要通过 CI 发布，可以使用下面的可选方案，仅在维护者手动启动时运行。推送、合并或创建 GitHub Release 都不会触发它。在模块仓库中创建 `.github/workflows/publish.yml`：

```yaml
name: Publish to UltiCloud

on:
  workflow_dispatch:
    inputs:
      version:
        description: Module version, for example 1.2.0
        required: true
        type: string

permissions:
  contents: read

jobs:
  publish:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
        with:
          persist-credentials: false

      - name: Extract release notes
        env:
          MODULE_VERSION: ${{ inputs.version }}
        shell: bash
        run: |
          set -euo pipefail
          python3 - <<'PY'
          import os
          import re
          from pathlib import Path

          version = os.environ["MODULE_VERSION"]
          if not re.fullmatch(r"(?:0|[1-9][0-9]*)\.(?:0|[1-9][0-9]*)\.(?:0|[1-9][0-9]*)", version):
              raise SystemExit("Expected a release version such as 1.2.0")
          lines = Path("CHANGELOG.md").read_text(encoding="utf-8").splitlines()
          heading = re.compile(r"^##[ \t]+(?:\[v?([^\]]+)\]|v?([0-9]+\.[0-9]+\.[0-9]+))(?=[ \t]|$)")
          sections = []
          start = None
          fence = None
          for index, line in enumerate(lines):
              marker = re.match(r"^ {0,3}(`{3,}|~{3,})", line)
              if fence:
                  if re.fullmatch(r" {0,3}" + re.escape(fence[0]) + "{" + str(len(fence)) + r",}[ \t]*", line):
                      fence = None
                  continue
              if marker:
                  fence = marker.group(1)
                  continue
              if re.match(r"^##(?:[ \t]|$)", line):
                  if start is not None:
                      sections.append(lines[start:index])
                      start = None
                  match = heading.match(line)
                  if match and (match.group(1) or match.group(2)) == version:
                      start = index + 1
          if start is not None:
              sections.append(lines[start:])
          if len(sections) != 1:
              raise SystemExit("Expected exactly one CHANGELOG section for " + version)
          body = "\n".join(sections[0]).strip()
          if not body:
              raise SystemExit("The CHANGELOG section is empty")
          Path("release-notes.md").write_text(body + "\n", encoding="utf-8")
          PY

      - name: Set up JDK 25
        uses: actions/setup-java@v4
        with:
          java-version: '25'
          distribution: 'temurin'
          cache: maven

      - name: Set project version and verify
        env:
          MODULE_VERSION: ${{ inputs.version }}
        shell: bash
        run: |
          set -euo pipefail
          [[ "$MODULE_VERSION" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]
          mvn -B versions:set "-DnewVersion=$MODULE_VERSION" -DgenerateBackupPoms=false
          mvn -B clean verify

      - name: Retain the built JAR
        uses: actions/upload-artifact@v4
        with:
          name: module-${{ inputs.version }}
          path: target/MyPlugin-${{ inputs.version }}.jar
          if-no-files-found: error
          retention-days: 7

      - name: Set up Node.js
        uses: actions/setup-node@v4
        with:
          node-version: '20'

      - name: Install a pinned UltiKits CLI
        run: npm install -g @ultikits/cli@3.0.0 --ignore-scripts

      - name: Publish to UltiCloud
        env:
          ULTIKITS_TOKEN: ${{ secrets.ULTIKITS_TOKEN }}
          MODULE_VERSION: ${{ inputs.version }}
        shell: bash
        run: |
          set -euo pipefail
          ultikits publish "target/MyPlugin-${MODULE_VERSION}.jar" --yes \
            --module-version "$MODULE_VERSION" \
            --changelog "$(cat release-notes.md)"
```

提取器接受唯一的 `## [1.2.0]`、`## [v1.2.0]` 或 `## 1.2.0` 标题，后面可以带日期。它保留子标题和围栏代码，到下一个二级标题或文件末尾结束；版本无效、节缺失、重复或正文为空时，在构建和发布之前拒绝。检查所选 ref，确保发布说明描述的是准备构建的字节。

### 配置步骤

1. 添加工作流文件，把两处精确 JAR 路径中的 `MyPlugin` 改为自己构建产物的最终名称。不要用通配符，以免上传源码包或未打包依赖的 JAR。
2. 把开发者密钥（`ucd_…`）设置为仓库的 `ULTIKITS_TOKEN` Secret，不要写进工作流正文或手动输入参数。上传作用域的密钥无法创建不存在的模块，请先创建模块。
3. 保持 CLI 版本固定，检查版本变更后再更新这个固定值。

::: warning 推送即发布
不要加入 `push` 或合并触发器，否则合并版本号改动就会自动发布。把工作流输入直接插入 `run:` 也可能造成 shell 注入；应像示例一样通过环境变量传递，并对变量展开放置引号。
:::

### 发布新版本

1. 检查源码和该版本的 `CHANGELOG.md` 一节。
2. 打开 **Actions > Publish to UltiCloud > Run workflow**，选择准备发布的分支或标签。
3. 只输入模块版本。工作流会从检出的 `CHANGELOG.md` 读取该版本完整节的正文，不使用多行表单输入。
4. 明确启动工作流，然后核对上传的版本与文件。这个可选方案只构建一次并发布到 UltiCloud，不会创建 GitHub Release。如需在 GitHub 发布，从工作流运行页下载 `module-<版本>` 产物，解压出其中的 JAR 并附加该文件，不要重新构建。

## 常见问题

### "Not logged in" 错误

```
未登录：请运行 ultikits login，或设置环境变量 ULTIKITS_TOKEN。
```

运行 `ultikits login` 进行交互式验证，或设置 `ULTIKITS_TOKEN` 环境变量。CLI 1.x 写入的凭据文件会得到 `凭据文件是旧版格式，对新接口无效，请重新 ultikits login。`，请重新运行 `ultikits login`。

### "No JAR file specified and none found in ./target/"

CLI 默认在 `./target/` 中查找 `.jar` 文件。确保先构建项目：

```bash
mvn clean package -DskipTests
```

### 缺少必填字段

```
Missing required fields:
  - identifyString (use --id or ultikits.json)
```

使用 `ultikits init` 创建 `ultikits.json`，或通过 CLI 参数传入缺少的字段。

### 发布时凭据无效

`[invalid_credential]` 表示凭据错误或已过期，`[role_required]` 表示该账号还不是开发者。确认仓库上的 `ULTIKITS_TOKEN` Secret 设置正确：

```bash
gh secret list --repo YourOrg/YourPlugin
```

该 Secret 必须是开发者密钥（`ucd_…`）。`[key_scope_insufficient]` 表示模块不存在，而上传作用域的密钥无法创建它。

### "Multiple JARs in ./target/"

`target/` 中有多个可发布的 JAR 而未指定路径时，CLI 4.0.0 会报告此错误。请写明要发布的 JAR 路径，见[`target/` 中有多个 JAR](#several-jars-in-target)。

### 因 API 级别被拒绝上传

服务器拒绝上传时，`ultikits publish` 会报 `upload_api_level_missing` 或 `upload_jar_invalid`。

自 CLI 4.0.0 起，CLI 先检查根目录 `plugin.yml` 是否声明了 1 至 99999 的整数。未通过这项检查时，它不发送请求，也不会留下待上传版本：

```
Set an integer api-version from 1 to 99999 (1-5 decimal digits) in the root plugin.yml and rebuild the JAR. No request was sent.
```

服务器也会检查文件，例如级别是否受支持。如果服务器拒绝上传，CLI 4.0.0 会显示同样的两种代码和英文消息。CLI 3.x 显示：

```
JAR 里的 plugin.yml 需要整数 api-version：补上后重新构建再发布。 [upload_api_level_missing]
上传的文件不是有效的 ZIP/JAR：检查构建产物路径。 [upload_jar_invalid]
```

`upload_api_level_missing` 涵盖：根目录没有 `plugin.yml` 或 `api-version`、值为空、声明了两次，以及 `'1.19'` 这样不是整数的 Bukkit 风格值；消息不会指出具体是哪一种。`upload_jar_invalid` 表示文件不是可读的 ZIP/JAR（例如不完整的 JAR）。按[模块的 API 级别](#模块的-api-级别)声明级别并重新构建。被拒绝的版本仍以旧文件的校验和处于待上传状态：请在开发者中心删除该待上传版本后重新发布，或改用更高的版本号。
