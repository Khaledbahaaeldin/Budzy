<p align="center">
  <img src="docs/images/banner.webp" alt="Budzy, the open source home for Galaxy Buds and Soundcore, with 3D earbuds turning inside an expressive shape" width="100%">
</p>

<p align="center">
  <b>Noise control, sound, battery, music rules and head gestures for your earbuds, in one app.</b><br>
  No Galaxy Wearable, no account, no ads.
</p>

<p align="center">
  <a href="https://budzy.vercel.app"><img src="https://img.shields.io/badge/Website-budzy.vercel.app-006871?style=for-the-badge" alt="Website"></a>
  <img src="https://img.shields.io/badge/Android-10_and_newer-006871?style=for-the-badge&logo=android&logoColor=white" alt="Android 10 and newer">
  <a href="https://github.com/Khaledbahaaeldin/Budzy/releases/latest"><img src="https://img.shields.io/github/v/release/Khaledbahaaeldin/Budzy?style=for-the-badge&label=Release&color=006871" alt="Latest release"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-GPL--3.0-006871?style=for-the-badge" alt="License: GPL 3.0"></a>
</p>

<p align="center">
  <a href="#download">Download</a> &nbsp;|&nbsp;
  <a href="#what-it-does">What it does</a> &nbsp;|&nbsp;
  <a href="#supported-earbuds">Supported earbuds</a> &nbsp;|&nbsp;
  <a href="#what-has-really-been-tested">What is tested</a> &nbsp;|&nbsp;
  <a href="#known-limits">Known limits</a> &nbsp;|&nbsp;
  <a href="#questions">Questions</a> &nbsp;|&nbsp;
  <a href="#build-it-yourself">Build it</a>
</p>

<p align="center">
  <a href="https://budzy.vercel.app/#film"><img src="docs/images/noise-loop.webp" alt="Street noise stops with one tap, then comes back as calm waves" width="100%"></a><br>
  <a href="https://budzy.vercel.app/#film">Watch the 32 second film, with sound</a>
</p>

