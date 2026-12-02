import { spawn } from 'node:child_process';
import path from 'node:path';
import { test } from 'node:test';
import { fileURLToPath, pathToFileURL } from 'node:url';
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import { createMessageConnection, StreamMessageReader, StreamMessageWriter } from 'vscode-jsonrpc/node.js';

const testDirectory = path.dirname(fileURLToPath(import.meta.url));
const workerPath = path.join(testDirectory, '../dist/lint-worker.cjs');
const corePath = path.join(testDirectory, '../node_modules/@rslint/core');
const fixtureDirectory = path.join(testDirectory, 'fixture');
const probePath = path.join(fixtureDirectory, 'probe.js');
const probeUri = pathToFileURL(probePath).href;

// Starts the worker the way the plugin does and opens the probe file, resolving with its diagnostics and the
// source.fixAll.rslint code actions.
async function lint(extraArguments) {
  const child = spawn(process.execPath, [workerPath, '--lsp', '--core', corePath, ...extraArguments], {
    cwd: fixtureDirectory,
    stdio: ['pipe', 'pipe', 'inherit'],
  });
  const connection = createMessageConnection(new StreamMessageReader(child.stdout), new StreamMessageWriter(child.stdin));
  const diagnostics = new Promise((resolve) => {
    connection.onNotification('textDocument/publishDiagnostics', (params) => {
      if (params.uri === probeUri && params.diagnostics.length > 0) {
        resolve(params.diagnostics);
      }
    });
  });
  connection.onRequest((method, params) => (method === 'workspace/configuration' ? params.items.map(() => null) : null));
  connection.onNotification(() => {});
  connection.listen();
  try {
    const rootUri = pathToFileURL(fixtureDirectory).href;
    await connection.sendRequest('initialize', {
      processId: process.pid,
      rootUri,
      workspaceFolders: [{ uri: rootUri, name: 'fixture' }],
      capabilities: { workspace: { configuration: true }, textDocument: { publishDiagnostics: {}, codeAction: {} } },
    });
    await connection.sendNotification('initialized', {});
    await connection.sendRequest('rslint/configRefresh', { reason: 'initial' });
    const text = await readFile(probePath, 'utf8');
    await connection.sendNotification('textDocument/didOpen', {
      textDocument: { uri: probeUri, languageId: 'javascript', version: 1, text },
    });
    const received = await diagnostics;
    const fixAll = await connection.sendRequest('textDocument/codeAction', {
      textDocument: { uri: probeUri },
      range: { start: { line: 0, character: 0 }, end: { line: 3, character: 0 } },
      context: { diagnostics: [], only: ['source.fixAll.rslint'] },
    });
    return { rules: received.map((diagnostic) => /^\[([^\]]+)]/.exec(diagnostic.message)?.[1]).sort(), fixAll };
  } finally {
    // Stops the worker like the IDE does: shutdown and exit, then the transport is closed.
    const exited = new Promise((resolve) => child.once('exit', resolve));
    const forcedExit = setTimeout(() => child.kill('SIGKILL'), 5_000);
    await connection.sendRequest('shutdown').catch(() => {});
    await connection.sendNotification('exit').catch(() => {});
    connection.dispose();
    child.stdin.end();
    await exited;
    clearTimeout(forcedExit);
  }
}

test('lints with the discovered config and fixes all problems', { timeout: 60_000 }, async () => {
  const { rules, fixAll } = await lint([]);
  assert.deepEqual(rules, ['no-var']);
  const edits = fixAll.flatMap((action) => action.edit.changes[probeUri]);
  assert.ok(edits.some((edit) => edit.newText.includes('let value')), JSON.stringify(edits));
});

test('lints with an explicitly selected config', { timeout: 60_000 }, async () => {
  const { rules } = await lint(['--config', path.join(fixtureDirectory, 'rslint.alternative.config.mjs')]);
  assert.deepEqual(rules, ['no-debugger']);
});
