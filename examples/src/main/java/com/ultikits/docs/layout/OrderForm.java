package com.ultikits.docs.layout;

import com.ultikits.ultitools.ui.Ack;
import com.ultikits.ultitools.ui.Form;
import com.ultikits.ultitools.ui.Layout;
import com.ultikits.ultitools.ui.SliderInput;
import com.ultikits.ultitools.ui.TextInput;
import com.ultikits.ultitools.ui.ToggleInput;
import com.ultikits.ultitools.ui.UiPage;
import com.ultikits.ultitools.ui.UiService;
import com.ultikits.ultitools.ui.UiSession;
import com.ultikits.ultitools.ui.layout.Node.Alignment;
import com.ultikits.ultitools.ui.layout.Controls;
import com.ultikits.ultitools.ui.layout.FormPage;
import com.ultikits.ultitools.ui.layout.FormPart;
import com.ultikits.ultitools.ui.layout.Node;
import com.ultikits.ultitools.ui.layout.Style;
import org.bukkit.entity.Player;

import java.util.function.Consumer;

import static com.ultikits.ultitools.text.Text.plain;

public class OrderForm {
    // #region page
    private static final TextInput NOTE = TextInput.builder("note", plain("Note")).build();

    sealed interface Action {
        record Save(String note) implements Action {}
        record Add() implements Action {}
    }

    /** The form stays the same object, so a redraw keeps what the player typed. */
    record Order(Form form, int boxes) {}

    public static UiSession<Ack> open(UiService ui, Player player, Consumer<String> save) {
        Form form = Form.builder(plain("Parcel")).input(NOTE)
                .required(NOTE, plain("Write a note"))
                .submit(plain("Send"))
                .build();
        return UiPage.of(new Order(form, 1))
                .<Action>view(OrderForm::page)
                .on((order, action) -> switch (action) {
                    case Action.Add _ -> UiPage.next(new Order(order.form(), order.boxes() + 1));
                    case Action.Save done -> {
                        save.accept(order.boxes() + " x " + done.note());
                        yield UiPage.end();
                    }
                })
                .show(ui, player);
    }

    private static Layout<Action> page(Order order) {
        return FormPage.<Action>of(order.form(), answer -> new Action.Save(answer.get(NOTE)))
                .header(Node.text(plain("Boxes: " + order.boxes())), 9)
                .below("add", Controls.button(plain("Add a box"), new Action.Add()))
                .build();
    }
    // #endregion page

    static Layout<String> styled() {
        // #region style
        TextInput note = TextInput.builder("note", plain("Note")).build();
        SliderInput count = SliderInput.builder("count", plain("Count"), 1, 10).build();
        ToggleInput gift = ToggleInput.of("gift", plain("Gift"), false);
        Form form = Form.builder(plain("Order")).input(note).input(count).input(gift).build();
        Layout<String> page = FormPage.of(form, answer -> "save " + answer.get(note))
                .style(note, FormPart.INPUT, (style, state) ->
                        style.width(282).radius(4).fill(0xeef4ff).border(0x2165bf))
                .style(FormPart.INPUT, (style, state) -> style.textColor(0x132238))
                .style(count, FormPart.TRACK, (style, state) -> style.width(178).fill(0x253957))
                .render(gift, FormPart.TOGGLE, part ->
                        Node.text(plain(part.state().on() ? "Gift: yes" : "Gift: no")))
                .render(FormPart.SUBMIT, part -> Node.box(
                        Style.builder().width(108).height(15).radius(4)
                                .fill(0x2165bf).textColor(0xffffff).build(),
                        Node.align(Alignment.CENTER, Alignment.CENTER, Node.text(plain("Save")))))
                .build();
        // #endregion style
        return page;
    }
}
