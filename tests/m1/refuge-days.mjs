import assert from 'node:assert/strict';

export async function testRefugeDays(call) {
  const cmd = async command => JSON.parse((await call('mc_command',{command,ticks:20}))
    .content[0].text).output.map(line => line.text).join('\n');
  const player = async () => JSON.parse((await call('mc_player')).content[0].text);

  // The enclosure keeps vanilla mobs away while the player waits in survival.
  await cmd('fill -2 79 -2 2 83 2 minecraft:glass hollow');
  await cmd('tp @s 0.5 80 0.5');
  const before = await player();
  assert.equal(before.dimension,'minecraft:overworld');
  assert.equal(before.gamemode,'survival');

  async function gameTime() {
    const output = await cmd('time query gametime');
    const ticks = output.match(/time is (\d+)/i)?.[1];
    assert.ok(ticks,output);
    return Number(ticks);
  }
  const start = await gameTime();
  await cmd('tick sprint 75000');
  let elapsed;
  for (let attempt=0;attempt<300;attempt++) {
    elapsed = (await gameTime()) - start;
    if (elapsed >= 75000) break;
  }
  assert.ok(elapsed >= 75000,'Fewer than 75000 ticks elapsed: '+elapsed);
  const after = await player();
  assert.equal(after.dimension,before.dimension);
  assert.equal(after.gamemode,before.gamemode);
  assert.ok(after.health > 0);
  const quarantine = await cmd('execute unless entity @e[type=#biocontainment:infectious_carriers] run say REFUGE_CLEAR');
  assert.match(quarantine,/REFUGE_CLEAR/);
  console.log('REFUGE_DAYS',elapsed,after.dimension,after.gamemode,after.health);
}
