import assert from 'node:assert/strict';

export async function testDedicated(call, address) {
  const join = () => call('mc_connect', {address, timeoutMs:120_000}, 140_000);
  async function waitForDimension(dimension) {
    for (let i=0; i<120; i++) {
      const result = await call('mc_player');
      const player = JSON.parse(result.content[0].text);
      if (player.dimension === dimension && player.health > 0) return player;
      await new Promise(resolve => setTimeout(resolve, 500));
    }
    throw Error('Expected living player in '+dimension);
  }
  await join();
  const home = 'lostcities:lostcity';
  const first = await waitForDimension(home);
  assert.equal(first.gamemode,'survival');
  await call('mc_world_leave',{},140_000);
  await join();
  const rejoined = await waitForDimension(home);
  assert.equal(rejoined.gamemode,'survival');
  console.log('DEDICATED_REJOIN',rejoined.dimension,rejoined.gamemode);
  await call('mc_command',{command:'evacuate',ticks:10});
  const safe = await waitForDimension('minecraft:overworld');
  assert.equal(safe.gamemode,'survival');
  console.log('DEDICATED_EVACUATION',safe.dimension,safe.gamemode,safe.health);
}
