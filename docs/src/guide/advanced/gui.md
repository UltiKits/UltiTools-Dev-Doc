# GUI Interface

UltiTools-API 7.x builds its screen APIs on Paper dialogs and chest inventories. [UI: Intents and Sessions](/guide/advanced/ui-service) owns display, click dispatch and session outcomes; [Declarative GUI](/guide/advanced/declarative-gui) describes a chest screen as an immutable widget tree. A module that still uses a 6.x chest page should start with [Migrating from UltiTools 6.x](/guide/advanced/upgrading-to-7#chest-and-confirmation).

## Colors

The `com.ultikits.ultitools.entities.Colors` enum selects glass pane colors for buttons and decorations. The framework's built-in GUI glass colors and button materials are unchanged.

```java
ItemStack glass = new ItemStack(Colors.CYAN.getGlassPaneMaterial());
```

Use `Colors#getGlassPaneMaterial()` to get a Bukkit `Material`, or use a concrete constant such as `Material.CYAN_STAINED_GLASS_PANE` directly.
