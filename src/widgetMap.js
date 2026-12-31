import { areaFor } from './geo.js';

// The maps on the Android home-screen widgets (InkmapWidget and Widgets.India). The page draws them once per change,
// as paths in the widget's own size, so the widget needs no map data. No dates or notes are handed over.

const WORLD = { w: 330, h: 160, least: 84 }; // least: degrees across, so one country still shows its neighbours

const ringsOf = f => (f.geometry.type === 'Polygon' ? f.geometry.coordinates : f.geometry.type === 'MultiPolygon' ? f.geometry.coordinates.flat() : []);

// Rings to one SVG path: points closer than `step` and shapes smaller than `min` or outside the window are left out.
export function pathOf(features, x, y, { w, h, step = 0.7, min = 1 }) {
  let d = '';
  for (const f of features) for (const ring of ringsOf(f)) {
    const p = ring.map(([lon, lat]) => [x(lon), y(lat)]);
    let l = Infinity, r = -Infinity, t = Infinity, b = -Infinity;
    for (const [px, py] of p) { l = Math.min(l, px); r = Math.max(r, px); t = Math.min(t, py); b = Math.max(b, py); }
    if (r < 0 || l > w || b < 0 || t > h || Math.max(r - l, b - t) < min) continue;
    const out = [p[0]];
    for (const q of p) { const last = out.at(-1); if (Math.hypot(q[0] - last[0], q[1] - last[1]) > step) out.push(q); }
    if (out.length > 2) d += `M${out.map(q => `${q[0].toFixed(1)} ${q[1].toFixed(1)}`).join('L')}z`;
  }
  return d;
}

const countedCities = visits => [...new Map(visits.filter(v => v.exitedAirport).map(v => [v.geonameId, v])).values()];

// Zoomed to the places visited, never closer than `least` degrees and never wider than the world.
export function worldWidget(geo, visits, codes) {
  const { w, h, least } = WORLD, cities = countedCities(visits);
  const lons = cities.map(v => v.lon), lats = cities.map(v => v.lat);
  const [west, east, south, north] = cities.length ? [Math.min(...lons), Math.max(...lons), Math.min(...lats), Math.max(...lats)] : [-180, 180, -58, 80];
  const across = Math.min(360, Math.max(least, (east - west) * 1.35, ((north - south) * 1.6 * w) / h)), k = w / across;
  const mid = Math.min(180 - across / 2, Math.max(across / 2 - 180, (west + east) / 2)), centre = (south + north) / 2;
  const x = lon => (lon - mid) * k + w / 2, y = lat => (centre - lat) * k + h / 2;
  const seen = new Set(codes), land = geo.features.filter(f => f.properties.iso !== 'AQ');
  return {
    land: pathOf(land.filter(f => !seen.has(f.properties.iso)), x, y, WORLD),
    seen: pathOf(land.filter(f => seen.has(f.properties.iso)), x, y, WORLD),
    dots: cities.slice(0, 300).map(v => [+x(v.lon).toFixed(1), +y(v.lat).toFixed(1)]),
  };
}

// India's states and union territories; a state counts when a visited place lies in it, as in the country view.
export function indiaWidget(adm1, visits) {
  const seen = new Set(countedCities(visits).filter(v => v.countryCode === 'IN').map(v => areaFor(v.lon, v.lat, adm1)).filter(Boolean));
  const x = lon => (lon - 68) * 3.77 + 24, y = lat => (37.3 - lat) * 4.05 + 8, box = { w: 158, h: 160, step: 0.6, min: 0.8 };
  return { land: pathOf(adm1.filter(f => !seen.has(f)), x, y, box), seen: pathOf([...seen], x, y, box), n: seen.size, of: adm1.length };
}
