# Publish a module

This page is for module authors. Publish your JAR to [UltiCloud](https://panel.ultikits.com/) with the [`ultikits` command](./ultikits-cli), and server owners can install it with `/upm`. UltiCloud accepts modules only. To publish an external plugin, or a module that [also works in `plugins/`](./modules-in-plugins), see [Publish on Plugin Sites](./plugin-sites).

[Install the CLI and log in](./ultikits-cli#authentication) first.

## Prepare ultikits.json {#init}

Run this once in the project directory:

```bash
ultikits init
```

It asks a few questions and writes `ultikits.json`:

```json
{
  "identifyString": "my-module",
  "name": "MyModule",
  "shortDescription": "One sentence about the module.",
  "categoryId": 1
}
```

| Field | Meaning |
|---|---|
| `identifyString` | The unique identifier on UltiCloud, which server owners type to install the module. It starts with a lowercase letter, may contain digits and single `.` or `-` between parts, and has up to 64 characters. `my-module` is valid; `my_module` is not |
| `name` | The displayed name, up to 128 characters |
| `shortDescription` | The summary, up to 200 characters |
| `categoryId` | The number of the category, without quotes |

Categories: `1` Utilities, `2` Economy, `3` World Management, `4` Social & Chat, `5` Permissions & Security, `6` Gameplay.

## Check before you publish {#before}

- `plugin.yml` has an integer [`api-version`](./module-versioning#version-selection-by-api-level). UltiCloud reads it from the JAR and refuses a JAR without it.
- The version in `plugin.yml` has three numbers, such as `1.2.0`, and is higher than every earlier one, including pending and withdrawn versions.
- Your tests passed, the JAR is the one you tested, and it is not larger than 50 MiB.

## Publish a version {#publish}

```bash
mvn clean verify
ultikits publish target/MyModule-1.2.0.jar --changelog "Players no longer pay for a failed teleport"
```

The version comes from `plugin.yml` in the JAR, the rest from `ultikits.json`. The first time, the CLI creates the module.

If you also offer the JAR in a GitHub Release, use the same file for both. Do not build it again.

### Options {#options}

Options win over `ultikits.json`, and `ultikits.json` wins over `plugin.yml`.

| Option | What it does |
|---|---|
| `--changelog <text>` | What changed in this version, up to 5,000 characters |
| `--module-version <version>` | Replaces the version in `plugin.yml` |
| `--id <identifier>` | Replaces `identifyString` |
| `--name`, `--short-description` | Used only when the module is created. To change them later, use `ultikits modules update` |
| `-y`, `--yes` | No questions |
| `--api-url <url>` | Another UltiCloud service, https only |

## The three states of a version {#states}

![The three states of a version. While the upload is not complete, it is pending: retry with the same JAR, or delete it in the developer centre. After the upload it is published: the file cannot change, and the version can only be withdrawn. A withdrawn version cannot be restored, and its number cannot be used again.](./diagrams/module-version-states.svg)

- **Pending**: the upload was interrupted or refused. Run the same command with the same JAR to continue. If the JAR has changed, first delete the pending version in the [developer centre](https://panel.ultikits.com/developer), or use a higher version.
- **Published**: the file cannot be replaced. If you find a bug, fix it and publish a higher version.
- **Withdrawn**: this cannot be undone. This version number and all lower ones can no longer be used.

If the connection broke and you do not know whether it worked, run `ultikits versions list <identifier>`. A version in the list is published.

## Manage modules {#modules}

| Command | What it does |
|---|---|
| `ultikits modules list` | Lists your modules |
| `ultikits modules info my-module` | Shows the category, the latest version and the downloads |
| `ultikits modules create` | Creates the module without a version, from `ultikits.json` |
| `ultikits modules update my-module --short-description "New summary"` | Changes the profile. Also accepts `--name`, `--category-id <number>` and, for the long description, `--description-file <file>` |
| `ultikits modules delete my-module` | Deletes the module; see below |
| `ultikits modules restore my-module` | Restores a module deleted in the last 30 days |

Creating, changing, deleting and restoring need permission to manage. `ultikits login` in the browser gives it to you. A developer key has to be changed to a manage key in the panel first.

### Delete a module {#delete}

::: danger The module is gone at once
Server owners can no longer find or install it. For 30 days you can bring it back with `ultikits modules restore`; the panel has no button for this. After that it is erased.
:::

The CLI asks you to type the identifier again. In a script, add `--yes --confirm my-module`.

## Manage versions {#versions}

```bash
ultikits versions list my-module
```

This lists the published and withdrawn versions, but no pending ones.

To make sure that the published file is the one you have, look up the version and compare `sha256`:

```bash
curl --fail-with-body 'https://api.ultikits.com/v1/catalogue/modules/my-module/versions/1.2.0'
sha256sum target/MyModule-1.2.0.jar
```

### Withdraw a version {#withdraw}

```bash
ultikits versions withdraw my-module 1.2.0
```

::: danger A withdrawal cannot be undone
Server owners can no longer install this version. Copies they already have keep working. This version number and all lower ones can never be published again.
:::

This command needs permission to manage. In a script, add `--yes --confirm my-module@1.2.0`.

## Publish from CI {#ci}

We recommend publishing from your own computer. If you want to use GitHub Actions, this workflow takes the JAR and the notes from a GitHub Release and builds nothing:

```yaml
name: Publish to UltiCloud

on:
  workflow_dispatch:
    inputs:
      tag:
        description: Release tag, for example v1.2.0
        required: true
        type: string

permissions:
  contents: read

jobs:
  publish:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v7
        with:
          persist-credentials: false
      - uses: actions/setup-node@v7
        with:
          node-version: '24'
      - run: npm install -g @ultikits/cli@4.1.1 --ignore-scripts
      - name: Publish the JAR of the release
        env:
          GH_TOKEN: ${{ github.token }}
          ULTIKITS_TOKEN: ${{ secrets.ULTIKITS_TOKEN }}
          TAG: ${{ inputs.tag }}
        run: |
          jar="MyModule-${TAG#v}.jar"
          gh release download "$TAG" --pattern "$jar" --dir release
          notes="$(gh release view "$TAG" --json body --jq .body)"
          ultikits publish "release/$jar" --yes --changelog "$notes"
```

1. Replace `MyModule` with the name of your JAR.
2. Create the secret `ULTIKITS_TOKEN` in the repository settings and put your developer key there. Do not write it into a file.
3. Publish the first version from your own computer. A key that can only upload cannot create a module.
4. Publish a GitHub Release with the JAR you tested. Then open **Actions > Publish to UltiCloud > Run workflow** and enter the tag.

When `ULTIKITS_TOKEN` is set, the CLI uses it instead of the credential stored by `ultikits login`.

::: warning Do not publish on every push
With a `push` trigger, merging a version change would publish it, and a publication cannot be taken back. Do not write <code v-pre>${{ inputs.tag }}</code> directly into `run:` either, because the input would run as a command.
:::

## Common errors {#troubleshooting}

| Error | What to do |
|---|---|
| `未登录：请运行 ultikits login…` (not logged in) | Run `ultikits login`, or set `ULTIKITS_TOKEN` in CI |
| `No JAR file specified and none found in ./target/` | Run `mvn clean package` first |
| `Multiple JARs in ./target/` | There are several JARs in `target/`. Name the one you want, and do not use `*.jar` |
| `Missing required fields` | Run `ultikits init`, or give the missing fields as options |
| `invalid_credential` | The key is wrong or has expired |
| `role_required` | The account is not a developer yet. Apply in the panel first |
| `key_scope_insufficient` | The key can only upload. Log in with `ultikits login` and try again |
| `upload_api_level_missing`, or `Set an integer api-version…` | `plugin.yml` at the top of the JAR has no integer `api-version`. A value such as `'1.19'` is not accepted |
| `upload_jar_invalid` | The file is not a complete JAR. Build it again |

If the server reported one of the last two, a pending version remains. Fix the JAR, delete the pending version in the developer centre, then publish again.
