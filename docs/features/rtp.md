# RTP & RTP zones

## Random teleport

Toggle: `features.rtp-enabled`  
Command: `/rtp` — permission `donutrtp.use`

Per-world RTP can be turned off independently:

- `features.rtp-overworld-enabled`
- `features.rtp-nether-enabled`
- `features.rtp-end-enabled`

These are also on `/serversettings`, and each world section in `donutrtpconfig.yml` has an `enabled` flag. Disabled worlds reply with `rtp.world-disabled`.

World radii and shapes: [RTP config](../configuration/rtp.md) (`donutrtpconfig.yml`).

GUI: `guis/donutrtpgui.yml`

## First-join RTP

```yaml
first-join-rtp:
  enabled: false
  world: "world"
  delay-ticks: 40
```

Fires once on a player's first join ever.

## Respawn RTP

```yaml
respawn-rtp:
  enabled: false
  world: "world"
  respect-bed-spawn: true
  pool-size: 8
  world-blacklist: [spawn, lobby, hub]
```

Bypass: `donutsmpcore.respawnrtp.bypass` (explicit grant; OP does not auto-bypass).

## RTP zones

Toggle: `features.rtp-zone-enabled`

Players stand in a marked zone; after `rtp-zone.countdown-seconds` they RTP.

Admin:

```
/rtpzone [delete|reload|info|help]
```

Permission: `donutcore.admin`

Hologram/title text: `config.yml` → `rtp-zone`.
