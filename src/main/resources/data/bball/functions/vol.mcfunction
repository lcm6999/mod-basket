advancement revoke @s only bball:vol
tag @s add bb_victime
execute if score #jeu bb matches 1 if entity @s[nbt={Inventory:[{id:"bball:ballon"}]}] unless score @s bb_cd matches 1.. on attacker run function bball:prend
tag @s remove bb_victime
