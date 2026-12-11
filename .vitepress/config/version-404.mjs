import { join } from 'node:path';

export function addVersion404Fallback(html, file, outDir, knownVersions) {
  if (file !== join(outDir, '404.html')) return;
  const versions = JSON.stringify(knownVersions.filter((version) => /^v\d+\.\d+\.\d+(?:-SNAPSHOT)?$/.test(version)));
  const script = `<script>
    (() => {
      const match = ${String(/^\/(zh\/)?(v\d+\.\d+\.\d+(?:-SNAPSHOT)?)\/(.*)$/)}.exec(location.pathname);
      if (!match || ${versions}.includes(match[2])) return;
      const rest = match[3];
      if (rest.startsWith('/') || rest.includes('\\\\')) return;
      location.replace('/' + (match[1] || '') + rest + location.search + location.hash);
    })();
  </script>`;
  return html.replace('</head>', `${script}</head>`);
}
