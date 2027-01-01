# Project guide for coding agents

A coding agent that writes from memory often uses the wrong version. Let it read the documentation of the version you depend on first. This works the same for modules and external plugins.

## Version-matched local documentation

The UltiTools JAR contains its own documentation. In a project from the [CLI](./ultikits-cli), run:

```bash
mvn initialize
```

The documentation is then in `target/ultitools-docs/`. Open `VERSION` there first and check that it is the right one:

| Path | Content |
|---|---|
| `README.md`, `index.json` | Where to start, and the list of files |
| `errors/` | Cause and fix for every error code |
| `migration/` | What was removed, and what replaces it |
| `testkit/` | Documentation and error codes of the test kit, if you depend on it |
| `guide/llms-full.txt` | The full English text of this site for the same version, if the download worked |

Every build creates this directory again, so do not keep your own files in it.

- In a Maven project you wrote yourself, add the [documentation goal](./maven-plugin#docs-and-migration) first.
- With Gradle, open the UltiTools-API JAR. The documentation is in `META-INF/ultitools-docs/`.

## The project AGENTS.md file

The `AGENTS.md` from the CLI explains how to read the documentation, build and run the tests. Most coding agents read it on their own.

Write your own rules outside `<!-- ultitools:managed:start -->` and `<!-- ultitools:managed:end -->`. The CLI may update what is between these marks later.

::: warning Do not let an agent accept the EULA for you
A real-server test runs only if you have agreed to the [Mojang EULA](https://aka.ms/MinecraftEULA) yourself. Write this setting yourself and do not leave it to an agent.
:::

## Full guides by version

If the agent can use the network, give it one of these addresses with the version you depend on:

| Language | Address |
|---|---|
| English | `https://dev.ultikits.com/v7.18.0/llms-full.txt` |
| Chinese | `https://dev.ultikits.com/zh/v7.18.0/llms-full.txt` |

Write a snapshot version in full, for example `v7.18.1-SNAPSHOT`.

## Check the agent's code {#migration-diagnostics}

Run `mvn verify` after a change. A project from the CLI [checks the migration](./maven-plugin#docs-and-migration) at the same time: if the code uses a removed class or annotation, the build fails and names the line and the replacement.
