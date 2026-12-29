// Fails when the built page points at a picture, script or section that is not there, or when its 3D models are older than the app's.
import { existsSync, readFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const SITE = join(dirname(fileURLToPath(import.meta.url)), ".."), DIST = join(SITE, "dist"), problems = [];
const text = (f) => readFileSync(f, "utf8").replace(/\r\n/g, "\n");
for (const page of ["index.html", "404.html"]) {
  const html = text(join(DIST, page)), ids = new Set([...html.matchAll(/\sid="([^"]+)"/g)].map((m) => m[1]));
  for (const [, link] of html.matchAll(/\s(?:src|srcset|href)="([^"]+)"/g)) {
    if (/^(https?:|mailto:|data:)/.test(link)) continue;
    if (link.startsWith("#")) { if (link.length > 1 && !ids.has(link.slice(1))) problems.push(`${page}: no section ${link}`); continue; }
    const file = link.split(/[?#]/)[0].replace(/^\//, ""); if (file && !existsSync(join(DIST, file))) problems.push(`${page}: missing ${file}`);
  }
  if (/\{\{/.test(html)) problems.push(`${page}: a {{name}} was not filled in`);
}
if (text(join(SITE, "models.js")) !== text(join(SITE, "../tools/render-buds/models.js"))) problems.push("site/models.js differs from tools/render-buds/models.js. Copy it over.");
if (problems.length) { console.error(problems.join("\n")); process.exit(1); }
console.log("Every link inside the page leads somewhere, and the models match the app's.");
