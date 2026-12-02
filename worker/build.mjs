import { copyFile } from 'node:fs/promises';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { build } from 'esbuild';

const workerDirectory = path.dirname(fileURLToPath(import.meta.url));
const rstackEditorDirectory = path.join(workerDirectory, '../rstack-editor');
const distDirectory = path.join(workerDirectory, 'dist');

// The worker sources live in the rstack-editor submodule, which has no installed node_modules:
// its runtime dependencies are resolved from this package.
await build({
  entryPoints: [path.join(rstackEditorDirectory, 'packages/vscode/src/stacks/lint/worker/main.ts')],
  outfile: path.join(distDirectory, 'lint-worker.cjs'),
  bundle: true,
  platform: 'node',
  format: 'cjs',
  target: 'node22',
  nodePaths: [path.join(workerDirectory, 'node_modules')],
  legalComments: 'external',
  logLevel: 'info',
});

// The bundle includes MIT-licensed code, whose license notices must be distributed with it.
await copyFile(path.join(rstackEditorDirectory, 'LICENSE'), path.join(distDirectory, 'LICENSE-rstack-editor.txt'));
await copyFile(
  path.join(workerDirectory, 'node_modules/vscode-jsonrpc/License.txt'),
  path.join(distDirectory, 'LICENSE-vscode-jsonrpc.txt'),
);
