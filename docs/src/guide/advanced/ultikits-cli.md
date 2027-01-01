# UltiKits CLI

`ultikits` is a command-line tool. It generates a project for a module or an external plugin, and it [publishes modules to UltiCloud](./publishing).

This page describes version 4.1.1.

## Installation

Install Node.js 18 or later first, then run:

```bash
npm install -g @ultikits/cli@latest
ultikits --version
```

Building a generated project also needs JDK 25 and Maven.

## Create a project {#scaffolding-a-new-module}

```bash
ultikits create
```

Answer the questions, and the project appears in the current directory. An existing directory is never overwritten.

### Template selection

| What you want to write | Command |
|---|---|
| An UltiTools module | `ultikits create` |
| Your own Paper plugin that uses UltiTools | `ultikits create --template external-plugin` |

Not sure which? See [Module or external plugin](./external-plugin-api#module-only-features).

### Questions and options {#interactive-prompts}

Every question has an option that answers it. With all five options there are no questions, so you can use the command in a script:

| Question | Option | Default |
|---|---|---|
| Name of the module or plugin, starting with a capital letter, such as `UltiHome` | `--name` | None |
| Java package | `--package-name` | `com.example.<name in lower case>` |
| A short description | `--description` | None |
| Author | `--author` | `git config user.name` |
| UltiTools-API version | `--api-version` | The newest 7.x release; press Enter |

```bash
ultikits create --name MyModule --package-name com.example.mymodule \
  --description "Example module" --author "Example Team" --api-version 7.16.0
```

::: tip Name the version when you are offline
You can create a project without reaching Maven Central, but the suggested version falls back to `7.12.1`. Use `--api-version` to name the version you want.
:::

### Generated project

```text
UltiHome/
├── pom.xml
├── AGENTS.md
├── README.md
└── src/
    ├── main/
    │   ├── java/com/example/ultihome/
    │   │   ├── UltiHome.java
    │   │   └── commands/ScaffoldExampleCommand.java
    │   └── resources/
    │       ├── plugin.yml
    │       └── messages/
    │           ├── en.yml
    │           └── zh.yml
    └── test/java/com/example/ultihome/
        ├── UltiHomeScaffoldTest.java
        └── UltiHomeServerIT.java
```

The `api-version` in `plugin.yml` is the first version of the line you chose. For 7.16.3, for example, it is `71600`. If you use something that only a patch version has, [raise it yourself](./module-versioning#version-selection-by-api-level). In an external plugin, `api-version` is the version of Paper instead.

### Examples and tests {#scaffold-tests}

The project has an example command, an [in-process test](./testing-in-process) and a [real-server test](./testing-real-server). Change or delete them as you like. `AGENTS.md` contains instructions for [coding agents](./ai-agents).

In `pom.xml`, `ultitools.version` is the UltiTools version you compile against, and `ultitools.testkit.version` is the test kit. If `create` warned you about the test kit version, check the second one before you build.

The real-server test does not run by default. Only after you have read and agreed to the [Mojang EULA](https://aka.ms/MinecraftEULA) yourself may you run it like this:

```bash
mvn verify -Dultitools.test.acceptMojangEula=true -DskipITs=false
```

Neither the CLI nor the generated project accepts it for you.

### Build and test

```bash
cd UltiHome
mvn package
```

This compiles the code, runs the in-process test and puts the JAR in `target/`. [Quick start](/guide/quick-start#build-and-installation) shows how to install a module on a server. An external plugin goes directly into `plugins/`.

## Log in {#authentication}

You need to log in before you publish or manage modules, but not to create a project.

### In the browser {#browser-login-device-authorization}

```bash
ultikits login
```

The CLI shows a code and opens the browser. Confirm the code there, and you are done. The credential is stored in `~/.ultikits/credentials.json`.

### Developer key

On a machine without a browser, log in with a developer key:

1. Open [panel.ultikits.com/developer](https://panel.ultikits.com/developer) and copy the key that starts with `ucd_`.
2. Run `ultikits login --token` and paste the key when asked.

Do not type the key after the command, because it would stay in your shell history. For CI, use the [environment variable](./publishing#ci).

### Check or end the login {#other-auth-commands}

```bash
ultikits whoami     # the account in use
ultikits logout     # remove the stored credential
```

## Where old links went {#moved}

Publishing moved to [Publish a module](./publishing). The test examples with hand-written mocks are replaced by the [test kit](./testing).

| Old section | Now at |
|---|---|
| Network access | [Questions and options](#interactive-prompts){#network-access .moved-anchor} |
| Command-line options | [Questions and options](#interactive-prompts){#command-line-options .moved-anchor} |
| Environment variable | [Publish from CI](./publishing#ci){#environment-variable .moved-anchor} |
| Project setup, Categories | [Prepare ultikits.json](./publishing#init){#project-setup .moved-anchor}, [Initialize](./publishing#init){#initialize-project-config .moved-anchor}, [Categories](./publishing#init){#categories .moved-anchor} |
| Publishing | [Publish a version](./publishing#publish){#publishing .moved-anchor}, [Basic usage](./publishing#publish){#basic-usage .moved-anchor}, [Options](./publishing#options){#publish-with-options .moved-anchor}, [Non-interactive mode](./publishing#options){#non-interactive-mode .moved-anchor} |
| Several JARs in `target/` | [Common errors](./publishing#troubleshooting){#several-jars-in-target .moved-anchor} |
| Metadata resolution | [Options](./publishing#options){#metadata-resolution .moved-anchor} |
| Failed uploads and retries | [The three states of a version](./publishing#states){#failed-uploads-and-retries .moved-anchor} |
| The module's API level | [Check before you publish](./publishing#before){#the-module-s-api-level .moved-anchor} |
| Managing modules | [Manage modules](./publishing#modules){#managing-modules .moved-anchor}, [List](./publishing#modules){#list-your-modules .moved-anchor}, [Details](./publishing#modules){#module-details .moved-anchor}, [Delete](./publishing#delete){#delete-a-module .moved-anchor}, [Other commands](./publishing#modules){#other-module-commands .moved-anchor} |
| Managing versions | [Manage versions](./publishing#versions){#managing-versions .moved-anchor}, [List](./publishing#versions){#list-versions .moved-anchor}, [Withdraw](./publishing#withdraw){#withdraw-a-version .moved-anchor} |
| CI/CD | [Publish from CI](./publishing#ci){#ci-cd-with-github-actions .moved-anchor}, [Setup](./publishing#ci){#setup-steps .moved-anchor}, [Publish a new version](./publishing#ci){#publishing-a-new-version .moved-anchor} |
| Troubleshooting | [Common errors](./publishing#troubleshooting){#troubleshooting .moved-anchor}, [Not logged in](./publishing#troubleshooting){#not-logged-in-error .moved-anchor}, [No JAR](./publishing#troubleshooting){#no-jar-file-specified-and-none-found-in-target .moved-anchor}, [Multiple JARs](./publishing#troubleshooting){#multiple-jars-in-target .moved-anchor}, [Missing fields](./publishing#troubleshooting){#missing-required-fields .moved-anchor}, [Invalid credential](./publishing#troubleshooting){#invalid-credential-on-publish .moved-anchor}, [API level](./publishing#troubleshooting){#upload-refused-for-the-api-level .moved-anchor} |
| Serverless module tests | [Unit tests](./testing-units){#serverless-module-tests .moved-anchor} |
| Message catalogues | [Language files](./testing-units#message-files){#message-catalogues .moved-anchor} |
| Form and chest callbacks | [Dialogs](./testing-in-process#dialogs){#form-and-chest-callbacks .moved-anchor} |
| Config-bound scheduling | [Time](./testing-in-process#time){#config-bound-scheduling .moved-anchor} |
| Config validation | [Change a setting](./testing-in-process#change-a-setting){#config-validation .moved-anchor} |
| Data entities | [Storage](./testing-in-process#storage){#data-entities .moved-anchor} |
| Bootstrap content | [Real-server tests](./testing-real-server){#bootstrap-content .moved-anchor} |
