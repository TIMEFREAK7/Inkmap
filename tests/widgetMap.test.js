import { readFileSync } from 'node:fs';
import { expect, it } from 'vitest';
import { feature } from 'topojson-client';
import { indiaWidget, worldWidget } from '../src/widgetMap.js';

const topo = f => JSON.parse(readFileSync(new URL(`../public/data/${f}`, import.meta.url)));
const world = topo('countries.topo.json'), india = topo('regions/IN.json');
const geo = feature(world, world.objects.countries), adm1 = feature(india, india.objects.adm1).features;
const at = (geonameId, countryCode, lat, lon, more = {}) => ({ geonameId, countryCode, lat, lon, exitedAirport: true, ...more });
const pune = at(1, 'IN', 18.52, 73.86), mumbai = at(2, 'IN', 19.08, 72.88), delhi = at(3, 'IN', 28.61, 77.21), nyc = at(4, 'US', 40.71, -74), suva = at(5, 'FJ', -18.14, 178.44);
const inside = ([x, y]) => x > 0 && x < 330 && y > 0 && y < 160;

it('shows every visited place inside the widget, close up or worldwide', () => {
  const near = worldWidget(geo, [pune, pune, delhi], ['IN']);
  expect(near.dots).toHaveLength(2);
  expect(near.dots.every(inside)).toBe(true);
  expect(near.seen.startsWith('M')).toBe(true);
  const far = worldWidget(geo, [pune, nyc, suva], ['IN', 'US', 'FJ']);
  expect(far.dots.every(inside)).toBe(true);
  expect(worldWidget(geo, [], []).seen).toBe('');
  expect(JSON.stringify(far).length).toBeLessThan(120_000);
});

it('counts states by position and leaves out layovers', () => {
  const s = indiaWidget(adm1, [pune, mumbai, delhi, { ...at(6, 'IN', 13.08, 80.27), exitedAirport: false }, nyc]);
  expect([s.n, s.of]).toEqual([2, 36]);
  expect(s.seen.startsWith('M')).toBe(true);
  expect(indiaWidget(adm1, []).n).toBe(0);
});
