import assert from 'node:assert/strict';

export async function testPortals(call) {
  const cmd = command => call('mc_command', {command,ticks:10});
  const player = async () => JSON.parse((await call('mc_player')).content[0].text);
  const home = 'lostcities:lostcity';
  const refuge = 'minecraft:overworld';
  await cmd('gamemode creative');
  async function check(origin,block,expected) {
    await cmd('execute in '+origin+' run tp @s 70.5 150 70.5');
    for(let i=0;i<80 && (await player()).dimension!==origin;i++) await new Promise(r=>setTimeout(r,250));
    assert.equal((await player()).dimension,origin);
    await cmd('fill 62 148 62 72 148 72 minecraft:stone');
    if (block==='nether_portal') {
      await cmd('fill 64 148 64 67 152 64 obsidian');
      await cmd('fill 65 149 64 66 151 64 minecraft:nether_portal[axis=x]');
    } else {
      await cmd('setblock 65 149 64 end_portal');
    }
    await cmd('tp @s 65.5 149 64.5');
    let after;
    for(let i=0;i<48;i++) {
      after=await player();
      if(after.dimension!==origin) break;
      await new Promise(r=>setTimeout(r,250));
    }
    assert.equal(after.dimension,expected);
    console.log('PORTAL',origin,block,'=>',after.dimension);
  }
  await check(home,'end_portal',home);
  await check(home,'nether_portal',home);
  await check(refuge,'nether_portal','minecraft:the_nether');
  // Vanilla portal cooldown expires after leaving the first portal.
  await cmd('tick sprint 400');
  await check(refuge,'end_portal','minecraft:the_end');
}
