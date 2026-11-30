export async function testEgg(call) {
  const cmd = command => call('mc_command', {command});
  const read = async (name,args) => JSON.parse((await call(name,args)).content[0].text);
  const egg = 'spore:mound_spawnegg';
  const player = () => read('mc_player');
  await cmd('gamerule doMobSpawning false');
  await cmd('fill -3 80 -3 3 80 3 minecraft:stone');
  await call('mc_teleport',{x:0.5,y:81,z:-1.5});
  await cmd('gamemode survival');
  await cmd('item replace entity @s weapon.mainhand with '+egg);
  function held(p) {
    return p.inventory.find(stack => stack.slot === p.selectedSlot);
  }
  for (let i=0;i<60;i++) {
    if (held(await player())?.item === egg) break;
    await new Promise(resolve => setTimeout(resolve,250));
  }
  const before = await player();
  if (before.dimension !== 'minecraft:overworld' || before.gamemode !== 'survival' || held(before)?.item !== egg) {
    throw Error('Expected survival player holding the Mound egg');
  }
  const click = await read('mc_use_on',{x:0,y:80,z:0,face:'up'});
  await new Promise(resolve => setTimeout(resolve,1200));
  const after = await player();
  const nearby = await read('mc_entities',{type:'spore:mound',radius:8});
  console.log('EGG_RESULT',JSON.stringify({click,held:held(after),nearby}));
  if (click.result !== 'FAIL' || held(after)?.item !== egg || held(after)?.count !== 1 || nearby.entities.length !== 0) {
    throw Error('Expected rejection before egg consumption or spawn');
  }
}
