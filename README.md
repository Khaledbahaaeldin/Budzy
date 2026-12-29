# Budzy

[![Latest Release](https://img.shields.io/github/v/release/Khaledbahaaeldin/Budzy?style=flat-square)](https://github.com/Khaledbahaaeldin/Budzy/releases)

<img src="icon.png" alt="Budzy icon" width="100"/>


Budzy is a Material 3 Expressive redesign of [BudBuddy](https://github.com/BenEgeDeniz/BudBuddy) by Ben Ege Deniz: an open-source alternative to the Samsung Galaxy Buds Manager. It brings advanced features to your earbuds to give you full control over your listening experience. Built with Jetpack Compose and modern Android architecture.

## Features

- **Head Gestures:** Control your device with custom head movements.
- **Dynamic Rules:** Auto-adjust your equalizer and noise control based on your currently playing music.
- **Diagnostics & Tracking:** Built-in earbud fit test, wear state monitoring, and "Find My Earbuds".
- **Advanced Controls:** Seamless noise control (with Quick Settings tile integration), sound balance tuning, and a global app search.

## Requirements

- **Android 10** or newer.
- A compatible pair of Galaxy Buds or Soundcore earbuds (see below).

## Earbud Support

| Earbud Model | Core Features | Head Gestures |
| :--- | :--- | :--- |
| **Galaxy Buds 4 Pro** | ✅ Supported | ✅ Supported |
| **Galaxy Buds 4** | ✅ Supported | ✅ Supported |
| **Galaxy Buds 3 Pro** | ✅ Supported | ⚠️ Experimental |
| **Galaxy Buds 3** | ✅ Supported | ⚠️ Experimental |
| **Galaxy Buds 3 FE** | ✅ Supported | ❌ Not Supported |
| **Galaxy Buds 2 Pro** | ✅ Supported | ⚠️ Experimental |
| **Galaxy Buds 2** | ✅ Supported | ⚠️ Experimental |
| **Galaxy Buds FE** | ✅ Supported | ❌ Not Supported |
| **Galaxy Buds On** | 🧪 Untested | ❌ Not Supported |
| **Galaxy Buds Core** | 🧪 Untested | ❌ Not Supported |
| **Galaxy Buds Pro** | 🧪 Untested | ❌ Not Supported |
| **Galaxy Buds Live** | 🧪 Untested | ❌ Not Supported |
| **Galaxy Buds+** | 🧪 Untested | ❌ Not Supported |
| **Galaxy Buds** | 🧪 Untested | ❌ Not Supported |
| **soundcore P20i / P25i / R50i** | 🧪 Untested | ❌ Not Supported |
| **soundcore P30i** | 🧪 Untested | ❌ Not Supported |
| **soundcore Liberty 4 NC** | 🧪 Untested | ❌ Not Supported |
| **soundcore Liberty 5** | 🧪 Untested | ❌ Not Supported |

Untested pairs are built from [GalaxyBudsClient](https://github.com/timschneeb/GalaxyBudsClient)'s protocol notes and
checked against messages captured from real earbuds, except the Buds Core, which are treated like the Buds FE, and the Buds On, for which only the notes exist. Nobody has tried any of them with this app yet. Reports are welcome.

Soundcore support is built from [OpenSCQ30](https://github.com/Oppzippy/OpenSCQ30) and checked against replies recorded from real earbuds.
Budzy shows only what each pair can do: the P20i has no noise modes. Other Soundcore pairs, the Liberty 5 Pro included, are not supported yet;
Budzy connects to them and offers a report you can share, with your Bluetooth address left out.

## Building from Source

This project uses standard Android build tools. To build it locally:
1. Clone the repository.
2. Open the project in Android Studio.
3. Build the project using Gradle.

## Download & Installation

Download the APK from [GitHub Releases](https://github.com/Khaledbahaaeldin/Budzy/releases). Budzy has its own app ID, so it installs next to BudBuddy.

## Contributing

We welcome contributions from the community! 

If you'd like to contribute, please read our [Contributing Guidelines](CONTRIBUTING.md) first. It contains important information about our strictly enforced branching strategy (`dev` -> `staging` -> `master`), code quality standards, and PR requirements.

- **Bug Reports & Feature Requests:** Please use the provided [Issue Templates](.github/ISSUE_TEMPLATE) when opening a new issue.
- **Security:** If you find a security vulnerability, please refer to our [Security Policy](SECURITY.md) for reporting instructions.
- **Community:** We expect all participants to adhere to our [Code of Conduct](CODE_OF_CONDUCT.md).

## Acknowledgments

Budzy is built on [BudBuddy](https://github.com/BenEgeDeniz/BudBuddy) by Ben Ege Deniz and contributors. See [NOTICE.md](NOTICE.md) for what changed.

The approach to controlling the earbuds via Bluetooth bytes was learned from the fantastic work done in the [GalaxyBudsClient](https://github.com/timschneeb/GalaxyBudsClient) project. Huge thanks to the maintainers for their work on the protocol! Everything about Soundcore earbuds was learned from [OpenSCQ30](https://github.com/Oppzippy/OpenSCQ30) by Oppzippy and contributors.

## License

This project is licensed under the [GNU General Public License v3.0](LICENSE).