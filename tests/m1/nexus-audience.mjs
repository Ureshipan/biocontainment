import assert from 'node:assert/strict';

export async function testNexusAudience(call) {
  const cmd = async command => JSON.parse((await call('mc_command',{command,ticks:25})).content[0].text);
  const player = async () => JSON.parse((await call('mc_player')).content[0].text);
  const home = 'lostcities:lostcity';
  const notice = 'Something has awoken';
  async function summon(x) {
    await cmd('execute in lostcities:lostcity run forceload add '+x+' 80');
    let ready = false;
    for (let i=0;i<30 && !ready;i++) {
      const probe = await cmd('execute in lostcities:lostcity if loaded '+x+' 100 80 run say M1_AREA_READY');
      ready = JSON.stringify(probe.output).includes('M1_AREA_READY');
    }
    assert.ok(ready);
    const result = await cmd('execute in lostcities:lostcity run infnexus summon '+x+' 100 80');
    assert.match(JSON.stringify(result.output),/Nexus summoned/);
    return JSON.stringify(result.output).includes(notice);
  }
  async function award(value) {
    const message = 'M1_AWARD_'+value;
    const r=await cmd('execute if entity @s[advancements={infnexus:awakening='+value+'}] run say '+message);
    assert.ok(JSON.stringify(r.output).includes(message));
  }
  assert.equal((await player()).dimension,'minecraft:overworld');
  assert.equal(await summon(80),false);
  await award(false);
  console.log('REFUGE notice=false awakening=false');
  await cmd('execute in lostcities:lostcity run tp @s 80.5 165 80.5');
  for(let i=0;i<60 && (await player()).dimension!==home;i++) await new Promise(r=>setTimeout(r,250));
  assert.equal((await player()).dimension,home);
  assert.equal(await summon(112),true);
  await award(true);
  console.log('HOME notice=true awakening=true');
}
