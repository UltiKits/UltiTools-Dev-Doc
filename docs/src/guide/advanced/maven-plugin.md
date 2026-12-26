# UltiTools Maven Plugin

::: info Maven plugin and UltiTools-API 7.x
The Maven plugin is a separate artifact; its copy and publishing workflows have not been verified with a 7.x module.
:::

For a new 7.x module, follow [Quick Start](../quick-start.md). Use `ultikits create` from `@ultikits/cli` 3.0.0 or later (3.1.0 or later for the 7.1 template) to scaffold a project, or follow Quick Start to create it by hand. The Maven plugin does not scaffold projects and is not required to build or manually install a module.

For later 7.x releases, use this temporary workaround with CLI 3.1.0 or later. Accept `7.1.0`, then set both `ultitools.version` and `ultitools.testkit.version` in the generated `pom.xml` to the target release (for example `7.12.1`). For a module, raise `api-version` in `plugin.yml` only if you use API added after 7.1. Set it to the oldest API level you need.

## Plugin configuration

Add the published [Maven Central artifact](https://repo.maven.apache.org/maven2/com/ultikits/ultitools-maven-plugin/2.1.0/) under `<build><plugins>` in `pom.xml`. Include only the configuration for the goals you use:

```xml
<plugin>
    <groupId>com.ultikits</groupId>
    <artifactId>ultitools-maven-plugin</artifactId>
    <version>2.1.0</version>
    <configuration>
        <pluginFolder>/path/to/server/plugins/UltiTools/plugins</pluginFolder>
        <identifyString>example-module</identifyString>
    </configuration>
</plugin>
```

| Goal | Parameters and defaults |
|---|---|
| `install`, `deploy` | Read `fileName` (default `${project.build.finalName}.jar`) under `outputDirectory` (default `${project.build.directory}`). |
| `install` | `pluginFolder` is the copy destination. No default; the goal does nothing if it is unset. |
| `deploy` | `version` defaults to `${project.version}`. `name`, `shortDescription`, and `changelog` are optional and have no configured defaults. `allowSnapshot` defaults to `false`. |
| `deploy`, `withdraw`, `delete-module` | `identifyString` is required; use the module's UltiCloud identifier. `accessKeyFile` has no default; relative paths are resolved against `baseDir` (default `${basedir}`). `apiUrl` defaults to `https://api.ultikits.com` and can be set with `-Dultitools.apiUrl`. |

## Maven goals

### Local JAR copy

For an UltiTools-API 7.x module, Quick Start uses `mvn clean package` and a manual copy into `plugins/UltiTools/plugins/` while the server is stopped. Remove the old JAR when replacing your own build, then start the server. `/ul reload` does not load a new JAR.

In Maven plugin 2.1.0, `mvn clean package ultitools:install` packages the project and then copies the resulting JAR to `pluginFolder`, overwriting the destination if it has the same filename. `ultitools:install` is a plugin goal, not Maven's `install` lifecycle phase. Declaring the plugin without an execution does not run the goal automatically.

### UltiCloud publishing

`mvn clean package ultitools:deploy` packages the project and uploads the built JAR to UltiCloud. The goal reads a developer key from a nonblank `ULTIKITS_TOKEN` environment variable first, or from the first line of `accessKeyFile` otherwise. Keep keys out of the POM and version control.

An upload key can publish a version of an existing module. To let the goal create a missing module, supply `name` and use a manage key. The goal also attempts to sync configured `name` and `shortDescription` for existing modules; it skips the metadata update and continues the upload if the key lacks manage scope.

The goal rejects `-SNAPSHOT` module versions by default; use `-Dultitools.allowSnapshot=true` to opt in. This checks the module version being published, not the UltiTools-API dependency version. Set release notes with `-Dultitools.changelog="…"` (at most 5000 characters). The JAR limit is 50 MiB. A successful upload does not establish that the JAR loads on UltiTools 7.0.

The next Maven plugin release after 2.1.0 will provide specific hints for the three UltiCloud errors below. That release is not yet available, and 2.1.0 does not provide these hints.

| Error code | What to check |
|---|---|
| `version_format_invalid` | Check that the module version meets UltiCloud's version format requirements. |
| `payload_too_large` | Check the size of the submitted data or JAR. |
| `origin_rejected` | Ask the administrator to check the allowed request origins. |

### Version withdrawal and module deletion

`ultitools:withdraw` withdraws one published version. `ultitools:delete-module` deletes the module. Neither has a default phase. Both require a manage key and an exact confirmation. Keep the target version and confirmation out of shared Maven configuration; pass them explicitly on the command line after checking the target.

A withdrawn version cannot be restored. A deleted module can be restored within 30 days of deletion with `ultikits modules restore <identifier>`.

```shell
# Withdraw one published version.
mvn ultitools:withdraw -Dultitools.withdrawVersion=1.2.3 -Dultitools.confirm=example-module@1.2.3

# Delete the module.
mvn ultitools:delete-module -Dultitools.confirm=example-module
```

## Documentation and migration goals {#docs-and-migration}

As of v7.1.0, module and external-plugin Maven projects can use Maven plugin 2.1.0 to generate documentation and check migrations. Run these goals in the project that depends on the framework:

```bash
mvn com.ultikits:ultitools-maven-plugin:2.1.0:docs
mvn com.ultikits:ultitools-maven-plugin:2.1.0:check-migration
```

When listed in `<execution><goals>` in the POM, `docs` defaults to `generate-resources` and `check-migration` to `process-sources`. The [7.1 scaffold](./ultikits-cli#scaffold-tests) (CLI 3.1.0 or later) explicitly binds `docs` to `initialize` so migration diagnostics can point to files that already exist. Declaring the plugin without a goal execution does not run either automatically.

| Goal | POM parameter | Command-line property | Default and effect |
| --- | --- | --- | --- |
| `docs` | `skip` | `ultitools.docs.skip` | `false`; set to `true` to skip the whole goal |
| `docs` | `downloadGuide` | `ultitools.docs.downloadGuide` | `true`; setting it to `false` still extracts embedded docs but omits the online full guide |
| `docs` | `docsSiteUrl` | `ultitools.docs.siteUrl` | `https://dev.ultikits.com`; base site for the resolved framework version's English guide |
| `check-migration` | `skip` | `ultitools.migration.skip` | `false`; set to `true` to skip the source check |

Pass properties as `-Dproperty=value`. Both goals have a POM parameter named `skip`; to skip just one, configure it inside that goal's `<execution>` or use its distinct command-line property. `docs` writes to `${project.build.directory}/ultitools-docs/`. Offline Maven uses only a matching cached guide. A failed download does not fail the build. Maven waits 24 hours before retrying; by default, a cached `-SNAPSHOT` guide also refreshes at most once every 24 hours. Pass `-U` to retry a failed download or refresh a snapshot guide immediately.

`check-migration` reads the migration table directly from the framework JAR and does not depend on a guide download. It scans class and annotation references in main and test Java sources. Removed entries fail the build; deprecated entries warn.

The next Maven plugin release after 2.1.0 will change guide downloads, bundle validation, and migration checks. It has not been published yet, and none of these changes are in 2.1.0. The `docs` goal will accept only `text/*` guide responses. It will stop a download after 15 seconds without receiving guide bytes or after 5 minutes total. The per-read timeout will still apply and may stop a stalled download sooner. When refreshing a guide, `docs` will clean up `guide-*.tmp` files in that version's cache directory that were last modified more than an hour ago. If a guide is missing in offline mode, it will warn only once per Maven session instead of on every execution.

In that release, `docs` will skip a bundle if a path collides with `VERSION`, `guide/` or `testkit/`, uses a Windows reserved name, or matches another path when case is ignored. If the bundle's declared framework version differs from the resolved dependency's base version, `docs` will log a warning and still copy the bundle. Version 2.1.0 does not compare these versions. These documentation and migration goals are optional for both module authors and external plugin developers.

The same plugin release will also let `check-migration` run in parallel Maven builds (`mvn -T 2`). If a class or annotation row's simple name does not match the last segment of its qualified name, the goal will treat the migration table as invalid. It will log a warning and skip the scan without failing the build.

UltiTools-API 7.0.0 and earlier have no embedded documentation bundle or migration table. With these versions, `docs` can still provide `VERSION` and the online guide, but `check-migration` skips the scan. The build can succeed with `Checked 0 Java file(s) against 0 class/annotation migration row(s)`. Both counts must be nonzero for any source to have been checked against a rule. See [project guidance for coding agents](./ai-agents) for the generated files and where to start reading.

## API level check {#check-api-version}

The next Maven plugin release after 2.1.0 will add `check-api-version`. It has not been published yet, and 2.1.0 does not have this goal. It needs Maven 3.1 or later.

The goal compares your compiled classes with the published UltiTools-API version that your declared level stands for. The build fails if that version lacks a method, constructor, field, type, annotation or annotation attribute you use, or a framework method you override. It also fails if that version does not implement a method you leave to the framework: `UltiToolsPlugin` implements `registerSelf()` only since 7.3.0. The message names the lowest version that has them all:

```text
[ERROR] Not in UltiTools-API 7.0.0: com.example.Api#added(): void | used by example.App.run(App.java:6)
api-version: 700 is too low: UltiTools-API 7.0.0 lacks 1 framework member(s) this project uses; see the errors above. The lowest version that has them all is 7.6.0: declare api-version: 760
```

Run it after compiling, or list it in `<execution><goals>`, where it defaults to `process-classes`:

```bash
mvn compile ultitools:check-api-version
```

- Module authors need no configuration: the goal reads the integer `api-version` from the built `plugin.yml`.
- External plugin developers declare Paper's `api-version`, not an UltiTools level. Set `apiVersion` to the level of the oldest UltiTools version you support, for example `-Dultitools.apiVersion=760`. UltiTools does not enforce this number at runtime.

| POM parameter | Command-line property | Default and effect |
| --- | --- | --- |
| `apiVersion` | `ultitools.apiVersion` | Read from `plugin.yml`; the level to check |
| `ignoredMembers` | `ultitools.apiVersion.ignoredMembers` | None; members to accept, as `package.Type` or `package.Type#member` |
| `skip` | `ultitools.apiVersion.skip` | `false`; set to `true` to skip the check |

Use `ignoredMembers` for code that runs only after your own version check, and for an overridden hook that may stay unused on older servers. Calls inside a `try` block that catches `NoSuchMethodError` or a related linkage error are not reported.

A pass means every member exists in the declared version, and every method you leave to the framework is implemented there. It does not show that the older version behaves the same, and it does not cover reflection or shaded classes from other modules. The first run downloads the older framework JAR. If Maven cannot resolve it, for example offline, the build fails.
