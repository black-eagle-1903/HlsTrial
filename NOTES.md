# Trial notes

## Questions to answer before choosing the final architecture
1. Can the problem sites be downloaded from Android at all?
2. Do `MediaExtractor` / `MediaMuxer` turn HLS segments (TS and fMP4, also with separate
   audio) into a correct MP4?

Devices: Huawei MediaPad T5 (Android 8) and Samsung Galaxy Tab A9+ (Android 16).

## Stage 1 (this version): find and diagnose
- In-app browser records playlist requests and their headers.
- Master playlists are expanded to every variant and track.
- The first bytes of the init section and first segment show the real format.
- A successful request is repeated without cookie, without Referer/Origin and with only
  User-Agent, to see what the server requires.

## Stage 2: download
Choose quality and audio, download, remux to MP4, save to a chosen folder (SD card).

## Known limits
- Playlists without `m3u8` in the address are only guessed from words such as `playlist`,
  `master`, `manifest` or `/hls`. The request list in the report helps to find missed ones.
- WebView does not expose every header the browser sends.
- Addresses with one-time tokens may fail when read a second time.
- Up to 12 captured playlists and 16 children per master are analysed.

## Out of scope
DRM or encrypted content (detected and reported only), CAPTCHA solving, login or paywall
bypass, live streams, byte ranges, resume, background download.

## Security
Only `http` and `https`. No JavaScript bridge. Non-web redirects are blocked.
Authorization and custom headers stay on the host they were seen on; other hosts get
only the origin of a Referer. The in-app browser runs the page's scripts and ads:
do not sign in there and do not accept downloads or installs.
