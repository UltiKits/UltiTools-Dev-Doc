# Auto Register

This article will teach you how to use annotations to let UltiTools help you complete a series of tedious registration tasks.

## @UltiToolsModule

Add this annotation above the class that extends `UltiToolsPlugin`.

This annotation can only be used in the main class of the UltiTools module to simplify the annotation configuration.

This annotation includes automatic scanning and registration of commands, listeners and configuration files under this class package name.

::: tip eventListener, cmdExecutor and config on @UltiToolsModule take effect (as of v6.3.0)
UltiTools honours the `@AliasFor` settings in `@UltiToolsModule`. Set `eventListener`, `cmdExecutor` or `config` to `false` to disable that category of automatic registration.
:::

```java
import com.ultikits.ultitools.abstracts.UltiToolsPlugin;
import com.ultikits.ultitools.annotations.UltiToolsModule;
import lombok.Getter;
import com.ultikits.ultitools.annotations.Autowired;

@UltiToolsModule(
        // enable auto register listener
        eventListener = true,
        // enable auto register command executor
        cmdExecutor = true,
        // enable auto register config
        config = true,
        // scan package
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

## @EnableAutoRegister

::: info Connector constructor as of v6.3.0
The six-parameter constructor has been removed. Both connector examples below use the seven-parameter constructor and receive `resourceFolderPath` from their caller.
For a new standalone Bukkit plugin, prefer `UltiToolsAPI.connect(this)` in your own `JavaPlugin`; see the [External Plugin API](/guide/advanced/external-plugin-api).
:::

`@UltiToolsModule` contains `@EnableAutoRegister`. Use `@EnableAutoRegister` directly on a class extending `UltiToolsPlugin` if you do not use `@UltiToolsModule`. It does not control [automatic registration for a `JavaPlugin` using `connect`](./external-plugin-api#component-scanning).

As of v7.7.1, UltiTools logs one `ULTI-6000` warning at load time if a module's main class declares neither annotation, directly or through a composed annotation, and neither annotation is found on a superclass. The module still loads and scans for beans, but it does not register commands, listeners, or `@ConfigEntity` classes automatically.

To enable automatic registration, add `@UltiToolsModule` or `@EnableAutoRegister` to the main class. If the module intentionally registers components manually, add `@EnableAutoRegister(cmdExecutor = false, eventListener = false, config = false)` instead to keep automatic registration disabled and silence the warning. Rebuild the module JAR and restart the server.

Component scanning uses `@ComponentScan` and defaults to the main class’s package. Configuration and converter discovery combines explicit component packages with `scanPackage`. It falls back to the main package only when neither supplies a package. Setting only `scanPackage` therefore limits that discovery to the selected package without moving component scanning.

As of v7.8.0, `@EnableAutoRegister.scanPackage` is deprecated. Existing modules keep their scan scope. To scan the same packages for components, configuration entities and converters, use `@UltiToolsModule(scanBasePackages = {"com.example.main", "com.example.extra"})`. Include the main package explicitly if you still need it. Keep the existing declaration if only configuration entities and converters should use the extra package.

Add this annotation above the class that extends `UltiToolsPlugin`, UltiTools will automatically register according to your configuration when loading your module:

```java
@EnableAutoRegister(
    eventListener = true, // whether to register listener
    cmdExecutor = true,   // whether to register command executor
    config = true        // whether to register config
)
public class UltiToolsConnector extends UltiToolsPlugin {
    
    // If you need to connect to UltiTools-API, you need to override this constructor with parameters,
    // the other one without parameters is for module development.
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

## @ContextEntry

The connector constructor in this example is the same seven-parameter overload described under `@EnableAutoRegister`.

Add this annotation above the class that extends `UltiToolsPlugin`. The named class is constructed with its no-argument constructor and registered as a singleton under its simple name, and the main class is then autowired again. As of v6.3.0 this happens both when UltiTools loads your module as a standard JAR and on the `register(UltiToolsPlugin)` connector path described above; through v6.2.5 only the connector path read it. Standard modules should still prefer `@Service` or `@Bean`.

Keep `MyBean` out of [component scanning](./ioc-container). If you also annotate it with `@Service` in a scanned package, the container holds two separate instances.

```java
@ContextEntry(MyBean.class)
public class UltiToolsConnector extends UltiToolsPlugin {

    // If you need to connect to UltiTools-API, you need to override this constructor with parameters,
    // the other one without parameters is for module development.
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

## @CmdExecutor

A command executor class with this annotation is registered when automatic command scanning is enabled.

For details please see [Command Executor](/guide/essentials/cmd-executor)

## @EventListener 

Class that implements `Listener` with this annotation will be automatically registered when the listener is automatically scanned and registered.

For details please see [Event Listener](/guide/essentials/event-listener)
