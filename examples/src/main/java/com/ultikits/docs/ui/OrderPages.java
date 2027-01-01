package com.ultikits.docs.ui;

import com.ultikits.ultitools.text.Text;
import com.ultikits.ultitools.ui.Ack;
import com.ultikits.ultitools.ui.Choice;
import com.ultikits.ultitools.ui.Form;
import com.ultikits.ultitools.ui.SliderInput;
import com.ultikits.ultitools.ui.TextInput;
import com.ultikits.ultitools.ui.UiPage;
import com.ultikits.ultitools.ui.UiService;
import com.ultikits.ultitools.ui.UiSession;
import org.bukkit.entity.Player;

import java.util.concurrent.CompletionStage;

public class OrderPages {
    @FunctionalInterface
    public interface Orders {
        CompletionStage<Boolean> save(String name, double count);
    }

    private final UiService ui;
    private final Orders orders;

    public OrderPages(UiService ui, Orders orders) {
        this.ui = ui;
        this.orders = orders;
    }

    // #region steps
    public UiSession<Ack> tour(Player player) {
        return UiPage.of(1)
                .view(step -> step == 1
                        ? Choice.<Integer>builder(Text.plain("Welcome"))
                                .option(2, Text.plain("Next")).build()
                        : Choice.<Integer>builder(Text.plain("Ready?"))
                                .option(1, Text.plain("Back"))
                                .option(0, Text.plain("Finish")).build())
                .on((step, answer) -> answer == 0 ? UiPage.end() : UiPage.next(answer))
                .show(ui, player);
    }
    // #endregion steps

    // #region async
    record Order(TextInput name, SliderInput count, String status) {
        static Order of(String name, double count, String status) {
            return new Order(
                    TextInput.builder("name", Text.plain("Item")).initial(name).build(),
                    SliderInput.builder("count", Text.plain("Count"), 1, 10).initial(count).build(),
                    status);
        }

        Form form() {
            return Form.builder(Text.plain("Order"))
                    .status(Text.plain(status))
                    .input(name).input(count)
                    .required(name, Text.plain("Enter an item"))
                    .build();
        }
    }

    public UiSession<Ack> order(Player player) {
        return UiPage.of(Order.of("", 1, "What would you like?"))
                .view(Order::form)
                .onAsync((order, answer) -> {
                    String name = answer.get(order.name());
                    double count = answer.get(order.count());
                    return orders.save(name, count).thenApply(saved -> saved
                            ? UiPage.<Order>end()
                            : UiPage.next(Order.of(name, count, "Not saved. Try again.")));
                })
                .show(ui, player);
    }
    // #endregion async
}
