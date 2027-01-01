package com.ultikits.docs.kits;

import com.ultikits.ultitools.config.CrashSafeYamlFiles;
import com.ultikits.ultitools.config.OperatorFiles;
import com.ultikits.ultitools.config.OperatorFiles.WriteResult;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KitFilesTest {
    @TempDir
    Path folder;

    @Test
    void anEditChangesOnlyItsKey() throws Exception {
        Path file = Files.writeString(folder.resolve("kits.yml"),
                "# My kits\nstarter:\n  items: old # do not touch\n  price:   5\n");
        OperatorFiles.Snapshot snapshot = OperatorFiles.read(file.toFile());

        assertEquals(WriteResult.WRITTEN,
                OperatorFiles.write(snapshot, Map.of(List.of("starter", "items"), "new")));
        assertEquals("# My kits\nstarter:\n  items: new # do not touch\n  price:   5\n", Files.readString(file));
    }

    @Test
    void anEditByTheOwnerInBetweenWins() throws Exception {
        Path file = Files.writeString(folder.resolve("kits.yml"), "starter:\n  items: old\n");
        OperatorFiles.Snapshot snapshot = OperatorFiles.read(file.toFile());
        Files.writeString(file, "starter:\n  items: mine\n");

        assertEquals(WriteResult.FILE_CHANGED,
                OperatorFiles.write(snapshot, Map.of(List.of("starter", "items"), "new")));
        assertEquals("starter:\n  items: mine\n", Files.readString(file));
    }

    @Test
    void savingAnEditorOpenedBeforeTheOwnersEditChangesNothing() throws Exception {
        Path file = Files.writeString(folder.resolve("kits.yml"), "starter:\n  items: old\n");
        KitFiles kits = new KitFiles();
        OperatorFiles.Snapshot opened = kits.open(file.toFile());
        Files.writeString(file, "starter:\n  items: mine\n");

        assertTrue(kits.saveItems(opened, "starter", new ItemStack[0]).startsWith("Not saved"));
        assertEquals("starter:\n  items: mine\n", Files.readString(file));
        assertEquals("Saved.", kits.saveItems(kits.open(file.toFile()), "starter", new ItemStack[0]));
    }

    @Test
    void creatingNeverOverwrites() throws Exception {
        Path file = folder.resolve("vip.yml");
        KitFiles kits = new KitFiles();

        assertTrue(kits.create(file.toFile(), "VIP"));
        assertFalse(kits.create(file.toFile(), "Other"));
        assertTrue(Files.readString(file).contains("VIP"));
    }

    @Test
    void onlyPlainDataCanBeWritten() throws Exception {
        Path file = Files.writeString(folder.resolve("kits.yml"), "a: 1\n");
        OperatorFiles.Snapshot snapshot = OperatorFiles.read(file.toFile());

        assertThrows(IllegalArgumentException.class,
                () -> CrashSafeYamlFiles.write(snapshot, Map.of(List.of("a"), new Object())));
    }
}
