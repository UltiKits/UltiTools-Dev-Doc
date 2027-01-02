---
description: "Find the right page for a player interface: dialogs, chest screens, slots for real items, declarative screens or full component pages."
---

# GUI Interface

The screen topics are now on these pages:

| What you want to do | Where to read |
|---|---|
| Show a confirmation, a choice or a notice | [Dialogs and menus](./ui-service) |
| Build icon menus and paged lists | [Chest screens](./ui/chest) |
| Let players put in and take out items | [Storing real items](./ui/containers) |
| Build chest screens from reusable parts | [Declarative GUI](./declarative-gui) |
| Arrange a full page yourself | [Component pages](./layout-pages) |
| Move 6.x screens to 7.x | [Migrating from UltiTools 6.x](./upgrading-to-7#chest-and-confirmation) |

## Colors

The `Colors` enum (`com.ultikits.ultitools.entities.Colors`) has 16 colours. `Colors.CYAN.getGlassPaneMaterial()` returns the matching glass pane, which is `Material.CYAN_STAINED_GLASS_PANE`. See [widgets](./declarative-gui#widgets) for the names.
