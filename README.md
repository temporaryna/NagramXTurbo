<div align="center">
  <img src="logo.png" width="96" alt="Nagram X Turbo logo">
</div>

# Nagram X Turbo

A fork of the [Nagram X](https://github.com/risin42/NagramX) **Telegram client for Android** with bug fixes and focused UX tweaks — no flashy widgets, just the small things that make everyday use a bit nicer. Separate package (`nu.gpu.nagramxturbo`), keystore and remote-config: an independent app that installs alongside Nagram X or the official Telegram client (chats are shared per account).

Grown from Nagram X [12.10.0-a6c7d0a](https://github.com/risin42/NagramX/commit/a6c7d0aec95f829a63aaa7bc591b8e809af84636) (the project is now archived). The fork layer now sits on the official Telegram client source, and the branch history follows upstream: the repository is synced to Telegram [13.4.6 — 4a0740dc](https://github.com/TelegramMessenger/Telegram-Android/commit/4a0740dc2a41e53bbb563eee9dafdcf3999bb8d7), so each new Telegram release merges in directly over the previous one.

Turbo updates on its own — in-app updates work independently of Nagram X.

## Features (vs Nagram X)

- **Photos as documents** (attach menu): the photo menu item switches between "Send as document" and "Send as photo"; a tap asks "Just this once" or "Always", and "Always" remembers the mode. With documents saved, the regular Send button sends photos without compression and the picker header shows a gray "As document" note; the default stays regular photos, and videos, live photos and spoilers are unaffected.
- **Hidden chats (PIN zone)**: hide selected chats behind a PIN — they vanish from the chat list, unread counters, search and forwarding targets until unlocked (long-press the Chats tab; an optional hold gesture on the tab shows them in 5 seconds and hides in 2, off by default; with the bottom tab bar hidden, the same toggle sits in the chat list menu). While unlocked the Chats tab is struck through, leaving the app or the auto-lock timer re-hides everything, screenshots are blocked; notifications and incoming calls are masked (normal / without content / pseudonym / silent) with per-chat and standard pseudonyms; zone settings hold the password, fingerprint, auto-lock, masking modes, a hidden chats manager (search, pseudonyms, unhide) and a red reset action; nothing appears anywhere until a password is set.
- **Landscape calls**: the call window follows the system auto-rotate on every device; the outgoing video keeps tracking how you hold it.
- **Video call display modes**: a button next to the call controls cycles how the peer's video fits the screen — the full frame with black bars or edge-to-edge fill (remembered across calls); pinch zoom keeps its scale when you let go, and your own preview thumbnail shows the whole camera frame instead of a crop.
- **Share sheet**: folder tabs with an animated swipe between folders, remembers the last opened folder, forwarding toggles (hide sender / hide caption / silent / comment position before-after), "Send later" and "Send when online", forward from protected chats as copies (ask / always / never; missing media downloads in the background with a progress notification and the copies are sent when ready; the ask covers the media viewer, profile shared-media tabs and the audio player too), edit the message text before forwarding (changed text is sent as a copy; the pencil is available in the share sheet, beside the comment field in the chat picker and in the preview bar menu), copies reference the original media on the server when possible (no re-download, albums as one group; the background download queue remains the fallback), rich posts with structured content are forwarded as full copies too — no author header, media by reference, the hide-caption toggle strips them to their media, and the text edit opens the rich editor (on free accounts the app asks before converting a rich post to plain text), text formatting in the comment field (long-press to select and style). The media viewer's forward menu, the message menu, the multi-select menu, the profile media bar and the audio player all offer a Fast forward item for this share sheet; the selection bar's right button is configurable (Forward / Fast forward / no-quote) via long-press like the left one.
- **Complex animations toggle** (Turbo → Animations): one switch turns off the heavy per-frame effects — the profile avatar "droplet", screen-open blur, fireworks and message loading skeletons — for smoother scrolling on older devices; on low-performance devices it is enabled out of the box. The "Blur and glass" row next to it mirrors Telegram's own blur/liquid-glass power-saving switches in both directions.
- **Online status dots** (Turbo → Chat settings): one setting picks the presence dots in the chat list — none, only the green online dot, or online plus the colored recently-online dots (yellow, orange, red by how long ago the person was online); in group chats the recent dots follow the online switch.
- **Turbo settings section**: all Turbo settings in one place — app icon picker, input bar (iOS), action button style, media viewer, forwarding, animations, deleted messages and fonts, next to the Nagram X settings groups.
- **Hide News tab & ads** (Turbo → News, both off by default): the first toggle removes the News tab from the bottom bar (Chats opens first; the News button inside channels stays available), the second one removes the sponsored posts from the News feed.
- **Disable swipe between folders** (Turbo → Folder tabs, off by default): swiping across the chat list no longer switches folders; tapping the tabs still does.
- **Speed boosts** (Turbo → Network, off by default): download lifts limits to Premium level — big files download faster without a Premium subscription, and stories, audio and secret-chat files download faster too; the upload boost sits next to it. Experimental: server limits may sometimes slow downloads back down.
- **Deleted messages**: per-category save settings (text and media for private chats, channels and groups) as a checkbox list directly in the settings — no more hidden popups; all categories are on by default. Saved messages blend into the chat history page by page while scrolling, and their media downloads gradually as you browse (or immediately, with the new toggle).
- **About screen**: the project's own links — the Turbo channel and GitHub — plus the current build version; also opens from the Settings version menu.
- **App icon**: 15 exclusive themes in three picker sections (Standard / Turbo / Hidden easter egg), the Turbo theme as the new default, classic themes with a "modern" look (full background, bigger plane), monochrome icons sized for the system stroke, notification mark follows the app icon (or Telegram / NekoX), test notification by long-pressing the preview; switching applies instantly on tap with an optional restart, and the mark matches the icon's visual style (classic icons use the plain Telegram plane).
- **iOS-style input bar** (Turbo → Input Bar, off by default): glass capsule field with round button bubbles — three independent toggles (button placement, iOS appearance, compact mode). The slow mode wait timer in the send slot is always a round dial: it starts full, melts counter-clockwise as the wait goes down (countdown in the middle), matches the send button size in both bar looks, and opens the boost bypass on tap when available.
- **Input bar text size** (Turbo → Input Bar): turn "Same as chat" off and pick a separate 12–30 text size for the message input field; changes apply to the open chat instantly, with a live "Hello" preview in the input bar mock above the setting. The same size is used by every message-typing field outside the chat bar — the media send caption, the attach menu, gallery and file picker captions, the share sheet comment and the group-call chat — and by the search fields: chats list, in-chat, settings, shared media, emoji and stickers.
- **Action button style** (Turbo → Input Bar): Accent / Neutral / White for the send, voice and apply buttons everywhere they show (input bar in glass form, share sheet / photo picker / attach menu / rich editor as a solid circle); replaces the white-send toggle. The neutral and white styles come with a "Button outline" toggle — a thin outline colored like the button icon (theme palette), in both themes and both bar looks; the accent style has no outline.
- **Hide AI button** (Turbo → Input Bar, off by default): hides the AI button that appears over the input field on long texts (chat bar, media captions in the send sheet, attach menu and photo viewer) so it can't be tapped by accident; a saved rich draft keeps its button.
- **Hide encryption emoji in calls** (Turbo → Calls, off by default): the emoji row shown in calls that looks like an encryption status — one-on-one calls show no row, group calls keep the "Encrypted" cell but without the emoji.
- **Avatar corners** (Turbo → Avatar corners): a slider sets how much avatars are rounded everywhere — the chat list, profile, search, drawer, members, headers and story rings; 100% keeps the circle (default), 0% makes them square. A preview with four sample avatars and four presets (Circle / Rounded / Almost square / Square) sit in the section, and the change applies on the spot.
- **Hide pinned messages bar** (Turbo → Chat Settings, off by default): removes the pinned messages bar at the top of the chat.
- **Auto-mute on join** (Turbo → Notifications, off by default): every channel or group you join — Join button, search or an invite link — starts muted; unmute it manually whenever you want.
- **Message date in bubbles** (Turbo → Media, off by default): the sending date next to the time in every message — no need to open the message details to see when it was sent; date format selector (9 patterns with a live preview in the settings).
- **Custom fonts**: pick by category (Regular / Bold / Italic / Mono), import your own `.ttf`/`.otf` from chat, text size in every input field, optional synthetic thickening of bold text without a real bold weight.
- **Numeric-id profile links**: the `tg://openmessage?user_id=`, `tg://user?id=` and `t.me/@id` links our profile sheet copies now open the chat even for users not in your local cache (server-side resolve); broken links show a clear message.
- **In-chat search by user id**: in group and supergroup search, type `from:<id>` (or `id:<id>`) and press search — all messages from that sender, even one who left the group or is only known by id (from a forwarded message, an admin log); words after the id search inside their messages; unknown ids are resolved on the server.
- **Media viewer**: swipe GIFs with photos and videos (toggle, off by default), instant swipe in large chats, optional scroll-to-seen-photo on close, seamless video handoff (opens at preview position, resumes on close/scroll-back; off by default), auto-rotate button (off / fit content / always), Photo HDR toggle (on by default), editor pencil auto-downloads missing media (progress dialog, asks for files over 100 MB) and is available for videos too.
- **Deleted messages**: save with filtering by chat category.
- **Base build**: a ToS-friendlier APK without the disputable features (deleted/edited saving, ghost mode, last seen history, regex filters, protected-forward, local premium), published side by side with the regular one, with its own in-app update channel. Base builds identify themselves with a "_base" suffix in the version number; the version string in settings is two lines (architecture and build type on the second line).
- **App updates**: in-app check and download of new builds (manual + automatic, once a day); beta channel — every staging build arrives as a regular in-app update, switchable right in the update screen.
- **Bookmarks manager** in the chats menu (instead of a settings link).
- **Folders**: edit folder membership from the chat list — add or remove chats to/from any folder in one go.
- **Audio**: background music pauses or ducks when playing videos, voice messages, and round videos (resumes after).

Full list & history — [CHANGELOG.md](CHANGELOG.md).

## Download

- [Latest release](https://github.com/temporaryna/NagramXTurbo/releases/latest) — APKs for `arm64-v8a` (64-bit) and `armeabi-v7a` (32-bit); in-app update picks the right one automatically
- [Telegram channel](https://t.me/nagramxturbo) — dev builds

## Discussion & support

- [4pda topic](https://4pda.to/forum/index.php?showtopic=1123710)
- [Report a bug](https://github.com/temporaryna/NagramXTurbo/issues)

## Verify APK

- Package name: `nu.gpu.nagramxturbo`
- Signing certificate SHA-256: `97:A8:4E:DE:76:3B:91:F4:F3:C8:6D:AD:1F:27:BD:1A:20:61:84:81:4A:DA:B1:B5:B7:10:13:45:E8:E6:AE:8D`

## Build

You will require Android Studio, Android NDK 27.2.12479018 and Android SDK 36/37.

1. Clone with submodules (third_party — ffmpeg/dav1d/libvpx — are submodules):
   ```bash
   git clone --recursive https://github.com/temporaryna/NagramXTurbo.git
   ```
   Already cloned without submodules:
   ```bash
   git submodule update --init --recursive
   ```
2. Put `TELEGRAM_APP_ID` / `TELEGRAM_APP_HASH` and keystore creds in `local.properties` (see the [Nagram X](https://github.com/risin42/NagramX) build guide).
3. `./gradlew :TMessagesProj:assembleStaging` (or `assembleRelease`).

## Acknowledgments

Based on [Nagram X](https://github.com/risin42/NagramX).
