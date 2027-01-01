package com.ultikits.docs.ui;

import com.ultikits.ultitools.scheduling.Scheduler;
import com.ultikits.ultitools.text.Text;
import com.ultikits.ultitools.ui.Form;
import com.ultikits.ultitools.ui.FormResponse;
import com.ultikits.ultitools.ui.SliderInput;
import com.ultikits.ultitools.ui.TextInput;
import com.ultikits.ultitools.ui.ToggleInput;
import com.ultikits.ultitools.ui.UiService;
import org.bukkit.entity.Player;

public class HomeForm {
    @FunctionalInterface
    public interface CreateHome {
        void create(Player player, String name, boolean shared, double radius);
    }

    private final UiService ui;
    private final Scheduler scheduler;
    private final CreateHome homes;

    public HomeForm(UiService ui, Scheduler scheduler, CreateHome homes) {
        this.ui = ui;
        this.scheduler = scheduler;
        this.homes = homes;
    }

    // #region form
    public void open(Player player) {
        TextInput name = TextInput.builder("name", Text.plain("Name")).maxLength(24).build();
        ToggleInput shared = ToggleInput.of("shared", Text.plain("Shared"), false);
        SliderInput radius = SliderInput.builder("radius", Text.plain("Radius (1-10)"), 1, 10)
                .initial(3)
                .build();
        Form form = Form.builder(Text.plain("Create a home"))
                .input(name).input(shared).input(radius)
                .required(name, Text.plain("Enter a name"))
                .check(name, value -> !value.contains(" "), Text.plain("No spaces in the name"))
                .build();

        ui.show(player, form).result().thenAcceptAsync(result -> {
            if (result.isCompleted()) {
                FormResponse answer = result.value();
                homes.create(player, answer.get(name), answer.get(shared), answer.get(radius));
            }
        }, scheduler.entity(player));
    }
    // #endregion form
}
