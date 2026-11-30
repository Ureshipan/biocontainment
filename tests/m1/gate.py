from pathlib import Path
import argparse
import shutil
import subprocess
import time

parser = argparse.ArgumentParser(description="Repeat P07 and I04 on a copy of the M0 seed-211248 F02 gate fixture.")
parser.add_argument("fixture", type=Path)
parser.add_argument("instance", type=Path, help="new, disposable instance directory")
parser.add_argument("adapter", type=Path)
args = parser.parse_args()
source = args.fixture.resolve()
instance = args.instance.resolve()
instance.mkdir()
for part in ('run.sh','server.properties','eula.txt','user_jvm_args.txt'):
    shutil.copy2(source/part, instance/part)
for part in ('libraries',):
    (instance/part).symlink_to(source/part, target_is_directory=True)
(instance/'mods').mkdir()
for jar in (source/'mods').glob('*.jar'):
    (instance/'mods'/jar.name).symlink_to(jar.resolve())
(instance/'mods'/'biocontainment.jar').symlink_to(args.adapter.resolve(strict=True))
shutil.copytree(source/'config',instance/'config')
shutil.copytree(source/'m0-test',instance/'m0-test',ignore=shutil.ignore_patterns('playerdata','advancements','stats','session.lock'))
log=instance/'gate-test.log'

def wait_for(marker, count, timeout=40):
    start=time.monotonic()
    while time.monotonic()-start<timeout:
        if log.read_text().count(marker)>=count: return
        if process.poll() is not None: raise RuntimeError(f'server exited awaiting {marker}')
        time.sleep(.25)
    raise RuntimeError(f'timeout awaiting {marker}')

def send(*commands):
    process.stdin.write('\n'.join(commands)+'\n')
    process.stdin.flush()

home='-34-30-15-28-18-8-14-1-0-'
local='execute in minecraft:overworld run '
remote='execute in lostcities:lostcity run '
network='sgjourney stargateNetwork '

with log.open('w') as stream:
    process=subprocess.Popen(['./run.sh','nogui','--port','25597'],cwd=instance,stdin=subprocess.PIPE,stdout=stream,stderr=subprocess.STDOUT,text=True)
    try:
        wait_for('Compat loaded:',1,100)
        send(local+'forceload add 5 17', remote+'forceload add 5 17', 'weather clear', 'gamerule doWeatherCycle false')
        time.sleep(8)
        send(remote+'data merge block 5 211 17 {energy:500000L}',network+f'dial {home} -27-25-4-35-10-28-0- false')
        wait_for('Interstellar connection established',1)
        time.sleep(10)
        for index,(tag,item) in enumerate((('infected_block','spore:infested_cobblestone'),('mound_egg','spore:mound_spawnegg'),('control','minecraft:stone'))):
            x=5.1+index*.4
            send(remote+f'summon minecraft:item {x} 213.7 16.8 {{Item:{{id:"{item}",count:1}},Tags:["m0_i04_{tag}"],NoGravity:1b,PickupDelay:32767s}}')
            time.sleep(.25)
            send(remote+f'tp @e[tag=m0_i04_{tag},limit=1] {x} 213.7 18.2')
        time.sleep(1)
        for tag in ('infected_block','mound_egg','control'):
            for dim in ('minecraft:overworld','lostcities:lostcity'):
                command=f'execute as @e[type=minecraft:item,tag=m0_i04_{tag}] at @s if dimension {dim} run '
                send(command+f'say M0_I04 {tag} {dim}',command+'data get entity @s Item')
        for tag,stack in [
            ('boxed', '{id:"minecraft:shulker_box",count:1,components:{"minecraft:container":[{slot:0,item:{id:"spore:mound_spawnegg",count:1}}]}}'),
            ('potion', '{id:"minecraft:splash_potion",count:1,components:{"minecraft:potion_contents":{custom_effects:[{id:"spore:mycelium_ef",duration:200}]}}}'),
            ('healing', '{id:"minecraft:potion",count:1,components:{"minecraft:potion_contents":{potion:"minecraft:healing"}}}'),
            ('charged', '{id:"mekanism:mekasuit_bodyarmor",count:1,components:{"mekanism:energy":{energy_containers:[42000L]}}}'),
        ]:
            send(remote+f'summon minecraft:item 5.2 213.7 16.8 {{Item:{stack},Tags:["m1_{tag}"],NoGravity:1b,PickupDelay:32767s}}')
            time.sleep(.5)
            send(remote+f'tp @e[tag=m1_{tag},limit=1] 5.2 213.7 18.2')
            time.sleep(.8)
            for dim in ('minecraft:overworld','lostcities:lostcity'):
                prefix=f'execute as @e[tag=m1_{tag}] at @s if dimension {dim} run '
                send(prefix+f'say M1_CARGO {tag} {dim}',prefix+'data get entity @s Item')
        for tag,rider in [('infected','spore:inf_human'),('clean','minecraft:pig')]:
            send(remote+f'summon minecraft:cow 5.5 213.7 16.8 {{Tags:["m1_{tag}"],NoAI:1b,NoGravity:1b,Passengers:[{{id:"{rider}",Tags:["m1_{tag}_rider"],NoAI:1b,NoGravity:1b}}]}}')
            time.sleep(.5)
            send(remote+f'tp @e[tag=m1_{tag},limit=1] 5.5 213.7 18.2')
            time.sleep(.8)
            for subject in (tag,tag+'_rider'):
                for dim in ('minecraft:overworld','lostcities:lostcity'):
                    send(f'execute as @e[tag=m1_{subject}] at @s if dimension {dim} run say M1_P07 {subject} {dim}')
        send(network+f'disconnect {home} true','forceload remove 5 17',remote+'forceload remove 5 17')
    finally:
        if process.poll() is None: send('stop')
        result=process.wait(60)
        if result: raise RuntimeError(f'server exit code {result}')

records = log.read_text().splitlines()
for name, dimension in {
    "M0_I04 infected_block": "lostcities:lostcity",
    "M0_I04 mound_egg": "lostcities:lostcity",
    "M0_I04 control": "minecraft:overworld",
    "M1_CARGO boxed": "lostcities:lostcity",
    "M1_CARGO potion": "lostcities:lostcity",
    "M1_CARGO healing": "minecraft:overworld",
    "M1_CARGO charged": "minecraft:overworld",
    "M1_P07 infected": "lostcities:lostcity",
    "M1_P07 infected_rider": "lostcities:lostcity",
    "M1_P07 clean": "minecraft:overworld",
    "M1_P07 clean_rider": "minecraft:overworld",
}.items():
    observed = [line.rsplit(" ", 1)[-1] for line in records if f"] {name} " in line]
    if observed != [dimension]:
        raise RuntimeError(f"{name}: expected {dimension}, saw {observed}")
    print(name, dimension)
