# IOC 容器

本页介绍 UltiTools-API 7.x 的 IoC（控制反转）。容器负责创建对象并注入依赖，由容器管理的对象称为 Bean。变更概览见 [7.0.0 发布说明](../release-notes/7.0.0)。

自 v7.0.0 起，模块容器在插件启用阶段组装，而不是在[引导阶段](./startup-phases)组装。引导钩子不能查找 IoC 服务。

## 模块容器

每个模块和已连接的外部插件都有独立的容器。父容器是框架的共享容器。查找单个 Bean 时，只有当前容器没有匹配项才查父容器；当前容器存在歧义时直接报错。仅在一个子容器中注册的 Bean 对其他同级容器不可见。要把 Bean 提供给其他模块或插件，见[共享服务](./sharing-services)。

自 v7.0.0 起，按接口 `com.ultikits.ultitools.services.NotificationService` 注入通知服务，或调用 `getBean(NotificationService.class)` 获取。旧的名称别名已移除。框架在首次按类型查找时创建并缓存该服务。

自 v7.10.0 起，`CloudPlayerLinks` 和 `SensitiveCommandRegistry`（均位于 `com.ultikits.ultitools.websocket`）也在共享容器中，模块和已连接的外部插件都可以注入。它们与 `UltiTools.getInstance()` 返回的是同一对象。通过构造器接收它们的类可以在不运行框架的情况下做单元测试。

自 v7.2.0 起，按类型注入 Bukkit 的 `CommandExecutor`、`TabExecutor` 和 `TabCompleter` 时，只查找模块自己容器中的匹配组件，不通过父容器取框架的插件实例。未找到时，可选依赖保持缺失，必需依赖注入失败。要取得正在运行的模块实例，请注入模块主类。

## Bean注册

### Bean 注册表

自 v7.6.0 起，`com.ultikits.ultitools.context.BeanRegistry` 是手动注册和查找的公开接口。模块可在 `registerSelf()` 执行时或之后调用 `getBeanRegistry()`，只在模块已加载期间使用注册表。

外部插件在 `UltiToolsAPI.connect(this)` 成功后调用 `UltiToolsAPI.getBeanRegistry(this)`，只能在断开开始前使用注册表。断开期间或断开后不要使用之前保存的引用，重连后请重新获取注册表。自 v7.7.0 起，连接或断开进行中调用此方法会抛出 `IllegalStateException`，并指出当前阶段。插件未连接时调用也会抛出此异常。

模块作者使用的 `UltiToolsPlugin#getContext()` 自 v7.6.0 起已弃用并标记为待移除（`forRemoval = true`），目前签名不变。外部插件使用上一段的公开注册表入口；`connect()` 不返回该连接的适配器。`BeanRegistry` 没有与 `containsBean` 或 `getBeanNamesForType` 等价的公开方法。请将受支持的注册和查找迁移到 `BeanRegistry`，避免依赖这些容器方法。

### 自动扫描

自 v7.7.2 起，在每个模块或已连接的外部插件中，不同的扫描组件必须使用不同的 Bean 名称。名称冲突会导致模块启动或插件连接失败。请显式指定 `@Service` 或 `@Component` 的名称，并更新按名称注入的位置。重复发现同一个类和通过编程方式显式替换 Bean 仍然可以使用。

UltiTools 默认扫描模块主类所在的包及其子包。可用 `@UltiToolsModule(scanBasePackages = {"com.example.module"})` 指定扫描包，也可以通过 `scanBasePackageClasses` 指定标记类所在的包。框架也支持 `@ComponentScan`。

`@Component`、`@Service`、`@EventListener` 和 `@Configuration` 位于 `com.ultikits.ultitools.annotations`，`@CmdExecutor` 位于 `com.ultikits.ultitools.annotations.command`。扫描也识别通过 `@Component` 组合的注解。`@Component` 和 `@Service` 的 `String value` 指定 Bean 名，默认是 `""`，此时使用类的简单名并将首字母转为小写。`@Service` 还提供 `int priority`，默认为 `0`。

