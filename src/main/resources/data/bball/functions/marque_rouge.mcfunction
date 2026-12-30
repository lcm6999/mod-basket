scoreboard players operation Rouge bb_score += #pts bb
title @a title {"text":"PANIER ROUGE !","color":"red"}
execute at @a run playsound minecraft:entity.player.levelup master @p
function bball:engagement
function bball:balle
execute at @e[type=marker,tag=bb_centre,limit=1] run tp @e[type=item,nbt={Item:{id:"bball:ballon"}}] ~5 ~1 ~
execute if score Rouge bb_score matches 21.. run title @a title {"text":"Victoire Rouge !","color":"red"}
execute if score Rouge bb_score matches 21.. run function bball:stop
