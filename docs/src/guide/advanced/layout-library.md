# Publishing a Component Library

<Badge type="info" text="7.15+" /> You can put your own components for [component pages](./layout-pages) into a library, and let other modules and [external plugins](./external-plugin-api) use them. This page explains what goes into the library, how others get it, and how they add it to their project.

These classes are still experimental, and later 7.x versions may change them. Compile and test your library again with each new version of UltiTools.

## What a library can contain

| Content | When it fits |
|---|---|
| [`UiComponent`](./layout-custom#a-star-rating-from-scratch) | The look is fixed, and users only pass data |
| [`PartComponent`](#parts) | Users also change colours, content or positions |
| [`Theme`](#theme) | One look for a whole page |

In the `pom.xml` of the library, give `UltiTools-API` and `paper-api` `<scope>provided</scope>`, and do not package them.

## Components that others can change {#parts}

First list the parts of the component in an enum. `Offer` is the data that users can see when they change a style:

<<< @/../examples/src/main/java/com/ultikits/docs/widgets/PriceTagPart.java#parts

Then write the component with `PartComponent`. This one is a price tag, which players can click when they have enough coins:

<<< @/../examples/src/main/java/com/ultikits/docs/widgets/PriceTag.java#component

`packed` is the look on a component page, and `plain` is the look in a plain dialog. You need both. Players without the resource pack see only `plain`, so put the action there as well.

Users can change every part that you draw with `parts.part(...)`, with `style` and `render`. For other changes, declare them first, and then call the matching method in `packed`:

| Declaration | What users can call | What you call |
|---|---|---|
| `arrangeable()` | `layout`, to move the parts | `parts.arrange(...)` |
| `repeated()` | `items`, to arrange repeated items | `parts.arrangeItems(...)` |
| `targets()` | `key` and `hint`, for the key and the tooltip | `parts.target(...)`, in `plain` too |

Without the declaration, these methods throw an exception when a user calls them.

Users write the same code as for the built-in components:

<<< @/../examples/src/main/java/com/ultikits/docs/widgets/SwordShop.java#use

## A complete theme {#theme}

One theme can change the built-in components and your own:

<<< @/../examples/src/main/java/com/ultikits/docs/widgets/WidgetThemes.java#theme

Users pass it to `theme(...)` of the page. They can also change it further with `toBuilder()`.

## Choosing how to distribute it {#distribution}

| Way | Who can use it | What the server owner installs | Library version |
|---|---|---|---|
| [Inside the user's JAR](#shade) (recommended) | Modules and external plugins | Nothing extra | Each user has its own |
| [A separate module](#module) | Only modules | The library module | One for the whole server |
| [A separate Paper plugin](#plugin) | Modules and external plugins | The library plugin | One for the whole server |

Choose the first way for a small library. The other two fit a library that must be updated in one place. Each update then affects every user, so you cannot freely remove or change public methods. See [binary compatibility](./binary-compatibility).

## Inside the user's JAR {#shade}

The library is an ordinary JAR, without a main class and without a `plugin.yml`. First install it on your computer with `mvn install`, or publish it to a Maven repository that the users can reach. Otherwise their build cannot find it.

Users write this in their own `pom.xml`, with their own name in place of `shop`:

```xml
<dependencies>
    <dependency>
        <groupId>com.example</groupId>
        <artifactId>widgets</artifactId>
        <version>1.0.0</version>
    </dependency>
</dependencies>

<build>
    <plugins>
        <plugin>
            <groupId>org.apache.maven.plugins</groupId>
            <artifactId>maven-shade-plugin</artifactId>
            <version>3.6.2</version>
            <executions>
                <execution>
                    <phase>package</phase>
                    <goals><goal>shade</goal></goals>
                    <configuration>
                        <artifactSet>
                            <includes>
                                <include>com.example:widgets</include>
                            </includes>
                        </artifactSet>
                        <relocations>
                            <relocation>
                                <pattern>com.example.widgets</pattern>
                                <shadedPattern>com.example.libs.shop.widgets</shadedPattern>
                            </relocation>
                        </relocations>
                    </configuration>
                </execution>
            </executions>
        </plugin>
    </plugins>
</build>
```

::: warning Modules must rename the package
All modules share one class loader. If two modules contain a class with the same name, only the copy in the JAR whose file name comes first is used.
:::

Without the new name, the other module gets the wrong version of the library. Its page can look different, or fail with `NoSuchMethodError` when it opens. With the new name, each module uses its own copy.

Put the new package outside the package of your main class. For example, if the main class is in `com.example.shop`, put the library in `com.example.libs.shop`. The framework then does not scan the library as if it were your code.

If your library depends on other libraries, users must add those to `<includes>` as well, each with its own `<relocation>`. If one is left out of the JAR, the build still succeeds, and the code fails with `NoClassDefFoundError` when it runs.

External plugins look in their own JAR first, so they have no conflict even without a new name. A new name works for them too.

## A separate module {#module}

Add a `plugin.yml` and a [module main class](./ulti-tools-plugin) to the library. It is enough that `registerSelf()` returns `true`. Users give the dependency `<scope>provided</scope>` and [declare it](./module-dependencies) on their main class:

```java
@PluginDependency(depends = "WidgetsModule")
```

If the library is not installed, the user's module does not load, and the log says what is missing. External plugins cannot see classes in a module, so they cannot use this way.

## A separate Paper plugin {#plugin}

The library is an ordinary `JavaPlugin`, and does not need to call `UltiToolsAPI.connect(this)`. If its name is `Widgets`, the `plugin.yml` files contain:

| Whose `plugin.yml` | What to write |
|---|---|
| The library | `depend: [UltiTools]` |
| A module that uses it | `depend: [Widgets]` |
| An external plugin that uses it | `depend: [UltiTools, Widgets]` |

An external plugin with a `paper-plugin.yml` lists both plugins under `dependencies.server`. See [external plugins](./external-plugin-api) for the format.

Users give this dependency `<scope>provided</scope>` as well. Components must not rely on the library's `onEnable()` having run, because a module can use its classes earlier.

## Images in a library {#images}

Images are looked up in the module or plugin that shows the page. A library cannot register its own set:

- Inside the user's JAR, the `dialog-images/` folder of the library is packaged too. When the user [generates the resource pack](./layout-images#pack-generation), it contains these images, and they count towards the image limits.
- Users cannot reach the images in a separate module or plugin. Ask them to copy the images into their own `dialog-images/`.

Put the name of the library into the image names, for example `widgets-coin.png`, so that they do not clash with the user's images. For small pictures, use [`PixelArt`](./layout-components#pixel-art), which needs no image in the resource pack.
