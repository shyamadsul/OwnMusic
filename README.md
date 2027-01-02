<p align="center"><img src="packaging/logo/ownmusic-logo.png" width="260" alt="OwnMusic Music Player"></p>

<p align="center"><strong>All your music in one app, without ads and without an account.</strong><br>
Android phones and tablets (<code>arm64-v8a</code>)<br>
OwnMusic 2027.01.04 · Developed by Shyam Adsul</p>

## Download OwnMusic 2027.01.04

| Device | File |
| --- | --- |
| Android phone or tablet (`arm64-v8a`, Android 8 or newer) | [OwnMusicV2027.01.04.apk](https://github.com/shyamadsul/OwnMusic/releases/download/v2027.01.04/OwnMusicV2027.01.04.apk) |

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

## What's new in OwnMusic 2027.01.04

Install OwnMusic 2027.01.04 over your existing build (`2.0.21`, `12.2026`, `01.2027.01`, `2027.01.02`, or `2027.01.03`) to keep your library, playlists, downloads, and settings.

- **Version update.** Bumped to `2027.01.04` (`versionCode 20270104`) so all previous builds detect this release automatically inside the app.
- **Home Top Card: location trending, favourite songs & recent releases.** Upgraded `PhoneSpotlightHero` and desktop/tablet/TV `AlbumStage` to interleave **top trending songs for your selected location** (`YtMusic.charts()`), your **favourite songs** (`liked` / most repeated), and **recent releases** (`YtMusic.newReleases()`) right at the top of Home with badge labels and direct one-tap playback.
- **Live region sync.** Synced `YtMusic.region` and `YtMusic.language` on `HomePage()` and prioritized trending song shelves when picking the location chart shelf.

<details>
<summary>Previous highlights (2027.01.03, 2027.01.02, 01.2027.01 &amp; V12.2026)</summary>

### 2027.01.03

- **Smarter voice search.** Android Auto voice search now strips filler phrases and checks **Liked songs**, **Downloads**, **On this device**, **Recent**, **Radio**, **user playlists**, **smart playlists**, and **saved artists/albums**, then YouTube Music **artists/albums** before falling back to song search (*Settings → In the car → Playback*).
- **Pinned quick-play favorites on Android Auto Home.** Pin up to 6 playlists, smart mixes, Liked songs, Downloads, local files, or Radio from *Settings → In the car → Android Auto → Pinned car favorites* to show them first under **Pinned** on Home.
- **Offline commute mode.** New toggle under *Settings → In the car → Android Auto* filters Home, Library, Shuffle, Smart playlists, Radio, and voice search to downloaded and on-device tracks for low-signal drives and tunnels.
- **Live car library sync & safe disconnect.** Automatically refreshes Android Auto browse trees (`700 ms` debounce) when likes, downloads, playlists, or car settings change while connected, and added *Pause on car disconnect* under *Settings → In the car → Car mode* so playback stops instead of jumping to the phone speaker.
- **Open Mappls launcher.** Added *Navigation → Open Mappls* under *Settings → In the car* (`com.mmi.maps`, `com.mappls.maps`, `com.mappls.auto`) to launch Mappls Maps directly or open its Play Store page when not installed.

### 2027.01.02

- **Music video playback on phone & tablet.** Added a *Play music videos* toggle under *Settings → In the car → Video* that extracts ≤ 720p video streams (`Streams.videoOf`) and overlays a muted ExoPlayer `TextureView` synced to OwnMusic's audio engine in Now Playing, with a corner **Video / Cover** toggle and automatic fallback to cover art. Android Auto stays audio-only while driving.
- **Compliant parked-only car video screen.** Added `CarVideoActivity` (no `distractionOptimized` metadata, optional `android.car` library, `values-car-v30` cutout config, explicit Back/Close buttons, and `safeDrawing` insets) gated by `CarUxRestrictionsManager`. When driving restrictions activate or the screen leaves foreground, video hides and pauses immediately while audio continues uninterrupted.
- **Car Bass boost override.** Added *Bass boost in the car* (`Same as usual` or `0–5`) under *Settings → In the car → Playback*, applying live in car mode and restoring your previous sound on disconnect.
- **Android Auto browsing & playback controls.** Added *Android Auto layout* (`Standard`, `Compact list`, `Cover grid`), *Smart car playlists* (*Most played this month*, *Forgotten favorites*, *Offline lossless*), *Show Bass quick action in car* (one-tap Bass toggles in Android Auto's *Sound* tab), *Radio after queue in the car*, and *Voice search plays immediately*.

### 01.2027.01

- **In-app update compatibility (`2.0.21` & `12.2026`).** Published under tag `v2027.01.01` and updated `Updates.newer()` to normalize both `MM.YYYY[.RR]` and `YYYY.MM[.RR]` tags to `[year, month, patch]`.
- **Live Bass slider.** Changing the Bass boost slider (`0` to `5`) in *Settings → Sound → Playback* now updates sound immediately while dragging instead of waiting for release.
- **Audio cache & streaming reliability.** Switched partial download tracking in `SongCache` to per-piece offsets so seeking doesn't lose progress, hardened file reopen/close error handling, added a missing-file safeguard, and cancelled superseded stream searches on refresh.
- **Library import & handoff fixes.** Preserved existing `sound` and `settings` during library import while merging Bluetooth `deviceSounds`, fixed play-history deduplication (`t to i`), isolated concurrent handoff uploads with unique temp files cleaned up on close, and normalized Windows path separators in uploaded filenames.
- **Bluetooth & updater safety.** Avoided overwriting manual EQ tweaks on Bluetooth disconnect, re-applied Bluetooth profiles after exiting car mode, prioritized A2DP/BLE speaker/BLE headset detection, logged HTTP `400` dropped ListenBrainz listens with exact single-occurrence queue removal, and cleaned old update files only after verifying the new download (with a `copyTo` fallback).
- **Android stability & concurrency.** Synchronized the secret cache, replaced the shared `renewing` mutex with a `ReentrantReadWriteLock` + `AtomicBoolean` so playback lookups don't block, completed pending permission requests and cleared picker callbacks on finishing `onDestroy()`, reset `LoadService` state when `startForeground` fails, replaced `hashCode()` `PendingIntent` request codes in `LoadService` and `Widget` with fixed mappings, and consumed the `"downloads"` intent extra.
- **UI polish & desktop fixes.** Fixed nullable ID handling in *In numbers* (`LookBack`), refreshed `WaveBar` every 4 seconds instead of every playback tick, narrowed `NowPlaying` state collection and fixed analyzer warnings, stabilized playlist drag-to-reorder keys, fixed `Home` seed and smart-playlist cache keys, cached `ffmpeg` sample-rate probing off-lock, and wrapped Windows SMTC COM `free()` calls in `try/finally`.

### V12.2026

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
- Install OwnMusic 2027.01.04 over your existing build and your library, playlists, and settings stay intact.
- Year-first release tags (`v2027.01.04`) ensure `2.0.21`, `12.2026`, `01.2027.01`, `2027.01.02`, and `2027.01.03` builds all detect updates automatically inside the app.
- Android Auto keeps media playback audio-only while driving. *Play music videos* runs on phone/tablet inside Now Playing, and *Parked-only video in car* uses `CarUxRestrictionsManager` on supported Android Automotive OS displays.

## Build it yourself

JDK 21 and, for Android, the Android SDK.

```bash
./gradlew :android:assemblePhoneRelease :android:assembleTvRelease
./gradlew -Pdesktop :desktop:run
```

Skipped parts come from [SponsorBlock](https://sponsor.ajay.app), whose data is under CC BY-NC-SA 4.0.

Licence: [GPL-3.0](LICENSE). The licences of the building blocks are in [licences/LICENCES.txt](licences/LICENCES.txt).

Made by **Shyam Adsul** · [@shyamadsul on GitHub](https://github.com/shyamadsul)
