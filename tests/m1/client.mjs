import { testBed } from './bed.mjs';
import { testCrossing } from './crossing.mjs';
import { testEgg } from './egg.mjs';
import { testEvacuation } from './evacuate.mjs';
import { testNexusAudience } from './nexus-audience.mjs';
import { testPortals } from './portals.mjs';
import { testRespawn } from './respawn.mjs';
import { testRefugeDays } from './refuge-days.mjs';

const scenarios = new Map([
  ['minecraft:overworld', call => testBed(call,'minecraft:overworld')],
  ['lostcities:lostcity', call => testBed(call,'lostcities:lostcity')],
  ['egg', testEgg],
  ['crossing', testCrossing],
  ['evacuate', testEvacuation],
  ['respawn', testRespawn],
  ['refuge-days', testRefugeDays],
  ['portals', testPortals],
  ['audience', testNexusAudience],
]);

export async function runScenario(name, call, worldId) {
  const scenario = scenarios.get(name);
  if (!scenario) throw Error('Unknown M1 client scenario: '+name);
  await scenario(call,worldId);
}
