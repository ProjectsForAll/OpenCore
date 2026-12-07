# permission naming scheme

## feature specific permissions
`opencore.<feature>.<sub-feature>` -> allows <sub-feature> for <feature>
`opencore.<feature>.<sub-feature>.<etc>` -> allows <sub-feature>.<etc> for <feature>
`opencore.<feature>.default` -> allows the default usage for <feature>

## commands specific permissions
`opencore.commands.<command>.<sub-feature>` -> allows <sub-feature> for <command>
`opencore.commands.<command>.<sub-feature>.<etc>` -> allows <sub-feature>.<etc> for <command>
`opencore.commands.<command>.default` -> allows the default usage for <command>

### admin stuff -> SPECIFICALLY FOR USE WITH /opencore admin <etc>
for like /opencore admin <admin-subcommand> (admin-etc)
`opencore.commands.admin.<admin-subcommand>.<sub-feature>` -> allows <sub-feature> for <admin-subcommand>
`opencore.commands.admin.<admin-subcommand>.<sub-feature>.<etc>` -> allows <sub-feature>.<etc> for <admin-subcommand>
`opencore.commands.admin.<admin-subcommand>.<admin-etc>` -> allows <admin-etc> for <admin-subcommand>
`opencore.commands.admin.<admin-subcommand>.<admin-etc>.<etc>` -> allows <admin-etc>.<etc> for <admin-subcommand>
