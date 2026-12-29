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
  <img src="https://img.shields.io/badge/Status-Preview-B3541E?style=for-the-badge" alt="Status: preview">
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-GPL--3.0-006871?style=for-the-badge" alt="License: GPL 3.0"></a>
</p>

<p align="center">
  <a href="#what-it-does">What it does</a> &nbsp;|&nbsp;
  <a href="#supported-earbuds">Supported earbuds</a> &nbsp;|&nbsp;
  <a href="#what-has-really-been-tested">What is tested</a> &nbsp;|&nbsp;
  <a href="#known-limits">Known limits</a> &nbsp;|&nbsp;
  <a href="#get-it">Get it</a> &nbsp;|&nbsp;
  <a href="#help-test">Help test</a>
</p>

Budzy is a full redesign of [BudBuddy](https://github.com/BenEgeDeniz/BudBuddy) by Ben Ege Deniz, drawn from scratch in Material 3 Expressive with spring motion. It started because Samsung's own app does not work on every phone, such as those with custom ROMs. It talks to the earbuds directly over Bluetooth.

> [!IMPORTANT]
> Budzy is a preview. It knows 18 models, but only the **Galaxy Buds2 Pro** is in regular use with it so far. The tables below say exactly how sure we are about each of the others.

<p align="center">
  <img src="docs/images/screens.webp" alt="Four screens: home with the battery ring, music rules, head gestures and tiled settings" width="100%">
</p>

## What it does

**Every day**

- **Battery ring.** Left, right and, where the earbuds report it, the case, around a 3D picture of your own pair, in your own color. 57 finishes are drawn, limited editions included.
- **Noise modes.** Off, ANC, Adaptive and Transparent, with strength and volume where the earbuds have them.
- **Equalizer.** The presets on your earbuds, and up to three curves of your own on pairs that accept them.
- **Music card.** See what is playing, pause it or skip it.

**Automatic**

- **Music rules.** Match a word in the title, artist or genre, and Budzy switches the equalizer and the noise mode. The first match wins.
- **Head gestures.** Record a nod or a shake, then choose what it does: music, calls, noise modes, opening an app, reading notifications aloud and more. Movement filters mute gestures while you walk or ride.
- **Wear actions.** Run a list of actions when you put both earbuds in or take one out.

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
| <img src="docs/images/models/soundcore_liberty_5_white.webp" height="40" alt=""> | **Liberty 5** | 🟡&nbsp;Untested | Earbuds and case | ANC, Transparent | 22 |

Music rules work on these four as well. Head gestures, wear actions, custom EQ, fit test, sound balance and Find earbuds are not available on Soundcore.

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
| **Soundcore** | ❌ | Checked against replies recorded from real pairs by OpenSCQ30 |

Automated tests cover the message formats, the rules, the equalizer and the screens in light and dark. They cannot prove that a real pair answers the way we expect, which is why the tables above are strict.

**Phones:** Android 10 or newer is required. The Note 20 Ultra is the main test phone, so reports from other phones help too.

## Known limits

- **Galaxy Wearable takes the earbuds back.** If it is installed, the connection may drop. Turn it off or uninstall it, together with its Galaxy Buds add-on. The Soundcore app may do the same on Soundcore pairs.
- **360 Audio and head gestures share one motion sensor.** Turn 360 Audio off to use gestures. On the Buds2 Pro and Buds2, double tapping the earbud edge needs that sensor too.
- **No firmware updates.** You need the maker's own app for those.
- **HearID stays safe.** On Soundcore, music rules never replace a HearID profile. Only a preset you tap does.

## Get it

There is no public release yet. Previews go to testers first, and the first download will appear under [Releases](https://github.com/Khaledbahaaeldin/Budzy/releases). Until then you can build it yourself:

```sh
git clone https://github.com/Khaledbahaaeldin/Budzy.git
cd Budzy
./gradlew assembleGithubDebug
```

You need JDK 21 and the Android SDK. The APK lands in `app/build/outputs/apk/github/debug`. Budzy has its own app ID, so it installs next to BudBuddy.

**First start**

1. Pair the earbuds in Android's Bluetooth settings.
2. Turn off Galaxy Wearable or the Soundcore app if you have it.
3. Open Budzy, allow Bluetooth, and choose your earbuds and their color.
4. Allow notification access if you want music rules. It is how Budzy sees which song is playing.

## Help test

Have a pair marked 🔵 or 🟡? Ten minutes with it is the most useful thing you can give this project. Try these and [open an issue](https://github.com/Khaledbahaaeldin/Budzy/issues/new/choose) with your model, phone and Android version:

- [ ] It connects, and stays connected after closing and opening the case
- [ ] The battery numbers look right
- [ ] Every noise mode changes what you hear
- [ ] Every equalizer preset changes the sound
- [ ] Widget and notification follow the app

"Everything works" is a valuable report too: it moves your pair to 🟢.

## Privacy

Budzy has no account, no ads and no server of its own. Your settings stay on the phone. When a song has no genre, Budzy can look it up with Apple's iTunes search, which sends the song's details. You can turn that off in Settings. More in the [privacy policy](PRIVACY_POLICY.md).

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

Run the tests with `./gradlew testGithubDebugUnitTest`.

</details>

## Thanks

- [BudBuddy](https://github.com/BenEgeDeniz/BudBuddy) by Ben Ege Deniz and contributors, the app Budzy is built on.
- [GalaxyBudsClient](https://github.com/timschneeb/GalaxyBudsClient) by Tim Schneeberger, for how to talk to Galaxy Buds.
- [OpenSCQ30](https://github.com/Oppzippy/OpenSCQ30) by Oppzippy and contributors, for how to talk to Soundcore earbuds.

Budzy is made by [Khaled Bahaaeldin](https://github.com/Khaledbahaaeldin) and shared under the [GNU General Public License v3.0](LICENSE). [NOTICE.md](NOTICE.md) lists what changed from BudBuddy and what is included. Budzy is not made by or connected to Samsung or Anker, and the earbud pictures are our own drawings, not theirs.
