# Module Versioning

Passages marked “as of v7.0.0” do not apply to 6.x.

This page describes the version number used by **your module**. `UltiTools-API` follows a different convention for its own version number, explained in [Differences from the framework's version](#differences-from-the-framework-s-version).

## Choosing the number

As of v7.14.1, version comparisons order even very long numeric segments such as timestamps by numeric value.

The deciding question is: after the server owner swaps in the new JAR, is there anything else they have to do?

| | Meaning | What the server owner does |
|---|---|---|
| MAJOR | The upgrade needs manual work | Edit configuration by hand, migrate data, learn a renamed or removed command or permission node, or upgrade UltiTools first |
| MINOR | New functionality, backwards compatible | Replace the JAR. Existing configuration keeps working; a new feature may need enabling in the configuration |
| PATCH | Fixes and internal changes, including CI and build-only changes | Replace the JAR. Nothing else |

The criterion is phrased as work rather than as size of change because the two are unrelated. Rewriting a module's internals is a PATCH as long as the configuration file and the commands stay the same, while renaming a single permission node is a MAJOR even though the change is one line, because every server that granted that node loses the permission.

### Checklist

- [ ] Does the server owner have to edit their configuration file? → MAJOR
- [ ] Does existing data need migrating? → MAJOR
- [ ] Was a command or permission node removed or renamed? → MAJOR
- [ ] Did `plugin.yml`'s `api-version` go up? → MAJOR
- [ ] None of the four, but there is new functionality? → MINOR
- [ ] None of the four, and no new functionality? → PATCH

The fourth item covers a case the first three miss, because nothing about the module itself has changed. Raising `api-version` means owners on the older framework cannot simply replace the JAR; they have to upgrade UltiTools first, which by the criterion above is a MAJOR. This holds even when the release is a rebuild with no source changes, and [Changed descriptors](#changed-descriptors) is the situation that produces such a release.

## Differences from the framework's version

As of v7.14.1, a module declaring an `api-version` above the installed level still runs its early hook. Successful contributions remain. If the main class resolves, enable reports `ULTI-6020` before constructing the module. A missing class in the hook also leads to `ULTI-6020` at enable. Upgrade UltiTools or install a compatible module build.

`UltiTools-API`'s [`COMPATIBILITY.md`](https://github.com/UltiKits/UltiTools-Reborn/blob/main/COMPATIBILITY.md) states that its version number is a product-stage signal rather than a strict semver contract, and that a MINOR release of the framework may remove an API.

::: tip Contributing to the framework itself, not just consuming it
If you plan to open a pull request against `UltiTools-Reborn`, note its contribution language policy differs from this site's: new comments, javadoc, workflow comments, and PR titles/bodies must be English-first with Chinese as a supplement.
A CI check enforces this over `src/main` comments/javadoc, workflow files, and one test package, against a small named allowlist visible in review.
This is the framework repository's own policy, not a requirement for this bilingual documentation site.
:::

This looks inconsistent with the rules above. It is not, and the difference is worth understanding first.

The framework's version is resolved and linked against. Maven uses it to select an artifact, and already compiled downstream plugins link to its classes at runtime. Both are compatibility questions, and a number that has to answer a compatibility question cannot be a free-form signal.

A module's version is also read by machines, but only to order two versions, never to judge compatibility:

| Consumer | What it does |
|---|---|
| `PluginManager.register(...)` | Compares the incoming version with the running version when both modules have the same main class |
| `PluginManager.unregisterSupersededVersions` | Unloads the older instance once the newer instance's `registerSelf()` returns `true`. Since v6.3.0 the framework runs the full unload procedure and logs any unload failure against the old version while the new version continues loading |
| `UpdateManager.checkModuleUpdates` | Compares the loaded version against the published one to report that an update is available |

All three go through `VersionComparatorUtil.compare` and ask whether A is greater than B. None of them looks at whether the difference is MAJOR, MINOR or PATCH.

Both overloads of `PluginManager.register(...)` already rejected a lower version of the same module before v7.7.3. As of v7.7.3, they also reject versions that compare equal (for example, `1.0` and `1.0.0`) and replacements where either `getVersion()` returns `null`. Only a strictly higher version can replace the running module. As of v7.12.2, the first `+` in a version and everything after it are ignored in the comparison, so `1.2.1+a` and `1.2.1+b` are equal and neither can replace the other. Raise the version number itself for a build that must replace a running one. On refusal the call returns `false` and logs `ULTI-6021` before building the new instance's beans. The class overload runs the constructor before this check. The original module keeps its commands and registrations.

For live registration, the main class comes from `main` in `plugin.yml` or the `mainClass` constructor argument. As of v7.7.3, if `getMainClass()` returns `"unknown"` or `null`, the framework compares fully qualified implementation class names instead. This lets unrelated modules register independently. Startup discovery still requires `main`.

You can pass the replacement as a class or as an instance. Before the new instance's container refresh, the framework releases the panel responders, EventBus handlers and tab completers recorded against the old instance. Since v6.3.0 this lets the new instance claim the same panel message types and completer keys.

The v7.7.3 documentation clarifies the replacement order in place since v6.3.0. If loading fails before the new instance's `registerSelf()` returns `true`, including when the hook returns `false` or throws, the framework restores the released entries and the old instance keeps running. Once the hook returns `true`, the framework unloads the old instance. An exception during subsequent resource, command or listener registration can leave both instances unloaded.

As of v7.10.1, commands that both versions register themselves with `CommandManager#register` keep working during a replacement. The old instance's commands answer until it is unloaded, and the new instance's commands answer from then on. If the new instance does not start, the old commands stay. A command whose labels, arguments or permission differ from the old version becomes available the next time Paper rebuilds its commands, and a warning is logged. In earlier versions, the new registration was refused with `ULTI-4017`, and the command disappeared when the old instance was unloaded.

For the stored data of both copies during a replacement, see [Replacing a Running Module](./player-cache#player-data-replacement).

`/upm update` takes effect at restart. External plugins calling `UltiToolsAPI.connect(this)` do not trigger live module replacement.

The first two rows of the table above do not apply to two JARs of the same module in the modules folder. All module JARs share one class loader, so both copies resolve to the same class and are never loaded side by side. Among API-admitted copies, which copy supplies the classes is decided by file name, not by version, as described in [Two copies of one module](#two-copies-of-one-module).

If other developers compile against your module, use a versioning policy that tells them which upgrades preserve binary compatibility.

So the split is that the order of a module's version is machine-consumed while the meaning of MAJOR, MINOR and PATCH is not. That produces one mandatory rule and leaves the rest to the author's judgement.

::: tip The one mandatory rule
Versions must increase monotonically and stay comparable. Going from `1.10.0` back to `1.9.0`, or switching numbering schemes partway through, makes the update check miss a newer release or offer an older one, and makes a second registration of the module keep the wrong instance.
:::

Beyond that, the shape of the number is a message to the server owner, which is why its rules can differ from the framework's without either being wrong.

## The `UltiTools-API` pin

A module declares the framework as `provided`:

```xml
<dependency>
    <groupId>com.ultikits</groupId>
    <artifactId>UltiTools-API</artifactId>
    <version>${ultitools.version}</version>
    <scope>provided</scope>
</dependency>
```

`provided` means the module compiles against the pinned version and runs against whatever framework is installed on the server. That asymmetry is central to how this works:

- Compiled against an older API, every symbol the compiler wrote into the bytecode exists in that version, so the module does not get a `NoSuchMethodError` for referencing something newer than the server provides. It can still get one for other reasons, described in [Compatibility breaks caused by the framework](#compatibility-breaks-caused-by-the-framework).
- Compiled against a newer API, the module may reference a method the server's framework does not have, producing a `NoSuchMethodError` the first time that call site is reached.

The scope of the first point matters. It describes statically linked references in one direction and is not a general guarantee: a later framework release can still remove or reshape something the module uses, and anything reached by reflection was never covered, because the compiler did not record it.

A pin that lags the latest release is therefore the normal state rather than drift to be corrected. Raise it only when the module actually starts using a newer API; moving to v7.0.0 is a new API baseline and requires rebuilding 6.x modules.

### The pin and `api-version`

The pin is not the module's runtime floor. These are two independent numbers, and only one of them is checked:

| Number | Decides | Checked by |
|---|---|---|
| The `UltiTools-API` version in `pom.xml` | Which version's descriptors your bytecode records | Nothing. It is `provided`, does not enter the JAR, and the framework cannot read it at runtime |
| `api-version` in `plugin.yml` | The declared runtime floor | In 6.x, `PluginManager.isUltiToolsVersionCompatible` checks it when the module loads; this is the only framework version consulted before admission. As of v6.3.0, `/upm` also checks it when installing or updating a module. As of v7.0.0, `ModuleJarAdmission` checks the integer declaration and floor of `700` before main-class resolution; `PluginManager.isUltiToolsVersionCompatible` still checks whether a newer framework is needed. `/upm` checks the accepted range too; see [Version selection by API level](#version-selection-by-api-level) |

Raising the pin does not raise the floor. A gap between the two numbers is not itself a fault: bytecode built against a newer pin still runs on the declared floor as long as every member it references already exists there. What breaks is a JAR whose bytecode references a symbol the framework version named in `api-version` does not declare, because that server admits it and then fails when the call site is reached.

In 6.x, only `api-version` has anything to do with which framework versions the module can run on. More than this one number is checked before a module is admitted: the JAR is structurally validated first and, as of v7.0.0, `ModuleJarAdmission` checks the declaration before main-class resolution. During registration, the framework checks the required API level and, if the same main class is already loaded, compares the two module versions. The `api-version` declaration alone cannot prove that every referenced API exists.

## Compatibility breaks caused by the framework

An older pin provides only the guarantee described in the previous section. A module whose own code has not changed can still produce a linkage error, because what the bytecode links to is determined by the framework installed on the server rather than by the module's build.

::: warning A successful build does not mean compatibility
A successful build only shows that the source still compiles. What breaks an already published JAR is the descriptor recorded in its bytecode, and compilation does not show it to you.
:::

[The JLS chapter on binary compatibility][jls13] lists every change that can cause this. The examples below cover removed APIs and changed descriptors that this project has shipped or announced; they are not a complete list.

### Removed API

A MINOR release of the framework may remove API, as described in `COMPATIBILITY.md`. Which linkage error you get depends on what was removed: removing a type produces `NoClassDefFoundError`, while removing a method, constructor or field produces `NoSuchMethodError` or `NoSuchFieldError`.

Raising the pin and rebuilding produces one of two outcomes, and you cannot tell which until you run it:

- The build fails. The removal is exposed here rather than on a server owner's machine, and you migrate away from the removed API.
- The build succeeds. Some surviving member absorbed the call, and the rebuilt artifact is already fixed.

Neither outcome repairs the JAR you have already published. That one keeps failing until you release the rebuild, which makes the second outcome the one to watch: a successful build looks like there is nothing to do, when in fact the fix is in your hands and has to be published.

A successful build is not hard to get, because this check only covers what the source names explicitly. Anything the source reaches implicitly may be resolved somewhere else:

- An overload absorbs the call. `m(String)` is removed, `m(Object)` remains, and unmodified source compiles against the surviving one.
- The removed type never appears in the source. In `factory.create().run()`, the return type of `create()` is inferred, so pointing `create()` at a replacement type still compiles cleanly while the old bytecode continues to reference the deleted one.

The cost only arrives if you publish the raised pin: building against a newer framework may record newer descriptors, which means raising `api-version` as well, which leaves behind every server still on the older framework. Raising the pin is therefore useful as a check and poor as a fix. Raise it in a throwaway build, see what fails to compile, migrate away from those APIs, then decide separately whether the released pin should move.

For APIs that carry deprecation notices, follow those notices and migrate before the removal is released.

::: tip Removal eligibility in 7.x
An API becomes eligible for removal only after at least one MINOR release has passed since the first release carrying `@Deprecated(forRemoval = true)`.
The `since` value can be backdated and gives no removal deadline.
See the [deprecation registry](https://github.com/UltiKits/UltiTools-Reborn/blob/main/compatibility/DEPRECATIONS.md).
:::

### 7.0 API baseline {#modules-6x-to-7}

For migration and rebuild steps, see [Migrating from UltiTools 6.x](./upgrading-to-7).

<span id="native-item-and-sound-apis-in-7-0"></span>
<span id="legacy-chest-removal"></span>

### Changed descriptors

This situation is harder to notice, because nothing is removed and there is nothing to mark as deprecated. A method's descriptor covers both its parameter types and its return type, so a change to either produces a different symbol under the same name.

This has happened twice.

**6.1.1 to 6.2.0, a MINOR release.** Removing Spring changed the type of a field on `UltiToolsPlugin`, and the return type of the Lombok-generated `getContext()` changed with it. Every already compiled module calling that method received a `NoSuchMethodError`. Nothing was removed and nothing was marked deprecated; in the source it reads as internal cleanup. The same applies to a public field whose type changes: the compiled `getfield` still carries the old descriptor and fails with `NoSuchFieldError`.

**6.2.0 to 6.2.1, a PATCH release.** Replacing `AbstractDataEntity` with `BaseDataEntity<String>` across the data APIs changed the descriptors of 14 public members across 5 types: `DataOperator`'s `exist(T)`, `getById`, `insert(T)` and `update(T)`, `Query`'s `first()`, and their implementations. Nothing was removed and nothing was added, and every affected member kept its name.

The second case occurred in a PATCH release, which shows that no version level is exempt. The version policy schedules intentional removals, so an unintended binary break is by definition unscheduled, and PATCH is not an exception.

A module that only uses `.query()….first()` calls none of the `DataOperator` methods and is affected all the same, so a list organised around `DataOperator` would not cover it.

#### Both directions

When a symbol keeps its name and changes its descriptor, both directions are affected. The same module, from the same source, with only the pin changed:

| Pin used at build time | On framework 6.2.0 | On framework 6.2.1 and later |
|---|---|---|
| 6.2.0 | Works | `NoSuchMethodError`, looking for `(AbstractDataEntity)`, which no longer exists |
| 6.2.1 | `NoSuchMethodError`, looking for `(BaseDataEntity)`, which does not exist yet | Works |

Rebuilding against the newer framework is therefore not a fix that leaves older servers where they were; it changes which side works. Both directions fail for the same reason, so the handling depends on which generation of type the missing symbol names, described in [Reading the output](#reading-the-output).

#### What has to be released

Rebuilding alone is not enough. With the pin still on the old version, the build regenerates the old descriptor and the new artifact fails in exactly the same way. As long as you keep the original direct call site, you have to raise the pin to a framework version carrying the new descriptor and rebuild. The third option below avoids that condition.

That covers only half of it, and by the table above, the half that is not checked. The rebuilt JAR now records the new descriptor, so it throws `NoSuchMethodError` on frameworks older than that one. If `api-version` stays where it was, an older server admits the new JAR and then fails on the first call. `api-version` therefore has to be raised as well, which by the checklist at the top of this page makes that release a MAJOR.

Raise it to what the artifact actually requires rather than mechanically following the pin. Raising the pin does not by itself mean the output needs the newer framework: if the rebuild only redirected a call onto a member that exists in both versions, or you raised the pin only to run a check, the bytecode may still run on the original floor, and raising `api-version` would turn a compatible repair into an unnecessary MAJOR release. The next section describes how to confirm this. Following the pin is the conservative choice when you have not confirmed it.

### Checking an artifact

Whether a given JAR can run on framework X is something you can confirm. The way to confirm it is not to rebuild, but to compare the symbols the bytecode references against what that framework actually declares:

```bash
# run from a checkout of UltiTools-Dev-Doc
python3 scripts/symcheck.py your-module.jar UltiTools-API-<the floor you declare>.jar
```

An exit code of 0 means no symbols are missing. A non-zero exit code lists what is missing, and the JAR will fail on that framework the first time it reaches one of those call sites.

Compare against the version you declare in `api-version`, not the one you pinned. These are different questions, and the first is the one your users will encounter.

This `scripts/symcheck.py` is a manual symbol-comparison tool in the docs repository, not the removed framework startup or offline server-linkage audit. Passing it does not replace the v7.0.0 integer floor of 700 or the rebuild requirement.

The next Maven plugin release after 2.1.0 will run this comparison in your build and name the lowest `api-version` that is high enough. It also reports gaps the script does not check: new annotation types and attributes, hooks you override that the older framework never calls, and methods you leave to the framework that the older version does not implement. See [API level check](./maven-plugin#check-api-version).

#### Reading the output

First distinguish two situations, because they need different work:

- The name is gone entirely, with no overload surviving, or the class itself is absent. This is a removed API. Consult that release's removal list; what you need is a source migration.
- A symbol of the same name is still there with a different descriptor. This is a changed descriptor, and only then does the table below apply.

For a changed descriptor, look at which generation of type the missing symbol names:

| The missing symbol names | Meaning | What to do |
|---|---|---|
| The newer type, such as `BaseDataEntity` | The artifact needs a higher version than the floor it declares | Raise `api-version`; the pin does not need to change |
| The older type, such as `AbstractDataEntity` | The pin stayed on an older version, so the output is older than the declared floor | Raise the pin and rebuild. Raising `api-version` does not help here and makes matters worse |

These two are easy to confuse and the responses point in opposite directions, so it is worth reading the symbol itself first.

The script cannot make this decision for you. It receives one module JAR and one framework JAR, so it can confirm that a symbol is absent but not why, and it never sees your pin.

There are two more situations the script states rather than guesses at. A reference whose hierarchy leaves both JARs is listed as inconclusive and does not affect the exit code; this happens when a framework class inherits from a type the API JAR does not bundle, such as a server API or a UI library, in which case a module calling the inherited method is behaving normally. And if `javap` itself fails, the script stops rather than analysing incomplete output.

A manual check runs into one more detail: the constant pool records the static type of the receiver at the call site, not the class that declares the member. When you call an inherited framework method from your own plugin class, the recorded owner is your own class, in the form `com/example/MyPlugin.getContext:()…`. Filtering for references whose owner is already inside the framework's package therefore misses every inherited call, and since plugins extend `UltiToolsPlugin`, those account for most of them.

::: tip The limits of a manual check
Running `javap -s` on a single class shows the descriptor of a member, but the question here is whether anything in the whole JAR references a symbol the target framework does not have, which requires comparing two artifacts.
:::

### Supporting two framework versions at once

What cannot cover both sides is a statically linked call site, because the descriptor is fixed at compile time and one call site matches one side. There are three options, in increasing cost:

1. Accept the higher floor. This is the default choice: older servers stay on the older JAR, and the new one serves the new framework.
2. Publish separate artifacts per framework range and maintain both lines.
3. Write an adapter layer that looks up the member through reflection or lazily loads a different adapter per framework version. Reflection avoids linking to either descriptor at compile time, but the member must still exist on each version using that reflective call. A missing member or an incompatible return value is detected only at runtime.

The third option is workable and should not be ruled out simply because it is listed last, but it trades a build-time failure for a runtime one, so it is worth taking only when older servers genuinely have to keep working.

This also shows the scope of the rule that a lagging pin is normal. That rule says not to move the pin without a reason, and a changed descriptor is a reason, as are the other situations the process above points back here.

### Other linkage errors

If the linkage error you have is neither of the two situations above, it belongs to one of the other JLS categories. Making an instance method `static` produces `IncompatibleClassChangeError`, narrowing a member's accessibility produces `IllegalAccessError`, and there are more. One question sets the direction: did the framework remove something?

- Yes. It should appear on the removal list. If it does not, please open an issue; that is a gap in the process rather than a problem only on your side.
- No. Try the rebuild path above: raise the pin, rebuild, raise `api-version`. If the rebuild **fails to compile**, the change broke source compatibility as well, and what you need is a migration rather than a rebuild.

As of v6.3.0, a framework API linkage error naming a type under `com.ultikits.ultitools` when loading the module's declared main class produces an English `SEVERE` diagnostic with the JAR name, `plugin.yml`'s `version` and `api-version` (when declared), and the original exception message after `Cause:`. As of v7.10.1, the message says `not compatible with the installed UltiTools-API version`, because the error does not show which side is older. If the JAR was built for a newer version, update UltiTools-API; if it was built for an older one, install or rebuild the module for the installed version and consult `COMPATIBILITY.md`. Earlier versions said `built against an older UltiTools-API version` in both cases, so update log filters that match this text. If the declared `api-version` is higher than the installed framework's, the message instead says `requires a newer UltiTools-API`, so upgrade the framework. The full stack trace is logged only at `FINE` (hidden by Paper's default logging), and this refusal is not sent as a panel error report. Missing third-party or Bukkit classes still produce the generic `SEVERE` error with a stack trace. For example:

```text
[ULTI-6011] What happened: Module 'Shop-1.0.0.jar' (version 1.0.0, api-version 710) declares main: 'com.example.Shop', but it is not compatible with the installed UltiTools-API version -- refusing to load. If the JAR was built for a newer UltiTools-API version, update UltiTools-API; if it was built for an older one, install or rebuild the JAR for the installed version (see https://github.com/UltiKits/UltiTools-Reborn/blob/main/COMPATIBILITY.md#compatibility-and-versioning-policy for the 7.0 migration guide). Cause: java.lang.IncompatibleClassChangeError: class com.example.Shop overrides final method com.ultikits.ultitools.abstracts.UltiToolsPlugin.unregisterSelf()V
How to fix: Install or rebuild a module compatible with the running UltiTools API, or upgrade UltiTools-API if the module was built for a newer version. Changing only api-version does not repair binary compatibility.
Where to read: META-INF/ultitools-docs/errors/ULTI-6011.md in the UltiTools-API JAR
```

As of v7.13.0, [`/ul list`](./startup-phases#did-not-start) shows such a module, and every other one that did not start, with the reason and how to fix it.

As of v6.3.0, a module refused this way is counted in the `Failed` number of the start-up summary `[UltiTools-API] Succeeded loaded <s>, Failed <f>.`, as is every other module JAR of that start that did not load: one refused while its main class is read, one excluded for a missing required plugin or a dependency cycle, and one whose registration failed. A second API-admitted copy of a module that did load is not counted; as of v7.0.0, an API-refused copy still counts once in `Failed`. When every JAR in the modules folder is refused, the summary reads `Succeeded loaded 0, Failed <n>.`; `No UltiTools plugin found.` appears only when the folder holds no module JAR. Before v6.3.0 the summary counted only modules that reached registration, so a start that refused a module could still print `Failed 0`.

As of v6.3.0, a module whose main class still overrides `unregisterSelf()` or `reloadSelf()`, both `final` since 6.3.0, is refused whole at load with the `[ULTI-6011]` message above, and a module that names it in `@PluginDependency(depends = ...)` is refused too, as for any missing hard dependency. A module that lists it only under `softDepends`, `loadBefore` or `loadAfter` still loads, and so does every unrelated module. The fix is a release of the module built for the current UltiTools-API version; module authors move the override's work to `onUnregister()` or `onReload()`.

[jls13]: https://docs.oracle.com/javase/specs/jls/se21/html/jls-13.html

### New annotation attributes

A missing method or field fails loudly with a linkage error. A missing annotation attribute does not: the JVM drops any attribute the running annotation type does not declare, and nothing is logged. As of v6.3.0, `@Scheduled(config = ..., periodKey = ..., delayKey = ...)` and `@CmdCD(config = ..., key = ...)` read an interval or cooldown from a config key. A module that uses them still loads on a 6.2.x framework, where a bound `@Scheduled` runs once at load instead of on its interval and a bound `@CmdCD` enforces no cooldown.

Raising the pin does not prevent this, for the reason given in [The pin and `api-version`](#the-pin-and-api-version). In 6.x, a module using either binding must declare at least `630` (`api-version: 630` for 6.3.0), so that an older framework refuses it at load. As of v7.0.0, every module must instead be rebuilt against 7.0 and declare at least `700`, whether or not it uses bindings. To surface the mistake on the version you develop against, 6.3.0 itself refuses a module that uses a binding while declaring a lower `api-version`, naming the module, the binding and the required floor. Existing literal usages such as `@Scheduled(period = 6000)` and `@CmdCD(60)` are unaffected and need no change.

## Two copies of one module

As of v7.0.0, API-refused JARs do not participate in the class-loading order below and each counts once in `Failed`; an old refused copy cannot shadow an admitted new copy. The framework does not clean up old copies automatically; keep only one.

As of v6.3.0, UltiTools reads the JARs in `plugins/UltiTools/plugins/` in file-name order, compared as plain strings, and builds the module class loader in the same order. Before v6.3.0 the order was whatever the file system listed, which Java does not define, so the same folder could load a different copy on another machine.

A module JAR is identified by the `main:` entry of its `plugin.yml`. When two or more admitted JARs declare the same `main:` class, the class comes from the first of them in that order that carries it, and the other copies are refused. When at least one JAR supplies the classes, one warning at start-up names every copy declaring that main class, including API-refused copies as of v7.0.0, and the JAR the classes load from:

```text
[ULTI-6021] What happened: These JAR files all declare the same module main class com.example.MyModule: MyModule-1.0.0.jar, MyModule-1.1.0.jar. The module's classes load only from MyModule-1.0.0.jar; the other copies are not loaded.
How to fix: Stop the server, keep only the intended compatible module JAR, and restart.
Where to read: META-INF/ultitools-docs/errors/ULTI-6021.md in the UltiTools-API JAR
```

As of v7.0.0, only that first copy's early hook can run at start-up, once; see [Start-up Phases and Early Hooks](/guide/advanced/startup-phases#duplicate-copies-and-order).

The version numbers play no part here. In the example the older `1.0.0` keeps running because its file name sorts first, whatever the two `plugin.yml` files say. Before v6.3.0 each refused copy logged its own error line instead of this one warning.

From v6.3.0 through the rest of 6.x, `/upm uninstall` identifies JARs whose `plugin.yml` `main:` names the module’s main class, regardless of their declared `name:`, and lists deleted files in its reply. As of v7.0.0, the command lists the identified JARs queued for deletion rather than deleting them while the server runs. At restart, it checks that the files still match the record.

`/upm update` refuses to update a module while such a copy would win. As of v6.3.0, before it downloads anything, it looks in the modules folder for another JAR that declares the module's `main:` and whose file name sorts before the new JAR's name. As of v7.0.0, an API-refused copy is not a class-path blocker for this check. If it finds one, the new version could never load there: the copy would keep supplying the classes and the update would be rolled back at every start. So the command stages nothing, and its reply names the new JAR and every such copy. After moving those copies away, you can retry `/upm update` without restarting first. Applying the queued update still requires a restart. A copy that sorts after the new JAR does not stop the update, and the start-up warning above still names it.

## Version selection by API level

As of v6.3.0, `api-version` is consulted twice: by the module loader at start-up, as described in [The pin and `api-version`](#the-pin-and-api-version), and by `/upm` when it installs or updates a module from UltiCloud.

UltiCloud reads `api-version` from the `plugin.yml` of every JAR published to it and stores it with that version. A JAR without an integer `api-version` is refused at upload, as described in [UltiKits CLI](/guide/advanced/ultikits-cli#the-module-s-api-level). Versions published before UltiCloud read the level are recorded as built for a framework before 6.3.0.

Which versions a server is offered and installs depends on the framework it runs:

| Server runs | Versions offered and installed |
|---|---|
| UltiTools-API 7.0 onward | Integer `api-version` from 700 up to the framework's own API level (700 for 7.0.0, 710 for 7.1.0) |
| UltiTools-API 6.3.0 through 6.x | `api-version` from 630 up to the framework's own API level (630 for 6.3.0) |
| UltiTools-API before 6.3.0 | `api-version` below 630 only |

Set `api-version` to the API level of the oldest framework release your module requires. Before 7.10.0 the level is the version without its dots. As of v7.9.0, releases from 7.10.0 on use major × 10000 + minor × 100 + patch, because joined digits would put 7.10.0 (`7100`) above 8.0.0 (`800`):

| UltiTools-API | API level |
|---|---|
| 7.0.0 | `700` |
| 7.9.0 | `790` |
| 7.10.0 | `71000` |
| 7.10.1 | `71001` |
| 7.11.0 | `71100` |
| 7.12.0 | `71200` |
| 7.12.1 | `71201` |
| 7.12.2 | `71202` |
| 7.13.0 | `71300` |
| 7.13.1 | `71301` |
| 7.14.0 | `71400` |
| 7.14.1 | `71401` |
| 7.15.0 | `71500` |
| 7.15.1 | `71501` |
| 7.15.2 | `71502` |
| 7.16.0 | `71600` |
| 8.0.0 | `80000` |

A later release always has a higher level, so a module that declares `790` still loads on 7.10.0, and one that declares `71000` is refused by 7.9.x. Do not write `710` for 7.10.0: it is the level of 7.1.0, so 7.1.0 through 7.9.x would load the module and it could fail later. Do not write `800` for 8.0.0: 7.10.0 is at `71000` and would load that module. Minor and patch numbers go up to 99; before 7.10.0 there are no two-digit ones, so there is no 7.9.10.

`UltiTools.getPluginVersion()` returns the level of the running framework. External plugins do not declare a level, but can compare this value with the numbers above, for example `>= 71000` for 7.10.0 or later.

A server on 6.3.0 through 6.x sends its level (`apiLevel`, and `minApiLevel=630`) when it looks up a module's versions: in 6.3.0 with every catalogue request, as of v6.3.1 only on the module versions route. A framework before 6.3.0 sends none, and UltiCloud treats such a request as coming from a framework before 6.3.0, so released 6.2.x servers are not offered a 6.3.0 build. This applies to `/upm install`, `/upm install <module> <version>`, `/upm versions`, `/upm update` and the update check at start-up. The update check reports only a version this server can install and never mentions one that needs a newer UltiTools-API. `/upm list` still lists every module in the catalogue; Install on a module with no compatible version replies with the reason.

From v6.3.2 through the rest of 6.x, `/upm check`, `/upm update <module>` and `/upm update all` reply `Update check still running; try again in a few seconds.` until the startup check completes, including before its manager exists. They do not consume partial results; update commands download and stage nothing during this time. These commands read the completed startup result, not a new check: wait for completion and retry. A completed check with failed lookups instead reports `Update check incomplete: could not confirm the latest version of <names>.`.

As of v7.0.0, module version requests carry `apiLevel` and `minApiLevel=700`. `/upm install` and `/upm update` use the same integer parser and floor of 700 after downloading; downloads above the framework's own level are still refused. `/upm update <module>` can proceed before the start-up update check completes if an existing queued change identifies the module. `/upm check` and `/upm update all` still wait for the check.

The download locations, 630 range and reply examples below apply to 6.x. `/upm` also checks what it downloads. `/upm install` writes the JAR into the modules folder as `<id>-<version>.jar.part`, a name the module loader never reads, and reads its `plugin.yml` again; `/upm update` makes the same check on the copy it downloads into `.ultikits/upm-transactions/`. A module whose `api-version` is absent, not an integer, below 630 or above the framework's level is refused: the download is deleted and nothing is written to the modules folder. For `/upm update` the staged download is discarded and no update is recorded. The reply names the declared level, the framework's level and the accepted range. With `language: en`:

```text
Cannot install example-shop: UltiCloud has no version of it that this server can install. This UltiTools-API is at API level 630 and installs only modules declaring api-version 630 to 630. Nothing was written to the modules folder.
Refused to install example-shop 1.0.0: the downloaded JAR declares api-version 620. This UltiTools-API is at API level 630 and installs only modules declaring api-version 630 to 630. The download was deleted; nothing was written to the modules folder.
No version of example-shop can be installed on this server. This UltiTools-API is at API level 630 and installs only modules declaring api-version 630 to 630.
```

The first line answers an install when UltiCloud reports that no version is compatible, the second an install whose download declares another level, and the third `/upm versions` with no compatible version. An update that is refused for the same reason replies `The update of <module> was not staged:` followed by the reason.

This has three consequences for a module author:

- Declare `api-version: 630` as an integer for the module to be installable through `/upm` on 6.3.0. A build for 6.2.x (`api-version: 620`) is refused by `/upm` on 6.3.0.
- Raising `api-version` above 630 hides the version from servers whose framework level is lower, in addition to the loader refusing it there.
- A JAR an operator copies into the modules folder by hand is judged only by the loader rule; `/upm` is not involved.

`PluginInstallUtils.installLatestPlugin`, `installPlugin` and `updatePlugin` keep their signatures and return `false` for a module refused this way.

::: warning A catalogue that does not filter
With a catalogue that ignores `apiLevel`, such as a self-hosted `api-url`, `/upm versions` and the update check can list a version that `/upm install` or `/upm update` then refuses after downloading it.
The post-download check is what protects the server in that case.
:::

## Updating and uninstalling on a server

As of v7.0.0, `/upm install`, `/upm update` and `/upm uninstall` queue changes for the next restart. Running modules keep working until then. An uninstall request does not disable the module immediately, and `/ul reload` does not apply the queue. To stop a module urgently, queue its uninstall and restart the server.

### Commands and pending changes

As of v7.0.0, operators (OPs) and the server console can run these commands. The new `pending` and `revoke` subcommands do not require separate permission nodes.

| Command | Action |
| --- | --- |
| `/upm install <module>` or `/upm install <module> <version>` | Stage a compatible catalogue version or the specified version. Installing a different version of a running module counts as an update. |
| `/upm update <module>` or `/upm update all` | Stage an update for one module or for all modules with available updates. |
| `/upm uninstall <module>` | Queue the identified JARs for deletion and list their names in the reply. |
| `/upm pending` | List changes, download status and the results of applying changes at this start. |
| `/upm revoke <module>` | Undo an unapplied change for that module or cancel an in-progress download. |

#### Names that `/upm` accepts {#upm-names}

As of v7.10.1, `/upm uninstall` and `/upm update` accept a module's runtime name, the `name` in its `plugin.yml` or its `identify-string`. If no name matches exactly, upper and lower case are ignored. `/upm uninstall` also finds modules that are not loaded; `/upm update` finds only loaded modules and modules with a pending change. In earlier versions, `/upm update` accepted only the exact runtime name.

- If the name fits several modules, neither command changes anything. For `/upm update`, an exact runtime name comes first, then the declared name, then the identifier. `/upm uninstall` lists the modules, with a command for each one that has a name or identifier of its own, for example `/upm uninstall Amber` and `/upm uninstall blue`. To remove a module without one, stop the server and delete its JAR from the modules folder.
- `/upm update` answers an unknown name, a name that fits several loaded modules and a module without an `identify-string` with separate messages. `No updates available.` now means only that the check found nothing newer.
- As of v7.12.1, `/upm update` looks at the loaded modules and the pending changes together. If the name fits different modules, it lists their names and identifiers and changes nothing. Retry with a name, identifier or JAR file name that only one of them has. Earlier versions refresh the pending change of the other module without saying so. A pending change of the loaded module itself is refreshed as before.
- `/upm uninstall` treats JARs that declare the same main class as one module. Otherwise, both the name and the `identify-string` must agree. A JAR that shares only one of them is another module, and uninstalling the first module does not remove it. A JAR without an identifier counts as a copy of the only other module with its name. If two modules share that name, the JAR is kept and listed as not identified. Module authors should declare an `identify-string` of their own.
- When you uninstall a module that is not loaded, the reply no longer says that it keeps running, and `/upm pending` shows the version its JAR declares.

As of v7.0.0, when uninstalling a module that added custom content, before the queued removal takes effect, the `/upm uninstall` reply and `/upm pending` both warn by content kind: custom enchantments are permanently lost from items when their chunks are loaded and saved, and items another plugin stored as raw bytes cannot be read while the enchantment is missing; a bundled data pack’s recipes and advancements disappear; and added item categories stop working.

The pending list shows at most one entry per module. A successfully staged different version replaces a pending install or update; requesting the same pending version changes nothing. Requesting an install of the running version cancels its pending update or uninstall, or changes nothing if neither is pending.

To cancel a pending uninstall before restarting, run `/upm revoke <module>`. If the running version is available in the cloud catalogue and compatible with the server, `/upm install <identify-string> <version>` with that exact version also cancels the uninstall and reports that the module stays installed.

Uninstall replaces a pending update. If a module is only waiting to be installed, uninstall cancels the install without queuing a deletion. Uninstall also cancels an in-progress download for the module, even if an uninstall is already queued. An ordinary update does not override a pending uninstall: revoke it first, or use `install` to specify the version to keep.

As of v7.12.1, `/upm uninstall` says that a module is already waiting to be uninstalled only if the pending uninstall covers its JARs. If that uninstall belongs to another module with the same identifier, or a JAR was added or replaced since, the reply names the JARs that were not added and the next steps. As before, nothing more is queued. If a running module has no JAR that can be identified, the reply says so.

When changes are pending, each OP gets one reminder on joining per server run. Adding or replacing a change can trigger another reminder the next time that OP joins; it does not notify OPs who stay online. At each OP's first join after a restart, they also get a summary if changes were handled at that start. Run `/upm pending` for the individual results.

As of v7.7.2, two modules with different known identifiers keep separate pending changes even if their names match. If `/upm revoke` matches several pending changes, it revokes none and lists the matches. Retry with a unique name, identifier or staged JAR filename. As of v7.12.1, `/upm revoke` ignores upper and lower case if no pending change matches the name exactly. Likewise, if `/upm uninstall` matches multiple modules that are waiting to install, it leaves all installs and downloads intact. Retry with a unique name or identifier. Tab suggestions for `/upm revoke` may be empty on first use or briefly show older names while a worker refreshes them.

As of v7.9.0, `/upm uninstall` also refuses when a name selects a loaded module and matches another module that is waiting to install or still downloading. It changes nothing, lists both modules and gives a command for each, such as `/upm uninstall blue` for the loaded module and `/upm revoke twin` for the pending install. If no other name selects only the loaded module, revoke the listed installs first, then repeat the uninstall. The loaded module’s own pending update does not count as a second match.

If the loaded module has no `identify-string` of its own, a waiting or downloading install with the same name may be the same module or a different one. This can happen when an old JAR lacks the identifier its catalogue entry has. As of v7.9.0, the uninstall refuses whichever of the module’s names you use and keeps the install. Revoke the install first, then uninstall the loaded module. If both are the same module, this takes one extra `/upm revoke`.

As of v7.10.0, `/upm uninstall` applies the same check to a module whose JAR is in the modules folder but which is not loaded, for example a JAR copied in while the server runs. The refusal names the module, its JARs and the matching installs. In v7.10.0, such a module can only be selected by the `name` in its `plugin.yml`. As of v7.10.1, its `identify-string` works too. Revoke the listed installs first, then repeat the uninstall. Earlier versions queued the JAR for deletion without mentioning the install, or cancelled the install if the JAR declared no `identify-string`.

As of v7.7.2, `/upm update` and `/upm update all` skip an equal or older catalogue version and show both versions. To downgrade intentionally, use `/upm install <id> <version>`.

As of v7.7.2, RCON receives an immediate acknowledgement for `/upm list`, `install`, `versions`, `uninstall`, `update` and `pending`. Read the full result in the server console. If a player disconnects before an asynchronous result arrives, it goes to the server console instead.

### Application and recovery at start-up

As of v7.0.0, install and update stage downloads in `.ultikits/upm-transactions/` under the server root and check the JAR's module identity, version and API level without modifying the modules directory. A new install in 6.x could overwrite a file of the same name. In 7.0, if that file already exists, a new install is refused before downloading or queuing anything, and the file is left untouched. Move or delete it before retrying. If a conflicting file appears after queuing, start-up leaves it in place and records the failed install.

On restart, the framework processes removals before applying installs and updates in the [bootstrap phase](/guide/advanced/startup-phases), before building the module class loader. If a JAR queued for deletion no longer matches the recorded file, the framework leaves it in place, drops its deletion and asks you in the start-up log to run `/upm uninstall` again if needed. The JAR can still load.

As of v7.3.0, the restart check compares the JAR's byte size and SHA-256. Queuing the uninstall reads the JAR without changing its modification time. Changing only the timestamp, for example with `touch` or by restoring a byte-identical copy, does not cancel the uninstall. If the framework cannot read the metadata or contents needed to check the JAR, it leaves the file in place and retries on the next start.

As of v7.12.1, the start-up log warns if a JAR queued for deletion is not found. If another JAR in the modules folder has the same size and SHA-256, for example because you renamed the file, the warning names it, the file is kept, and `/upm pending` says that the change could not be applied. The module can still load, so run `/upm uninstall` again to remove the file. A JAR of that size that cannot be read is also named and kept. Restore read access to it first, then run `/upm uninstall` again. If you deleted the JAR yourself, no action is needed. Earlier versions count the JAR as deleted without a warning.

As of v7.7.0, `/upm uninstall` scans and hashes the installed JARs on a worker thread, then replies on the server thread. As of v7.7.1, `/upm update all` announces each module when it starts staging its update. The ordered results still appear together after staging finishes.

An install or update is kept only if the module loads from the target JAR at the expected version. Otherwise the framework rolls back the change: it removes a newly installed JAR from the modules directory or restores the previous JAR for an update, and reports the result in the start-up log. A failed bootstrap hook also triggers rollback for a new install. If a JAR is held open and cannot be removed, the log warns you and recovery continues at the next start.

If start-up is interrupted, the framework uses the retained transaction record to finish or roll back the change at the next start. An unconfirmed install or update does not count as successful. Entries marked as failed remain visible in `/upm pending` but cannot be revoked; the next change request for that module reports the earlier failure. Entries that require operator action cannot be revoked either; check the files named in the start-up log.

As of v7.7.1, newly recorded failures also include a plain-English reason with file names only. A server downgraded to v7.6 can show that reason in `/upm pending` and in the panel. On v7.7.1, the pending list skips records whose message key was made invalid by a manual edit, without hiding the other records.

As of v7.7.0, the framework flushes the temporary transaction record to disk before atomically replacing the saved record. Older versions in the 7.x series replace the file without flushing it first.

As of v7.7.2, if an update swaps JARs but start-up cannot save its record, the framework tries to restore the old JAR before loading. It reports any failure to restore it. If a pending record for the same module is unreadable, restore access and check `/upm pending` before retrying the change. If start-up warns that an uninstall record could not be cleared, restore write access to the transaction directory and clear the pending uninstall before restoring the JAR. Otherwise a later start may delete a byte-identical copy again.

### Known limitations

- As of v7.0.0, both install and update rely on atomic moves: the modules and transaction directories must be on the same file system.
- As of v7.7.0, only the temporary transaction record is flushed; the transaction directory is not flushed after replacement. A power loss or system crash can still lose the latest rename; use `/upm pending` to check the queue after restarting.

### Updates and uninstalls in 6.x

As of v6.3.0, `/upm update <module>` no longer replaces the JAR while the server runs. It downloads the new version into `.ultikits/upm-transactions/` under the server root and records it, and nothing in the modules folder changes until the next start. At that start, before any module loads, the old JAR is moved aside and kept and the new JAR is moved in. After the modules load, the update is kept only if your module is loaded from the new JAR at the new version; otherwise the new JAR is removed, the old JAR is put back, and the start-up log names both versions and says the restored version loads at the next start.

This has two consequences for a module author:

- The new JAR must declare in `plugin.yml` the version UltiCloud offers for it. A download that declares another version is refused before anything is recorded.
- A release that fails to load, for example because of a linkage error or an exception from `registerSelf()`, is rolled back rather than left installed.

A move that fails, such as a read-only folder or a file held open, leaves the modules folder unchanged and the current version loads. The start-up log reports it, and the next `/upm update` of that module reports it again. When `plugins/` and the server root are on different file systems the move is refused, with one error line naming both folders.

As of v6.3.0, an update only ever moves, replaces or deletes a file whose SHA-256 matches its record: the downloaded JAR, or the old JAR it kept aside. If something else has changed one of those files, or put a file where the update needs a free place (for example a copy under the new JAR's name), the update does nothing to any file. It keeps its record in a state that means "on hold for the operator", and the start-up log names each unexpected file with the hash it expected and the one it found. Later starts repeat that line and do nothing else, and `/upm update` and `/upm uninstall` of that module refuse until you resolve it. To resolve it, check the named files, take back any JAR you need from `.ultikits/upm-transactions/`, then delete the update record named in the line and the folder of the same name.

In 6.x, `/upm uninstall <module>` unloads every loaded instance through the framework's full unload path, deletes the module's JARs, and cancels any update of it still waiting for the next start, whichever of the module's names it was given. A JAR it cannot delete now, for example on Windows where the running server keeps every module JAR open, is recorded and deleted at the next start before any module loads.

As of v6.3.0, before the next start deletes a recorded JAR it confirms that the file is still the one the uninstall recorded. If it cannot read the JAR to confirm that, it leaves the JAR in place, so the module can load again at that start, reports the JAR and the read error in the start-up log at SEVERE level, and keeps the deletion recorded for the start after.

If the deletion cannot be recorded either, for example on a read-only file system, the reply to `/upm uninstall` names only the module JARs to delete by hand and says on a separate line that the deletion could not be recorded, so the next start will not delete them.

If a module's own unload hook throws, including a checked exception it does not declare, the framework still releases everything the module registered: its commands, listeners, scheduled tasks, tab-completion completers, EventBus handlers and panel responders, and its container is closed. The reply to `/upm uninstall` is then an error line saying the module was removed from the loaded modules but its unload threw (details are in the console), followed by a line saying the module's JARs were deleted.
