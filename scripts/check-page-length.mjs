// Reminds authors when a current guide page gets long. It never fails the build.
//
//   node scripts/check-page-length.mjs [docs source directory, default docs/src]
//
// It counts the characters of every Markdown file under guide/ (English) and zh/guide/
// (Chinese) and prints one ::warning per page over the limit. GitHub shows at most 10
// warnings per step, so the last line also gives the total.
//
// Not counted: release notes, archived versions (docs/archive is outside the source
// directory), and text that the build includes from elsewhere. The error reference and
// the end of the migration guide come from the framework JAR through @include, and Java
// examples through <<<. Only the line that includes them counts.
//
// Limits:
//   Chinese  12,000 characters, set by the writing rules in AGENTS.md.
//   English  20,000 characters. The same text takes more characters in English. Measured
//            on alpha at aba3af800, over the 17 pages with more than 6,000 Chinese
//            characters: 1.67 English characters for each Chinese one, and
//            12,000 x 1.67 is about 20,000. Over all 108 pages the ratio is 1.84, but short pages
//            raise it, and the limit concerns long pages. The longest English page then had
//            16,262 characters and the longest Chinese page 10,231.
import { readdirSync, readFileSync } from 'node:fs';
import path from 'node:path';

const LIMITS = [
  { directory: 'guide', limit: 20_000 },
  { directory: 'zh/guide', limit: 12_000 },
];

const source = process.argv[2] ?? 'docs/src';
// Escapes for GitHub workflow commands. Properties need two more than the message.
const message = (text) => text.replaceAll('%', '%25').replaceAll('\r', '%0D').replaceAll('\n', '%0A');
const property = (text) => message(text).replaceAll(':', '%3A').replaceAll(',', '%2C');
const number = (value) => value.toLocaleString('en-US');

let pages = 0;
let long = 0;
for (const { directory, limit } of LIMITS) {
  try {
    const root = path.join(source, directory);
    for (const name of readdirSync(root, { recursive: true }).sort()) {
      const parts = name.split(path.sep);
      if (!name.endsWith('.md') || parts[0] === 'release-notes') continue;
      const file = path.join(root, name);
      const length = [...readFileSync(file, 'utf8').replaceAll('\r', '')].length;
      pages += 1;
      if (length <= limit) continue;
      long += 1;
      console.log(`::warning file=${property(file)},title=Long guide page::${message(file)} has ${number(length)} characters, `
        + `over the limit of ${number(limit)}. Consider splitting it. See AGENTS.md.`);
    }
  } catch (error) {
    console.log(`::warning title=Page length not checked::${directory}: ${message(error.message)}`);
  }
}
console.log(`check-page-length: ${pages} pages checked, ${long} over the limit`);
