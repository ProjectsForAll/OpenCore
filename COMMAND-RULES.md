rule:
(string of text) = string of text is a placeholder described as "string of text" for a command argument that is optional, where "string of text" is a DescribedPlaceholder
<string of text> = string of text is a placeholder described as "string of text" for a command argument that is required
(<string of text1>|<string of text2>) = a command argument that is optional that has 2 possible DescribedPlaceholders: "string of text1" and "string of text2"

Example: /back (<player> (target)||<n> <player> (target))
this means that:
/back -> is a proper command
/back PlayerNameHere -> is a proper command
/back PlayerNameHere PlayerNameHere -> is a proper command
/back 1 -> is a proper command
/back 1 PlayerNameHere -> is a proper command
/back 1 PlayerNameHere PlayerNameHere -> is a proper command
