# Custom command aliases

Create shortcuts that run one or more commands, with optional custom tab completion.

## Command

```
/aliaseditor [page|add|new|reload|<alias> …]
```

Permission: `donutalias.admin`

Players may need `donutalias.use.<alias>` depending on how the alias is configured.

## Examples of use

- Map `/discord` style marketing commands to custom messages
- Chain admin checklists
- Provide simpler names for nested OpenDonut admin subcommands

Always `/aliaseditor reload` (or restart) after manual file edits if you bypass the GUI.
