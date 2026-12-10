# Gift command (keep it working): execute as CantSleepZane at @s run function zane:chunk
# Explicitly dispatch by CURRENT execution dimension; no forced dimension context.
execute if dimension minecraft:overworld run function zane:clear_overworld
execute if dimension minecraft:the_end run function zane:clear_end
execute if dimension minecraft:the_nether run function zane:clear_nether
