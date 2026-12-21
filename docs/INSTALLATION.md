# Installation and updates

Download the APK from this repository's Releases page, not the separate Android
patch or Android TV project. The 0.1.5 community preview file is
`MovieBox-Android-App-0.1.5.apk`; installed label MovieBox; package
`org.emransm.moviebox.phone`; Android 6/API 23 minimum.

If Android blocks installation, check free space and the browser/file-manager
installation permission. An incompatible signature or a different project cannot
update this app in place. Do not uninstall a working app just to bypass a signature
mismatch if you need its private library. Report the package/version instead.

To update, use Me -> Check for updates, or the repository Releases page.
Successful automatic checks are spaced twelve hours apart. Failed or limited checks
wait for their saved retry time. Reminders respect their setting, wait during
playback, and offer Update or Later. Starting in 0.1.4, Update starts an in-app download. Android still asks you to confirm installation.

Version 0.1.5 retains the package and signing certificate. Updating 0.1.4 in place preserved the saved library and tested preferences on an emulator. The owner's physical update is still pending. The updater requires a newer APK from a published GitHub release outside the draft and prerelease channels. Version 0.1.5 remains a community preview on this channel.

Before an update, you can use **Me -> Back up library** to save your list and
progress. Restoring a backup previews a merge before you confirm. Downloaded
videos and another app's private data are not transferred. Keep backups private.

Missing subtitle/audio/quality choices can reflect the source itself. Try another
available source or quality, verify the connection, then report the exact title,
season/episode and app version. Do not include personal tokens or private URLs.

## Updating with 0.1.4 and newer

Use Me -> Check for updates. Update downloads inside MovieBox; Cancel stops an unfinished download. When Ready to install appears, tap Install and confirm in Android. Android 8+ may first ask you to allow installs from MovieBox; return and tap Install afterward. You can revoke that permission later. An older installed version retains its older update interface until it is updated. Do not uninstall to update if you want to preserve the local library.

Rate-limit or connection failures do not mean a new version was installed or that playback is unavailable. The app waits for the server's retry time before making another update check.

## Links, notifications and legal information in 0.1.5

**Episode alerts and the daily roundup are paused.** The catalogue service is declining requests from the notification server. “Show alerts connected” confirms that your preferences reached the server. The release webhook passed a signed GitHub ping. Delivery of the first public release alert remains unverified. Use **Me → Check for updates** to check manually.

Use Me -> Notifications for optional push alerts and Me -> About MovieBox for offline privacy and library licenses. Push starts off and Android 13+ requires permission; no Google Play services means push is unavailable, not that video or manual updates must stop working. See [notification timing and limits](NOTIFICATIONS.md). Exact-title links require 0.1.5 or later; older versions cannot gain link handling from a website change alone.
