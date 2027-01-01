package com.example.units;

import com.example.welcome.WelcomeModule;
import com.ultikits.ultitools.testkit.doubles.TestMessages;
import com.ultikits.ultitools.testkit.text.CatalogueAssertions;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LanguageFilesTest {
    // #region catalogue
    @Test
    void languageFilesMatch() {
        CatalogueAssertions.of(WelcomeModule.class).requireLocales("en", "zh")
                .sameKeysInEveryLocale().sameArgumentsInEveryLocale().everyValueParses();
    }
    // #endregion catalogue

    @Test
    void readsTheRealMessages() {
        try (var texts = TestMessages.of(WelcomeModule.class)) {
            var messages = texts.messages();
            var shown = messages.render(messages.key("home.refused"), Locale.ENGLISH);
            assertEquals("The payment was refused.", PlainTextComponentSerializer.plainText().serialize(shown));
        }
    }
}
