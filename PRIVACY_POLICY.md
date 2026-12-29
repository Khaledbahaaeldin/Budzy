# Privacy Policy for Budzy

**Effective Date:** December 30, 2026

This privacy policy applies to the **Budzy** app (hereby referred to as "Application") for mobile devices that was created as an open-source project. This service is provided "AS IS".

## Information Collection and Use

Budzy is designed to be privacy-conscious. The Application does not collect, store, or transmit your personal data to our servers. All processing is done locally on your device or via direct requests to designated third-party APIs.

### Permissions Requested

To provide its core functionality, the Application requires the following permissions:

* **Bluetooth (BLUETOOTH, BLUETOOTH_ADMIN, BLUETOOTH_CONNECT, BLUETOOTH_SCAN):** Finds, connects to and controls your Galaxy Buds or Soundcore earbuds. It is never used to work out where you are (`neverForLocation`).
* **Notifications (POST_NOTIFICATIONS):** Shows the notification with the battery levels and noise modes. The version from GitHub also shows one when there is an update.
* **Notification access (BIND_NOTIFICATION_LISTENER_SERVICE), optional:** Reads which song is playing, for music rules. If you choose the action "Read notifications", your notifications are also read aloud on the phone by its own text-to-speech engine. Budzy does not store their content or send it anywhere.
* **Answer phone calls (ANSWER_PHONE_CALLS), optional:** Answers or declines a call when you choose that action for a gesture.
* **Background work and start with the phone (FOREGROUND_SERVICE, FOREGROUND_SERVICE_CONNECTED_DEVICE, RECEIVE_BOOT_COMPLETED, WAKE_LOCK):** Keeps the connection, the rules and the widgets working.
* **Internet (INTERNET, ACCESS_NETWORK_STATE):** Used only for the services below.

Budzy also checks whether Galaxy Wearable, Samsung's earbud apps or the Soundcore app is installed, so it can tell you which app may take the connection. The answer stays on your phone.

## Third-Party Services

* **Apple iTunes Search.** When a song has no genre, Budzy sends its title and artist to Apple to look the genre up. You can turn this off in Settings. See [Apple's privacy policy](https://www.apple.com/legal/privacy/).
* **GitHub.** The version of Budzy from GitHub asks GitHub for the newest release when you open the app, when you tap the update check, and once a day in the background. You can turn the daily check off in Settings, under About. The Google Play and F-Droid editions do not. See [GitHub's privacy statement](https://docs.github.com/site-policy/privacy-policies/github-privacy-statement).

As with any request on the internet, these services see your IP address.

## Soundcore reports

If your Soundcore model is not supported, Budzy can prepare a report about it. It leaves out your Bluetooth address, and it goes nowhere unless you share it yourself.

## Data Retention Policy

The Application does not retain any user-provided data on external servers. Settings, custom EQ rules, and preferences are stored locally on your device and are removed when you uninstall the Application or clear its data.

## Children

The Application does not address anyone under the age of 13. The Application does not knowingly collect personally identifiable information from children under 13 years of age. 

## Changes to This Privacy Policy

We may update our Privacy Policy from time to time. Thus, you are advised to review this page periodically for any changes. We will notify you of any changes by posting the new Privacy Policy on this page.

These changes are effective immediately after they are posted on this page.

## Contact Us

If you have any questions or suggestions about our Privacy Policy, do not hesitate to contact us by opening an issue on the project's GitHub repository.
