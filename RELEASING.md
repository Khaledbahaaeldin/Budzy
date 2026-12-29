# Releasing Budzy

GitHub Actions does the building. You decide when a version is public.

| Workflow | Runs when | Does |
| :--- | :--- | :--- |
| [App](.github/workflows/app.yml) | The app changes on `master` or in a pull request | Runs every test and builds all three editions, unsigned |
| [Release](.github/workflows/release.yml) | A tag like `v1.0.0` is pushed | Runs the checks again, signs the APK and the Google Play bundle, and creates a **draft** release |
| [Website](.github/workflows/website.yml) | The website changes, or a release is published | Checks the page, and has Vercel build it again after a release |

Vercel publishes the website by itself on every push to `master`.

## Set up once

**1. The signing key.** Keep `budzy-release.jks` and its password in two safe places. Without them nobody can update an installed Budzy. The alias is `budzy`.

**2. Give GitHub the key.** In PowerShell, with the GitHub CLI signed in:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("$HOME\budzy-release.jks")) | gh secret set SIGNING_KEYSTORE_BASE64 --repo Khaledbahaaeldin/Budzy
```

```powershell
gh secret set SIGNING_STORE_PASSWORD --repo Khaledbahaaeldin/Budzy
```

The second command asks for the password without showing it.

**3. Let a release refresh the website.** In Vercel, open the project's **Settings, Git, Deploy Hooks** and create a hook for the branch `master`. Then store its address:

```powershell
gh secret set VERCEL_DEPLOY_HOOK --repo Khaledbahaaeldin/Budzy
```

Without this, press **Redeploy** in Vercel after each release.

**4. Try it.** On GitHub, open **Actions, Release, Run workflow**. It signs the files and creates no release.

## Make a version

1. In `app/build.gradle.kts`, set `versionName` and `versionCode`. Version 1.2.3 has the code 10203.
2. Write `docs/releases/v1.2.3.md`. It becomes the release text, and the app shows it to people who update.
3. Write `fastlane/metadata/android/*/changelogs/10203.txt`, at most 500 characters each.
4. Merge into `master` and wait until **App** is green.
5. Tag it:

   ```sh
   git tag v1.2.3
   git push origin v1.2.3
   ```

6. Open the draft under **Releases**, install the APK on a phone, and press **Publish release**. Leave "pre-release" off: Budzy's update check and the website ignore those.

BudBuddy's old tags `v1.0` to `v1.9.0` are still in this repository, so a new version cannot reuse one of those names, such as `v1.1.1`.

## Stores

- **Obtainium** reads GitHub Releases, so there is nothing to upload. Keep one APK per release.
- **Orion Store** also reads GitHub Releases. Submit the repository address once with **Submit app** in Orion.
- **Google Play** needs the `google-play-bundle` file from the Release run. When you create the app there, choose to upload your own app signing key, so versions from Google Play and GitHub can replace each other.
