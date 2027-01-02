<p align="center"><img src="packaging/logo/ownmusic-logo.png" width="260" alt="OwnMusic Music Player"></p>

<p align="center"><strong>All your music in one app, without ads and without an account.</strong><br>
Android phones and tablets (<code>arm64-v8a</code>)<br>
OwnMusic 01.2027.01 · Developed by Shyam Adsul</p>

## Download OwnMusic 01.2027.01

| Device | File |
| --- | --- |
| Android phone or tablet (`arm64-v8a`, Android 8 or newer) | [OwnMusicV01.2027.01.apk](https://github.com/shyamadsul/OwnMusic/releases/download/v2027.01.01/OwnMusicV01.2027.01.apk) |

All releases: https://github.com/shyamadsul/OwnMusic/releases

## The interface

Frosted glass, soft colour that follows your music, and one calm design on every screen.

### OwnMusic V12.2026 on Android

<table>
<tr>
<td width="50%" valign="top" align="center"><strong>Home · V12.2026</strong><br><br><img src="docs/images/android-home-122026.png" width="100%" alt="OwnMusic V12.2026 Android Home"></td>
<td width="50%" valign="top" align="center"><strong>Settings · V12.2026</strong><br><br><img src="docs/images/android-settings-122026.png" width="100%" alt="OwnMusic V12.2026 Android Settings"></td>
</tr>
<tr>
<td width="50%" valign="top" align="center"><strong>Sound &amp; Bass (0–5) · V12.2026</strong><br><br><img src="docs/images/android-sound-bass-122026.png" width="100%" alt="OwnMusic V12.2026 Android Sound and Bass slider"></td>
<td width="50%" valign="top" align="center"><strong>About · V12.2026</strong><br><br><img src="docs/images/android-about-122026.png" width="100%" alt="OwnMusic V12.2026 Android About"></td>
</tr>
<tr>
<td width="50%" valign="top" align="center"><strong>Player Tera Mera Viah</strong><br><br><img src="docs/images/11781_2_8erz.jpg" width="100%" alt="Android player Tera Mera Viah"></td>
<td width="50%" valign="top" align="center"><strong>Controls Night 5%</strong><br><br><img src="docs/images/android-controls-2011.jpg" width="100%" alt="Android Controls Night 5%"></td>
</tr>
</table>

## What's new in OwnMusic 01.2027.01

Install OwnMusic 01.2027.01 over your existing build to keep your library, playlists, downloads, and settings.

- **Version update.** Bumped the app to `01.2027.01` (`versionCode 20270101`).
- **In-app update compatibility (`2.0.21` & `12.2026`).** Published the GitHub Release under tag `v2027.01.01` (year-first) so existing `2.0.21` and `12.2026` installs automatically detect and install `OwnMusicV01.2027.01.apk` in-app, and updated `Updates.newer()` to normalize both `MM.YYYY[.RR]` and `YYYY.MM[.RR]` tags to `[year, month, patch]` so `01.2027.01` recognizes `v2027.01.01` as current and compares future updates accurately across year boundaries.
- **Live Bass slider.** Changing the Bass boost slider (`0` to `5`) in *Settings → Sound → Playback* now updates sound immediately while dragging instead of waiting for release.
- **Audio cache & streaming reliability.** Switched partial download tracking in `SongCache` to per-piece offsets so seeking doesn't lose progress, hardened file reopen/close error handling, added a missing-file safeguard, and cancelled superseded stream searches on refresh.
- **Library import & handoff fixes.** Preserved existing `sound` and `settings` during library import while merging Bluetooth `deviceSounds`, fixed play-history deduplication (`t to i`), isolated concurrent handoff uploads with unique temp files cleaned up on close, and normalized Windows path separators in uploaded filenames.
- **Bluetooth & updater safety.** Avoided overwriting manual EQ tweaks on Bluetooth disconnect, re-applied Bluetooth profiles after exiting car mode, prioritized A2DP/BLE speaker/BLE headset detection, logged HTTP `400` dropped ListenBrainz listens with exact single-occurrence queue removal, and cleaned old update files only after verifying the new download (with a `copyTo` fallback).
- **Android stability & concurrency.** Synchronized the secret cache, replaced the shared `renewing` mutex with a `ReentrantReadWriteLock` + `AtomicBoolean` so playback lookups don't block, completed pending permission requests and cleared picker callbacks on finishing `onDestroy()`, reset `LoadService` state when `startForeground` fails, replaced `hashCode()` `PendingIntent` request codes in `LoadService` and `Widget` with fixed mappings, and consumed the `"downloads"` intent extra.
- **UI polish & desktop fixes.** Fixed nullable ID handling in *In numbers* (`LookBack`), refreshed `WaveBar` every 4 seconds instead of every playback tick, narrowed `NowPlaying` state collection and fixed analyzer warnings, stabilized playlist drag-to-reorder keys, fixed `Home` seed and smart-playlist cache keys, cached `ffmpeg` sample-rate probing off-lock, and wrapped Windows SMTC COM `free()` calls in `try/finally`.

<details>
<summary>Previous highlights (V12.2026)</summary>

- **New OwnMusic logo & branding.** Replaced the launcher icon, monochrome vector icon, TV banner, widgets, notifications, desktop icons, in-app badge, and README branding with the glowing OwnMusic vinyl waveform logo.
- **Version update.** Bumped the full app to `12.2026` (`versionCode 202612`) with support for both `v` and `V` prefixes in GitHub release tags and updates served from `shyamadsul/OwnMusic`.
- **Bass boost slider (0–5).** Added a Bass slider under *Settings → Sound → Playback* (`0` to `5`, step `0.5`) that auto-enables Studio sound when raised above `0`.
- **Smooth karaoke wipe & waveform seek bar.** Unlocked fluid progress-wipe fill on line-synced lyrics and upgraded `WaveBar` to rounded vertical waveform bars with played/buffered states and drag scrubbing.
- **Visual polish & softer onboarding.** Added directional shimmer skeletons, a time-of-day Home header tint, hero carousel cover parallax with page dots, carousel edge fades, marquee Mini-Player titles, non-flickering mood chips on pull-to-refresh, and a compact dismissible welcome strip.
- **Smart playlists & playlist tools.** Added local *Most played this month*, *Forgotten favorites*, and *Offline lossless* playlists, plus *Edit details* (name, description, custom cover picker) and drag-to-reorder tracks in user playlists.
- **Shareable In Numbers card.** Export a Wrapped-style 1080×1350 listening summary image card directly from *In numbers*.
- **Player controls & audio profiles.** Added an active A–B loop pill on Now Playing, quick `−100 ms / +100 ms` lyrics timing nudge buttons, and automatic per-Bluetooth-device EQ profile switching under *Settings → Sound*.
- **Jump back in & diagnostics.** Added a recently opened albums/playlists/concerts shelf on Home and an in-app diagnostics log viewer (Copy/Clear) under *Settings → Updates*.
- **Performance & stability.** Narrowed Compose state slices, extended the frame-rate watchdog beyond TV with a *Reduce visual effects* toggle, added stable lazy-list keys, fixed PiP request-code collisions, enforced `Locale.ROOT` formatting, removed unsafe `!!` checks, and split `Pages.kt` into focused files.

</details>

## Music from everywhere

- Songs, albums, artists, playlists, charts, new releases and moods from YouTube Music
- Lossless concerts in FLAC, many in 24-bit, from the Internet Archive
- Free albums in FLAC under Creative Commons licences, and free classical recordings from Wikimedia Commons, each with its licence and maker
- 50,000 radio stations, some of them lossless
- Music files on your device, and your own Navidrome or Subsonic server
- Playlists and liked songs brought over from Spotify, Apple Music and YouTube Music with the file each service gives its users, and public playlists by link from YouTube Music, Deezer, Tidal, JioSaavn and Gaana. No password needed; unsure matches are shown for checking

## Sound

- Studio with a ten-band equaliser, a parametric one, bass boost slider (0–5), clarity, width and room
- Measured corrections for 8,800 headphones
- No gap between songs, or a crossfade of up to 12 seconds
- Even loudness, and an untouched path for lossless files
- Exact USB DAC output on Android 14 or later
- Slowed, sped up, higher or lower, 8D, and a sing-along mode

## Yours

- One floating search for songs, pages and your own library, on every device
- Lyrics that follow the voice, with a search for every line
- Endless stations, sleep timer, downloads with cover and lyrics inside the file
- Android Auto, widget, small floating player, voice search
- Automix that joins songs beat on beat, and a part of a song repeated for practice
- Lyrics translated line by line, in Latin letters for many scripts, or shared as a picture
- Liked songs downloaded by themselves, talking in music videos skipped (can be turned off), optional ListenBrainz history, HTTP and SOCKS5 proxy
- Updates from inside the app, each checked before it is installed

## What to know

- YouTube Music itself is not lossless, up to about 160 kbps. True lossless comes from your own files, your own server, the FLAC concerts and FLAC radio stations.
- The app talks directly to the services it plays from. It has no server of its own, no advertising and no tracking.
- Install OwnMusic 01.2027.01 over your existing build and your library, playlists, and settings stay intact.
- The GitHub Release uses tag `v2027.01.01` so previous `2.0.21` and `12.2026` builds detect the update automatically inside the app (`2027 > 12` and `2027 > 2`). Once installed, the app reports version `01.2027.01`, recognizes `v2027.01.01` as up to date, and handles both `MM.YYYY[.RR]` and `YYYY.MM[.RR]` tags going forward.

## Build it yourself

JDK 21 and, for Android, the Android SDK.

```bash
./gradlew :android:assemblePhoneRelease :android:assembleTvRelease
./gradlew -Pdesktop :desktop:run
```

Skipped parts come from [SponsorBlock](https://sponsor.ajay.app), whose data is under CC BY-NC-SA 4.0.

Licence: [GPL-3.0](LICENSE). The licences of the building blocks are in [licences/LICENCES.txt](licences/LICENCES.txt).

Made by **Shyam Adsul** · [@shyamadsul on GitHub](https://github.com/shyamadsul)
