#!/usr/bin/env node
// Builds the Budzy website into site/dist. No dependencies, Node 18 or newer.
//   node site/tools/build-site.mjs            asks GitHub whether there is a release to download
//   node site/tools/build-site.mjs --offline  builds as if there is none
import { cpSync, existsSync, mkdirSync, readFileSync, readdirSync, rmSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const SITE = join(dirname(fileURLToPath(import.meta.url)), ".."), OUT = join(SITE, "dist"), read = (f) => readFileSync(join(SITE, f), "utf8").replace(/\r/g, "");
const data = JSON.parse(read("data.json")), host = process.env.SITE_URL || (process.env.VERCEL_PROJECT_PRODUCTION_URL ? "https://" + process.env.VERCEL_PROJECT_PRODUCTION_URL : "https://budzy.vercel.app");
const esc = (s) => String(s).replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;").replace(/"/g, "&quot;");
const inline = (s) => esc(s).replace(/`([^`]+)`/g, "<code>$1</code>").replace(/\*\*([^*]+)\*\*/g, "<b>$1</b>").replace(/\[([^\]]+)\]\((https?:\/\/[^)\s]+)\)/g, '<a href="$2">$1</a>');
const icon = (name) => read(`assets/icons/${name}.svg`).trim().replace("<svg ", '<svg class="i" aria-hidden="true" ');

/** The newest release with an APK, or null. A site without one links to the source instead of a download. */
async function release() {
  if (process.argv.includes("--offline")) return null;
  try {
    const res = await fetch(data.repo.replace("github.com", "api.github.com/repos") + "/releases?per_page=10", { headers: { "User-Agent": "site-build", Accept: "application/vnd.github+json" }, signal: AbortSignal.timeout(15000) });
    if (!res.ok) throw new Error("HTTP " + res.status);
    for (const r of await res.json()) { const apk = !r.draft && !r.prerelease && r.assets.find((a) => a.name.endsWith(".apk")); if (apk) return { tag: r.tag_name, date: r.published_at, name: r.name || r.tag_name, url: r.html_url, size: (apk.size / 1e6).toFixed(1) + " MB" }; }
  } catch (e) { console.warn("Could not ask GitHub for releases (" + e.message + "). Building without a download."); }
  return null;
}

function update(file) {
  const m = /^---\n([\s\S]*?)\n---\n([\s\S]*)$/.exec(read("updates/" + file)); if (!m) throw new Error(file + ": missing the lines between ---");
  const meta = Object.fromEntries(m[1].split("\n").map((l) => [l.slice(0, l.indexOf(":")).trim(), l.slice(l.indexOf(":") + 1).trim()])); if (!meta.title || !meta.when) throw new Error(file + ": needs title and when");
  const lines = m[2].trim().split("\n"), items = lines.filter((l) => l.startsWith("- ")).map((l) => `<li>${inline(l.slice(2))}</li>`), text = lines.filter((l) => l.trim() && !l.startsWith("- ")).map((l) => `<p>${inline(l)}</p>`).join("");
  return `    <li data-in${meta.kind === "next" ? ' class="next"' : ""}><svg class="knot" viewBox="-54 -54 108 108" aria-hidden="true"><path data-shape="cookie9" d=""></path></svg><time>${esc(meta.when)}</time><h3>${esc(meta.title)}</h3>${text}${items.length ? `<details><summary>What changed ${icon("caret-down-bold")}</summary><ul>${items.join("")}</ul></details>` : ""}</li>`;
}

/** A widget cut into its loose shapes, so each one can spring in by itself. `boxes` are left, top, right and bottom in pixels. */
const pieces = (file, [w, h], alt, boxes) => boxes.map(([l, t, r, b], i) => `<img src="assets/screens/${file}.webp" width="${w}" height="${h}" alt="${i ? "" : esc(alt)}" loading="lazy" style="--i:${i};clip-path:inset(${[t / h, 1 - r / w, 1 - b / h, l / w].map((v) => (Math.max(0, v) * 100).toFixed(2) + "%").join(" ")});transform-origin:${((l + r) / 2 / w * 100).toFixed(1)}% ${((t + b) / 2 / h * 100).toFixed(1)}%">`).join("");

const latest = await release();
/** Whether a release's own page, named after its version, is about one that people can already download. */
const isOut = (f) => {
  const parts = (v) => (/v(\d+)\.(\d+)\.(\d+)/.exec(v) || []).slice(1).map(Number), want = parts(f), have = parts(latest?.tag || "");
  const i = want.findIndex((n, k) => n !== have[k]);
  return have.length === 3 && (i < 0 || want[i] < have[i]);
};
/** What is coming leaves the page once there is a download, and what a release brought waits for that release. */
const timely = (f) => { const s = read("updates/" + f); return !(latest && /^kind: next$/m.test(s)) && (!/^kind: release$/m.test(s) || isOut(f)); };
const values = {
  site_url: host.replace(/\/$/, ""), repo: data.repo, branch: data.branch,
  cta_url: latest ? latest.url : data.repo, cta_label: latest ? "Download" : "View on GitHub", cta_short: latest ? "Download" : "GitHub",
  status: latest ? `${esc(latest.name)}, ${latest.size}` : "The first download is on its way. Until then you can build it from the source.",
  screens: data.screens.map(([f, name, text, alt]) => `<figure><div class="shell"><img src="assets/screens/${f}.webp" width="640" height="1421" alt="${esc(alt)}" loading="lazy" draggable="false"></div><figcaption><b>${esc(name)}</b>${esc(text)}</figcaption></figure>`).join("\n    "),
  widget: pieces("widget", [760, 512], "Widget with a pair of earbuds, three battery levels and three noise control buttons", [[0, 0, 380, 380], [380, 0, 760, 120], [380, 120, 760, 249], [380, 249, 760, 380], [0, 380, 151, 512], [151, 380, 311, 512], [311, 380, 760, 512]]),
  changelog: readdirSync(join(SITE, "updates")).filter((f) => f.endsWith(".md") && timely(f)).sort().reverse().map(update).join("\n"),
};
const render = (f) => read(f).replace(/\{\{icon:([\w-]+)\}\}/g, (_, n) => icon(n)).replace(/\{\{(\w+)\}\}/g, (_, k) => { if (!(k in values)) throw new Error(`${f}: nothing to put in {{${k}}}`); return values[k]; });

rmSync(OUT, { recursive: true, force: true }); mkdirSync(OUT, { recursive: true });
for (const f of ["styles.css", "boot.js", "stage.js", "app.js"]) cpSync(join(SITE, f), join(OUT, f));
cpSync(join(SITE, "assets"), join(OUT, "assets"), { recursive: true, filter: (f) => !/[\\/]icons([\\/]|$)/.test(f) });
cpSync(join(SITE, "models.js"), join(OUT, "models.js"));
for (const f of ["index.html", "404.html"]) writeFileSync(join(OUT, f), render(f));
writeFileSync(join(OUT, "robots.txt"), `User-agent: *\nAllow: /\nSitemap: ${values.site_url}/sitemap.xml\n`);
writeFileSync(join(OUT, "sitemap.xml"), `<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9"><url><loc>${values.site_url}/</loc></url></urlset>\n`);
for (const f of ["index.html", "404.html"]) for (const m of readFileSync(join(OUT, f), "utf8").matchAll(/(?:src|href)="\/?([\w./-]+\.(?:css|js|webp|png|woff2))"/g)) if (!existsSync(join(OUT, m[1]))) throw new Error(`${f} needs ${m[1]}, which is missing`);
console.log(`Built site/dist for ${values.site_url}. ${latest ? "Download: " + latest.name : "No release yet, so the buttons go to GitHub."}`);