自 v7.0.0 起，扫描到的命令执行器通过 Paper 注册为 Brigadier 命令树。发现 Bean、注册命令或监听器，以及 AOP 拦截是不同的步骤。

自 v7.2.0 起，每个模块或连接的外部插件只扫描自己的 JAR 或编译输出目录。JAR 不需要包目录条目。不同 JAR 可以使用相同或互相嵌套的扫描包，不会发现对方的组件。如果类加载器从其他位置解析出同名类，扫描器会记录日志并跳过该类。共用类加载器的模块应使用不同的类全名。

如果 `scanBasePackages` 或 `@ComponentScan` 指定的包在扫描来源中没有类，框架会输出一条包含插件名和包名的 `WARNING`，该包不会发现任何组件。框架不会搜索其他类路径根目录，配置类上的 `@ComponentScan` 也遵守此规则。扫描不会跟随编译输出目录内指向包目录的符号链接。如果两个插件共用一个编译输出目录，扫描包不要重叠：`com.example` 包含 `com.example.extra`，扫描器无法区分同一目录内的类分别属于哪个插件。

v7.2.0 之前各版本的打包要求见 [7.1.0 的已知限制](../release-notes/7.1.0#已知限制)。

发现类或创建 Bean 时可能跳过某个类。对应的警告取决于跳过发生的阶段：

- 组件扫描的警告默认以 `[ULTI-6017]` 开头。如果底层原因带有错误码，则使用该错误码，例如 `[ULTI-6019]`。
- 配置扫描会输出不带错误码的 `could not load scanned class` 警告。
- 创建 Bean 时会输出带错误码的 `Skipping bean` 警告。如果缺少服务器类，可能先输出一条含 `was skipped because server class` 且不带错误码的警告。

插件日志以 `SEVERE` 输出以下汇总（控制台显示为 `ERROR`，面板日志流显示为 `error`）。中英文环境均输出英文原文。

扫描对象可以是 `Module 'Shop'`、已连接外部插件 `Plugin 'Shop'` 或包 `Package 'com.example'`。

```text
[ULTI-6017] What happened: Module 'Shop' skipped 1 class(es) that failed to load or initialize during startup and continued loading without them: <classes>.
How to fix: Correct the named classes' packaging or names, supply missing runtime dependencies, rebuild against the running API, or update UltiTools-API if the JAR was built for a newer version; then restart to scan the corrected JAR.
Where to read: META-INF/ultitools-docs/errors/ULTI-6017.md in the UltiTools-API JAR
```

自 v7.10.1 起，与已安装框架不匹配的类会标为 `not compatible with the installed UltiTools-API version`，后面注明缺少的类或成员。消息还会分别说明 JAR 为较新或较旧版本构建时的处理办法。更早的版本在两种情况下都写 `built against an older UltiTools-API version`。

自 v7.0.0 起，旧的类名过滤审计及其启动汇总已移除，但上述跳过诊断仍保留。被跳过的类不会由该次扫描注册。

### 上下文连接器

仅适用于模块。`@ContextEntry(Connector.class)` 在容器初次刷新后，通过无参构造器另行创建连接器，以类的简单名注册，再对模块实例执行一次注入。它不复用扫描所得的 Bean。不要把该连接器同时作为扫描组件注册，以免创建第二个实例。

### 手动注册

在模块中，先获取注册接口，再按对象的创建方选择注册方法：

```java
BeanRegistry registry = getBeanRegistry();
registry.registerType(MyApi.class, existingInstance);
registry.registerSingleton("myHelper", new MyHelper());
registry.registerBean(MyService.class);
```

外部插件在 `onEnable()` 中获取自己的注册接口，然后调用相同的注册方法：

```java
UltiToolsAPI.connect(this);
BeanRegistry registry = UltiToolsAPI.getBeanRegistry(this);
```

- `registerType(Class, instance)` 将现有实例绑定到指定类型，不注入字段，也不执行生命周期钩子。
- `registerSingleton(name, instance)` 在容器首次组装该实例时注入字段并执行 `@PostConstruct`。它不能给已有对象补建 AOP 代理，因此组装时会拒绝需要 `@Transactional` 或 `@ExceptionCatch` 拦截却未代理的实例。
- `registerBean(Class, Object...)` 和组件扫描一样注册 Bean 定义，由容器构造实例。需要由容器创建代理时，使用这两种方式。要在依赖方首次使用前注册；`registerSelf()` 执行时，容器已完成初次组装。

扫描所得和通过 `registerBean` 注册的 Bean 定义默认是单例，同一容器内的查找会复用实例。`BeanRegistry` 不支持配置原型作用域（每次查找都创建新实例）。

自 v7.7.1 起，将单例的最后一个注册名称改绑到另一实例时，容器会移除旧实例在本容器中的全部类型绑定。如果仍有其他名称指向旧实例，则保留其类型绑定。

`registerSingleton` 一直在调用线程上同步执行 Bean 后置处理器和 `@PostConstruct`。自 v7.6.0 起，每个容器串行创建新单例并执行回调，期间不持有保护已发布绑定的锁。模块和外部插件的注册表都遵循此规则。初始化期间，其他线程仍可查找已发布的 Bean。初始化成功后，其他线程才能查到新的绑定。

容器按定义创建单例时，如果另一线程查找该单例，会等到创建完成。v7.5 的查找可能提前拿到尚未初始化完成的实例。

框架不会把回调切换到 Paper 主线程。需要在主线程上执行的操作应由你自行调度。不要在创建回调中同步等待另一个线程在同一容器中创建尚未发布的单例，用 `registerSingleton` 注册新实例也属于创建。即使两个线程需要的不是同一个 Bean，也可能互相等待。查找已发布的 Bean 不需要等待创建。

自 v7.6.0 起，容器正在关闭时，如果查找需要创建单例，或者尝试注册新实例，会抛出 `ContainerException`。在 `@PreDestroy` 中发起这些操作也一样。如果容器在发布前关闭，本次注册失败，不会在关闭后发布该实例。

## 依赖获取

### 自动注入

容器创建组件时，可通过构造器接收必需依赖。没有显式构造参数时，容器先尝试无参构造器；只有不存在无参构造器时，才选择参数最多的构造器，并按类型解析参数。需要明确使用构造器注入时，只声明一个构造器。

```java
@Service
public class MyService {
    private final MyBean dependency;

    public MyService(MyBean dependency) {
        this.dependency = dependency;
    }
}
```

字段注入使用 `com.ultikits.ultitools.annotations.Autowired`。容器在构造后按类型注入字段，也会处理继承的字段。`required` 默认是 `true`；设为 `false` 时，找不到 Bean 就保留字段原值。查找出现歧义或供应器抛出异常时，异常仍会传播。该注解不用于选择构造器，也不会触发方法注入。

自 v7.5.0 起，组件扫描期间注册 Bean 时，每个标有 `@Autowired` 的方法或构造器都会产生一条 `WARNING`，标明类、成员和所属模块或已连接的外部插件。告警不改变构造器选择或字段注入。容器自动选择构造器时，有无参构造器就用无参构造器，否则使用参数最多的构造器。要使用字段注入，把 `@Autowired` 移到字段上；要使用构造器注入，移除注解，并只保留要用的有参构造器。

自 v7.6.0 起，`@Bean` 工厂方法返回的实例不产生构造器告警，因为实例由工厂提供。工厂返回的测试替身，以及在进程内测试中被测试替身替换的组件，也不产生构造器告警。方法上的注解仍会产生告警。

单例缓存可以在字段注入完成前，将已构造的实例提供给正在创建它的线程。自 v7.6.0 起，其他线程无法通过查找拿到这个早期引用。创建串行后，如果字段注入循环可以解析，并发首次查找也会取得同一批单例。通过循环引用使用依赖时，不要假定依赖已完成初始化。

容器逐个发布 Bean，不等整个循环初始化完成。如果字段注入循环中创建 A 需要先创建 B，B 可以在 A 仍在初始化时完成初始化并发布。其他线程可在 A 的 `@PostConstruct` 结束前查到 B。使用 B 时，不要假定 A 已就绪。

缓存无法解决没有实例可供提前引用的构造器或供应器循环、原型循环，或两个已有对象分别调用 `registerSingleton` 时形成的循环。

自 v7.10.0 起，模块和已连接的外部插件都可以注入 `java.time.Clock`。它是使用服务器时区的系统时钟，进程内测试可以[随 tick 推进它](./testing#clock)。自己的容器中有 `Clock` Bean 时优先使用该 Bean。

### Bean 实例化扩展

自 v7.5.0 起，模块和已连接的外部插件可以用 `com.ultikits.ultitools.context.BeanInstantiationExtension` 提供已有实例，或排除不应参与选择的构造器。扩展适用于容器创建的 Bean，不适用于模块或插件入口、`@Configuration`、`@ConfigEntity`、`@ContextEntry` 或 `@Bean` 工厂方法。

用带公共无参构造器的公共类实现此接口。在模块 JAR 中，或在调用 `UltiToolsAPI.connect(this)` 的外部插件 JAR 中，添加 `META-INF/services/com.ultikits.ultitools.context.BeanInstantiationExtension`。每行写一个实现类的全限定名，下面示例对应 `example.plugin.ExistingClockProvider`。

在 `@UltiToolsTest` 进程内测试中，将声明放在包含模块或插件入口类的编译输出目录中，相对路径与 JAR 中相同。发现时只读取正在注册的宿主自己的声明，不读取类路径上的其他声明。发现失败只记录告警并忽略。未提供实现的宿主保持默认行为；框架自己的容器不发现扩展。

```java
package example.plugin;

import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.context.BeanInstantiationExtension;

public final class ExistingClockProvider implements BeanInstantiationExtension {
    @Override
    public Object existingInstance(Class<?> declaredType) {
        return declaredType == Clock.class ? Clock.INSTANCE : null;
    }

    @Service
    public static final class Clock {
        public static final Clock INSTANCE = new Clock();

        private Clock() {}
    }
}
```

`existingInstance` 的首个非空结果必须能赋给 Bean 的声明类型。容器直接使用该实例，不另行构造；对新 Bean 仍执行字段注入和生命周期回调。容器不会为实现提供的实例创建 AOP 代理，因此 `@Transactional`、`@ExceptionCatch` 等注解不会对原本没有代理的实例执行通知（advice）。

自 v7.7.2 起，对于容器构造的 Bean，如果 `@Transactional` 或 `@ExceptionCatch` 只写在接口方法上，解析器会在首次解析时发出警告，通常是在启动时或首次使用惰性 Bean 时。若需要拦截，请把注解写在实现方法上；必要时重写接口的默认方法。通过 `registerSingleton` 提供的现成实例（包括 `@Bean` 工厂方法的返回值）不经过此检查。

并发解析 Bean 类之前，先完成 AOP 通知器（advisor）和不可用注解的注册。v7.7.2 补充说明了这条规则，行为不变。

自 v7.7.0 起，如果扩展提供了带 AOP 注解、尚未代理的新实例，容器会按 Bean 名称记录一次警告，但仍会使用该实例。如果没有扩展提供实例，容器自行构造 Bean，且仅在有匹配的 AOP 通知器时创建代理。要把构造交给容器，请让 `existingInstance` 返回 `null`；如需限制构造器的选择，可使用 `constructorCandidates`。

自 v7.5.0 起，如果提供的对象已经是本容器或上级容器管理的单例，新的单例名称只是所属容器发布的实例的别名。注册别名不会再次执行生命周期回调。

自 v7.6.0 起，为原型 Bean 提供实例时，每次创建都应返回新对象，也可以返回 `null` 交给容器构造。在同一个容器中重复提供曾作为原型返回的对象时，创建会失败，不会再次执行字段注入或 `@PostConstruct`。

没有实现返回实例时，`constructorCandidates` 接收 Bean 声明类型、实际要实例化的类（可能是 AOP 子类）和剩余构造器。实现只能返回列表的非空子集。返回 `null`、空列表或输入中没有的构造器时，Bean 创建失败，错误会标明实现类与 Bean。容器保留原候选顺序与选择规则：无参优先，否则按参数最多选择。实现不能重排候选项或改变注入规则。

`existingInstance` 或 `constructorCandidates` 抛出异常时，对应的 Bean 创建失败。只有在发现实现时，才会记录告警并忽略失败。

这两个回调都在创建 Bean 的线程上同步执行。调用线程可能是启动期间组装 Bean 的线程，也可能是触发延迟创建的线程，不一定是 Paper 主线程。自 v7.6.0 起，同一容器中创建单例的回调串行执行。创建原型 Bean 或在不同容器中创建 Bean 时，仍可能并发调用扩展。请保护回调之间共享的可变状态。

模块共用一个类加载器。如果多个模块声明同名的扩展实现类，各模块都会启用扩展，但都使用包含该类、按文件名排序最靠前的模块 JAR 中的那一份，与模块初始化顺序无关。即使各模块打包的适配库版本不同，也使用同一份实现。建议各模块使用同一个适配库版本，或在打包时重定位它的包名。已连接的外部插件使用自己的插件类加载器解析实现，不受此限制。

### 手动获取

用 `registry.getBean(MyBean.class)` 按类型获取，或用 `registry.getBean("myBean", MyBean.class)` 按名称获取并校验类型。只按名称获取、不校验类型时，用 `registry.getBean("myBean")`。未找到 Bean 或具名 Bean 未通过类型校验时，返回 `null`。

如果通过 `registerSingleton` 用不同名称注册同一具体类的两个不同实例，按该具体类查找会返回最后注册的实例，按名称仍可分别获取两个实例。如果按类型查找进入可赋值候选的选择步骤，且最高优先级相同，仍会抛出异常。

### 模块主类

容器提供正在运行的模块实例，不会创建副本。

#### 通过自动注入获取模块主类

托管的服务、命令执行器和监听器遵循同样的注入规则。例如：

```java
@Autowired
private MyPlugin plugin;
```

#### 手动获取

如果已取得模块的 `BeanRegistry`，可在容器组装后调用 `registry.getBean(MyPlugin.class)`。否则，将正在运行的模块实例传给容器外的代码，而不是另建实例。

## Bean 生命周期钩子 <Badge type="tip" text="v6.2.0+" />

用 `@PostConstruct` 在字段注入完成后初始化托管 Bean，用 `@PreDestroy` 在容器关闭时释放资源。两个注解都位于 `com.ultikits.ultitools.annotations`。将钩子声明为无参 `void` 方法，可以声明受检异常。

### @PostConstruct

初始化在 Bean 组装时执行，而不是每次查找都执行。`@PostConstruct` 抛出异常会导致本次组装失败。

自 v7.7.1 起，如果 `@PostConstruct` 内查找 Bean 时遇到容器正在关闭，并因此拒绝创建 Bean，框架会以 `INFO` 记录，即使查找发生在另一个容器。

::: info 自 v7.4.0 起的单例别名
同一容器再次注册已托管的实例时，只会给该对象绑定另一个名称；`@Bean` 方法返回该对象时也是如此。注册别名不会改变已有的类型绑定，也不会重新运行 Bean 后置处理器、字段注入或 `@PostConstruct`。
:::

首次解析该名称绑定的 `getBean(name)` 会调用单例 supplier。自 v7.4.0 起，此次查找发布新实例时，容器会将其纳入管理。把已托管的实例传给 `registerSingleton` 只会添加别名。自 v7.6.0 起，若该内部 supplier 返回的是上级容器托管的单例，新名称只是上级容器已发布实例的别名，子容器关闭时不会销毁该实例。要替换按确切类型的绑定，请使用 `registerType`。

自 v7.5.0 起，在同一容器中并发调用 `registerSingleton` 注册同一个新对象时，只要首次组装成功，就不会重复组装。如果 Bean 后置处理器替换了单例，注册原对象或替换实例都会给已发布的替换实例添加别名。这适用于模块容器和 `UltiToolsAPI.connect` 创建的外部插件容器，`@Bean` 方法返回原对象时也适用。

<<< @/../examples/src/main/java/com/ultikits/docs/ioc/DatabaseConnection.java

### @PreDestroy

容器关闭时，每个托管的单例实例只销毁一次，即使它有多个别名。容器记录 `@PreDestroy` 抛出的异常并继续清理。

自 v7.5.0 起，卸载模块或断开外部插件时，会移除该子容器中的别名，但不会销毁上级容器管理的单例。该单例的所属容器在关闭时执行一次 `@PreDestroy`。

::: info 自 v7.3.0 起的销毁顺序
在同一容器中，`@PreDestroy` 按单例实例完成初始化并可供查找的顺序逆序执行。注册别名不会改变该实例的销毁顺序。
:::

<<< @/../examples/src/main/java/com/ultikits/docs/ioc/ResourceManager.java

## 工厂方法 Bean <Badge type="tip" text="v6.2.0+" />

用 `@Configuration` 和 `@Bean` 注册第三方对象或需要多步初始化的对象。两个注解都位于 `com.ultikits.ultitools.annotations`。

<<< @/../examples/src/main/java/com/ultikits/docs/ioc/HttpClientConfiguration.java

扫描器先发现组件定义，再调用工厂方法。配置类应有可访问的无参构造器；`@Bean` 方法也不能带参数。返回的对象注册为单例；类型查找依据保存的对象的实际类型，而不只看工厂方法的签名。不要依赖各个 `@Bean` 方法的执行顺序，在一个工厂产物中注入另一个。

默认使用方法名作为 Bean 名。`@Bean(name = {"client", "httpClient"})` 将 `client` 用作注册名，`httpClient` 是同一实例的别名。`value` 是 `name` 的别名；同时设置时，两个数组必须一致。

自 v7.9.0 起，同一模块或已连接的外部插件中，两个 `@Bean` 方法的主名称相同时，框架会以 `ULTI-2004` 拒绝，与扫描到同名组件时一致。模块不会启动，外部插件调用 `UltiToolsAPI.connect(this)` 会抛出异常。报错会列出 Bean 名和两个方法。该模块或插件已注册的 Bean 会被销毁，其他模块照常加载。两个工厂方法都会在拒绝前执行，第二个方法返回的对象不会被销毁，因此不要在重名的工厂方法中打开资源。v7.8.0 只发出警告，并以后注册的对象为准。

请删除不用的方法。如果两个都要保留，请分别设置不同的主名称，并更新按名称查找的代码。若两者匹配同一类型，请给首选实现设置更高的 `@Service(priority = ...)`，或按名称查找，否则按类型注入可能出现歧义。

别名与另一个方法的名称相同不算重名。抛出异常或返回 `null` 的工厂方法、被测试替身取代的工厂方法，以及编译器为泛型或协变返回类型生成的桥接方法，也不算重名。如果扫描到的多个配置类共用同一个继承来的 `@Bean` 方法，框架与 v7.8.0 一样只发出警告，并以后注册的对象为准。

自 v7.5.0 起，如果模块或通过 `UltiToolsAPI.connect(this)` 连接的外部插件在 `@Bean` 方法中返回一个注入进来的上级容器单例，当前容器只添加本地名称。这些名称指向上级容器实际发布的实例；如果原对象已被替换，则指向替换后的实例。子容器不再执行 Bean 后置处理器、字段注入或 `@PostConstruct`。如果 Bean 需要由子容器管理生命周期，请返回新实例。

与 v7.4 相比，子容器的资源注册视图（`getSingletonValues()`）不再包含只通过本地别名引用的上级容器单例，因此子容器不会通过该视图为这些实例注册 `@Scheduled` 任务、`@PlayerCache` 缓存或 `@ModuleEventHandler` 处理器，也不会校验它们的配置绑定；卸载模块时也不再为这类根容器服务调用 `unregisterBean`。

## 插件实例注入 <Badge type="tip" text="v6.2.0+" />

框架将每个模块的 `UltiToolsPlugin` 实例注册到该模块的容器。

已连接的外部插件可以注入自己的主类、`JavaPlugin` 或 `Plugin`。下方的 `UltiToolsPlugin` 示例仅适用于模块。

### 为什么使用此模式

优先注入模块实例，而不是调用静态 `getInstance()`。这样依赖关系是显式的，测试也可以提供自己的实例。

### 构造函数注入示例

<<< @/../examples/src/main/java/com/ultikits/docs/ioc/PlayerDataService.java

### 工作原理

扫描前，框架先将实例绑定到 `UltiToolsPlugin.class`。扫描后，再以具体类的简单名注册为单例。完成该项注册后，普通 Bean 可以注入基类或具体类型。在扫描期间初始化的工厂或 Bean 能依赖已建立的基类绑定，不能依赖稍后才建立的具体类型注册。

## 服务优先级

按类型查找单个 Bean（`getBean(Class)`、字段注入和自动构造器注入）在模块容器中采用以下顺序：

1. 精确类型绑定，包括为该类型注册的供应器。
2. 与请求类型相同的类所对应的 Bean 定义，或者请求类型在自身 `@Component` 或 `@Service` 中显式命名、且类型可赋值的定义。恰好与接口默认生成的名称相同不算匹配。
3. 可赋值候选中 `@Service(priority = ...)` 最高的 Bean。默认优先级是 `0`；最高的两个候选并列时，查找会因歧义而报错。仅在本地没有匹配项时才查父容器。

例如，即使 `PreferredProcessor extends BaseProcessor` 的优先级为 `10`，`getBean(BaseProcessor.class)` 仍会先返回精确匹配的 `BaseProcessor` Bean。要在同一接口的实现中作选择，可设置优先级，或显式绑定接口。

扫描到下列实现且没有显式绑定 `PaymentProcessor` 时，注入选择 `PayPalProcessor`。

```java
@Service(priority = 10)
class PayPalProcessor implements PaymentProcessor { /* ... */ }

@Service(priority = 5)
class StripeProcessor implements PaymentProcessor { /* ... */ }

@Service
class DirectBankProcessor implements PaymentProcessor { /* ... */ }
```

```java
@Autowired
private PaymentProcessor processor;

List<PaymentProcessor> processors = registry.getOrderedBeansOfType(PaymentProcessor.class);
```

两种集合查找都只查当前容器的具名 Bean，不包含仅通过 `registerType` 建立的类型绑定和父容器中的 Bean。`getOrderedBeansOfType()` 按 `@Service` 优先级降序返回实例，不保证同优先级实例的顺序。同一实例有多个名称时，列表只包含该实例一次。`getBeansOfType()` 返回无序映射，每个匹配的名称（包括别名）各有一项。

## 条件注册 <Badge type="tip" text="v6.2.0+" />

用 `@ConditionalOnConfig` 根据模块或已连接外部插件的 YAML 设置决定扫描器是否注册组件。自 v7.10.0 起，需要[其他服务器插件](./conditional-registration#依赖其他插件)的组件可以使用 `@ConditionalOnPlugin`。

<<< @/../examples/src/main/java/com/ultikits/docs/ioc/EconomyService.java

`/ul reload` 会报告条件结果的变化，但不会改变已注册的组件集合。详见[条件注册](./conditional-registration)。
