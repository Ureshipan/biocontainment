import assert from 'node:assert/strict';

export async function testRespawn(call,worldId) {
  const cmd = async command => JSON.parse((await call('mc_command',{command,ticks:12})).content[0].text);
  const player = async () => JSON.parse((await call('mc_player')).content[0].text);
  const home = 'lostcities:lostcity';
  const refuge = 'minecraft:overworld';
  async function awaitLiving(dim) {
    for (let i=0;i<80;i++) {
      const current = await player();
      if (current.dimension === dim && current.health>0) return current;
      await new Promise(resolve=>setTimeout(resolve,250));
    }
    throw Error('Expected living player in '+dim);
  }
  await cmd('gamerule doImmediateRespawn true');
  await cmd('effect give @s minecraft:slow_falling 90');
  assert.equal((await player()).gamemode,'survival');
  await cmd('gamerule doMobSpawning false');
  await cmd('execute in lostcities:lostcity run tp @s 2.5 171 2.5');
  await awaitLiving(home);
  await cmd('fill 0 170 0 4 170 4 stone');
  await cmd('tp @s 2.5 171 2.5');
  await cmd('effect clear @s minecraft:slow_falling');
  assert.equal((await player()).gamemode,'survival');
  await cmd('save-all flush');
  await call('mc_world_leave',{},140_000);
  await call('mc_world_join',{name:worldId,timeoutMs:120_000},145_000);
  const joined = await awaitLiving(home);
  assert.equal(joined.gamemode,'survival');
  console.log('REJOIN',joined.dimension,joined.gamemode);
  const death = await cmd('kill @s');
  assert.match(JSON.stringify(death),/Killed|died|fell out/);
  const alive = await awaitLiving(refuge);
  console.log('RESPAWN',alive.dimension,alive.health,alive.gamemode);
  await cmd('fill 62 100 62 68 100 68 minecraft:stone');
  await cmd('setblock 65 101 65 minecraft:red_bed[facing=north,part=head]');
  await cmd('setblock 65 101 66 minecraft:red_bed[facing=north,part=foot]');
  await cmd('tp @s 66.5 101 65.5');
  await cmd('time set noon');
  await call('mc_use_on',{x:65,y:101,z:65,face:'up'});
  const spawn = await cmd('data get entity @s SpawnX');
  assert.match(JSON.stringify(spawn),/65/);
  await cmd('execute in lostcities:lostcity run tp @s 2.5 171 2.5');
  await awaitLiving(home);
  await cmd('kill @s');
  const atBed = await awaitLiving(refuge);
  const position = await cmd('execute if entity @s[x=65,y=101,z=65,distance=..4] run say BED_RESPAWN_CONFIRMED');
  assert.match(JSON.stringify(position.output),/BED_RESPAWN_CONFIRMED/);
  console.log('PERSONAL_BED_RESPAWN',atBed.dimension,atBed.gamemode,atBed.health);
}
