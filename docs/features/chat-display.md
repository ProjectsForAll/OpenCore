# Chat, tags & nicknames

## Custom chat format

```yaml
features:
  chat-hover-enabled: true

chat:
  custom-format:
    enabled: false
    placeholderapi: true
    format: "%opendonut_star_emoji% %opendonut_star_level% %opendonut_user_displayname%%tag-left% &8» &r%message%"
```

Placeholders available in format:

| Token | Meaning |
|-------|---------|
| `%prefix%` / `%suffix%` | LuckPerms |
| `%player%` | Name |
| `%tag%` | Active chat tag |
| `%tag-left%` / `%tag-right%` | Spaced tag or empty |
| `%message%` | Chat text |
| `%opendonut_star_*%` | Progression |
| Any PAPI placeholder | When `placeholderapi: true` |

Disable OpenDonut chat if another plugin formats chat.

## Display names & nicknames

```yaml
display-name:
  format: "%prefix%%nickname%%suffix%"

connection-messages:
  enabled: true
  login: "&8[&a+&8] &r%opendonut_user_displayname%"
  logout: "&8[&c-&8] &r%opendonut_user_displayname%"
```

| Command | Permission |
|---------|------------|
| `/nick <display> [player]` | `donutsmpcore.nick.use` / `.others` |

Placeholders: `%opendonut_user_displayname%`, `%opendonut_user_nickname%`, `%opendonut_tag%`, `%opendonut_tag_left%`, `%opendonut_tag_right%`

## Chat tags

| Command | Permission |
|---------|------------|
| `/tags` | players — pick active tag |
| `/tag …` | `donuttags.admin` — create/grant/group |

## Private messages

`/msg`, `/reply` (`/r`) — work during combat by default.
