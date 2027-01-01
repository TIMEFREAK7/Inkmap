import { feature } from 'topojson-client';

// Relative URLs so the same build works from Vercel, Capacitor (https://localhost) and Electron (file://).
const url = name => `${import.meta.env.BASE_URL}data/${name}`;

export async function loadCountries() {
  const [list, topo, admin1] = await Promise.all([
    fetch(url('countries.json')).then(r => r.json()),
    fetch(url('countries.topo.json')).then(r => r.json()),
    fetch(url('admin1.json')).then(r => r.json()),
  ]);
  const byCode = Object.fromEntries(list.map(c => [c.code, c]));
  const geo = feature(topo, topo.objects.countries);
  for (const f of geo.features) f.properties.continent = byCode[f.properties.iso]?.continent;
  return { list, byCode, geo, admin1 };
}

// Columns: id name ascii lat lon cc admin1 pop alts section (see data-pipeline/build.mjs).
// Git on Windows can check these files out with CRLF, so both parsers take either line ending.
export function parsePlaces(text) {
  const lines = text.split(/\r?\n/);
  const places = new Array(lines.length - 2);
  let n = 0;
  for (let i = 1; i < lines.length; i++) {
    const l = lines[i];
    if (!l) continue;
    const f = l.split('\t');
    places[n++] = {
      id: +f[0], name: f[1], ascii: f[2] || f[1], lat: +f[3], lon: +f[4],
      cc: f[5], admin1: f[6], pop: +f[7], alts: f[8] ? f[8].split('|') : [], section: f[9] === 'x',
    };
  }
  places.length = n;
  return places;
}

// Starts the places worker. Resolves once the index is built; then search(query) answers in the background.
export function startPlaces() {
  const worker = new Worker(new URL('./places.worker.js', import.meta.url), { type: 'module' });
  const pending = new Map();
  let seq = 0;
  const ask = msg => new Promise((resolve, reject) => {
    const id = ++seq;
    pending.set(id, { resolve, reject });
    worker.postMessage({ ...msg, id });
  });
  worker.onmessage = ({ data }) => {
    const p = pending.get(data.id);
    if (data.error) p?.reject(new Error(data.error)); else p?.resolve(data);
    pending.delete(data.id);
  };
  worker.onerror = e => {
    for (const p of pending.values()) p.reject(new Error(e.message || 'places worker failed'));
    pending.clear();
  };
  // Absolute URL: the worker's own base is assets/.
  const airportsUrl = new URL(url('airports.tsv'), document.baseURI).href;
  return ask({ type: 'load', url: new URL(url('places.tsv'), document.baseURI).href }).then(({ count, ms }) => ({
    count, ms,
    search: query => ask({ type: 'search', query }).then(r => r.results),
    // points: [{ lat, lon, day }] from photos, home: { lat, lon } or null -> { trips, skipped } (see backfill.js)
    trips: (points, home) => ask({ type: 'trips', points, home, airportsUrl }),
    // IATA codes -> { code: place } for the city each airport serves
    airportCities: codes => ask({ type: 'airportCities', codes, airportsUrl }).then(r => r.cities),
  }));
}

// States (adm1) and districts (adm2) of one country from geoBoundaries, loaded when its view first opens.
// Resolves null for the few small territories geoBoundaries doesn't cover.
const regions = {};
export function loadRegions(code) {
  regions[code] ||= fetch(url(`regions/${code}.json`))
    .then(r => (r.ok ? r.json() : null))
    .then(topo => topo && Object.fromEntries(Object.keys(topo.objects).map(k => [k, feature(topo, topo.objects[k]).features])))
    .catch(() => null);
  return regions[code];
}

export const loadBoundarySources = () => fetch(url('boundary-sources.json')).then(r => r.json());

// Columns: iata name lat lon cc city (see data-pipeline/build.mjs).
export const parseAirports = text => text.split(/\r?\n/).slice(1).filter(Boolean).map(l => {
  const f = l.split('\t');
  return { iata: f[0], name: f[1], lat: +f[2], lon: +f[3], cc: f[4], city: f[5] };
});

// Cities of 150,000+ people as [lon, lat, size], for the globe's night-side lights.
export const loadLights = () => fetch(url('lights.json')).then(r => r.json());
