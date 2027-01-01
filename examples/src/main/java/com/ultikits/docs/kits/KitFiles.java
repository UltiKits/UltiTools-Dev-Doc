package com.ultikits.docs.kits;

import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.config.CrashSafeYamlFiles;
import com.ultikits.ultitools.config.OperatorFiles;
import com.ultikits.ultitools.utils.ItemSerializationException;
import com.ultikits.ultitools.utils.ItemStackUtils;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/** Edits kit files that the server owner also edits by hand. */
@Service
public class KitFiles {
    // #region edit
    /** Returns what to tell the admin. */
    public String saveItems(File file, String kit, ItemStack[] items)
            throws IOException, ItemSerializationException {
        OperatorFiles.Snapshot snapshot = OperatorFiles.read(file);
        Map<List<String>, Object> changes =
                Map.of(List.of(kit, "items"), ItemStackUtils.serializeItemsOrThrow(items));

        return switch (OperatorFiles.write(snapshot, changes)) {
            case WRITTEN, UNCHANGED -> "Saved.";
            case FILE_CHANGED -> "Not saved: the file was edited at the same time. Try again.";
            case REFUSED -> "Not saved: the file cannot be edited, see the console.";
        };
    }
    // #endregion edit

    // #region create
    /** Creates the file of a new kit. The folder must exist. */
    public boolean create(File file, String title) throws IOException {
        Map<String, Object> content = Map.of("title", title, "enabled", true);
        return CrashSafeYamlFiles.create(file, content) == OperatorFiles.WriteResult.WRITTEN;
    }
    // #endregion create
}
