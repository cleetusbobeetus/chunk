# all models: Blender in five jobs, then the engine's checks and the mod's own format.  bash build.sh [groups...]
BL="${BLENDER:-C:/Program Files/Blender Foundation/Blender 5.3/blender.exe}"; W=J:/tmp/lcm; mkdir -p $W/glb; cd "$(dirname "$0")"
for k in ${@:-beast,show,jenny ball,props,rocket santa warroom,theend stadium forge village}; do ("$BL" -b -t 2 --factory-startup -P build_models.py -- --out $W/glb --only $k > "$W/$k.log" 2>&1; echo "$k exit $?"; grep -h "Error\|line [0-9]" "$W/$k.log" | tail -3) & done; wait
node convert.mjs $W/glb ../src/main/resources/assets/legendcinema/mesh
