import assert from 'node:assert/strict';

export async function testCrossing(call, worldId) {
  const cmd = async command => JSON.parse((await call('mc_command',{command,ticks:20})).content[0].text).output.map(line => line.text).join('\n');
  const player = async () => JSON.parse((await call('mc_player')).content[0].text);
  const city = 'lostcities:lostcity';
  const site = async dim=>cmd('sgjourney stargateNetwork getAllStargates '+dim);
  async function until(fn,label) {
    for(let i=0;i<60;i++) {
      const result = await fn();
      if(result) return result;
      await new Promise(resolve=>setTimeout(resolve,300));
    }
    throw Error('Timed out waiting for '+label);
  }
  const lines = await until(async()=>{const s=await site(city);return s.includes('[X:')&&s;},'native home landing');
  const keys = [...lines.matchAll(/(-(?:\d+-){9}) \[X:/g)];
  assert.equal(keys.length,1,lines);
  await cmd('tp @s 5.5 213 14.5');
  await cmd('forceload add 0 0 15 31');
  await until(async()=> (await cmd('execute if loaded 5 211 17 run say SOURCE_READY')).includes('SOURCE_READY'),'source chunks');
  await cmd('place template sgjourney:stargate/milky_way/terra_stargate 0 210 0');
  await cmd('data merge block 5 211 17 {generation_step:1b,energy:1000000L}');
  await call('mc_world_leave', {}, 140_000);
  await call('mc_world_join', {name:worldId, timeoutMs:120_000}, 145_000);
  const address = await until(async()=> (await site('minecraft:overworld')).match(/(-(?:\d+-){9}) \[X: 5\.5 Y: 214\.5 Z: 17\.5\]/)?.[1], 'source registration');
  await cmd('fill 4 211 9 6 211 12 minecraft:stone');
  await cmd('gamemode survival');
  await cmd('tp @s 5.5 212 10.0');
  assert.equal((await player()).dimension,'minecraft:overworld');
  const dial = 'sgjourney stargateNetwork dial '+address+' -3-7-11-15-19-23-0- false';
  await cmd('data merge block 5 211 17 {energy:0L}');
  assert.match(await cmd(dial),/not enough power/i);
  assert.equal((await player()).dimension,'minecraft:overworld');
  console.log('NO_POWER', 'minecraft:overworld');
  await cmd('data merge block 5 211 17 {energy:1000000L}');
  await cmd(dial);
  await new Promise(resolve=>setTimeout(resolve,8000));
  let arrived;
  for (const [front, yaw] of [[15,0], [20,180]]) {
    await cmd('fill 5 212 '+front+' 5 212 '+(front === 15 ? 16 : 18)+' minecraft:stone');
    await call('mc_teleport',{x:5.5,y:213,z:front+0.5,yaw,pitch:0});
    await call('mc_keybind',{name:'forward',action:'hold',ticks:25});
    const result = await player();
    if (result.dimension === city) {
      arrived = result;
      break;
    }
  }
  assert.ok(arrived,'Player did not cross the active horizon');
  assert.equal(arrived.gamemode,'survival');
  console.log('CROSSED',arrived.dimension,arrived.gamemode,JSON.stringify(arrived.pos));
  const grounded = await until(async () => {
    const p = await player();
    assert.equal(p.dimension,city);
    assert.ok(p.health > 0,'Player died on arrival');
    return Math.abs(p.pos.y - (await player()).pos.y) < 0.0001 &&
      (await cmd('execute if entity @s[nbt={OnGround:1b}] run say LANDING_STABLE')).includes('LANDING_STABLE') && p;
  }, 'living player on the landing surface');
  console.log('LANDED',grounded.dimension,grounded.health,JSON.stringify(grounded.pos));
  await cmd('fill 5 65 15 5 65 16 minecraft:stone');
  await cmd('fill 5 65 18 5 65 20 minecraft:stone');
  await cmd('sgjourney stargateNetwork disconnect '+address+' true');
  await cmd('data merge block 5 64 17 {energy:2000000L}');
  await cmd('sgjourney stargateNetwork dial '+keys[0][1]+' '+address+' false');
  await new Promise(resolve=>setTimeout(resolve,8000));

  async function walkFromHome() {
    await call('mc_teleport',{x:5.5,y:66,z:15.5,yaw:0,pitch:0});
    await call('mc_keybind',{name:'forward',action:'hold',ticks:25});
    return player();
  }
  await cmd('give @s spore:mound_spawnegg 1');
  const held = await walkFromHome();
  assert.equal(held.dimension,city);
  assert.ok(held.pos.z > 17.5,'Player did not walk past the horizon');
  console.log('CARGO_BLOCKED',held.dimension,held.gamemode);
  await cmd('clear @s spore:mound_spawnegg');
  await walkFromHome();
  const back=await until(async()=>{const p=await player();return p.dimension==='minecraft:overworld'&&p;},'clean player through return gate');
  assert.equal(back.gamemode,'survival');
  console.log('NATIVE_RETURN',back.dimension,back.gamemode,back.health);
}
