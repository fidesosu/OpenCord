# OpenCord backlog

Everything still needed for OpenCord to be a fully working Discord client, grouped by kind and prioritized.
[ROADMAP.md](ROADMAP.md) is the short 1.0 summary; this is the full list. File:line references point at existing TODOs.
Items with a "?" are assumptions that haven't been checked yet. Check them when picking the item up.
**✅** marks what's done (with what's left of it, if anything); **◐** marks partly done.

**Priorities**
- **P0**: blocks daily use. Without it people go back to the official app.
- **P1**: expected in 1.0.
- **P2**: polish, or less common features. Can come shortly after 1.0.
- **P3**: later or optional (plugins, tablets, niche features).

**Next up** (in this order)
1. Background connection: start measuring on a real phone (runs overnight; see Performance)

Later: server folders, invite dialog redesign, a WebRTC + DAVE spike for voice.

---

## 0. Bugs
| Pri | Item | Cause / fix |
|---|---|---|
| P0 | ✅ **Channel highlight didn't follow the open channel after switching servers** | Selecting a server calls `ChannelsViewModel.load()`, which cancels everything in `viewModelScope`, including the `openChannel` observer that moves the highlight. Only going to the DMs and back (another `load()`) refreshed it. The observer now runs in a `longLivedScope`, like `ChatViewModel`'s. |
| P1 | ✅ **Media viewer opening transition** | It slid the whole screen sideways like any other screen. Now the picture grows out of its thumbnail (shared element, `ui/screens/media/MediaTransition.kt`) over a fading black background while the chat stays still; back shrinks it into the thumbnail again, and a swipe down flings it off screen. The viewer shows the chat's already-decoded thumbnail until the original has loaded. |
| P1 | ✅ **Media viewer: a picture dragged down but not dismissed stayed down** | Every drag delta launched its own `snapTo`; one still queued when the finger lifted cancelled the spring back (reproduced on the emulator: a short drag left the picture ~70px off with the controls hidden). The offset is now a plain float set right in the drag callback, and the spring back/fling out runs as a job that a new drag cancels. |
| P2 | ✅ **Long-pressing a picture opened the media viewer** | `AttachmentPicture` and `AttachmentVideoPreview` take an `onLongClick` (`combinedClickable`); the chat passes the message's long-press, so it opens the message menu. Video long-press is untested (no video in the test server). |
| P2 | ✅ **"1 attachments"** in the message menu preview | `message_attachments` and `message_embeds` plurals ("N embeds" was hardcoded too). |
| P2 | **Others see the alt account on web, but the main account on mobile** | Not the client: both accounts send the same Identify (`properties` from `PropertyProvider`, `browser: "Discord Android"`, `os: "Android"`). **Checked 2026-12-04:** with only the emulator connected, `SESSIONS_REPLACE` lists one session for the alt, ours, classified as `client: mobile, os: android`. So Discord accepts the properties, which rules out guesses 2 and 3 as stated, and leaves **another session of the alt being online** when others saw web (a browser tab or desktop app, or one that hadn't timed out yet; others see one platform icon, and mobile only shows when no desktop/web session is online). Next time it shows web: look at `SESSIONS_REPLACE` in a debug build's logcat (`Gateway` tag, every inbound payload is logged) to see which other session is there, and log out other devices if one is. |
| P1 | ✅ **The chat stayed on "An error occurred" after the connection came back** | Seen on a cold emulator start without network. `ChatViewModel` only reloaded the open channel on READY when it had loaded; it now also reloads from `State.Error`, so it loads as soon as the gateway is back (tested with Wi-Fi and data off, then on). The empty channel name in the header was the same failed load. |
| P2 | ✅ **"Copy text" in the message menu for messages without text** | It copied an empty string and still said "copied". Hidden when the content is blank. |
| P1 | ✅ **Jumping to a message from mentions, friends or a link could get lost** | Those screens went back with `replaceAll(Main)`, which builds a new Main entry and a new `ChatViewModel`. The old one, still closing, took the `ChatNavigator` request in its `longLivedScope` and jumped in a chat nobody saw; when the channel was already open nothing moved. `nav.toChat()` pops back to the existing Main entry instead (found while testing search, verified 3/3 on the emulator). |
| P1 | ✅ **Typed text followed you into the next channel** | `ChatInputViewModel` is one instance for the whole chat and never looked at channel switches, so the text (and picked files) stayed in the input when another channel opened, ready to be sent to the wrong place. It now keeps a draft per channel (text, files, picked mentions) and puts it back when that channel opens again; a message that fails to send after switching goes back to its own channel's draft. Drafts live as long as the chat (not across restarts). |
| P1 | ✅ **Links did nothing once the app had been started from a link** | `LinkActivity` shared the app's task affinity, so a cold start from a link made it the task's root. Later links (with `FLAG_ACTIVITY_NEW_TASK`, as browsers send them) only brought that task forward without running `LinkActivity` again. It now has an empty `taskAffinity`, so it never roots the app's task (tested: cold start from a link, then two more links). |

## Fixed along the way
- READY failed to decode when a presence had a numeric activity timestamp (would have broken the whole session once presences were read); READY's presences, relationships and guild settings are now read item by item.
- Messages fetched over REST had no guild id, so the message menu treated them like DM messages (wrong permission checks, wrong links).
- User mentions rendered as `@<user id>`; channel mentions as `#<channel id>`.
- Spoilers were only a black background, readable in dark theme.
- Code blocks added stray blank lines (`AnnotatedString.Builder.toString()` isn't the text).
- Announcement channels weren't shown in the channel list; forum, stage and thread channels were treated as text channels.
- Cached messages lost their mentions (no highlight after a reload).
- The message menu's reply preview showed the message's own text instead of the replied-to one.
- Deleting a message and reacting didn't report failures (no error toast).

## 1. Additions

### Permissions
| Pri | Item | How it works |
|---|---|---|
| P1 | ✅ **Remaining permission checks** | **Status:** Attach Files hides the attach button and ignores pasted images; Add Reactions hides the quick reactions and the picker in the message menu (existing reactions can still be tapped, as in Discord); Use External Emojis greys out other servers' emoji in the picker and quick reactions (`EmojiRules`, shared with the Nitro rule); Mention @everyone adds @everyone/@here to autocomplete. The calculation moved to `PermissionMath` and is unit tested. Only the allowed side was tried on the emulator (the alt can't change permissions in testing_server). Left: timeouts (`communication_disabled_until`), greying locked emoji in `:` autocomplete. |

### Messaging
| Pri | Item | How it works |
|---|---|---|
| P0 | ◐ **Push notifications** | **Status:** done: opt-in background connection (foreground service), notifier with the guild/channel mute and mention rules (unit tested), MessagingStyle per channel, reply and mark-read actions, opening the message. Left: an in-app banner, per-server notification settings in the UI, end-to-end test with a second account. Discord sends FCM pushes only to the official app, so OpenCord uses its own connection. A foreground service (`NotificationService`, type `dataSync`/`specialUse`, persistent low-importance notification) keeps `DiscordGateway` alive while the app is in the background. A `NotificationStore` subscribes to `MessageCreate`. It filters with the guild/channel notification settings from `user_guild_settings` in READY (all / mentions / nothing, muted, suppress @everyone), skips the open channel and the user's own messages, and posts `MessagingStyle` notifications grouped per channel. They support direct reply (`RemoteInput` → `postChannelMessage`) and mark read (`ackMessage`). Add `POST_NOTIFICATIONS`, plus channels per DM and per server, and a settings toggle so the always-on connection is opt-in. |
| P0 | ✅ **Mention autocomplete in the input** | **Status:** @users (member list, gateway member search, friends in DMs), #channels and :custom emoji: with a suggestion list; picked ones are sent as <@id>/<#id>/<:name:id>. Left: unicode :shortcodes:. `ChatInput` watches the text before the cursor for `@`, `#`, `:` and `/`. `@` queries `MemberListStore`/`UsersDao` (and uses `RequestGuildMembers` op 8 with `query` for members that aren't cached), `#` uses `ChannelStore`, and `:` uses unicode and guild emoji. A suggestion popup above the input inserts `<@id>`, `<#id>` or `<:name:id>`, and the input shows them as chips/display names. Parsing stays in `ast/`. |
| P0 | ✅ **Emoji picker in the input + custom emoji** | **Status:** an emoji button in the input opens the picker: Frequently used (kept on the device, `EmojiFrecency`), a tab per server with custom emoji (open server first), and every unicode emoji (AndroidX picker). Custom emoji are sent as `<:name:id>`/`<a:name:id>`; two with the same name get `:name~1:` in the input. Without Nitro (`premium_type`), other servers' and animated emoji are greyed out, in the picker and the quick reaction row. `GUILD_EMOJIS_UPDATE` keeps the lists current. The picker also serves reactions. Left: Discord's own frecency from the protobuf settings (so it matches other devices); custom emoji in the picker are only unit tested, since the test account's server has none. |
| P1 | ✅ **Message search** | **Status:** the search button next to the member list opens a search of the open channel's server (or the open DM): text, plus filter chips that open pickers for From and Mentions (members, found by name through the gateway member search), In (channels), Has (link, embed, file, image, video, sound, sticker, poll), Before and After (date picker). Results are paged by 25 (`offset`), show their channel, open the message menu on long-press, and tapping one jumps to it in the chat. The 202 "indexing" answer is retried (`getIndexed`). Query building is unit tested (`SearchQueryTest`). Tried on the emulator: text, From, Has, Before, paging to the end and the jump; In, Mentions, After and DM search not yet. Left: searching all DMs at once, pinned:/author type filters, sorting by relevance, highlighting the matched words. |
| P1 | ✅ **Attachments from the camera and the clipboard** | **Status:** "Camera" in the attach menu (`TakePicture` into `cache/camera` through a FileProvider). Images pasted or sent from the keyboard (Gboard clipboard, GIF keyboards) become attachments: the chat input is now a `TextFieldState` field with `contentReceiver`, since the older `TextFieldValue` field can't receive images. Received images are copied to `cache/received` right away, as the permission to read them can end before sending. Both folders drop files older than a day. Left: the long-press menu of the input offers no Paste for an image-only clipboard (Compose's text toolbar only pastes text), so pasting goes through the keyboard's clipboard. |
| P1 | ◐ **Message forwarding (render + send)** | **Status:** forwards render under a Forwarded label. Left: sending. Render: parse `message_snapshots` (type 0 with `message_reference.type = 1`) into a `DomainMessageForwarded` with a "Forwarded" header. Send: a "Forward" action in `MessageActionRegistry` opens a channel/DM picker and POSTs with `message_reference { type: 1 }`. |
| P1 | ◐ **Invite rendering + join** | **Status:** invite links open a join dialog (counts, Join). Left: invite cards inside messages. Detect `discord.gg/` / `discord.com/invite/` links, fetch `GET /invites/{code}?with_counts=true` (cached), and show an invite card (icon, name, online/member counts, a Join button → `POST /invites/{code}`). |
| P1 | **Invite dialog redesign** | The "Join a server" dialog looks bad: no server icon shows, and it's a bare AlertDialog. Make it a proper card like Discord's: banner/splash if any, the server icon (check why `guild.icon` doesn't render: wrong CDN URL or a missing field in the invite response), name, verified/partner badge, online and member counts with colored dots, the channel it leads to, who invited you, and a full-width Join button with a loading state; already-joined servers say "Joined" and open the server instead. The same card is used for invite links inside messages. |
| P1 | ◐ **Stickers** | **Status:** stickers render (PNG/APNG/GIF; Lottie shows its name). Left: sending. Render: `sticker_items` → PNG/APNG/GIF through the CDN (Lottie through `lottie-compose`, or a placeholder at first). Send: a sticker tab in the picker, sent as `sticker_ids` in `MessageBody`. |
| P1 | ◐ **Polls** | **Status:** polls render with results and voting (optimistic). Left: live MESSAGE_POLL_VOTE events, creating polls. Render `poll` (question, answers, vote bars, expiry), vote with `PUT /channels/{c}/polls/{m}/answers/@me`, and update live through `MESSAGE_POLL_VOTE_ADD/REMOVE`. Creating polls is P2. |
| P1 | **Message components (buttons, selects)** | Parse `components` (action rows, buttons, string selects; later components v2: containers, text displays, media galleries). Link buttons open the URL. Interaction buttons POST `/interactions` (type 3) with session_id and nonce, show a loading state, and show `INTERACTION_FAILURE`. |
| P1 | **Slash commands** | `/` in the input fetches `GET /channels/{id}/application-commands/search` (or the guild application command index), lists the commands, and shows an option form for arguments. It sends `POST /interactions` (type 2). The "is thinking…" deferred state comes from message flags. |
| P1 | ✅ **Manual mark read / unread** | **Status:** channel long-press Mark as read, server long-press Mark server as read (ack-bulk), message menu Mark unread (stops auto-read until the channel is reopened). Channel long-press → "Mark as read" (`ackMessage` with the last message id). Message menu → "Mark unread" (ack with the previous message id and `manual: true`, which updates `UnreadStore`). Server long-press → "Mark server read" (`POST /read-states/ack-bulk`). |
| P1 | ✅ **Remaining message types** | **Status:** recipient add/remove, calls, renames, icon changes, pins, boosts, follows, thread created, stage events. Left: thread starter, auto-mod, poll result. `ChatLoaded.kt:397` and `MessageMenuPreviewMessage.kt:96` only render Default/Reply/Join. Add system messages: pins (6), calls (3), recipient add/remove (1/2), channel name/icon change (4/5), boosts (8–11), follows (12), thread created (18), thread starter (21), auto-mod (24), stage events, poll result (46). Each is a one-line system row with an icon, and the type enum in `ApiMessageType` gets extended. |
| P1 | ✅ **Remaining markdown** | **Status:** headings, -# subtext, lists, quotes, <t:…> timestamps, role mentions, slash-command mentions, tap-to-reveal spoilers; user/channel mentions show names. Left: syntax highlighting, >>> quote bar on every line. `ast/rule` has bold/italic/underline/strike/spoiler/code/links/mentions/emotes. Missing: headings `#/##/###`, `-#` subtext, lists (`-`, `*`, `1.`), block quotes `>` / `>>>`, timestamps `<t:123:R>` (formatted locally, relative ones re-render), role mentions `<@&id>` (role color; the TODOs in `ApiMessage.kt:64` and `EntityMessage.kt:51`), slash-command mentions `</name:id>`, and syntax highlighting in code blocks. Spoilers need a tap to reveal (check that `SpoilerNode` hides the text). |
| P1 | ◐ **Reaction details** | **Status:** long-press a reaction to see who reacted. Left: MESSAGE_REACTION_REMOVE_EMOJI, super reactions. Long-press a reaction → a sheet listing who reacted (`GET /channels/{c}/messages/{m}/reactions/{emoji}`). Also handle `MESSAGE_REACTION_REMOVE_EMOJI` (commented out in `EventName.kt`). Super reactions show as their own style. |
| P1 | ✅ **Mentions/@everyone highlighting** | **Status:** messages mentioning the user directly, through one of their roles or @everyone get a yellow tint and a bar on the left. |
| P2 | Create polls, "send as silent" (`@silent` → flag 4096), and suppress embeds (flag 4) | Input menu options that set `flags` on `MessageBody`. |
| P2 | Voice messages (render + record) | Render: attachment flag `IS_VOICE_MESSAGE` with a waveform and player. Record: a hold-to-record mic button, OGG/Opus via `MediaRecorder`, uploaded with `duration_secs` and `waveform`. |
| P2 | Message link previews | `discord.com/channels/g/c/m` links render as a quote card and open the message in place. |
| P2 | ◐ **Draft persistence per channel** | **Status:** drafts are kept per channel while the app runs (see Bugs). Left: keeping them across restarts. |
| P2 | Bookmarks / "saved messages" (local), and copying text/links/IDs | Message menu actions (Copy ID needs a developer-mode setting). |

### Guilds, channels, social
| Pri | Item | How it works |
|---|---|---|
| P0 | ✅ **Threads** | **Status:** thread channel types, gateway events, list under their channel, threads sheet (active + archived), create from a message, open/back navigation, thread permissions. Left: join/leave, thread starter preview on messages. Add channel types 10/11/12 to `DomainChannel` mapping. Threads come from `GUILD_CREATE.threads` and `THREAD_CREATE/UPDATE/DELETE/LIST_SYNC/MEMBER(S)_UPDATE`. The channel list shows joined active threads under their parent. The chat header gets a "Threads" button (`GET /channels/{id}/threads/archived/public`, active ones through `threads/search`). Messages show a thread starter preview ("N messages ›"). Creating threads uses `POST /channels/{c}/messages/{m}/threads`, and join/leave uses `PUT/DELETE /channels/{id}/thread-members/@me`. Unread works like channels. |
| P0 | ✅ **Forum & media channels** | **Status:** forums show their posts (search API, first messages) with a New post dialog. Left: tags, sorting. Type 15/16. Instead of chat, a forum channel opens a post list (`threads/search` with sort/tags, plus first-message previews through `/channels/{id}/post-data` or the starter message). Each post is a thread chat. "New post" takes a title, tags and a body. |
| P0 | ✅ **Friends list & requests** | **Status:** Online / All / Pending / Blocked tabs, accept/ignore/cancel/unblock, add by username, message. `AppActivity.kt:103` is a TODO. Relationships come from READY `relationships` + `RELATIONSHIP_ADD/REMOVE/UPDATE`, kept in a new `RelationshipStore`. The screen has tabs (Online / All / Pending / Blocked) with actions: accept/ignore (`PUT/DELETE /users/@me/relationships/{id}`), add by username (`POST /users/@me/relationships`), block, remove, and message (`POST /users/@me/channels`). |
| P0 | ✅ **User profiles** | **Status:** profile sheet from avatars, names, member list, friends and reactions: banner, bio, pronouns, roles, dates, mutual servers, connections, message/add friend/remove, copy ID. Left: note, avatar decorations, mutual friends. Tap an avatar/name → a profile sheet from `GET /users/{id}/profile?with_mutual_guilds=true&guild_id=` showing the banner, avatar decoration, display name, pronouns, bio (markdown), roles in this server, member-since dates, activities, connections, mutual servers/friends, a note (`PUT /users/@me/notes/{id}`), and actions (message, add friend, block, copy ID). |
| P0 | ✅ **Presence for everyone** | **Status:** PresenceStore from READY and PRESENCE_UPDATE; status badges and activity text in DMs, friends and profiles. There's no `PRESENCE_UPDATE` handling. Add a `PresenceStore` (READY `merged_presences` / friend presences, `PRESENCE_UPDATE`, member list `presence` items). It feeds status dots on DMs, the member list, profiles and the friends list, plus activity text ("Playing X", custom status). Domain activity models already exist. |
| P1 | **Server folders** | `DomainGuildFolder` exists, so `GuildsList` should group by `guild_folders` order. Folders show a collapsed 2×2 icon grid in the folder color, expand on tap, and have unread/mention badges summed up. Reordering/creating folders writes `guild_folders` (settings proto or the legacy `PATCH /users/@me/settings`) and is P2. |
| P1 | ✅ **Per-guild/channel notification settings + mute** | **Status:** server and channel long-press menus mute (15m/1h/3h/8h/24h/until turned back on) and unmute, and set all / @mentions / nothing (channels can follow the server), plus suppress @everyone and @roles for servers (`PATCH /users/@me/guilds/{id}/settings`, optimistic, `NotificationMenu`). Timed mutes end on their own. Muted channels are dimmed, muted servers faded. Left: a long-press menu for DMs (muted DMs are already respected). |
| P1 | ◐ **Server & channel long-press menus** | **Status:** mark read, mute, notification settings, copy link, copy ID. Left: invite people, leave server. Server: invite people (`POST /channels/{id}/invites`), leave server (`DELETE /users/@me/guilds/{id}`). Channel: invite. |
| P1 | **Join / create server** | A "+" at the bottom of the guild list. Join by invite (shared invite join), create from a template (`POST /guilds`), and discovery as P3. |
| P1 | **DM management** | Close DM (`DELETE /channels/{id}`), create a group DM / add people (`PUT /channels/{id}/recipients/{u}`), rename the group/change its icon, leave the group. Message requests and spam inbox (`/users/@me/message-requests`) are P2. |
| P1 | **Server nickname, per-server profile** | Change your own nickname (`PATCH /guilds/{id}/members/@me`). |
| P1 | **Server/channel settings basics (with permission)** | Rename/topic/slowmode/NSFW on channels (`PATCH /channels/{id}`), and the server name/icon. Role and permission editing is P2. Every entry is gated by `PermissionStore`. |
| P1 | **Moderation actions** | In the member/profile menu, depending on permissions: kick, ban (with delete-message days), timeout (`PATCH member communication_disabled_until`), manage roles, delete others' messages (the permission is already checked). |
| P1 | ◐ **Channel header** | **Status:** threads button; channel type icons. Left: topic sheet, member count. Topic (tap → full topic sheet with markdown), member count, buttons for pins, threads, search and notification settings. |
| P1 | ◐ **Stage channels + voice channel occupancy** | **Status:** stage channels are recognised and shown. Left: voice occupancy. Type 13 in the mapping. `VOICE_STATE_UPDATE` shows who's in each voice channel under it in the list (avatars), even before voice itself works. |
| P1 | **Rules / announcement extras** | Follow announcement channels (`POST /channels/{id}/followers`) and publish messages (`POST .../crosspost`). Show the onboarding/rules-acceptance screen (`member verification`) when a server requires it, otherwise sending fails. |
| P2 | Scheduled events | `GUILD_SCHEDULED_EVENT_*` → an events list per server, plus an interested toggle. |
| P2 | Server boosts / role icons / member list subscription groups | Show role icons next to names and the boost badge. |
| P2 | Discovery, app directory, activities | Mostly view-only. |

### Voice & video
| Pri | Item | How it works |
|---|---|---|
| P1 | **Voice channels: join, mute, deafen, speaking indicators** | Gateway op 4 (voice state update) → `VOICE_SERVER_UPDATE` + `VOICE_STATE_UPDATE` → connect to the voice gateway (WebSocket v8: identify, select protocol, session description with DAVE/E2EE). Media over UDP with xsalsa20/aead_aes256_gcm and Opus (or through WebRTC from `libwebrtc`, which Discord's mobile clients use; WebRTC is the easier route). It runs in a foreground service (`microphone` type) with an ongoing call notification and mute/deafen/leave actions. Audio focus, Bluetooth headset routing, and noise suppression later. **This is the biggest single item. Spike WebRTC + DAVE first.** |
| P1 | DM/group calls (ring, accept, decline) | `CALL_CREATE/UPDATE/DELETE`, ring with `POST /channels/{id}/call/ring`, incoming calls use a full-screen intent notification. Builds on the voice work. |
| P2 | Video & screen share (view first, then send) | WebRTC video tracks. Go Live viewing comes through stream keys. |
| P3 | Soundboard, voice activities, stage moderation | |

### Accounts, settings, security
| Pri | Item | How it works |
|---|---|---|
| P0 | **Finish & test multi-account** (work in progress) | Test on a phone with two accounts: switching, per-account cookies/token (`AccountCookieManager`), logging out of one, notifications for non-active accounts (P2: one gateway per account in the service). |
| P1 | ◐ **Reworked status/profile sheet** | **Status:** status picker, text-only custom status and the account switcher are in `CurrentUserSheet`. Left: a redesign, because everything looks too big right now (56dp avatar with titleLarge, 52dp rows with titleMedium, large section cards). Make it look like a compact profile card: the banner at the top (the custom `banner` image when set, otherwise the solid `accent_color` fill; `ApiUser` already parses both, and the URL comes from `DiscordCdnServiceImpl.getUserBannerUrl`), the avatar overlapping the banner with a status badge, then the display name, @username and custom status. Below that go compact rows for profile/account things: Edit profile, Set status, custom status (text + emoji + expiry, which needs the `expiresAt` serializer from the TODO in `ApiCustomStatus.kt:26`), Switch account, Settings / My account, and Copy user ID. |
| P1 | **Settings: Notifications** | Background connection toggle, per-type toggles, sound/vibration (links to Android channel settings), and an in-app notification banner for other channels. |
| P1 | **Settings: Chat / Message display** | Compact vs cozy density, font scale, show embeds/link previews, autoplay GIFs/animated emoji, render spoilers, 24h time, developer mode (Copy ID). These come from Discord settings where they exist (`inline_embed_media`, `gif_auto_play`, `animate_emoji`, `render_embeds`, `developer_mode`), otherwise local through `PersistentDataManager`. |
| P1 | **Settings: Privacy & safety basics** | DMs from server members (`restricted_guilds`, `default_guilds_restricted`), friend request sources (`DomainFriendSources` exists), message request settings, explicit media filter, and the blocked users list. |
| P1 | **Settings: My account / profile** | Edit display name, username, avatar, banner, bio, pronouns (`PATCH /users/@me`, `PATCH /users/@me/profile`). Email/password/2FA management is P2. |
| P1 | **Login improvements** | QR-code login (the remote auth gateway `wss://remote-auth-gateway.discord.gg` lets you scan from desktop, or show a QR code for another device), passkey/WebAuthn as P2, SMS 2FA and backup codes, MFA for sensitive actions (`X-Discord-MFA-Authorization`), and token expiry handling → re-login prompt instead of a crash loop. |
| P1 | **Settings: Language** | Choose the app locale (resources are already on Crowdin) via `AppCompatDelegate.setApplicationLocales`. `DiscordLocale` sends it to Discord. |
| P2 | Settings: Connections, devices/sessions (`SESSIONS_REPLACE` already parsed → log out other sessions), data/storage (cache size, clear cache), keybinds for hardware keyboards | |
| P2 | Backup/export of local settings | |

### Platform & system integration
| Pri | Item | How it works |
|---|---|---|
| P1 | ✅ **Deep links** | **Status:** discord.com/channels/… and invite links open in the app (LinkActivity); Discord links tapped in messages stay in the app. Android only routes https links once the user allows it under Open by default. Intent filters for `discord.com/channels/...`, `discord.gg/...`, `discord.com/invite/...`, and `discord://`. They route through `AppDestination`/the home navigation to a guild/channel/message/invite. |
| P1 | **Share target** | Receive `ACTION_SEND`/`SEND_MULTIPLE` text and media → channel picker → composer prefilled (direct-share shortcuts for recent DMs as P2). |
| P1 | ◐ **Offline / connectivity UX** | **Status:** Connecting… banner while the gateway is down. Left: queued sends, failed-send state. A "Connecting…/Offline" banner from the `DiscordGateway.State` flow, queued sends with a failed state and retry (nonce exists), and reading cached messages offline. |
| P1 | ◐ **Rate-limit & error handling** | **Status:** 429 retried after Retry-After; search endpoints retry while Discord indexes (202). Left: Discord's error messages in toasts, captcha on send. Handle 429 with `retry_after` globally in the Ktor client, toast REST errors with Discord's message (`code` + `message`), and Captcha on message send (`captcha_key` retry, `HCaptcha` exists). |
| P2 | App shortcuts / widgets, conversation shortcuts and bubbles for DMs | Pairs with notifications (`ShortcutManagerCompat` + `LocusId`). |
| P2 | In-app update check (GitHub releases) | Matters because of the client version bump (`discordVersionCode`). |
| P3 | **Plugins & themes** | Follow the ROADMAP architecture notes: JSON themes loaded into `OpenCordThemeSpec`, registries (`MessageActionRegistry` pattern) for input actions, settings pages and message decorations, and sandboxed plugin loading. |
| P3 | Tablet / foldable layouts | A three-pane layout with `WindowSizeClass`: guilds + channels \| chat \| members. |

---

## 2. Changes (reworks of existing code)
| Pri | Item | Details |
|---|---|---|
| P0 | ✅ **Jump to message scrolls to the target** | **Status:** already worked; jump from the mentions screen, links and notifications now goes through ChatNavigator. `ChatLoaded.kt:72` TODO: after loading around the target (`around=` already used?), scroll to it and flash-highlight it. It's needed for replies, search, pins, mentions and deep links. |
| P1 | **`AccountManager` refactor** (`AccountManager.kt:21` "refactor this completely") | One source of truth per account (token, cookies, user id, gateway session), used by `AccountSwitcher`. Lands together with the multi-account finish. |
| P1 | **DB caching for current user and settings** (`CurrentUserStore.kt:31`, `UserSettingsStore.kt:35`) | Persist the self user and settings in `CacheDatabase` so the profile/settings show instantly on cold start, before READY. |
| P1 | **Guild list shouldn't refetch without cache** (`GuildsViewModel.kt:120`) | Stay in Loading until the cache or READY fills the list. Drop the REST `fetchGuilds` call when the gateway supplies the guilds. |
| P1 | **Proper session domain models** (`SessionStore.kt:16`) | Needed for the devices settings page and presence of your own sessions. |
| P1 | **Move user settings to the protobuf settings API** | Modern clients use `PATCH /users/@me/settings-proto/{1,2}` (preloaded settings + frecency). The legacy `/users/@me/settings` is being phased out. Folders, status, custom status, frecent emoji and guild folders all live there. Do this before folders/frecency work. |
| P1 | ✅ **Unread rules respect mutes and notification settings** | **Status:** `UnreadRules.guildUnread`/`showsUnread`: muted channels (or channels in a muted category) don't light up, a muted server shows no dot, mentions still count; muted DMs show no unread look or count. Local mention counting uses the same rules as notifications (role mentions count, suppressed @everyone/@roles don't). Unit tested (`UnreadRulesTest`). |
| P1 | **Bitfields** | `DomainUser.flags`, `purchasedFlags` → typed flag sets (badges, Nitro for emoji/upload limits). The upload size limit follows Nitro/boost tier, so `AttachmentUploader` should check it before uploading. |
| P2 | ✅ **Attachment type detection** (`DomainAttachment.kt:53`) | **Status:** cached files no longer turn into pictures; types from content_type, or the extension when missing. Use `content_type` + extension. Audio and text-file previews are new kinds. |
| P2 | **Activity buttons model** (`ApiActivity.kt:58`) and `DomainActivityUnknown` removal once all types map | |
| P2 | **`BasePersistenceViewModel` → store** (`BasePersistenceViewModel.kt:9`) | |
| P2 | Animated avatars/guild icons (`CurrentUserViewModel.kt:156` "animated = false") | `a_` hash prefix → `.gif`/`.webp?animated=true`, animated only when the setting allows. |
| P2 | Voice channel tap (`ChannelsListLoaded.kt:240` TODO) | Opens the voice panel and joins once voice exists. Until then it shows participants and a text-in-voice chat (voice channels have text chats, type 2 with messages). |

## 3. Removals / cleanup
Done: STATUS.md, unused DomainGuildMember / DomainActivityButton / ApiActivityButton, ic_discord_logo_text and the unused chat_title string were removed.
| Pri | Item | Details |
|---|---|---|
| P2 | Remove `user.txt` from the repo root if it isn't meant to be tracked | Check its contents first. |
| P2 | Remove the REST guild fetch in favour of gateway data (see Changes) | |
| P2 | Drop `DomainActivityUnknown` and `ApiUser.kt:85` workaround once their TODOs are resolved | |
| P2 | Dead/unused code sweep | Unused resources (`./gradlew lint` UnusedResources), unused strings in the Crowdin files, leftover Aliucord-era names. |

## 4. Performance
| Pri | Item | Details |
|---|---|---|
| P1 | **Measure on a real phone** (ROADMAP) | Macrobenchmark module: cold start, opening a channel, scrolling the chat (frame timings / jank %). Add a baseline profile only if it gains on a device. |
| P1 | **READY processing** | READY is several MB. Parse it off the main thread in a streaming way and do DB inserts in one transaction. Consider `compress=zstd-stream` (Discord supports it) instead of zlib for less CPU and bandwidth. Look into lazy guilds (READY guilds without members, already the case with capabilities?). |
| P1 | **Chat list stability** | Stable keys (message id) and `contentType` per item kind in `ChatLoaded`. Immutable domain models (already using `ImmutableList`). Compute `contentRendered` off the main thread and cache it per id+edit. Avoid re-parsing markdown when nothing changed. |
| P1 | ◐ **Image loading** | **Status:** one shared Coil loader (25% memory, 256 MB disk); avatars/icons/emoji come from the CDN at small sizes; chat pictures and embeds ask the media proxy for at most 1280px (`DiscordCdnServiceImpl.getMediaPreviewUrl`) and decode at that size instead of the full photo. Left: `format=webp` for previews (check GIFs stay animated). Request CDN images at display size (`?size=` / `width&height` on media proxy, `format=webp`), memory+disk cache limits, and placeholders sized from the attachment width/height so the list doesn't jump. |
| P1 | **Member list** | `GUILD_MEMBER_LIST_UPDATE` ranges subscription (op 14/37) only for the visible range when scrolling, without fetching everything. |
| P2 | Cache pruning | Cap stored messages per channel in `CacheDatabase` and drop channels not opened in N days, with a vacuum on update. |
| P1 | ◐ **Background connection battery and data use** | **Status:** reconnects wait for a network (`NetworkMonitor`) and happen right away when one comes back, instead of retrying every 30s offline; with only the service running, incoming messages aren't written to the message cache (it's cleared on launch anyway) and a new session doesn't re-subscribe to the member list. Left: **measure on a real phone** over a day (Battery Historian / `dumpsys batterystats`), since the emulator can't show Doze behaviour: how often the connection dies while the phone sleeps (heartbeats can't run while the CPU is suspended) and how often that costs a full READY (several MB) instead of a resume. Also: drop the member list/typing subscription of a live session when the app goes to the background (op 37's unsubscribe semantics aren't documented, so check against gateway logs first); `compress=zstd-stream` (Discord supports it; needs a zstd library); Identify sends `compress: true` while the URL asks for `zlib-stream`, and Discord's docs say the two can't be combined, so check which one is in effect. |
| P2 | Startup | Lazy Koin modules and deferred non-critical init (crash log, app icon manager) after the first frame. |

## 5. Visual / UX
| Pri | Item | Details |
|---|---|---|
| P0 | ✅ **Media viewer complete** | **Status:** pinch/double-tap zoom with pan, pager, video (Media3), save to gallery, open in browser, share, swipe down to dismiss, shared-element open/close. Left (P2): share sends the link as text; sharing the file itself can use the FileProvider (`${applicationId}.files`) that camera attachments added. |
| P1 | **Message density & grouping** | Compact mode (inline timestamp, no avatar). Grouping by author within 7 min already exists? Verify it, and make the threshold match Discord's. |
| P1 | **Embeds parity** | Rich embed layout (color bar, thumbnail on the right, image grid for multi-image embeds, fields inline 3-column), video embeds (YouTube thumbnail → open/inline), Twitter/X multi-image, and article embeds. |
| P1 | ◐ **Attachment layouts** | **Status:** non-media files show as a file card with download. Left: mosaic grid, spoiler blur, audio player. Mosaic grid for multiple images, spoiler blur on `SPOILER_` files, file cards with size/download, and audio players. |
| P1 | **Swipe-to-reply and gestures** | Swipe a message left to reply, double-tap to react (optional), and pull down on the input to dismiss the keyboard. |
| P1 | **Typing/unread/connection affordances** | "Jump to present" and an unread "N new messages since X" bar at the top of the chat, plus a mark-as-read button. |
| P1 | **Empty/error states everywhere** | `CurrentUser.kt:44` TODO (CurrentUserError). Also failed message sends (red with retry/delete) and an empty DM list. (No-permission channels are done: the input is replaced with a notice.) |
| P1 | **Accessibility** | Content descriptions on icons/avatars (many are `null`; `AttachmentVideoPreview`'s "Play video" is hardcoded English), TalkBack labels for messages ("author, time, content"), 48dp touch targets, and respect for the font scale. |
| P1 | **Animations and transitions** | Panel swipe physics like Discord's, shared-element transitions into the media viewer, reaction add animation, smooth insertion of new messages. |
| P2 | Role colors in more places (mentions, member list headers), gradient role colors, name fonts/display name styles, avatar decorations, nameplates, profile effects | |
| P2 | Theme picker extras: Discord-like presets (Dark/Midnight/Light) through `OpenCordThemeSpec` (pure black already exists), and a chat font size slider | |
| P2 | Landscape handling on phones, edge-to-edge/IME insets correctness on all screens | |
| P2 | ✅ **Send button always visible** | **Status:** the send button stays next to the input and is dimmed (disabled) while there's nothing to send, instead of sliding in and out. |
| P2 | Haptics on long-press/send | |
| P3 | Custom fonts, per-server theming | |

## 6. Reliability, quality, release
| Pri | Item | Details |
|---|---|---|
| P0 | ✅ **Client version upkeep** | **Status:** `scripts/discord-version.sh` reads the official app's version from a connected device (`dumpsys package com.discord`) and bumps `discordVersionName/Code`; `--check` only reports (exit 1 when behind), documented in the README. Reading Google Play instead was left out as too brittle. Left: run it in CI or a reminder (needs a device, so probably a monthly manual step). |
| P1 | ◐ **Tests** | **Status:** unit tests for the markdown parser, autocomplete, links, notification rules, unread rules, emoji frecency, message extras, the permission calculation (`PermissionMath`) and emoji usability (`EmojiRules`). Left: gateway fixtures. There are no tests at the moment. Add unit tests for the markdown parser (`ast/`), `UnreadRules`, the permission calculation (`PermissionStore`), the gateway event decoding (fixtures of real payloads), and DAO migrations. |
| P1 | **Room migrations** | Make sure `CacheDatabase`/`AccountDatabase` have explicit migrations (or destructive for the cache only), so updates never crash on start. |
| P1 | **CI** | A GitHub Actions workflow that builds the release, runs lint and unit tests on each push, and attaches a signed APK to tags. |
| P2 | Crash/ANR reporting beyond the local crash log (opt-in, self-hosted or just "share log" → GitHub issue template) | |
| P2 | Translations: hook new strings into Crowdin regularly, and remove unused keys | The status sheet (`CurrentUserSheet.kt`) and its custom status dialog are now string resources. |
