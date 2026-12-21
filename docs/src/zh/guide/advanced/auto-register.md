# 自动注册

这篇文章将会教你如何使用注解让UltiTools帮你完成一系列的、繁琐的注册任务。

## @UltiToolsModule 注解

在继承了 `UltiToolsPlugin` 的类的上方添加这一注解。

此注解仅可用于UltiTools模块主类，用于简化注解配置。

此注解包含了自动扫描并注册此类包名下的命令，监听器和配置文件。

::: tip @UltiToolsModule 上的 eventListener、cmdExecutor 与 config 现在会生效（v6.3.0 起）
UltiTools 遵循 `@UltiToolsModule` 中的 `@AliasFor` 设置。将 `eventListener`、`cmdExecutor` 或 `config` 设为 `false`，即可关闭对应的自动注册。
:::

```java
import com.ultikits.ultitools.abstracts.UltiToolsPlugin;
import com.ultikits.ultitools.annotations.UltiToolsModule;
import lombok.Getter;
import com.ultikits.ultitools.annotations.Autowired;

@UltiToolsModule(
        // 是否扫描并注册监听器
        eventListener = true,
        // 是否扫描并注册命令
        cmdExecutor = true,
        // 是否扫描并注册配置文件
        config = true,
        // 扫描包名
        scanBasePackages = {"com.test.plugin"}
)
public class PluginMain extends UltiToolsPlugin {
    
    @Getter
    private static PluginMain pluginMain;

    public PluginMain() {
        super();
        pluginMain = this;
    }

    @Override
    public boolean registerSelf() {
        return true;
    }
    
    ...
}
```

## @EnableAutoRegister 注解

::: info 自 v6.3.0 起的连接器构造器
六参数构造器已移除。下面两个连接器示例使用七参数构造器，由调用方传入 `resourceFolderPath`。
新的独立 Bukkit 插件优先在自己的 `JavaPlugin` 中调用 `UltiToolsAPI.connect(this)`，见[外部插件 API](/zh/guide/advanced/external-plugin-api)。
:::

`@UltiToolsModule` 包含 `@EnableAutoRegister`。如果不使用 `@UltiToolsModule`，可以直接在 `UltiToolsPlugin` 的子类上添加 `@EnableAutoRegister`。它不控制[通过 `connect` 连接的 `JavaPlugin` 的自动注册](./external-plugin-api#组件扫描)。

自 v7.7.1 起，如果模块主类及其父类都没有直接或通过组合注解声明这两个注解中的任意一个，UltiTools 会在模块加载时记录一条 `ULTI-6000` 警告。模块仍然加载并扫描 Bean，但不会自动注册命令、监听器或标有 `@ConfigEntity` 的类。

要启用自动注册，在主类上添加 `@UltiToolsModule` 或 `@EnableAutoRegister`。如果模块有意手动注册，则添加 `@EnableAutoRegister(cmdExecutor = false, eventListener = false, config = false)`，保持自动注册关闭且不再出现该警告。修改后重新构建模块 JAR 并重启服务器。

组件扫描使用 `@ComponentScan`，默认扫描主类所在包。配置实体和转换器的扫描范围合并显式指定的组件包与 `scanPackage`，仅在两者都未指定包时才回退到主类所在包。因此只设置 `scanPackage` 时，配置实体和转换器仅在指定包内查找，组件扫描范围保持不变。

自 v7.8.0 起，`@EnableAutoRegister.scanPackage` 已弃用，已有模块的扫描范围保持不变。如果组件、配置实体和转换器都要扫描同一组包，请使用 `@UltiToolsModule(scanBasePackages = {"com.example.main", "com.example.extra"})`。如果仍需扫描主类所在包，请显式列出它。如果只有配置实体和转换器需要扫描额外的包，请保留原声明。

在继承了 `UltiToolsPlugin` 的类的上方添加这一注解，UltiTools 在加载你的模块时会根据你的配置进行自动注册：

```java
@EnableAutoRegister(
    eventListener = true, //是否注册监器
    cmdExecutor = true,   //是否注册执行器
    config = true        //是否注册配置文件类
)
public class UltiToolsConnector extends UltiToolsPlugin {

    // 如果需要连接到UltiTools-API，则需要重写这个有参数的构造函数，另一个无参数的是给模块开发使用的。
    // 在这里请不要主动使用无参数的构造函数
    public UltiToolsConnector(String pluginName, String version, List<String> authors, List<String> loadAfter, int minUltiToolsVersion, String mainClass, String resourceFolderPath) {
        super(pluginName, version, authors, loadAfter, minUltiToolsVersion, mainClass, resourceFolderPath);
    }

    @Override
    public boolean registerSelf() throws IOException {
        return true;
    }

    ...
}
```

## @ContextEntry 注解

本示例中的连接器构造器与 `@EnableAutoRegister` 一节所述是同一个七参数重载。

在继承了 `UltiToolsPlugin` 的类的上方添加这一注解。注解指定的类会用无参构造器创建，以类的简单名注册为单例，随后主类会再执行一次自动装配。自 v6.3.0 起，UltiTools 以标准 JAR 方式加载模块时与上方所述的 `register(UltiToolsPlugin)` 连接器路径下都会这样处理；到 v6.2.5 为止只有连接器路径读取它。标准模块仍建议使用 `@Service` 或 `@Bean` 注册 Bean。

请将 `MyBean` 排除在[组件扫描](./ioc-container)之外。如果还在扫描包内给它加上 `@Service`，容器中会出现两个独立实例。

```java
@ContextEntry(MyBean.class)
public class UltiToolsConnector extends UltiToolsPlugin {

    // 如果需要连接到UltiTools-API，则需要重写这个有参数的构造函数，另一个无参数的是给模块开发使用的。
    // 在这里请不要主动使用无参数的构造函数
    public UltiToolsConnector(String pluginName, String version, List<String> authors, List<String> loadAfter, int minUltiToolsVersion, String mainClass, String resourceFolderPath) {
        super(pluginName, version, authors, loadAfter, minUltiToolsVersion, mainClass, resourceFolderPath);
    }

    @Override
    public boolean registerSelf() throws IOException {
        return true;
    }
    
    ...
}
```

## @CmdExecutor 注解
带有此注解的命令执行器类，在启用自动扫描注册命令时会被注册

详情参见 [命令执行器](/zh/guide/essentials/cmd-executor)

## @EventListener 注解

带有此注解的实现 `Listener` 的类在自动扫描注册监听器启用的情况下被自动注册

详情参见 [事件监听器](/zh/guide/essentials/event-listener)
