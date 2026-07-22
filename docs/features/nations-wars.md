# Nations & wars

Built on top of the claims/teams system (`features.claims-enabled`).

## Nations

Command: `/nations` (`/nation`, `/n`)

Typical subcommands (create / invite / leave / list / info — as implemented in-game).

Nations group teams into larger alliances. Team leaders create and manage membership.

## Wars

Command: `/wars` (`/war`)

Declare, deny, list, and inspect wars between teams. Requires the claim flag / role that allows `MANAGE_WAR` (team permission inside claims).

## Admin notes

- Wars should be playtested with claim protection + combat tag interaction.
- Disable claims entirely if you want vanilla land rules.
