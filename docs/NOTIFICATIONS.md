# Optional MovieBox alerts

**Episode alerts and the daily roundup are paused.** The catalogue service is declining requests from the notification server. “Show alerts connected” confirms that your preferences reached the server. The release webhook passed a signed GitHub ping. Delivery of the first public release alert remains unverified. Use **Me → Check for updates** to check manually.

Version 0.1.5 build 8 includes optional alerts. Open **Me → Notifications** to manage them. Notifications, followed-show alerts and daily roundups start off. Android 13 and newer require system permission. Push delivery needs Google Play services and a network connection. In-app update checks work independently.

## How alerts are designed to work

- App updates: only a newly published non-prerelease project APK with valid public metadata/digest can qualify. Tap the alert to recheck the trusted GitHub release. No push supplies an APK URL, downloads silently or installs automatically.
- Followed shows: use the series alert control, then allow followed-show alerts in Notifications. A new episode alert opens its exact public title, season and episode. Explicit selection overrides a different saved episode without erasing progress.
- Daily roundup: optional, at 7 PM Bangladesh time (UTC+6) for all subscribers. It summarizes newly observed listings, not a personalized recommendation feed.

Episode and roundup alerts can show matched catalogue artwork in Android's collapsed thumbnail and expanded picture. Artwork is best-effort: a usable text alert is posted first, and a failed/slow image does not suppress it. Update alerts use your selected local MovieBox logo. Dismissed alerts are not intentionally recreated by a later artwork update.

## Planned timing after catalogue access resumes

The service is designed to poll followed-show metadata on a rotating list, with capacity for 200 shows. Planned detection intervals are about 11 minutes for established follows and up to about 23 minutes for an initial check. Initial snapshots do not send old-episode floods. New-title discovery checks the latest 30 movie listings and 30 TV listings every 15 minutes; more additions between checks can be missed. The first discovery snapshot is quiet.

Those timings describe server observation, not guaranteed arrival. Google Play services, Android notification settings, battery management, offline devices and service errors may delay or prevent delivery. A newly published GitHub commit is not itself a downloadable app release.

## Privacy and troubleshooting

Google processes installation/messaging identifiers and selected public topics after consent. The owner-operated registry receives a random installation ID, followed public show IDs and roundup preference; it does not receive the FCM device token. No Google Analytics SDK is added. See PRIVACY.md for the complete current description.

If alerts do not arrive, check Allow notifications, the relevant alert category and Android's notification permission/system setting. Check Google Play services and the network. You can still use Me -> Check for updates. Unfollow all shows keeps My list and playback progress. Turning alerts off disables messaging initialization and requests token deletion; an offline removal can take time to reach services.

## What was tested

An Android 16 emulator received a direct Firebase message. Tapping it opened the requested title, season and episode. Separate tests checked permission grant and denial and showed matched artwork in controlled examples of collapsed and expanded notifications. Physical devices, broadcast delivery and the visual system prompt remain unverified. See [validation details](VALIDATION.md).

Version 0.1.4 cannot receive these alerts. When 0.1.5 appears in Releases, use **Me → Check for updates** and choose your notification settings after installation.
