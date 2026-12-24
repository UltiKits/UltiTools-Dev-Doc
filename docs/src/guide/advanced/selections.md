# Player, Entity, and Chunk Selections

::: info As of v7.6.0 (experimental)
The selection API may change or be removed in a 7.x minor release. Check the compatibility notes before upgrading.
:::

Selections query Bukkit objects and let you filter, limit, or capture the results. Module authors and external `JavaPlugin` developers use the same classes in `com.ultikits.ultitools.selection`. Declare UltiTools as a dependency for an [external plugin](./external-plugin-api), but do not call `UltiToolsAPI.connect(this)` just to use selections. They do not require a container or a registered connection.

## Entry Points

| Query | Result |
| --- | --- |
| `Players.online()` | The players currently returned by `Bukkit.getOnlinePlayers()`, ordered by name (ignoring case), then UUID. |
| `Players.near(location, radius)` | Online players in the same world within a three-dimensional radius, ordered by distance, then UUID. |
| `Players.visibleTo(viewer)` | As of v7.10.0, the online players that the viewer can see, ordered like `online()`. A player viewer is included and does not see players hidden from them, for example by a vanish plugin. The console and other senders see everyone. The result is empty while the viewer is offline. |
| `Entities.near(location, radius)` | Loaded entities, including players, in the same world within a three-dimensional radius, ordered by distance, then UUID. |
| `Entities.type(type)` / `Entities.inWorld(world)` | Loaded entities of the given type or in the given world, ordered by UUID. |
| `Chunks.inRadius(location, radius)` | Already loaded chunks in a square around the containing chunk, ordered by squared distance, then X and Z. The query does not load chunks. |

A zero radius matches the exact position for players and entities, or just the containing chunk for chunks. Live selections query again on every terminal operation. On a live selection, `filter` and `limit` are applied in call order when the selection is evaluated. For instance, filter before limiting if you want to take the first five matches.

As of v7.7.0, `Entities.near` also includes point-sized entities at the exact radius boundary. It still tests the entity's position against the requested radius and uses the same result ordering.

As of v7.8.0, live `Players` and `Entities` queries without a limit can filter before sorting. `exists()` stops at a match and `count()` skips sorting. `first()` scans once and, after finding a match, tests only candidates that would rank ahead of it. Predicate order can change and calls may increase or decrease, so keep predicates free of side effects. `forEach` still tests each item in order just before acting on it. A `limit(n)` also keeps ordered evaluation and stops its stage after n matches.

## Thread Ownership and Snapshots

Operations that query live selections or access the objects resolved by a handle must be called on the thread that owns the queried worlds and entities; on Paper this is the server thread. UltiTools does not currently declare Folia support. If Folia support is declared later, only the implementation will be relaxed; this ownership contract stays.

Call `snapshot()` on that thread to capture the current membership. `first()` instead captures at most one result. An empty result from `first()` can be handled with `toOptional()` or `orElse(fallback)`; the fallback may be `null`. Unlike a snapshot or a single selection, a handle from `Players.of(uuid)` or `Entities.of(uuid)` resolves the current object on every access.

Snapshots and single selections can be read from another thread, but they still contain references to live Bukkit objects. This does not make those objects, or predicates and consumers that access them, thread-safe. Capture plain data on the owning thread if the background work needs object state.

## Examples

Call both methods on the server thread. The first sends a message to nearby players with the `vip` permission. The second reports the captured count on the supplied executor without accessing the players on that thread.

```java
import java.util.concurrent.Executor;
import java.util.logging.Logger;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import com.ultikits.ultitools.selection.Players;
import com.ultikits.ultitools.selection.SnapshotSelection;

public final class SelectionExamples {
    public static void greetNearbyVips(Location anchor) {
        Players.near(anchor, 10)
                .filter(player -> player.hasPermission("vip"))
                .forEach(player -> player.sendMessage("Hello!"));
    }

    public static void reportNearbyCount(Location anchor, Executor executor, Logger logger) {
        SnapshotSelection<Player> nearby = Players.near(anchor, 10).snapshot();
        executor.execute(() -> logger.info("Nearby players at capture: " + nearby.count()));
    }
}
```
