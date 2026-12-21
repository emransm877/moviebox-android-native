# Open a specific title or episode

MovieBox Android App 0.1.5 adds links that open a title and, for a series, an exact season and episode. Earlier installed versions do not support these links and need an update first.

Public format:

`https://emransm877.github.io/moviebox-projects/watch/?subjectId=2188973988783817112&season=5&episode=1`

Native format:

`moviebox://watch?subjectId=2188973988783817112&season=5&episode=1`

The public link format depends on the website watch page being deployed. Until it is available, use the native link on an Android device with 0.1.5 installed. HTTPS links are not claimed as verified Android App Links; browser and Android defaults may leave them on the web page. A published website alone cannot add incoming-link support to older APKs.

Only numeric subject IDs and optional positive season/episode numbers are accepted. Episode requires season. Duplicate or unknown parameters, fragments, embedded credentials, external hosts and source URLs are rejected. The app obtains metadata and availability through its existing service adapter; a link grants no account access or service entitlement.

An explicit requested season/episode overrides a different saved episode. Saved progress for the chosen episode is retained. If the selected season or episode is unavailable, the app shows that result without automatically playing another season. A link with a season but no episode starts the first available episode in that season; a series link without either starts its first available episode. A transient detail failure retains the requested selection on Retry.

Share sends the current selection's public link. Offline files share the project website instead of a device-private file path.

Validation is recorded separately for parser/unit tests, packaged manifest handling, emulator fixtures and real-service behavior. No physical-device installation is implied by emulator evidence.
