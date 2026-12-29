# HlsTrial

Small Android trial app (Java, no third-party libraries, Android 8.0+).
It opens a web page, records the playlists the player asks for, analyses them
and produces a diagnostic report. It does not download videos yet (see `NOTES.md`).

## Install
1. Download `HlsTrial.apk` from the latest release, or from Actions → latest run → Artifacts.
2. Uninstall any older copy first: every build is signed with a new debug key.
3. Open the APK and allow installation from this source.

## Use
1. Type a page address, press **Open** and start the video.
2. **Playlists: N** shows what was captured. Press it, then **Analyse captured playlists**.
3. Tap a result to copy its address or a `curl` command.
4. **Export** → save, share or preview the diagnostic report. Analyse first for a full report.

A playlist address can also be pasted into the address field.

## Release
On GitHub: Releases → Draft a new release → new tag such as `v0.2.0` → Publish.
The workflow builds the app and attaches the APK to that release.
The tag gives the version name; the run number gives the version code.

## Privacy
Captured addresses, headers and cookies stay in memory. Browser cookies and site data
are cleared when the app starts. The exported report has host names, file extensions,
playlist tags, header names and the browser's User-Agent. It has no URL paths, queries,
cookie values or other header values. "Copy" puts full values on the clipboard.

Do not commit reports or real addresses to this repository.

`reference/` holds an earlier remux app's source. It is not compiled.

Experimental. Use it only for content you are allowed to download. No DRM, login or paywall bypass.
