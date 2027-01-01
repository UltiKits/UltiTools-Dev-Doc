import { existsSync, readFileSync } from 'node:fs';
import path from 'node:path';

// `<<< @/../<folder>/<path>` can end in `#region`, `{lines}` or ` [title]`. Only <path> names a file.
const REFERENCE = /<<<\s+@\/\.\.\/([^\s#{]+)/g;

/**
 * Lists the code-snippet references of the given pages whose file does not exist under `root`.
 * A region that is not in its file is not checked here: VitePress stops the build for that.
 */
export function missingSnippetFiles(pages, folder, root = '.') {
  const missing = [];
  for (const page of pages) {
    for (const [, target] of readFileSync(page, 'utf-8').matchAll(REFERENCE)) {
      if (target.startsWith(`${folder}/`) && !existsSync(path.join(root, target))) {
        missing.push(`${page} -> ${target}`);
      }
    }
  }
  return missing;
}
