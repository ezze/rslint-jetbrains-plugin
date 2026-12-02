# <img src="src/main/resources/META-INF/pluginIcon.svg" width="32" height="32" alt=""> Rslint (unofficial)

[![Latest release](https://img.shields.io/github/v/release/ezze/rslint-jetbrains-plugin)](https://github.com/ezze/rslint-jetbrains-plugin/releases/latest)
[![Build](https://github.com/ezze/rslint-jetbrains-plugin/actions/workflows/build.yml/badge.svg)](https://github.com/ezze/rslint-jetbrains-plugin/actions/workflows/build.yml)

Integrates [Rslint](https://rslint.rs) into JetBrains IDEs with JavaScript support (WebStorm, IntelliJ IDEA Ultimate, PhpStorm, PyCharm Professional, GoLand, RubyMine, Rider; 2026.3+) through its language server:

- errors and warnings right in the editor;
- quick fixes on Alt+Enter, including disabling a rule for a line;
- fixing all problems in a file: Fix Rslint Problems in the editor context menu (assign a shortcut to it in Settings → Keymap) or on save;
- status in the Language Services widget of the status bar, including config loading errors.

> [!NOTE]
> This is an unofficial community plugin. It is not affiliated with or endorsed by the Rslint project, the Rstack team or ByteDance. Rslint is a project of [web-infra-dev](https://github.com/web-infra-dev/rslint).

## Installation

Download the plugin archive from [Releases](https://github.com/ezze/rslint-jetbrains-plugin/releases) and install it via Settings → Plugins → ⚙ → Install Plugin from Disk.

Rslint itself is not bundled: install `@rslint/core` in the project.

## Configuration

Settings → Languages & Frameworks → JavaScript → Code Quality Tools → Rslint, modeled after the ESLint page:

- Disable Rslint.
- Automatic Rslint configuration: Rslint runs for files having `rslint.config.{js,mjs,ts,mts}` above them, using `@rslint/core` from the closest `node_modules` and the project's Node.js interpreter.
- Manual Rslint configuration: the Node.js interpreter, the `@rslint/core` package and the configuration file (automatic search or a specific file) are selected explicitly.
- Run for files: a glob pattern of the linted files.
- Run rslint --fix on save, also available in Settings → Tools → Actions on Save.

## How it works

- The Rslint Go server (`rslint --lsp`) doesn't read JavaScript configs itself: a Node.js worker loads the config, passes it to the server and runs the rules of ESLint plugins.
- The worker is bundled from the sources of the [rstack-editor](https://github.com/rstackjs/rstack-editor) VS Code extension, attached as the `rstack-editor` git submodule. The submodule version must match the `@rslint/core` version supported by the extension, which is pinned in `worker/package.json` for tests.
- The plugin runs `node lint-worker.cjs --lsp --core <node_modules/@rslint/core>` in the config directory, sends `rslint/configRefresh` after initialization and repeats it when configs or lockfiles change.

## Development

Requires pnpm, Node.js and a JDK to run Gradle (Gradle provisions JDK 25 for compilation itself).

```bash
$ git submodule update --init
$ ./gradlew buildPlugin
$ ./gradlew check
```

- `buildPlugin` writes the plugin archive to `build/distributions`.
- `check` runs the plugin tests and the worker tests, which start the bundled worker with the pinned `@rslint/core` through LSP.
- `runIde` starts a sandbox IDE with the plugin.

## Releasing

1. Describe the changes in `CHANGELOG.md` under `[Unreleased]`, then move them to the new version section with `./gradlew patchChangelog` and bump `pluginVersion` in `gradle.properties`.
2. Push to `main`.
3. Run the Release workflow manually in GitHub Actions. It runs the build and the tests, and only if both succeed, creates the `v<pluginVersion>` release with the plugin archive and the version's `CHANGELOG.md` section as release notes.

## Credits and licenses

The plugin is distributed under the [MIT License](LICENSE). It builds on:

- [Rslint](https://github.com/web-infra-dev/rslint) by Bytedance Inc and its affiliates, MIT License. Not bundled: the plugin runs the `@rslint/core` package installed in the project.
- [rstack-editor](https://github.com/rstackjs/rstack-editor) by Rstack, MIT License. Its lint worker is bundled into the plugin, the license is distributed as `worker/LICENSE-rstack-editor.txt`.
- [vscode-jsonrpc](https://github.com/microsoft/vscode-languageserver-node) by Microsoft Corporation, MIT License. Bundled into the lint worker, the license is distributed as `worker/LICENSE-vscode-jsonrpc.txt`.
- The plugin logo is original artwork and is not derived from the Rslint logo.
