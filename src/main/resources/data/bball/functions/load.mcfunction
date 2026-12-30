scoreboard objectives add bb dummy
scoreboard objectives add bb_cd dummy
scoreboard objectives add bb_score dummy "BASKET (21 pts)"
team add bb_rouge "Rouge"
team modify bb_rouge color red
team modify bb_rouge friendlyFire false
team add bb_bleu "Bleu"
team modify bb_bleu color blue
team modify bb_bleu friendlyFire false
tellraw @a "Basket charge : /function bball:terrain"
execute unless score #max bb matches 1.. run scoreboard players set #max bb 21
