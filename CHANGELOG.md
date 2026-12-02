# Changelog

## Unreleased

## 0.1.0 (2026-12-02)

### Added

- Rslint diagnostics and quick fixes in the editor through the Rslint language server, including disabling a rule for a line.
- Fix Rslint Problems action in the editor context menu and Run rslint --fix on save.
- Automatic configuration: `rslint.config.*` and `@rslint/core` are discovered above each linted file.
- Manual configuration: Node.js interpreter, `@rslint/core` package and configuration file.
- Validation of the manual configuration fields.
- Run for files glob pattern.
- Rslint status in the Language Services widget of the status bar, including config loading errors.