Budzy is a full redesign of [BudBuddy](https://github.com/BenEgeDeniz/BudBuddy) by Ben Ege Deniz, drawn from scratch in Material 3 Expressive with spring motion. It started because Samsung's own app does not work on every phone, such as those with custom ROMs. It talks to the earbuds directly over Bluetooth.

> [!IMPORTANT]
> Budzy is young. It knows 18 models, but only the **Galaxy Buds2 Pro** is in regular use with it so far, and a tester has tried the **Soundcore Liberty 5**. The tables below say exactly how sure we are about each of the others.

<p align="center">
  <img src="docs/images/screens.webp" alt="Four screens: home with the battery ring, music rules, head gestures and tiled settings" width="100%">
</p>

## Download

You need Android 10 or newer.

| From | Status | Updates |
| :--- | :--- | :--- |
| [**GitHub Releases**](https://github.com/Khaledbahaaeldin/Budzy/releases/latest) | The main source, signed by us | Budzy tells you when there is a new version, also with a notification |
| [**Obtainium**](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/Khaledbahaaeldin/Budzy) | Takes the same file from GitHub | Obtainium finds and installs them |
| **Orion Store** | Planned, not listed yet | |
| **Google Play** | Planned, waiting for a developer account | |

<p>
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/Khaledbahaaeldin/Budzy"><img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" alt="Get it on Obtainium" height="54"></a>
</p>

**With GitHub:** open the latest release, download `Budzy-<version>.apk`, open it, and allow your browser to install apps if Android asks.

**With Obtainium:** tap the badge on your phone, or add `https://github.com/Khaledbahaaeldin/Budzy` as an app. No filter is needed, because every release has one APK.

**Check your download (optional):** each release lists the SHA-256 of the APK and of the certificate it was signed with. The certificate stays the same in every version from GitHub.

### First start

1. Pair the earbuds in Android's Bluetooth settings.
2. Turn off Galaxy Wearable or the Soundcore app if you have it.
3. Open Budzy, allow Bluetooth, and choose your earbuds and their color.
4. Allow notification access if you want music rules. It is how Budzy sees which song is playing.

**Android will not let you allow notification access?** Android 13 and newer block it for apps installed from a file. Open Android's settings for Budzy, tap the three dots, choose **Allow restricted settings**, and try again.

**Coming from a preview?** Budzy installs next to it. Set it up once more, then uninstall the preview so the two do not compete for the earbuds.

## What it does

**Every day**

- **Battery ring.** Left, right and, where the earbuds report it, the case, around a 3D picture of your own pair, in your own color. 57 finishes are drawn, limited editions included.
- **Noise modes.** Off, ANC, Adaptive and Transparent, with strength and volume where the earbuds have them.
- **Equalizer.** The presets on your earbuds, and up to three curves of your own on pairs that accept them.
- **Music card.** See what is playing, pause it or skip it.

**Automatic**

- **Music rules.** Match a word in the title, artist or genre, and Budzy switches the equalizer and the noise mode. The first match wins.
- **Head gestures.** Record a nod or a shake, then choose what it does. Movement filters mute gestures while you walk or ride.
- **Wear actions.** Run a list of actions when you put both earbuds in or take one out.

<details>
<summary><b>Everything a gesture or wear action can do</b></summary>

| Group | Actions |
| :--- | :--- |
| Music | Play, pause, next or previous track, volume up, down or to a set level, say what is playing |
| Noise control | ANC, Adaptive, Transparent or off, or switch between two of them |
| Phone and calls | Answer or decline a call, voice assistant, read notifications aloud |
| Other | Open an app, say something, start the fit test, wait before the next action |

Only the actions your earbuds support are offered.

</details>

**Tools**

- **Find earbuds**, **fit test**, **sound balance** with a short hearing test, and call options.

**Outside the app**

- **Home screen widgets**, a **notification** that is slim when closed and full when open, and a **Quick Settings tile**.
- Light and dark theme, two app icons, and English, Turkish, Azerbaijani and Russian.

<p align="center">
  <img src="docs/images/outside.webp" alt="The home screen widget with batteries and noise modes, and the notification closed and open" width="100%">
</p>

## Supported earbuds

How sure we are:

| Mark | Meaning |
| :---: | :--- |
| 🟢&nbsp;**Tested** | Used with Budzy on a real pair |
| 🔵&nbsp;**Inherited** | On BudBuddy's supported list. Budzy keeps that code, but nobody has confirmed the pair with Budzy yet |
| 🟡&nbsp;**Untested** | Built from protocol notes or recorded messages. Not confirmed on a real pair |

### Samsung Galaxy Buds

| | Model | Confidence | Noise modes | Custom EQ | Head gestures | Fit test |
| :---: | :--- | :--- | :--- | :---: | :---: | :---: |
| <img src="docs/images/models/buds_4_pro_pink_gold.webp" height="40" alt=""> | **Buds4 Pro** | 🔵&nbsp;Inherited | ANC, Adaptive, Transparent | ✅ | ✅ | ✅ |
| <img src="docs/images/models/buds_4_white.webp" height="40" alt=""> | **Buds4** | 🔵&nbsp;Inherited | ANC | ✅ | ✅ | ❌ |
| <img src="docs/images/models/buds_3_pro_silver.webp" height="40" alt=""> | **Buds3 Pro** | 🔵&nbsp;Inherited | ANC, Adaptive, Transparent | ✅ | ⚠️ | ✅ |
| <img src="docs/images/models/buds_3_white.webp" height="40" alt=""> | **Buds3** | 🔵&nbsp;Inherited | ANC | ✅ | ⚠️ | ❌ |
| <img src="docs/images/models/buds_3_fe_gray.webp" height="40" alt=""> | **Buds3 FE** | 🔵&nbsp;Inherited | ANC, Transparent | ❌ | ❌ | ✅ |
| <img src="docs/images/models/buds_2_pro_violet.webp" height="40" alt=""> | **Buds2 Pro** | 🟢&nbsp;**Tested** | ANC, Transparent | ❌ | ⚠️ | ✅ |
| <img src="docs/images/models/buds_2_olive.webp" height="40" alt=""> | **Buds2** | 🔵&nbsp;Inherited | ANC, Transparent | ❌ | ⚠️ | ✅ |
| <img src="docs/images/models/buds_fe_white.webp" height="40" alt=""> | **Buds FE** | 🔵&nbsp;Inherited | ANC, Transparent | ❌ | ❌ | ✅ |
| <img src="docs/images/models/buds_core_white.webp" height="40" alt=""> | **Buds Core** | 🟡&nbsp;Untested | ANC, Transparent | ❌ | ❌ | ✅ |
| <img src="docs/images/models/buds_on_black.webp" height="40" alt=""> | **Buds On** | 🟡&nbsp;Untested | None, open ear | ✅ | ❌ | ❌ |
| <img src="docs/images/models/buds_pro_violet.webp" height="40" alt=""> | **Buds Pro** | 🟡&nbsp;Untested | ANC, Transparent | ❌ | ❌ | ❌ |
| <img src="docs/images/models/buds_live_bronze.webp" height="40" alt=""> | **Buds Live** | 🟡&nbsp;Untested | ANC | ❌ | ❌ | ❌ |
| <img src="docs/images/models/buds_plus_deep_blue.webp" height="40" alt=""> | **Buds+** | 🟡&nbsp;Untested | Transparent | ❌ | ❌ | ❌ |
| <img src="docs/images/models/buds_yellow.webp" height="40" alt=""> | **Buds** (2019) | 🟡&nbsp;Untested | Transparent | ❌ | ❌ | ❌ |

⚠️ Experimental: gestures may miss movements or stop working.
Every pair here also has battery levels, equalizer presets, music rules, wear actions and Find earbuds.
Sound balance works on all of them except the Buds+ and Buds.

### Anker Soundcore

| | Model | Confidence | Battery | Noise modes | EQ presets |
| :---: | :--- | :--- | :--- | :--- | :---: |
| <img src="docs/images/models/soundcore_p20i_white.webp" height="40" alt=""> | **P20i**, also sold as P25i and R50i | 🟡&nbsp;Untested | Earbuds | None | 22 |
| <img src="docs/images/models/soundcore_p30i_white.webp" height="40" alt=""> | **P30i**, also sold as R50i NC | 🟡&nbsp;Untested | Earbuds | ANC, Transparent | 22 |
| <img src="docs/images/models/soundcore_liberty_4_nc_white.webp" height="40" alt=""> | **Liberty 4 NC** | 🟡&nbsp;Untested | Earbuds and case | ANC, Transparent | 22 |
| <img src="docs/images/models/soundcore_liberty_5_white.webp" height="40" alt=""> | **Liberty 5** | 🟢&nbsp;**Tested** | Earbuds and case | ANC, Transparent | 22 |

The Liberty 5 also has a switch for LDAC, in its color and battery page in the settings, and three HearID features: a switch, a page to see and change your profile, and a hearing test of Budzy's own. The HearID features are 🟡&nbsp;untested on a real pair, so copy your profile there before you change it. Music rules work on these four as well. Head gestures, wear actions, custom EQ, fit test, sound balance and Find earbuds are not available on Soundcore.

**Another Soundcore pair, such as the Liberty 5 Pro?** Budzy connects to it but shows no controls. It offers a report you can share instead, with your Bluetooth address left out, so the model can be added.

<p align="center">
  <img src="docs/images/screens-more.webp" alt="Four more screens: Buds4 Pro and Liberty 4 NC in dark theme, the custom equalizer and the wear actions editor" width="100%">
</p>

## What has really been tested

| | On real earbuds | How we know |
| :--- | :---: | :--- |
| **Buds2 Pro** | ✅ | Previews used on a Galaxy Note 20 Ultra with LineageOS. This is where the design feedback and fixes come from |
| **Buds Live** | ⏳ | One tester's connection kept dropping. Reconnecting was added after that and is waiting to be confirmed |
| **Buds4 Pro, Buds4, Buds3 Pro, Buds3, Buds3 FE, Buds2, Buds FE** | ❌ | Listed as supported by BudBuddy, whose protocol code Budzy keeps |
| **Buds Pro, Buds+, Buds** | ❌ | Checked against messages captured from real pairs by GalaxyBudsClient |
| **Buds Core** | ❌ | Treated like the Buds FE, as GalaxyBudsClient does |
| **Buds On** | ❌ | Written from GalaxyBudsClient's notes only |
| **Liberty 5** | ✅ | Connection, battery and noise modes work for a tester with a real pair. The LDAC switch and the presets still need a report |
| **Other Soundcore pairs** | ❌ | Checked against replies recorded from real pairs by OpenSCQ30 |

Automated tests cover the message formats, the rules, the equalizer and the screens in light and dark. They cannot prove that a real pair answers the way we expect, which is why the tables above are strict.

**Phones:** Android 10 or newer is required. The Note 20 Ultra is the main test phone, so reports from other phones help too.

## Known limits

- **Galaxy Wearable takes the earbuds back.** If it is installed, the connection may drop. Turn it off or uninstall it, together with its Galaxy Buds add-on. The Soundcore app may do the same on Soundcore pairs.
- **360 Audio and head gestures share one motion sensor.** Turn 360 Audio off to use gestures. On the Buds2 Pro and Buds2, double tapping the earbud edge needs that sensor too.
- **No firmware updates.** You need the maker's own app for those.
- **HearID stays safe.** On Soundcore, music rules never replace a HearID profile. Only a preset you tap does. Your own version and Budzy's hearing test never change the result of the test in the Soundcore app.

## Questions

<details>
<summary><b>It does not connect, or the connection drops</b></summary>

Another app is probably holding the earbuds. Turn off Galaxy Wearable and its Galaxy Buds add-on, or the Soundcore app, then open Budzy again. If your phone saves battery aggressively, also allow Budzy to run in the background.

</details>

<details>
<summary><b>Music rules never match</b></summary>

Check that notification access is allowed, that the rule is on, and that the player is not on the ignored list in Settings. Rules are read from top to bottom and the first match wins, so drag the important ones up.

</details>

<details>
<summary><b>Head gestures do nothing</b></summary>

Turn 360 Audio off, because it uses the same motion sensor. Movement filters may also be muting gestures while you walk. Not every model has them: see the table above.

</details>

<details>
<summary><b>A button from Samsung's or Anker's app is missing</b></summary>

Budzy only shows what it knows your model can do. If your pair can do more, [open an issue](https://github.com/Khaledbahaaeldin/Budzy/issues/new/choose) with the model and the feature.

</details>

<details>
<summary><b>Will my other brand work?</b></summary>

Not now. Budzy speaks the languages of Galaxy Buds and of the Soundcore models listed here.

</details>

## Help test

Have a pair marked 🔵 or 🟡? Ten minutes with it is the most useful thing you can give this project. Try these and [open an issue](https://github.com/Khaledbahaaeldin/Budzy/issues/new/choose) with your model, phone and Android version:

- [ ] It connects, and stays connected after closing and opening the case
- [ ] The battery numbers look right
- [ ] Every noise mode changes what you hear
- [ ] Every equalizer preset changes the sound
- [ ] Widget and notification follow the app

"Everything works" is a valuable report too: it moves your pair to 🟢.

## Privacy and permissions

Budzy has no account, no ads, no tracking and no server of its own. Your settings stay on the phone. It goes online for two things only:

- **Genre search.** When a song has no genre, its title and artist go to Apple's iTunes search. You can turn this off in Settings.
- **Update check.** The version from GitHub asks GitHub for the newest release when it opens and once a day. The daily one can be turned off in Settings, under About.

| Permission | What it is for |
| :--- | :--- |
| Bluetooth | Finding and controlling your earbuds. Never used for location |
| Notifications | The notification with batteries and noise modes, and a silent one when there is an update |
| Notification access | Seeing which song is playing, and reading notifications aloud if you choose that action. Optional |
| Answer calls | The answer and decline actions. Optional |
| Run in the background and start with the phone | Keeping the connection, the rules and the widgets working |
| Internet | The two things above |

More in the [privacy policy](PRIVACY_POLICY.md).

## Build it yourself

You need JDK 21 and the Android SDK.

```sh
git clone https://github.com/Khaledbahaaeldin/Budzy.git
cd Budzy
./gradlew assembleGithubDebug
```

The APK lands in `app/build/outputs/apk/github/debug`. It is signed with your own debug key, so uninstall Budzy before you switch between your build and ours.

| Edition | For | Difference |
| :--- | :--- | :--- |
| `github` | GitHub and Obtainium | Checks GitHub for updates and tells about them |
| `playstore` | Google Play | Leaves updates to the store |
| `fdroid` | F-Droid | Leaves updates to the store |

**How a version is made:** GitHub Actions runs the tests and builds every edition on each change. A version tag makes it build again from that exact code, sign the APK, and prepare the release with its checksums. [RELEASING.md](RELEASING.md) has every step.

## Contributing

Ideas, bug reports and code are welcome. For anything bigger than a small fix, please open an issue first. [CONTRIBUTING.md](CONTRIBUTING.md) explains how the code is organized, [SECURITY.md](SECURITY.md) how to report a security problem, and the [Code of Conduct](CODE_OF_CONDUCT.md) applies to everyone.

<details>
<summary><b>Where things are in the code</b></summary>

| Path | What is there |
| :--- | :--- |
| `app/src/main/java/.../bluetooth` | Talking to the earbuds. `BudsModel.kt` lists what each model can do |
| `app/src/main/java/.../bluetooth/soundcore` | Soundcore messages, models and presets |
| `app/src/main/java/.../ui` | Screens, widgets and notification, in Jetpack Compose |
| `tools/render-buds` | The hand made 3D earbud models and the page that renders them |
| `tools/readme` | The script that draws the pictures on this page |
| `site` | The website |
| `.github/workflows` | The automatic checks, the signed release and the website check |

Run the tests with `./gradlew testGithubDebugUnitTest`.

</details>

## Thanks

- [BudBuddy](https://github.com/BenEgeDeniz/BudBuddy) by Ben Ege Deniz and contributors, the app Budzy is built on.
- [GalaxyBudsClient](https://github.com/timschneeb/GalaxyBudsClient) by Tim Schneeberger, for how to talk to Galaxy Buds.
- [OpenSCQ30](https://github.com/Oppzippy/OpenSCQ30) by Oppzippy and contributors, for how to talk to Soundcore earbuds.

Budzy is a Bahaa Labs product, made by [Khaled Bahaaeldin](https://github.com/Khaledbahaaeldin) and shared under the [GNU General Public License v3.0](LICENSE). [NOTICE.md](NOTICE.md) lists what changed from BudBuddy and what is included. Budzy is not made by or connected to Samsung or Anker, and the earbud pictures are our own drawings, not theirs.
