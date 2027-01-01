package com.ultikits.docs.spawn;

import com.ultikits.ultitools.annotations.config.Range;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** One reply; its name is the key in the file. */
public record AutoReply(List<String> keywords,
                        String answer,
                        @Range(min = 0, max = 100) int chance,
                        @Nullable String permission) {
}
