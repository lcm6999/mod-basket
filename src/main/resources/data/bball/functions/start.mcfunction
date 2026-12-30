execute unless entity @e[type=marker,tag=bb_centre] run tellraw @s "Fais d'abord /function bball:terrain"
execute unless entity @e[type=marker,tag=bb_centre] run return 0
execute store result score #r bb if entity @a[team=bb_rouge]
execute store result score #b bb if entity @a[team=bb_bleu]
execute unless score #r bb = #b bb run tellraw @s "Les equipes doivent avoir le meme nombre de joueurs"
execute unless score #r bb = #b bb run return 0
execute unless score #r bb matches 1..3 run tellraw @s "Il faut 1, 2 ou 3 joueurs par equipe"
execute unless score #r bb matches 1..3 run return 0
scoreboard players set Rouge bb_score 0
scoreboard players set Bleu bb_score 0
scoreboard objectives setdisplay sidebar bb_score
gamemode adventure @a[team=bb_rouge]
gamemode adventure @a[team=bb_bleu]
scoreboard players set #jeu bb 1
function bball:engagement
function bball:balle
title @a title "C'est parti !"
