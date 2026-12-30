clear @a bball:ballon
kill @e[type=item,nbt={Item:{id:"bball:ballon"}}]
kill @e[type=bball:ballon_lance]
scoreboard players set #vol bb 0
scoreboard players set #perdu bb 0
scoreboard players set #sol bb 0
execute at @e[type=marker,tag=bb_centre,limit=1] run summon item ~ ~1 ~ {Item:{id:"bball:ballon",Count:1b},PickupDelay:20s,Glowing:1b}
