package com.ultikits.docs.market;

import com.ultikits.ultitools.annotations.ExceptionCatch;
import com.ultikits.ultitools.annotations.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

@Service
public class PriceFiles {
    // #region read
    /** Returns an empty list if the file cannot be read. */
    @ExceptionCatch(value = IOException.class, defaultValue = "empty")
    public List<String> read(Path file) throws IOException {
        return Files.readAllLines(file);
    }
    // #endregion read

    // #region handler
    @ExceptionCatch(handler = "defaultPrices")
    public List<String> readOrDefault(Path file) throws IOException {
        return Files.readAllLines(file);
    }
    // #endregion handler
}
