# Auction house & orders

## Auction house

Toggle: `features.auction-enabled`

### Commands

- `/ah` (`/auction`, `/auctionhouse`)

### Config (`auction`)

| Key | Meaning |
|-----|---------|
| `default-expiration` | e.g. `24h`, `1d 12h` |
| `default-listing-limit` | Default max listings |
| `max-listing-limit` | Cap for permission overrides |
| `expired-item-deletion` | How long unsold items stay reclaimable |

### Permissions

- `donutsmpcore.auction.limit.<N>` — override limit
- `donutsmpcore.auction.unlimited` — no limit

GUI: `guis/donutauctiongui.yml`

## Orders

Toggle: `features.orders-enabled`

### Commands

- `/order` (`/orders`) — player buy-order GUI
- Admin helpers via `/donutsmpcore` (add/remove order hand items)

GUI: `guis/orders/ordersgui.yml`

Orders let players post demand for items; pair with the shop/AH carefully so markets stay healthy.
