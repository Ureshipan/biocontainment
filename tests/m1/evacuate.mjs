import assert from 'node:assert/strict';

export async function testEvacuation(call) {
  const cmd = async command => JSON.parse((await call('mc_command', {command, ticks:18})).content[0].text);
  const player = async () => JSON.parse((await call('mc_player')).content[0].text);
  const home = 'lostcities:lostcity';
  const refuge = 'minecraft:overworld';
  async function waitPlayer(predicate) {
    for (let i=0;i<80;i++) {
      const current = await player();
      if (predicate(current)) return current;
      await new Promise(resolve => setTimeout(resolve,250));
    }
    throw Error('Timed out waiting for expected player state');
  }
  async function denied(label,reason,dimension) {
    const reply = await cmd('evacuate');
    assert.ok(JSON.stringify(reply).includes(reason), JSON.stringify(reply));
    assert.equal((await player()).dimension,dimension);
    console.log('DENIED',label,dimension);
  }
  await cmd('gamerule doMobSpawning false');
  await cmd('execute in lostcities:lostcity run tp @s 2.5 171 2.5');
  await waitPlayer(p => p.dimension === home);
  await cmd('fill 0 170 0 4 170 4 stone');
  await cmd('tp @s 2.5 171 2.5');
  await cmd('gamemode survival');
  await waitPlayer(p => p.dimension === home && p.gamemode === 'survival');
  await cmd('item replace entity @s weapon.mainhand with spore:mound_spawnegg');
  await denied('egg','груз',home);
  assert.ok((await player()).inventory.some(s => s.item === 'spore:mound_spawnegg' && s.count === 1));
  await cmd('item replace entity @s weapon.mainhand with minecraft:shulker_box[minecraft:container=[{slot:0,item:{id:"spore:mound_spawnegg",count:1}}]]');
  await waitPlayer(p=>p.inventory.some(s=>s.item==='minecraft:shulker_box'));
  await denied('shulker','груз',home);
  await cmd('item replace entity @s weapon.mainhand with minecraft:stone 3');
  await cmd('item replace entity @s enderchest.0 with spore:mound_spawnegg');
  await denied('ender_chest','груз',home);
  await cmd('item replace entity @s enderchest.0 with air');
  await cmd('effect give @s spore:mycelium_ef 60');
  await denied('infection','эффект Spore',home);
  await cmd('effect clear @s spore:mycelium_ef');
  await cmd('evacuate');
  const arrived = await waitPlayer(p=>p.dimension===refuge);
  assert.ok(arrived.inventory.some(s=>s.item==='minecraft:stone' && s.count===3));
  assert.ok(arrived.health>0);
  console.log('ARRIVED',arrived.dimension,arrived.gamemode,'stone=3');
  await denied('from_refuge','только на родине',refuge);
}
