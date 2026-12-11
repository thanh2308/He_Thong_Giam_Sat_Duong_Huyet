import { readdir, readFile, mkdir, writeFile } from 'node:fs/promises';
import { createHash } from 'node:crypto';
import { resolve, relative } from 'node:path';
import { execFileSync } from 'node:child_process';

const root = resolve(import.meta.dirname, '..');
const excluded = new Set(['node_modules', 'target', 'dist', '.git', '.venv', '__pycache__', '.expo', '.pytest_cache', '.m2', '.gradle', 'build', 'android', 'ios']);
const entries = [];
async function scan(path) {
  for (const entry of await readdir(path, { withFileTypes: true })) {
    if (excluded.has(entry.name) || entry.name === '.env' || entry.name.startsWith('.env.')) continue;
    const file = resolve(path, entry.name);
    if (entry.isDirectory()) await scan(file);
    else if (entry.isFile()) entries.push({ path: relative(root, file).replaceAll('\\', '/'), sha256: createHash('sha256').update(await readFile(file)).digest('hex') });
  }
}
for (const directory of ['backend', 'doctor-web', 'mobile-app', 'nutrition-engine', 'shared', 'scripts', '.github', 'ops']) await scan(resolve(root, directory));
for (const name of ['compose.yml','compose.validation.yml','compose.https.yml','.gitignore','.dockerignore']) entries.push({ path: name, sha256: createHash('sha256').update(await readFile(resolve(root,name))).digest('hex') });
entries.sort((a, b) => a.path.localeCompare(b.path));
const digest = createHash('sha256').update(JSON.stringify(entries)).digest('hex');
const output = resolve(root, process.argv[2] || '.cache/release/source-manifest.json');
await mkdir(resolve(output, '..'), { recursive: true });
let head = 'unavailable';
try { head = execFileSync('git', ['-c', `safe.directory=${root.replaceAll('\\', '/')}`, 'rev-parse', 'HEAD'], { cwd: root, encoding: 'utf8' }).trim(); } catch {}
await writeFile(output, JSON.stringify({ created_at: new Date().toISOString(), head, source_sha256: digest, note: 'Includes uncommitted source; excludes environment files and dependencies. This manifest is not a Git release tag.', files: entries }, null, 2));
console.log(`Source SHA-256: ${digest}; ${entries.length} files; ${relative(root, output)}`);
