// Made-up visits drawn on the real maps, to look at the widgets on the laptop:
//   node scripts/widget-sample.mjs <where to write>.json   (then widget-kit/bench/run.ps1 inkmap on the SSD)
import { readFileSync, writeFileSync } from 'node:fs';
import { feature } from 'topojson-client';
import { indiaWidget, worldWidget } from '../src/widgetMap.js';

const topo = f => JSON.parse(readFileSync(new URL(`../public/data/${f}`, import.meta.url)));
const world = topo('countries.topo.json'), india = topo('regions/IN.json');
const geo = feature(world, world.objects.countries), adm1 = feature(india, india.objects.adm1).features;
const HOME = [[73.86, 18.52], [72.88, 19.08], [77.21, 28.61], [77.59, 12.97], [76.27, 9.93], [73.71, 24.58], [74.12, 15.3], [77.17, 31.1]].map(p => ['IN', ...p]);
const ASIA = [['NP', 85.32, 27.72], ['LK', 79.86, 6.93], ['TH', 100.5, 13.75], ['VN', 105.85, 21.03], ['SG', 103.82, 1.35], ['AE', 55.27, 25.2]];
const FAR = [['US', -74, 40.71], ['US', -122.4, 37.77], ['BR', -43.2, -22.9], ['FR', 2.35, 48.86], ['NZ', 174.76, -36.85], ['KE', 36.82, -1.29]];
const state = list => {
  const visits = list.map(([countryCode, lon, lat], i) => ({ geonameId: i, countryCode, lon, lat, exitedAirport: true })), codes = [...new Set(list.map(v => v[0]))];
  return { data: { countries: codes.length, cities: list.length, world: worldWidget(geo, visits, codes), india: indiaWidget(adm1, visits) } };
};
const more = state([...HOME, ...ASIA, ...FAR]);
Object.assign(more.data, { countries: 124, cities: 1088 }); // the widest counts
writeFileSync(process.argv[2], JSON.stringify({ ok: state([...HOME, ...ASIA]), home: state(HOME), far: more, 'no places': state([]), 'never opened': { data: {} } }));
