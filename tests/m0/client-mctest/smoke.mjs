import { createRequire } from 'node:module';
import { resolve } from 'node:path';
import { pathToFileURL } from 'node:url';
import { access, readFile } from 'node:fs/promises';

if (!process.argv[2]) throw new Error('Usage: node smoke.mjs /path/to/mctest/mcp/dist/index.js');
const bridge = resolve(process.argv[2]);
const upstreamRequire = createRequire(bridge);
const { Client } = await import(pathToFileURL(upstreamRequire.resolve('@modelcontextprotocol/sdk/client/index.js')));
const { StdioClientTransport } = await import(pathToFileURL(upstreamRequire.resolve('@modelcontextprotocol/sdk/client/stdio.js')));

const client = new Client({ name: 'biocontainment-m0-smoke', version: '1.0.0' });
const transport = new StdioClientTransport({
  command: process.execPath,
  args: [bridge],
  env: process.env.MCTEST_PORT ? { MCTEST_PORT: process.env.MCTEST_PORT } : undefined,
});
const contentText = result => result.content.filter(entry => entry.type === 'text').map(entry => entry.text);
async function call(name, args = {}, duration = 60_000) {
  const result = await client.callTool({ name, arguments: args }, undefined, {timeout:duration});
  if (result.isError) throw new Error(`${name}: ${contentText(result).join('\n')}`);
  return result;
}
async function state() {
  return JSON.parse(contentText(await call('mc_status'))[0]);
}
async function screenshot(name) {
  const result = await call('mc_screenshot', {name,maxSize:640});
  const info = JSON.parse(contentText(result)[0]);
  if (!result.content.some(entry => entry.type === 'image')) throw new Error('MCP screenshot returned no image');
  const png = await readFile(info.path);
  if (png.subarray(0,8).toString('hex') !== '89504e470d0a1a0a') throw new Error('Screenshot is not PNG');
  console.log('SCREENSHOT',name,info.path,png.length,'bytes');
}
let connected = false;
let ownsClient = false;
try {
  await client.connect(transport);
  connected = true;
  const {tools} = await client.listTools();
  console.log('DISCOVER',tools.length,'tools');
  for (let attempt=0;attempt<36;attempt++) {
    try {
      const status = await state();
      if (status.ready || status.state === 'title') break;
    } catch (error) {
      if (attempt===35) throw error;
    }
    await new Promise(resolve => setTimeout(resolve,2500));
  }
  const ready = await state();
  await access(resolve(ready.gameDir, '.biocontainment-mctest'));
  ownsClient = true;
  console.log('TITLE',JSON.stringify({state:ready.state,screen:ready.screen,version:ready.minecraftVersion,loader:ready.loader,loaderVersion:ready.loaderVersion}));
  if (ready.state !== 'title') throw new Error('Expected a fresh test client at the title screen');
  await screenshot('m0-title');
  const scenario = process.argv[3];
  if (scenario === 'join') {
    const address = process.argv[4] ?? '127.0.0.1:25585';
    if (!/^127\.0\.0\.1:[0-9]+$/.test(address)) throw new Error('Use a localhost test server');
    await call('mc_connect', {address, timeoutMs:120_000}, 140_000);
    const player = JSON.parse(contentText(await call('mc_player'))[0]);
    if (player.dimension !== 'minecraft:overworld' || !(player.health > 0)) {
      throw new Error('Expected a living player in the refuge: '+JSON.stringify(player));
    }
    console.log('JOIN',player.dimension,player.gamemode,player.health);
    await screenshot('m2-dedicated');
  } else if (scenario === 'dedicated') {
    const { testDedicated } = await import('../../m1/dedicated.mjs');
    await testDedicated(call,process.argv[4] ?? '127.0.0.1:25598');
  } else {
    const naturalWorld = scenario === 'crossing';
    const world = await call('mc_world_create', {
      name: scenario === 'meka-gun' ? 'M2 Meka-Gun' : scenario ? 'M1 '+scenario : 'M0 MCTest Smoke',
      seed:'211248', flat:!naturalWorld, structures:naturalWorld, cheats:true,
      gamemode: ['respawn','refuge-days'].includes(scenario) ? 'survival' : 'creative',
      timeoutMs:180_000,
    },200_000);
    console.log('WORLD',contentText(world)[0]);
    if (scenario === 'meka-gun') {
      await call('mc_command', {command:'fill -6 99 -6 6 99 24 minecraft:stone'});
      await call('mc_command', {command:'fill -6 100 19 6 106 19 minecraft:black_concrete'});
      await call('mc_teleport', {x:0.5,y:100,z:0.5,yaw:0,pitch:0});
      await call('mc_command', {command:'item replace entity @s hotbar.0 with mekaweapons:meka_gun[mekanism:energy={energy_containers:[L;10000000L]}]'});
      await call('mc_select_slot', {slot:0});
      await call('mc_key', {key:'f5'});
      await screenshot('m2-meka-gun-ready');
      await call('mc_keybind', {name:'use',action:'press'});
      try {
        await new Promise(resolve => setTimeout(resolve,750));
        await screenshot('m2-meka-gun-fired');
      } finally {
        await call('mc_keybind', {name:'use',action:'release'});
      }
      await new Promise(resolve => setTimeout(resolve,1500));
      await screenshot('m2-meka-gun-released');
    } else if (process.argv[3]) {
      const { runScenario } = await import('../../m1/client.mjs');
      await runScenario(process.argv[3], call, JSON.parse(contentText(world)[0]).levelId);
    } else {
      const control = await call('mc_key',{key:'e'});
      console.log('INPUT',contentText(control)[0]);
      await new Promise(resolve => setTimeout(resolve,750));
      const inventory = JSON.parse(contentText(await call('mc_snapshot'))[0]);
      if (!JSON.stringify(inventory.screen).toLowerCase().includes('inventory')) {
        throw new Error(`Input did not open inventory: ${JSON.stringify(inventory.screen)}`);
      }
      console.log('INVENTORY',JSON.stringify(inventory.screen));
      await screenshot('m0-inventory');
      await call('mc_key',{key:'escape'});
      await call('mc_command',{command:'gamerule doMobSpawning false'});
      await call('mc_command',{command:'fill -3 80 -3 3 80 3 minecraft:stone'});
      await call('mc_command',{command:'setblock 0 81 0 sgjourney:milky_way_dhd'});
      await call('mc_teleport',{x:0.5,y:81,z:-1.5});
      await call('mc_use_on',{x:0,y:81,z:0,face:'up'});
      await new Promise(resolve => setTimeout(resolve,750));
      const dhd = JSON.parse(contentText(await call('mc_snapshot'))[0]);
      if (!JSON.stringify(dhd.screen).includes('MilkyWayDHDScreen')) {
        throw new Error(`DHD UI did not open: ${JSON.stringify(dhd.screen)}`);
      }
      console.log('DHD',JSON.stringify(dhd.screen));
      await screenshot('m0-dhd');
      await call('mc_key',{key:'escape'});
    }
  }
  await call('mc_world_leave',{},140_000);
  console.log('SAVED',JSON.stringify((await state()).state));
} finally {
  if (connected) {
    if (ownsClient) {
      try { await call('mc_quit',{},10_000); } catch (error) { console.error(error.message); }
    }
    await client.close();
  }
}
