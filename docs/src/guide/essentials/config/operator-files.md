# Files Managed for the Server Owner

In YAML files such as kits, menus, and shops, the server owner chooses the keys, so they do not fit a configuration class. The server owner edits them by hand, and your editor menu or command has to change them too. `OperatorFiles` changes only the keys you name, and keeps the server owner's comments, layout, and other keys. Modules and external plugins can both use it.

## Choosing a Method {#choosing}

| The file | What to use |
|---|---|
| The keys are fixed, and each one is a field | [A configuration class](../config-file) |
| Every file has the same keys, and the server owner decides how many files there are | [Several files in one directory](../config-file#directory) |
| The server owner chooses the keys, and the program changes only some of them | `OperatorFiles` |
| The program's own data, which the server owner does not edit | [The database](../data-storage) |

Do not change a file of an `@ConfigEntity` class with `OperatorFiles`. Use the [methods that write settings](./saving) there.

## Editing a File {#edit}

Read the file when the editor opens. To save, pass that snapshot and only the keys to change. If you read the file only when saving, you overwrite what the server owner changed in the meantime.

<<< @/../examples/src/main/java/com/ultikits/docs/kits/KitFiles.java#edit

The path of a key is a `List` with one element per level. A name that contains a `.` is still one key.

| Result | Meaning | What to do |
|---|---|---|
| `WRITTEN` | The file was written | Update your data in memory |
| `UNCHANGED` | The file already had this value | Same as `WRITTEN` |
| `FILE_CHANGED` | The file changed after it was read, and nothing was written | Read it again and let the admin decide |
| `REFUSED` | Nothing was written, and the log says why | Tell the admin that nothing was saved |

Update your data in memory only after one of the first two results. This class never creates, deletes, or renames a file. It throws an `IOException` on a disk error.

### Several Edits in a Row <Badge type="info" text="7.10+" /> {#write-and-report}

When an editor menu saves many times, use `writeAndReport`. It returns the snapshot for the next write, so you do not have to read the file again:

```java
OperatorFiles.WriteReport report =
        OperatorFiles.writeAndReport(snapshot, changes);
snapshot = report.getSnapshot().orElse(snapshot);
```

If the server owner changes the file between two saves, the next one returns `FILE_CHANGED` and does not overwrite the change.

For `REFUSED`, `report.getRefusal()` gives the cause:

| Cause | Meaning |
|---|---|
| `UNEDITABLE_CONTENT` | The file cannot be read, or this key cannot be changed alone. The server owner has to correct the file first |
| `UNSUPPORTED_TARGET` | The file is read-only or a symbolic link. The server owner may have done this on purpose, so do not write it in another way |
| `UNSUPPORTED_FILE_SYSTEM` | The disk does not support [crash-safe writes](#crash-safe). You can use `OperatorFiles` instead |

The last two come only from `CrashSafeYamlFiles`. More causes may be added later. Do not write when you meet one that you do not know.

## Storing Items {#items}

You can write only text, numbers, `true` or `false`, lists, and maps. Turn an `ItemStack` into text with `ItemStackUtils.serializeItemsOrThrow` <Badge type="info" text="7.10+" /> first, and read it back with `deserializeItemsOrThrow`. Passing an `ItemStack` directly throws an `IllegalArgumentException`, and the file does not change.

Empty slots of the array are kept and are read back as `null`.

## Creating a File {#create}

<<< @/../examples/src/main/java/com/ultikits/docs/kits/KitFiles.java#create

If the file already exists, it returns `FILE_CHANGED` and does not overwrite it. It has the same requirements as the writes in the next section and does not work on Windows.

## Crash-Safe Writes {#crash-safe}

In most cases, `OperatorFiles` also writes a temporary file first and then replaces the whole file. When it cannot replace the file, it makes a backup and then writes directly into the original. For a file that could not be recovered, you can use `CrashSafeYamlFiles`, which never writes directly into the original. If the server process crashes in the middle of a write, the file has either the old content or the complete new content.

`write` and `writeAndReport` are used in the same way as in `OperatorFiles`, but have stricter requirements:

- They support only local disks of systems such as Linux and macOS, not Windows or network disks.
- The file must be writable and must not be a symbolic link.
- Every write replaces the file with a new one. Permissions and owner are kept, but ACLs and hard links are not.
- Only the user that runs the server can read and write a newly created file.
- They do not guarantee the result when the operating system crashes or the power fails, and cannot write several files at once.

### Temporary Files Left Behind {#temporary-files}

When the server crashes during a write, a file named `<name>.ultitools-stage-<32 characters>.tmp` can stay behind. The framework never uses or deletes it later. Stop the server, check that the real file is correct, and then delete it.

## Limits {#limits}

- Do not let another program write the same file while the server is running.
- Your code has to choose the path. These methods do not check that a file is in your folder, so do not use a name that a player typed without checking it.
- A file that uses YAML anchors or aliases cannot be changed.
