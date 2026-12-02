# Rslint for JetBrains IDEs

Integrates [Rslint](https://rslint.rs) into JetBrains IDEs with JavaScript support (WebStorm, IntelliJ IDEA Ultimate, PhpStorm, PyCharm Professional, GoLand, RubyMine, Rider; 2026.3+) through its language server:

- errors and warnings right in the editor;
- quick fixes on Alt+Enter, including disabling a rule for a line;
- fixing all problems in a file: Fix Rslint Problems in the editor context menu (assign a shortcut to it in Settings → Keymap) or on save;
- status in the Language Services widget of the status bar, including config loading errors.

## Configuration

Settings → Languages & Frameworks → JavaScript → Code Quality Tools → Rslint, modeled after the ESLint page:

- Disable Rslint configuration.
- Automatic Rslint configuration: Rslint runs for files having `rslint.config.{js,mjs,ts,mts}` above them, using `@rslint/core` from the closest `node_modules` and the project's Node.js interpreter.
- Manual Rslint configuration: the Node.js interpreter, the `@rslint/core` package and the configuration file (automatic search or a specific file) are selected explicitly.
- Run for files: a glob pattern of the linted files.
- Run rslint --fix on save, also available in Settings → Tools → Actions on Save.

## Installation

Download the plugin archive from [Releases](../../releases) and install it via Settings → Plugins → ⚙ → Install Plugin from Disk.

## How it works

- The Rslint Go server (`rslint --lsp`) doesn't read JavaScript configs itself: a Node.js worker loads the config, passes it to the server and runs the rules of ESLint plugins.
- The worker is bundled from the sources of the [rstack-editor](https://github.com/rstackjs/rstack-editor) VS Code extension (MIT), attached as the `rstack-editor` git submodule. The submodule version must match the `@rslint/core` version supported by the extension.
- The plugin runs `node lint-worker.js --lsp --core <node_modules/@rslint/core>` in the config directory, sends `rslint/configRefresh` after initialization and repeats it when configs or lockfiles change.

## Development

Requires pnpm and a JDK to run Gradle (Gradle provisions JDK 25 for compilation itself).

```bash
$ git submodule update --init
$ ./gradlew buildPlugin
```

The plugin archive is written to `build/distributions`.

Running a sandbox IDE with the plugin:

```bash
$ ./gradlew runIde
```

## Releasing

1. Bump `pluginVersion` in `gradle.properties` and push it to `main`.
2. Run the Release workflow manually in GitHub Actions: it builds the plugin and creates the `v<pluginVersion>` release with the plugin archive and generated release notes.
