# OpenCord roadmap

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
- [ ] Reworked profile/status sheet (status, custom status, account switcher)
- [ ] Settings: appearance (theme, density), notifications, privacy basics

### Messages
- [ ] Media viewer (zoom, swipe between images, video playback, save/share)
- [ ] Upload attachments (pick, camera, paste), with progress
- [ ] Mark as read / unread, unread and mention badges on guilds and DMs
- [ ] Jump to replied message, jump to present
- [ ] Invite, sticker and forwarded-message rendering; polls; components (buttons)
- [ ] Message search
- [ ] Emoji picker and custom emoji in the input; mention autocomplete (@user, #channel, :emoji:)
- [ ] Typing indicator

### Guilds and channels
- [ ] Permissions (hide what can't be seen or done)
- [ ] Threads and forum channels
- [ ] Server folders, server and channel settings basics
- [ ] Friends list, friend requests, user profiles

### Platform
- [ ] Push notifications (Discord sends them through FCM to the official app only, so this
      needs a gateway-based approach while the app runs, or a foreground service; to decide)
- [ ] Voice channels (join, mute, deafen)
- [ ] Performance pass on release builds (baseline profile, list item stability)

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
  item list), so a registry can add entries.
- Keep everything Discord-specific (models, endpoints, client identity) out of UI code, so a
  plugin or theme never has to depend on internals that change with Discord updates.
