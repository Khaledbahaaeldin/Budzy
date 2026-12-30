# Budzy website

A static site with no framework. `node site/tools/build-site.mjs` writes `site/dist`; open it with any static server.

- `index.html`, `styles.css`: the page. `{{names}}` are filled in by the build.
- `stage.js`: the earbuds, the shape and the line that run through the whole page, on the app's springs.
- `app.js`: which part is in view, and the controls.
- `updates/*.md`: the changelog. Add a file named `YYYY-MM-DD-name.md` with `title` and `when`, and it appears on the page.
- `assets/film/`: the launch film and its silent loop, wide and upright. They are made outside this repository.
- `data.json`: the screenshots and the repository.
- `tools/make-assets.py`: remakes `assets/` and `models.js` from the app's own renders and `tools/render-buds/models.js`. Run it after the app's screens or models change.

The build asks GitHub for the newest release with an APK. Until there is one, the buttons go to the repository.

On Vercel: Root Directory `site`, everything else is in `vercel.json`.
