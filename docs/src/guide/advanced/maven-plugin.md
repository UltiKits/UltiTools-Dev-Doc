---
description: "Use ultitools-maven-plugin to copy the JAR to a test server, publish a module, download matching documentation and find removed classes."
---

# UltiTools Maven plugin

`ultitools-maven-plugin` lets Maven do a few jobs for you: copy the JAR to a test server, publish a module, download the documentation that matches your dependency, and check your code for removed classes. It is optional. You need it neither to build nor to install.

| What you want to do | Goal | For |
|---|---|---|
| Copy the JAR to a server | [`install`](#local-jar-copy) | Modules |
| Publish to UltiCloud | [`deploy`](#ulticloud-publishing) | Modules |
| Withdraw a version, delete a module | [`withdraw`, `delete-module`](#version-withdrawal-and-module-deletion) | Modules |
| Get the documentation, check a migration | [`docs`, `check-migration`](#docs-and-migration) | Modules and external plugins |

## Plugin configuration

Add it to `<build><plugins>` in `pom.xml`. Configure only what you use:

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
| `install`, `deploy` | The JAR to use: `fileName` (default `${project.build.finalName}.jar`) in `outputDirectory` (default `${project.build.directory}`) |
| `install` | `pluginFolder`: where to copy it. There is no default, and without it nothing is copied |
| `deploy` | `version` (default `${project.version}`); optionally `name`, `shortDescription` and `changelog`; `allowSnapshot` (default `false`) |
| `deploy`, `withdraw`, `delete-module` | `identifyString`: the identifier of the module, required; `accessKeyFile`: a file with the key; `apiUrl` (default `https://api.ultikits.com`) |

## Local JAR copy

Stop the server, then run:

```bash
mvn clean package ultitools:install
```

It builds the JAR and copies it to `pluginFolder`, replacing a file with the same name. It does not delete a JAR with an older version number, so delete that yourself. `ultitools:install` is not Maven's own `mvn install`.

## UltiCloud publishing

[`ultikits publish`](./publishing) does the same job. With Maven, run:

```bash
mvn clean package ultitools:deploy -Dultitools.changelog="Players no longer pay for a failed teleport"
```

- Put the developer key in the environment variable `ULTIKITS_TOKEN`, or in the first line of the file that `accessKeyFile` names. Do not write it into the POM and do not commit it.
- A key that can only upload publishes versions of an existing module. To let the goal create the module, configure `name` and use a manage key.
- For an existing module, the goal also tries to update `name` and `shortDescription`. If the key cannot manage the module, this step is skipped, the JAR is still uploaded and the build succeeds.
- A `-SNAPSHOT` version is refused by default. If you really want to publish one, add `-Dultitools.allowSnapshot=true`.
- The changelog has up to 5,000 characters, and the JAR up to 50 MiB.

## Version withdrawal and module deletion

```bash
# Withdraw a published version.
mvn ultitools:withdraw -Dultitools.withdrawVersion=1.2.3 -Dultitools.confirm=example-module@1.2.3

# Delete the module.
mvn ultitools:delete-module -Dultitools.confirm=example-module
```

::: danger A withdrawn version cannot be restored
A deleted module can be restored for 30 days with `ultikits modules restore <identifier>`. A withdrawn version cannot.
:::

Both commands need a manage key. The version to withdraw and the confirmation work only on the command line. In the POM they have no effect.

## Documentation and migration goals {#docs-and-migration}

Modules and external plugins can use these:

```bash
mvn com.ultikits:ultitools-maven-plugin:2.1.0:docs
mvn com.ultikits:ultitools-maven-plugin:2.1.0:check-migration
```

- `docs` unpacks the documentation inside UltiTools and the test kit to `target/ultitools-docs/` and downloads the English guide of the same version. [Project guide for coding agents](./ai-agents) shows what is in it.
- `check-migration` checks your source code and tests. If you use a removed class or annotation, the build fails and tells you the replacement. A deprecated one only gives a warning. Methods are not checked: the compiler reports removed methods.

A project from the [CLI](./ultikits-cli#scaffold-tests) runs both goals in every build. In your own project, add an execution. Declaring the plugin alone does not run them:

```xml
<executions>
    <execution>
        <goals>
            <goal>docs</goal>
            <goal>check-migration</goal>
        </goals>
    </execution>
</executions>
```

::: warning Make sure that it really checked
The log has a line `Checked … Java file(s) against … migration row(s)`. Only if neither number is zero was something checked. With a zero, the build succeeds too.
:::

If the download of the guide fails, the build continues, and there is no new attempt for 24 hours. Add `-U` to try again at once.

| Goal | Property | Effect |
|---|---|---|
| `docs` | `-Dultitools.docs.skip=true` | Does not run |
| `docs` | `-Dultitools.docs.downloadGuide=false` | Only unpacks the documentation in the JARs, no download |
| `docs` | `-Dultitools.docs.siteUrl=<url>` | Downloads from another site; the default is `https://dev.ultikits.com` |
| `check-migration` | `-Dultitools.migration.skip=true` | Does not run |

## Where old links went {#moved}

| Old section | Now at |
|---|---|
| Maven goals | [The table at the top](#ultitools-maven-plugin){#maven-goals .moved-anchor} |
| API level check | The released plugin does not have this goal. [Binary compatibility](./binary-compatibility){#check-api-version .moved-anchor} shows how to check by hand |
