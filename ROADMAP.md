# OpenCord roadmap

Full prioritized backlog: see [BACKLOG.md](BACKLOG.md).

**1.0.0 = daily-drivable:** everything you'd normally do in the official Android app works,
looks and feels at least as good, and the app needs as little upkeep as possible.
Until then versions are 0.x.

## Done (0.1.0)

- Fork identity (`tools.senko.opencord`), release signing, modern toolchain
- Client identity matching the official Android app (only `discordVersionName`/`discordVersionCode` need bumping)
- Login (captcha, 2FA), gateway with resume/reconnect, messages (read, send, reply, edit, delete, react)
- DMs, member list, settings (account, log out, app icon, about)
- Links and code in messages, image/GIF link embeds, Material You splash and themed icon

## Required for 1.0.0

### Accounts and settings
- [ ] Multi-account: add accounts, switch between them, log out of one
      (built: each account keeps its own cookies and token, switching resets in-memory state,
      logging out of one continues with another; still to be tested with two accounts on a phone)
- [ ] Reworked profile/status sheet (status, custom status, account switcher)
- [x] Settings: appearance (light/dark/system, dynamic color, pure black)
- [ ] Settings: message density, notifications, privacy basics

### Messages
- [ ] Media viewer (zoom, swipe between images, video playback, save/share)
- [x] Upload attachments (photo picker, files), with progress
- [ ] Attachments from the camera and the clipboard
- [x] Unread and mention badges on guilds and DMs; channels marked read while viewed
- [x] Manual mark as read / unread
- [x] Jump to replied message, jump to present; older messages load on scroll
- [x] Day separators and a "new messages" divider
- [ ] Invite, sticker and forwarded-message rendering; polls; components (buttons)
      (done: stickers, forwards, polls with voting, invite links open a join dialog; left: invite cards, components)
- [ ] Message search
- [x] Emoji picker for reactions (unicode)
- [ ] Emoji picker in the input; custom emoji; mention autocomplete (@user, #channel, :emoji:)
      (done: autocomplete for all three, with custom emoji; left: the picker in the input)
- [x] Typing indicator

### Guilds and channels
- [x] Permissions: hidden channels and categories, message actions, read-only channels
- [ ] Permissions: remaining checks (reactions, attachments, mentions)
- [x] Threads and forum channels
- [ ] Server folders, server and channel settings basics
- [x] Friends list, friend requests, user profiles

### Platform
- [x] Crash log: the last crash is saved and shown in Settings → About, so it can be read
      without adb. Gateway event handlers that throw are logged and skipped instead of crashing.
- [ ] Push notifications: done as an opt-in foreground service that keeps the gateway open, with
      Discord's mute/mention rules, reply and mark-read; still to be tested with a second account
- [ ] Voice channels (join, mute, deafen)
- [ ] Performance pass on release builds (baseline profile, list item stability).
      Done so far: chat items no longer read the whole list, batched reaction queries.
      A custom baseline profile showed no measurable gain on the emulator (full AOT wasn't
      faster either), so it's not set up yet; worth re-measuring on a real phone.

## Later

- Plugins and themes (see below)
- Tablet / foldable layouts

## Architecture notes for plugins and themes

Built with these in mind now, so adding them later doesn't mean a rework:

- **Themes:** all colors and shapes come from `MaterialTheme` (`ui/theme`); no hard-coded colors
  in screens except for content that's Discord's own (role colors, link color). A theme is then
  a color scheme + shapes + typography that `OpenCordTheme` picks instead of the dynamic or
  default scheme. Theme files can be plain JSON (color tokens), loaded at runtime.
- **Plugins:** features talk to Discord only through the stores (`store/`), the gateway's
  `events` flow and `DiscordApiService`. That's where plugins hook in:
  - read events from `DiscordGateway.events` and store flows,
  - add message decorations and actions through registries (message menu items, chat input
    actions, settings pages) rather than editing screens,
  - run sandboxed (separate class loader, an API surface we version), with the plugin list in
    settings.
  Screens should therefore keep building their menus/lists from data (like the message menu's
  item list), so a registry can add entries. `MessageActionRegistry` (Koin) is the first:
  the message menu is built from it and the built-in actions register there too.
- **Themes, now:** `OpenCordTheme` takes an `OpenCordThemeSpec` (light/dark color schemes,
  shapes, typography); the user's light/dark/dynamic/pure-black choice comes from
  `AppearanceManager`. Screens use color-scheme tokens (`surfaceContainer*`) rather than
  tonal elevation, so a theme fully controls them.
- Keep everything Discord-specific (models, endpoints, client identity) out of UI code, so a
  plugin or theme never has to depend on internals that change with Discord updates.
