# permission naming scheme

## feature specific permissions
`<plugin-name>.<feature>.<sub-feature>` -> allows <sub-feature> for <feature>
`<plugin-name>.<feature>.<sub-feature>.<etc>` -> allows <sub-feature>.<etc> for <feature>
`<plugin-name>.<feature>.default` -> allows the default usage for <feature>

## commands specific permissions
`<plugin-name>.commands.<command>.<sub-feature>` -> allows <sub-feature> for <command>
`<plugin-name>.commands.<command>.<sub-feature>.<etc>` -> allows <sub-feature>.<etc> for <command>
`<plugin-name>.commands.<command>.default` -> allows the default usage for <command>

### admin stuff -> SPECIFICALLY FOR USE WITH /<plugin-name> admin <etc>
for like /<plugin-name> admin <admin-subcommand> (admin-etc)
`<plugin-name>.commands.admin.<admin-subcommand>.<sub-feature>` -> allows <sub-feature> for <admin-subcommand>
`<plugin-name>.commands.admin.<admin-subcommand>.<sub-feature>.<etc>` -> allows <sub-feature>.<etc> for <admin-subcommand>
`<plugin-name>.commands.admin.<admin-subcommand>.<admin-etc>` -> allows <admin-etc> for <admin-subcommand>
`<plugin-name>.commands.admin.<admin-subcommand>.<admin-etc>.<etc>` -> allows <admin-etc>.<etc> for <admin-subcommand>
