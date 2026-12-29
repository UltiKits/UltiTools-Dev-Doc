# Component pages

Since 7.15.0, a `UiPage` can display a `Layout` with text, buttons and images in one dialog. The layout API is experimental and may change.

## First page

Call `Counter.open(ui, player)` from a player command. The title starts at Count 0. Each click on Add increases it by one. Leave or Escape closes the page.

![Count and Add before the first click](./layout/count.webp)

~~~java
import com.ultikits.ultitools.ui.*;
import com.ultikits.ultitools.ui.layout.*;
import static com.ultikits.ultitools.text.Text.plain;
import org.bukkit.entity.Player;
import com.ultikits.ultitools.text.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

public class Counter {
    public static void open(UiService ui, Player player) {
        var add = plain("Add");
        Node<Integer> button = new Node.Target<>(add, 1, null, "add",
            Node.box(Style.builder().width(96).height(20).fill(0x9addd1).build(),
                new Node.Align<>(Node.Alignment.CENTER, Node.Alignment.CENTER, Node.text(add))));
        UiPage.of(0).<Integer>view(n ->
            Layout.<Integer>builder(Text.literal(
                Component.text("Count ", TextColor.color(0x2165bf))
                    .append(Component.text(n.toString(), TextColor.color(0xf48923),
                        TextDecoration.BOLD))))
                .root(button)
                .build())
            .on((n, step) -> UiPage.next(n + step))
            .show(ui, player);
    }
}
~~~

In a module, inject `UiService` into a managed bean. In a standalone Paper plugin, declare `depend: [UltiTools]`, call `UltiToolsAPI.connect(this)` in `onEnable()`, then obtain `UltiToolsAPI.getBeanRegistry(this).getBean(UiService.class)`. Disconnect in `onDisable()`. See [UI service](./ui-service#obtaining-the-service).

## State and actions

Here `n` is the page state. The button returns the action `1` to `on`. Return `UiPage.next(newState)` to rebuild the view or `UiPage.end()` to finish. Each view accepts one answer. For repeated clicks, keep a unique `Node.Target` key and the same visible position. Change the key when the operation changes so the 300 ms guard rejects stray clicks.

## Plain dialogs

Players without a working panel pack see a plain dialog. Supply a `Choice` with matching action values to `Layout.Builder.fallback` for a custom alternative. Otherwise the framework converts the components to text and actions. Include a `default` branch when switching over `UiIntent`, `Node` or layout enums.

The following examples use the imports above, plus `java.util.*`, `java.time.*` and `static com.ultikits.ultitools.ui.layout.Node.*`. Pass a node to `root` and return the built layout from `view`.

[Layout](./layout-guide) · [Components](./layout-components) · [Forms](./layout-forms) · [Images and animation](./layout-images) · [Server settings](./layout-settings)
