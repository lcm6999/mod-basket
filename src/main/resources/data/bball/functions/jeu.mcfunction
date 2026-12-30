effect give @a[team=bb_rouge] regeneration 2 4 true
effect give @a[team=bb_bleu] regeneration 2 4 true
effect give @a[team=bb_rouge] saturation 2 0 true
effect give @a[team=bb_bleu] saturation 2 0 true
effect give @a[nbt={Inventory:[{id:"bball:ballon"}]}] glowing 1 0 true
scoreboard players remove @a[scores={bb_cd=1..}] bb_cd 1
execute if entity @e[type=item,nbt={Item:{id:"bball:ballon"}}] run scoreboard players add #sol bb 1
execute unless entity @e[type=item,nbt={Item:{id:"bball:ballon"}}] run scoreboard players set #sol bb 0
scoreboard players add #perdu bb 1
execute if entity @a[nbt={Inventory:[{id:"bball:ballon"}]}] run scoreboard players set #perdu bb 0
execute if entity @e[type=item,nbt={Item:{id:"bball:ballon"}}] run scoreboard players set #perdu bb 0
execute if entity @e[type=bball:ballon_lance] run scoreboard players set #perdu bb 0
execute if score #perdu bb matches 60.. run function bball:balle
execute if score #sol bb matches 200.. run function bball:balle
execute at @e[type=marker,tag=bb_centre] as @e[type=item,nbt={Item:{id:"bball:ballon"}},distance=36..] run function bball:balle
