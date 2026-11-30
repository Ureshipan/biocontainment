// Setup commands build the ritual. Only the server's ordinary bed handler moves the player.
export async function testBed(call, expected) {
  const cmd = command => call('mc_command', {command});
  const player = async () => JSON.parse((await call('mc_player')).content[0].text);
  await cmd('gamerule doDaylightCycle false');
  await cmd('time set midnight');
  await cmd('gamerule playersSleepingPercentage 101');
  await cmd('fill -3 80 -3 3 80 3 minecraft:stone');
  await cmd('fill 0 80 0 0 80 1 minecraft:diamond_block');
  await cmd('setblock 0 81 0 minecraft:red_bed[facing=north,part=head]');
  await cmd('setblock 0 81 1 minecraft:red_bed[facing=north,part=foot]');
  for (const [x,z] of [[0,-1],[1,0],[-1,0],[0,2],[1,1],[-1,1]]) {
    await cmd(`setblock ${x} 81 ${z} minecraft:skeleton_skull`);
  }
  await cmd('execute in lostcities:lostcity run forceload add 0 0');
  await cmd('execute in lostcities:lostcity run setblock 0 85 0 minecraft:stone');
  await call('mc_teleport',{x:2.5,y:81,z:0.5});
  await cmd('gamemode survival');
  for (let i=0;i<80 && (await player()).gamemode !== 'survival';i++) await new Promise(resolve => setTimeout(resolve,250));
  const before = await player();
  if (before.dimension !== 'minecraft:overworld' || before.gamemode !== 'survival') throw Error('Invalid starting state '+JSON.stringify(before));
  const click = await call('mc_use_on',{x:0,y:81,z:0,face:'up'});
  console.log('BED_CLICK',click.content[0].text);
  for (let i=0;i<30;i++) {
    await new Promise(resolve => setTimeout(resolve,500));
    const after = await player();
    const snapshot = JSON.parse((await call('mc_status')).content[0].text);
    if (after.dimension === expected && (expected === 'lostcities:lostcity' || /sleep|inbed/i.test(JSON.stringify(snapshot.screen)))) {
      console.log('BED_RESULT',after.dimension,JSON.stringify(snapshot.screen),after.gamemode);
      return;
    }
  }
  throw Error('Unexpected outcome: '+JSON.stringify(await player())+' '+(await call('mc_status')).content[0].text);
}
