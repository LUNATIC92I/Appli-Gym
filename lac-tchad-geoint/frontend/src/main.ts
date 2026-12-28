import maplibregl from "maplibre-gl";
import "maplibre-gl/dist/maplibre-gl.css";
import "./style.css";
import { blob, headers, json, type Acq, type Check, type Cmp, type Result } from "./api";

/** Un passage regroupe les tuiles prises par un même satellite au même moment. */
interface Pass { key: string; items: Acq[]; main: Acq; t: number; out: boolean; cover: number }
/** Sources relues une par une : les autres (à clé) ne donnent que des métadonnées. */
const CHECKED = ["cdse", "usgs", "nasa", "eumetsat"];
type Box = [number, number, number, number];

const $ = <T extends HTMLElement = HTMLElement>(s: string) => document.querySelector(s) as T;
const esc = (s: unknown) => String(s ?? "").replace(/[&<>"']/g, (c) => `&#${c.charCodeAt(0)};`);
const href = (u: string) => (/^https:\/\//.test(u) ? esc(u) : "#");
const num = (x: number, d = 0) => x.toLocaleString("fr-FR", { minimumFractionDigits: d, maximumFractionDigits: d });
const utc = (s: string | number, o: Intl.DateTimeFormatOptions = { day: "2-digit", month: "2-digit", year: "numeric", hour: "2-digit", minute: "2-digit", second: "2-digit" }) => new Date(s).toLocaleString("fr-FR", { ...o, timeZone: "UTC" });
const hm = (t: number | string) => utc(t, { hour: "2-digit", minute: "2-digit" });
const PRESETS: [string, Box][] = [["Lac entier", [12.9, 12.4, 15.5, 14.4]], ["Bassin nord", [12.9, 13.35, 14.4, 14.4]], ["Bassin sud", [13.6, 12.4, 15.5, 13.6]], ["Rive tchadienne", [14.0, 12.7, 15.4, 13.8]]];

let aoi: Box = [...PRESETS[0][1]];
let win = { t0: 0, t1: 0 };
let result: Result | null = null;
let context: Acq[] = [];
let passes: Pass[] = [];
let sel: Pass | null = null;
let variant = "";
let tab = "meta";
let pins = new Set<string>();
let cmpReq: { a: string[]; b: string[]; bbox: Box } | null = null;
let cmpRes: Cmp | null = null;
let run = 0;
const verif = new Map<string, { checks: Check[] } | string>();
const thumbs = new Map<string, string>();

const map = new maplibregl.Map({
  container: "map", style: { version: 8, sources: {}, layers: [{ id: "bg", type: "background", paint: { "background-color": "#0a1628" } }] }, bounds: aoi, fitBoundsOptions: { padding: 30 },
  maxZoom: 16, attributionControl: { compact: true }, dragRotate: false, pitchWithRotate: false,
  transformRequest: (u) => (new URL(u, location.href).pathname.startsWith("/api/") ? { url: new URL(u, location.href).href, headers: headers() } : { url: u }),
});
map.touchZoomRotate.disableRotation();
map.addControl(new maplibregl.NavigationControl({ showCompass: false }), "top-right");
map.addControl(new maplibregl.ScaleControl({ maxWidth: 140 }), "bottom-left");

const poly = (b: Box): GeoJSON.Polygon => ({ type: "Polygon", coordinates: [[[b[0], b[1]], [b[2], b[1]], [b[2], b[3]], [b[0], b[3]], [b[0], b[1]]]] });
const fc = (f: GeoJSON.Feature[] = []): GeoJSON.FeatureCollection => ({ type: "FeatureCollection", features: f });
const setData = (id: string, d: GeoJSON.GeoJSON) => (map.getSource(id) as maplibregl.GeoJSONSource | undefined)?.setData(d);
const baseIds: string[] = [];

async function basemap() {
  try {
    const st = await (await fetch("https://tiles.openfreemap.org/styles/dark")).json();
    map.setGlyphs(st.glyphs);
    map.addSource("openmaptiles", { ...st.sources.openmaptiles, attribution: '<a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>' });
    for (const l of st.layers) {
      if (l.source !== "openmaptiles") continue;
      if (l.layout) { delete l.layout["icon-image"]; }
      if (l.id === "water") l.paint = { "fill-color": "#10294a" };
      if (l.type === "symbol") l.paint = { "text-color": "#dfe8f5", "text-halo-color": "#0a1628", "text-halo-width": 1.4 };
      if (l.id.startsWith("boundary")) l.paint = { ...l.paint, "line-color": "#8fa3c1" };
      const above = l.type === "symbol" || l.id.startsWith("boundary");
      map.addLayer(l, above ? "foot-line" : "img-anchor");
      baseIds.push(l.id);
    }
  } catch {
    $("#l-base").closest("label")!.title = "Fond de carte indisponible. Les images restent consultables.";
  }
}

const ready = new Promise<void>((ok) => map.on("load", () => {
  map.addSource("aoi", { type: "geojson", data: poly(aoi) });
  map.addSource("foot", { type: "geojson", data: fc() });
  map.addSource("mark", { type: "geojson", data: fc() });
  map.addLayer({ id: "img-anchor", type: "background", layout: { visibility: "none" } });
  map.addLayer({ id: "foot-line", type: "line", source: "foot", paint: { "line-color": ["case", ["get", "out"], "#b98a35", "#4f8fc0"], "line-width": 1, "line-opacity": 0.35 } });
  map.addLayer({ id: "mark-line", type: "line", source: "mark", paint: { "line-color": "#63bdf5", "line-width": 2 } });
  map.addLayer({ id: "aoi-line", type: "line", source: "aoi", paint: { "line-color": "#ffb020", "line-width": 2 } });
  void basemap();
  ok();
}));

// ---------- image affichée ----------
let shown: string[] = [];
function clearImage() {
  for (const id of shown) { if (map.getLayer(id)) map.removeLayer(id); if (map.getSource(id)) map.removeSource(id); }
  shown = [];
}
function bounds(g: Acq["geometry"]): Box {
  const p = (g.type === "Polygon" ? g.coordinates : g.coordinates.flat()).flat();
  const x = p.map((c) => c[0]), y = p.map((c) => c[1]);
  return [Math.min(...x), Math.max(-85, Math.min(...y)), Math.max(...x), Math.min(85, Math.max(...y))];
}
function drawImage() {
  clearImage();
  const p = sel;
  if (!p || p.main.display === "aucun") return;
  const before = map.getLayer("img-top") ? "img-top" : firstAbove();
  p.items.forEach((a, i) => {
    const id = `img-${++run}-${i}`;
    map.addSource(id, { type: "raster", tiles: [`${location.origin}/api/tuiles/${variant}/{z}/{x}/{y}.png?id=${encodeURIComponent(a.id)}`], tileSize: 256, maxzoom: a.max_native_zoom, bounds: bounds(a.geometry), attribution: esc(a.source_name) });
    map.addLayer({ id, type: "raster", source: id, paint: { "raster-opacity": +$<HTMLInputElement>("#opacity").value / 100, "raster-fade-duration": 0 }, layout: { visibility: $<HTMLInputElement>("#l-img").checked ? "visible" : "none" } }, before);
    shown.push(id);
  });
}
function firstAbove() {
  const s = map.getStyle().layers.find((l) => l.id !== "img-anchor" && (l.type === "symbol" || l.id.startsWith("boundary") || l.id === "foot-line"));
  return s?.id;
}

// ---------- regroupement ----------
function group(xs: Acq[], out: boolean): Pass[] {
  const g = new Map<string, Acq[]>();
  for (const a of xs) {
    const k = a.source === "eumetsat" ? a.id : `${a.platform}|${a.product}|${Math.floor(Date.parse(a.start) / 9e5)}|${a.display}`;
    g.set(k, [...(g.get(k) ?? []), a]);
  }
  return [...g].map(([key, items]) => {
    items.sort((a, b) => (b.aoi_coverage ?? 0) - (a.aoi_coverage ?? 0));
    return { key, items: items.slice(0, 24), main: items[0], t: Math.min(...items.map((a) => Date.parse(a.start))), out, cover: Math.min(100, items.reduce((s, a) => s + (a.aoi_coverage ?? 0), 0)) };
  });
}
const label = (p: Pass) => `${p.main.platform} ${p.main.instrument}`;
function delta(p: Pass) {
  const d = p.t < win.t0 ? win.t0 - p.t : p.t - win.t1, h = d / 36e5;
  return `${h >= 48 ? num(h / 24, 1) + " jours" : num(h, h < 10 ? 1 : 0) + " h"} ${p.t < win.t0 ? "avant" : "après"} la fenêtre`;
}

// ---------- recherche ----------
const val = (s: string) => $<HTMLInputElement>(s).value;
function criteria(out = false) {
  const d = 864e5 * 4, now = Date.now();
  const r = val("#res") ? +val("#res") : null;
  return {
    aoi: poly(aoi), start: new Date(out ? win.t0 - d : win.t0).toISOString(), end: new Date(out ? Math.max(Math.min(win.t1 + d, now), win.t1) : win.t1).toISOString(),
    sensors: [...document.querySelectorAll<HTMLInputElement>("#sensors input:checked")].map((x) => x.value), platforms: val("#platform") ? [val("#platform")] : [],
    max_resolution_m: out ? Math.min(r ?? 30, 30) : r, max_cloud: val("#cloud") ? +val("#cloud") : null,
  };
}
function readForm(): string | null {
  const b = ["#w", "#s", "#e", "#n"].map((k) => parseFloat(val(k).replace(",", "."))) as Box;
  if (b.some(Number.isNaN) || b[0] >= b[2] || b[1] >= b[3]) return "Coordonnées invalides : l'ouest doit précéder l'est, et le sud le nord.";
  const t0 = Date.parse(`${val("#date")}T${val("#t0")}:00Z`), t1 = Date.parse(`${val("#date")}T${val("#t1")}:00Z`);
  if (Number.isNaN(t0) || Number.isNaN(t1) || t1 <= t0) return "L'heure de fin doit suivre l'heure de début.";
  if (!document.querySelector("#sensors input:checked")) return "Choisissez au moins un type de capteur.";
  aoi = b; win = { t0, t1 };
  return null;
}
let abort: AbortController | null = null;
async function search(fit = false) {
  const err = readForm();
  if (err) { $("#verdict").innerHTML = `<strong class="none">${esc(err)}</strong>`; return; }
  abort?.abort();
  const ac = (abort = new AbortController());
  await ready;
  setData("aoi", poly(aoi));
  if (fit) map.fitBounds(aoi, { padding: 30, duration: 500 });
  $("#window-label").textContent = `Images prises le ${utc(win.t0, { day: "numeric", month: "long", year: "numeric" })}, de ${hm(win.t0)} à ${hm(win.t1)} UTC`;
  $("#verdict").innerHTML = "<strong>Interrogation des catalogues officiels</strong><p>Chaque créneau Meteosat est contrôlé séparément. Quelques secondes suffisent en général.</p>";
  $<HTMLButtonElement>("#go").disabled = true;
  closeSwipe();
  try {
    const [r, c] = await Promise.all([json<Result>("recherche", criteria(), ac.signal), $<HTMLInputElement>("#ctx").checked ? json<Result>("recherche", criteria(true), ac.signal) : null]);
    result = r;
    context = (c?.acquisitions ?? []).filter((a) => Date.parse(a.end) < win.t0 || Date.parse(a.start) > win.t1);
    passes = [...group(r.acquisitions, false), ...group(context, true)].sort((a, b) => a.t - b.t);
    cmpReq = cmpRes = null; pins = new Set(); $("#report").textContent = "Exporter le rapport PDF";
    verif.clear(); thumbs.clear();
    const keep = passes.find((p) => p.key === sel?.key);
    const inside = passes.filter((p) => !p.out && p.main.display !== "aucun").sort((a, b) => a.main.resolution_m - b.main.resolution_m || b.cover - a.cover);
    platforms();
    renderAll();
    select(keep ?? inside[0] ?? null);
  } catch (e) {
    if ((e as Error).name === "AbortError") return;
    result = null; passes = []; renderAll(); select(null);
    $("#verdict").innerHTML = `<strong class="none">La recherche n'a pas abouti</strong><p>${esc((e as Error).message)}. Ce n'est pas un constat d'absence d'image.</p>`;
  } finally { if (abort === ac) $<HTMLButtonElement>("#go").disabled = false; }
}
function platforms() {
  const s = $<HTMLSelectElement>("#platform"), v = s.value;
  const known = ["Sentinel-1A", "Sentinel-1C", "Sentinel-1D", "Sentinel-2A", "Sentinel-2B", "Sentinel-2C", "Sentinel-3A", "Sentinel-3B", "Landsat 8", "Landsat 9", "Meteosat MTG", "Terra", "Aqua", "Suomi NPP", "NOAA-20", "NOAA-21", "PACE", "PlanetScope", "SkySat"];
  const all = [...new Set([...known, ...passes.map((p) => p.main.platform), ...(v ? [v] : [])])];
  s.innerHTML = '<option value="">Tous</option>' + all.map((x) => `<option>${esc(x)}</option>`).join("");
  s.value = v;
}

// ---------- affichage ----------
function renderAll() { verdict(); sources(); timeline(); gallery(); }
function verdict() {
  if (!result) return;
  const n = result.acquisitions.length, bad = result.sources.filter((s) => s.status === "erreur"), key = result.sources.filter((s) => s.status === "cle_manquante");
  let h = "";
  if (!n) h = `<strong class="none">${esc(result.message)}</strong>`;
  else {
    const best = Math.min(...result.acquisitions.map((a) => a.resolution_m));
    h = `<strong>${n} ${n > 1 ? "acquisitions vérifiées" : "acquisition vérifiée"} dans la fenêtre, ${num(best)} m au mieux</strong>`;
    if (result.haute_resolution.message) h += `<p class="none">À 30 m ou mieux : ${esc(result.haute_resolution.message)}</p>`;
    if (best >= 100) h += "<p>À cette finesse, aucun bâtiment, véhicule ou bateau n'est visible.</p>";
  }
  const hid = result.sources.reduce((t, s) => t + s.count, 0) - n;
  if (hid > 0) h += `<p>${hid} ${hid > 1 ? "acquisitions de la fenêtre sont masquées" : "acquisition de la fenêtre est masquée"} par vos filtres.</p>`;
  if (bad.length) h += `<p class="none">Constat incomplet. Sans réponse : ${esc(bad.map((s) => s.name).join(", "))}.</p>`;
  if (key.length) h += `<p>Non interrogés, faute de clé : ${esc(key.map((s) => s.name).join(", "))}.</p>`;
  $("#verdict").innerHTML = h;
}
function sources() {
  $("#sources").innerHTML = (result?.sources ?? []).map((s) => {
    const [t, c] = s.status === "ok" ? [String(s.count), s.count ? "has" : ""] : s.status === "erreur" ? ["erreur", "bad"] : ["clé requise", "key"];
    return `<li><span>${esc(s.name)}</span><span class="n ${c}">${t}</span>${s.message ? `<small>${esc(s.message)}</small>` : ""}</li>`;
  }).join("");
}
const LANES = ["30 m ou mieux", "Radar", "300 à 1200 m", "Meteosat"];
const lane = (p: Pass) => (p.main.source === "eumetsat" ? 3 : p.main.sensor === "radar" ? 1 : p.main.resolution_m <= 30 ? 0 : 2);
function timeline() {
  const el = $("#timeline"), W = el.clientWidth || 900, L = 104, R = 14, wide = passes.some((p) => p.out);
  const a = wide ? win.t0 - 4 * 864e5 : win.t0 - 9e5, b = wide ? win.t1 + 4 * 864e5 : win.t1 + 9e5;
  const x = (t: number) => L + ((t - a) / (b - a)) * (W - L - R);
  let s = `<svg viewBox="0 0 ${W} 88" role="group" aria-label="Chronologie des acquisitions, heures UTC"><rect x="${x(win.t0)}" y="2" width="${Math.max(3, x(win.t1) - x(win.t0))}" height="68" fill="#57cf9b" opacity=".13"/>`;
  LANES.forEach((l, i) => (s += `<text x="12" y="${15 + i * 17}">${l}</text><line x1="${L}" x2="${W - R}" y1="${11 + i * 17}" y2="${11 + i * 17}" stroke="#1f3556"/>`));
  const step = wide ? 864e5 : (b - a) / 36e5 > 12 ? 108e5 : 36e5;
  for (let t = Math.ceil(a / step) * step; t <= b; t += step) s += `<line x1="${x(t)}" x2="${x(t)}" y1="2" y2="70" stroke="#1f3556" stroke-dasharray="2 3"/><text x="${x(t)}" y="83" text-anchor="middle">${wide ? utc(t, { day: "2-digit", month: "2-digit" }) : hm(t)}</text>`;
  passes.forEach((p, i) => {
    const on = p === sel, w = on ? 7 : 5;
    s += `<g class="mk" tabindex="0" role="button" data-i="${i}" aria-label="${esc(label(p))}, ${utc(p.t)} UTC"><title>${esc(label(p))}, ${utc(p.t)} UTC${p.out ? ", hors fenêtre" : ""}</title><rect x="${x(p.t) - w / 2}" y="${(on ? 3 : 5) + lane(p) * 17}" width="${w}" height="${on ? 16 : 12}" fill="${on ? "#fff" : p.out ? "#c9922e" : "#63bdf5"}"/></g>`;
  });
  el.innerHTML = s + "</svg>";
}
const io = new IntersectionObserver((es) => es.forEach((e) => { if (e.isIntersecting) { io.unobserve(e.target); void thumb(e.target as HTMLElement); } }), { root: $("#gallery"), rootMargin: "120px" });
async function thumb(el: HTMLElement) {
  const p = passes[+el.dataset.i!];
  if (!p) return;
  const box = el.querySelector<HTMLElement>(".im")!;
  if (p.main.display === "aucun") { box.textContent = "Pas de rendu public"; return; }
  try {
    if (!thumbs.has(p.key)) thumbs.set(p.key, URL.createObjectURL(await blob(`apercu.png?variant=${p.main.variants[0].key}&bbox=${aoi.join(",")}&${p.items.map((a) => "id=" + encodeURIComponent(a.id)).join("&")}`)));
    box.textContent = ""; box.classList.add("ok"); box.style.backgroundImage = `url(${thumbs.get(p.key)})`;
  } catch { box.textContent = "Aperçu indisponible"; }
}
function gallery() {
  const card = (p: Pass) => {
    const a = p.main, cl = p.items.map((i) => i.cloud_cover).filter((c): c is number => c !== null);
    return `<button class="card ${p.out ? "out" : ""} ${p === sel ? "sel" : ""}" data-i="${passes.indexOf(p)}"><div class="im">Chargement</div><div><b>${esc(label(p))}</b>${utc(p.t, { day: "2-digit", month: "2-digit", hour: "2-digit", minute: "2-digit" })} UTC<br><em>${num(a.resolution_m)} m${p.items.length > 1 ? `, ${p.items.length} tuiles` : ""}${cl.length ? `<br>Nuages ${num(Math.min(...cl))}${cl.length > 1 ? " à " + num(Math.max(...cl)) : ""} %` : ""}${p.out ? `<br><span class="warn">${delta(p)}</span>` : ""}</em></div></button>`;
  };
  const order = (a: Pass, b: Pass) => a.main.resolution_m - b.main.resolution_m || a.t - b.t;
  const ins = passes.filter((p) => !p.out).sort(order), outs = passes.filter((p) => p.out);
  $("#gallery").innerHTML = `<h3>Dans la fenêtre</h3>${ins.map(card).join("") || `<p class="empty">${esc(result ? result.message ?? "" : "Aucune recherche aboutie.")}</p>`}${outs.length ? `<h3 class="out">Hors fenêtre, pour contexte seulement</h3>${outs.map(card).join("")}` : ""}`;
  document.querySelectorAll<HTMLElement>(".card").forEach((c) => io.observe(c));
}
function select(p: Pass | null) {
  sel = p;
  variant = p?.main.variants.some((v) => v.key === variant) ? variant : p?.main.variants[0]?.key ?? "";
  document.querySelectorAll<HTMLElement>(".card").forEach((c) => c.classList.toggle("sel", passes[+c.dataset.i!] === p));
  timeline(); drawImage(); stamp();
  setData("mark", fc(p && p.main.source !== "eumetsat" ? p.items.map((a) => ({ type: "Feature", properties: {}, geometry: a.geometry })) : []));
  setData("foot", fc(passes.filter((x) => x.main.source !== "eumetsat").flatMap((x) => x.items.map((a) => ({ type: "Feature" as const, properties: { out: x.out }, geometry: a.geometry })))));
  $("#variants").innerHTML = p && p.main.variants.length > 1 ? `<label>Rendu<select id="variant">${p.main.variants.map((v) => `<option value="${v.key}" ${v.key === variant ? "selected" : ""}>${esc(v.label)}</option>`).join("")}</select></label>` : "";
  panel();
}
function stamp() {
  const el = $("#stamp");
  el.hidden = !sel;
  if (!sel) return;
  el.className = sel.out ? "out" : "";
  const over = map.getZoom() > sel.main.max_native_zoom + 1.5;
  el.innerHTML = `<b>${esc(label(sel))}, ${utc(sel.t)} UTC</b> <span>${sel.out ? "Hors fenêtre, " + delta(sel) : "Dans la fenêtre"}</span>${sel.main.display === "aucun" ? "<i>Aucun rendu public de cette image. Le fichier original est à télécharger.</i>" : over ? "<i>Agrandi au-delà de la résolution réelle. Aucun détail supplémentaire.</i>" : ""}`;
}
const dms = (v: number, p: string, m: string) => { const s = Math.round(Math.abs(v) * 3600); return `${Math.floor(s / 3600)}° ${String(Math.floor(s / 60) % 60).padStart(2, "0")}′ ${String(s % 60).padStart(2, "0")}″ ${v >= 0 ? p : m}`; };

// ---------- panneau ----------
function panel() {
  document.querySelectorAll<HTMLElement>("nav button").forEach((b) => b.setAttribute("aria-selected", String(b.dataset.tab === tab)));
  const el = $("#tab");
  if (tab === "comp") return compTab(el);
  if (!sel) { el.innerHTML = '<p class="mut">Sélectionnez une image dans la galerie ou la chronologie.</p>'; return; }
  if (tab === "meta") metaTab(el); else void verifTab(el);
}
function metaTab(el: HTMLElement) {
  const p = sel!, a = p.main, b = bounds(a.geometry), disk = a.source === "eumetsat";
  const rows: [string, string][] = [
    ["Satellite et capteur", `${esc(label(p))}, ${esc(a.sensor)}`],
    ["Capture", `${utc(a.start)} UTC${a.end !== a.start ? `, jusqu'à ${utc(a.end, { hour: "2-digit", minute: "2-digit", second: "2-digit" })}` : ""}${a.time_note ? `<br><span class="mut">${esc(a.time_note)}</span>` : ""}`],
    ["Publication", a.published ? `${utc(a.published)} UTC <span class="mut">(mise en ligne, à ne pas confondre avec la capture)</span>` : "Non fournie par ce catalogue"],
    ["Résolution", `${num(a.resolution_m)} m. <span class="mut">${esc(a.resolution_note)}</span>`],
    ["Nuages", a.cloud_cover !== null ? `${num(a.cloud_cover)} % sur l'image entière` : a.sensor === "radar" ? "Sans objet pour le radar" : "Non publiés pour ce produit"],
    ["Emprise", disk ? "Disque terrestre complet, vu de 0° de longitude" : `${num(b[1], 4)} à ${num(b[3], 4)}° N, ${num(b[0], 4)} à ${num(b[2], 4)}° E`],
    ["Centre", disk ? "0° N, 0° E" : `${dms((b[1] + b[3]) / 2, "N", "S")}, ${dms((b[0] + b[2]) / 2, "E", "O")}`],
    ["Zone d'étude couverte", `${num(p.cover)} %${p.items.length > 1 ? `, avec ${p.items.length} tuiles` : ""}`],
    ["Identifiant", `<span class="mono">${esc(a.product_id)}</span>`],
    ["Source officielle", `${esc(a.source_name)}. <a href="${href(a.catalog_url)}" target="_blank" rel="noopener noreferrer">Fiche du catalogue</a>, <a href="${href(a.official_url)}" target="_blank" rel="noopener noreferrer">visionneuse</a>`],
    ["Données originales", a.download_url ? `<a href="${href(a.download_url)}" target="_blank" rel="noopener noreferrer">Télécharger</a>. ${esc(a.download_access)}` : esc(a.download_access)],
    ["Image affichée", esc(a.display_note)],
    ...(a.notes.length ? [["À savoir", a.notes.map(esc).join("<br>")] as [string, string]] : []),
  ];
  const others = p.items.length > 1 ? `<details><summary>Identifiants des ${p.items.length} tuiles</summary><p class="mono">${p.items.map((i) => esc(i.product_id)).join("<br>")}</p></details>` : "";
  el.innerHTML = `<div class="row">${CHECKED.includes(a.source) ? `<button id="pin">${pins.has(p.key) ? "Retirer du rapport" : "Ajouter au rapport"}</button>` : ""}<button id="zoomto">Voir l'emprise</button></div><dl>${rows.map(([k, v]) => `<dt>${k}</dt><dd>${v}</dd>`).join("")}</dl>${others}`;
}
const STATE: Record<string, string> = { ok: "Vérifié", attention: "À nuancer", info: "Information", inconnu: "Inconnu", echec: "Échec" };
async function verifTab(el: HTMLElement) {
  const a = sel!.main, k = sel!.key;
  if (!CHECKED.includes(a.source)) { el.innerHTML = '<p class="mut">Contrôle automatique non disponible pour cette source commerciale. Vérifiez les métadonnées auprès du fournisseur.</p>'; return; }
  if (!verif.has(k)) {
    el.innerHTML = '<p class="mut">Contrôle en cours auprès des sources officielles.</p>';
    try { verif.set(k, await json("verification", { aoi: poly(aoi), id: a.id })); } catch (e) { verif.set(k, (e as Error).message); }
    if (sel?.key !== k || tab !== "verif") { if (typeof verif.get(k) === "string") verif.delete(k); return; }
  }
  const v = verif.get(k)!;
  if (typeof v === "string") { verif.delete(k); el.innerHTML = `<p class="warn">${esc(v)}</p><button id="retry">Réessayer</button>`; return; }
  el.innerHTML = `${sel!.items.length > 1 ? '<p class="mut">Contrôle de la tuile qui couvre le mieux la zone.</p>' : ""}${v.checks.map((c) => `<div class="k"><span class="s-${c.state}">${STATE[c.state]}</span><div><b>${esc(c.label)}</b><p>${esc(c.detail)}</p></div></div>`).join("")}`;
}
function compTab(el: HTMLElement) {
  const ps = passes.filter((p) => p.main.display !== "aucun");
  if (ps.length < 2) { el.innerHTML = '<p>Il faut deux images. Cochez « Ajouter les images voisines » dans les filtres pour disposer de dates avant et après.</p>'; return; }
  const cmpable = (p: Pass) => p.main.display === "cog" && p.main.sensor === "optique";
  const good = ps.filter(cmpable), a0 = [...good].reverse().find((p) => p.t < win.t0 && good.some((q) => q.t > win.t1 && q.main.product === p.main.product)) ?? ps[0];
  const b0 = good.find((p) => p.t > win.t1 && p.main.product === a0.main.product) ?? ps[ps.length - 1];
  const cur = (s: string, d: Pass) => { const v = $<HTMLSelectElement>(s)?.value; return ps.find((p) => p.key === v) ?? d; };
  const A = cur("#ca", a0), B = cur("#cb", b0);
  const opt = (s: Pass) => ps.map((p) => `<option value="${esc(p.key)}" ${p === s ? "selected" : ""}>${utc(p.t, { day: "2-digit", month: "2-digit", hour: "2-digit", minute: "2-digit" })} ${esc(label(p))}, ${num(p.main.resolution_m)} m${p.out ? " (hors fenêtre)" : ""}</option>`).join("");
  let h = `<div class="row"><label>Image A<select id="ca">${opt(A)}</select></label><label>Image B<select id="cb">${opt(B)}</select></label><button class="primary" id="docmp">Comparer la vue actuelle</button></div><p class="warn">Une différence visuelle ne prouve ni une cause, ni une activité militaire.</p><div id="cres">`;
  if (cmpRes) {
    const c = cmpRes;
    h += `<p>${esc(c.a.plateformes.join(", "))}, ${utc(c.a.debut)} UTC, puis ${esc(c.b.plateformes.join(", "))}, ${utc(c.b.debut)} UTC.</p>`;
    if (c.classes?.length) h += `<p>${num(c.part_changee!, 1)} % de la surface comparable a changé. Surface comparable : ${num(c.part_comparable!)} % de la vue, à ${num(c.pas_m!)} m par pixel.</p><table><tr><th>Écart observé</th><th>Critère</th><th>Surface</th></tr>${c.classes.map((k) => `<tr><td><span class="sw" style="background:${esc(k.couleur)}"></span>${esc(k.nom)}</td><td class="mut">${esc(k.description)}</td><td class="num">${num(k.km2, 2)} km²</td></tr>`).join("")}${(c.indicateurs ?? []).map((k) => `<tr><td>${esc(k.nom)}</td><td></td><td class="num">${k.valeur !== undefined ? num(k.valeur, 2) : `${num(k.avant!, 2)} puis ${num(k.apres!, 2)}`}</td></tr>`).join("")}</table>`;
    h += c.limites.map((l) => `<p class="mut">${esc(l)}</p>`).join("");
  }
  el.innerHTML = h + "</div>";
}
async function doCompare() {
  const f = (s: string) => passes.find((p) => p.key === val(s))!;
  const A = f("#ca"), B = f("#cb"), b = map.getBounds(), out = $("#cres");
  if (A === B) { out.innerHTML = '<p class="warn">Choisissez deux images différentes.</p>'; return; }
  const bbox: Box = [Math.max(-180, b.getWest()), Math.max(-85, b.getSouth()), Math.min(180, b.getEast()), Math.min(85, b.getNorth())];
  const hit = (p: Pass) => p.items.filter((a) => { const q = bounds(a.geometry); return q[0] < bbox[2] && q[2] > bbox[0] && q[1] < bbox[3] && q[3] > bbox[1]; }).map((a) => a.id);
  const req = { a: hit(A), b: hit(B), bbox };
  if (!req.a.length || !req.b.length) { out.innerHTML = '<p class="warn">L\'une des images ne couvre pas la vue actuelle.</p>'; return; }
  const btn = $<HTMLButtonElement>("#docmp");
  btn.disabled = true; out.innerHTML = '<p class="mut">Lecture des bandes et calcul des écarts.</p>';
  try { const r = await json<Cmp>("comparaison", req); cmpRes = r; cmpReq = req; swipe(r); if (tab === "comp") panel(); }
  catch (e) { out.innerHTML = `<p class="warn">${esc((e as Error).message)}</p>`; btn.disabled = false; }
}
function closeSwipe() { $("#swipe").hidden = true; $("#swipe").innerHTML = ""; }
function swipe(c: Cmp) {
  const el = $("#swipe");
  const tg = (x: Cmp["a"]) => `${esc(x.plateformes.join(", "))}, ${utc(x.debut, { day: "2-digit", month: "2-digit", hour: "2-digit", minute: "2-digit" })} UTC`;
  el.innerHTML = `<div class="hd"><button id="cls">Revenir à la carte</button>${c.ecarts ? '<label><input type="checkbox" id="ec">Écarts calculés (image dérivée)</label>' : ""}</div><div class="fr" tabindex="0" role="slider" aria-label="Limite entre les deux images" aria-valuemin="0" aria-valuemax="100" aria-valuenow="50"><img id="ia" alt="Image A"><img id="ib" alt="Image B"><img id="ie" alt="Écarts" hidden><div class="bar"></div><span class="tg" style="left:8px">A : ${tg(c.a)}</span><span class="tg" style="right:8px">B : ${tg(c.b)}</span></div>`;
  ($("#ia") as HTMLImageElement).src = c.image_a; ($("#ib") as HTMLImageElement).src = c.image_b;
  if (c.ecarts) ($("#ie") as HTMLImageElement).src = c.ecarts;
  el.hidden = false;
  const fr = el.querySelector<HTMLElement>(".fr")!, bar = fr.querySelector<HTMLElement>(".bar")!;
  let v = 50;
  const put = (x: number) => { v = Math.max(0, Math.min(100, x)); $("#ib").style.clipPath = `inset(0 0 0 ${v}%)`; bar.style.left = v + "%"; fr.setAttribute("aria-valuenow", String(Math.round(v))); };
  const mv = (e: PointerEvent) => { const r = fr.getBoundingClientRect(); put(((e.clientX - r.left) / r.width) * 100); };
  fr.onpointerdown = (e) => { fr.setPointerCapture(e.pointerId); mv(e); fr.onpointermove = mv; };
  fr.onpointerup = fr.onpointercancel = () => { fr.onpointermove = null; };
  fr.onkeydown = (e) => { if (e.key === "ArrowLeft") put(v - 3); if (e.key === "ArrowRight") put(v + 3); };
  $("#cls").onclick = closeSwipe;
  const ec = document.querySelector<HTMLInputElement>("#ec");
  if (ec) ec.onchange = () => { $("#ie").hidden = !ec.checked; };
  put(50);
}

// ---------- rapport ----------
async function report() {
  if (!result) return;
  const b = $<HTMLButtonElement>("#report"), t = b.textContent;
  b.disabled = true; b.textContent = "Préparation du rapport";
  const chosen = pins.size ? passes.filter((p) => pins.has(p.key)).slice(0, 8) : sel && !sel.out && CHECKED.includes(sel.main.source) ? [sel] : [];
  try {
    const f = await blob("rapport", { recherche: criteria(), fiches: chosen.map((p) => ({ id: p.main.id, tuiles: p.items.map((a) => a.id), variant: p.main.variants[0]?.key ?? null })), comparaison: cmpReq, contexte_jours: $<HTMLInputElement>("#ctx").checked ? 4 : 0 });
    const a = document.createElement("a");
    a.href = URL.createObjectURL(f); a.download = `lac-tchad-${val("#date")}.pdf`; a.click();
    setTimeout(() => URL.revokeObjectURL(a.href), 6e4);
    b.textContent = t;
  } catch (e) { b.textContent = t; $("#verdict").insertAdjacentHTML("beforeend", `<p class="none">Rapport non produit : ${esc((e as Error).message)}</p>`); }
  b.disabled = false;
}

// ---------- interactions ----------
const fill = () => (["#w", "#s", "#e", "#n"] as const).forEach((k, i) => ($<HTMLInputElement>(k).value = aoi[i].toFixed(4).replace(".", ",")));
$("#preset").innerHTML = PRESETS.map(([n], i) => `<option value="${i}">${n}</option>`).join("") + '<option value="">Zone personnalisée</option>';
$("#preset").onchange = () => { const p = PRESETS[+val("#preset")]; if (val("#preset") && p) { aoi = [...p[1]]; fill(); void search(true); } };
["#w", "#s", "#e", "#n"].forEach((k) => ($(k).oninput = () => ($<HTMLSelectElement>("#preset").value = "")));
$("#filters").onsubmit = (e) => { e.preventDefault(); void search(true); };
$("#ctx").onchange = () => void search();
let drawing = false;
const drawMode = (on: boolean) => { drawing = on; $("#draw").classList.toggle("on", on); $("#draw").textContent = on ? "Cliquez et faites glisser sur la carte" : "Tracer la zone sur la carte"; map.getCanvas().style.cursor = on ? "crosshair" : ""; if (on) map.dragPan.disable(); else map.dragPan.enable(); };
$("#draw").onclick = () => { closeSwipe(); drawMode(!drawing); };
const startDraw = (e: maplibregl.MapMouseEvent | maplibregl.MapTouchEvent) => {
  if (!drawing) return;
  e.preventDefault();
  const o = e.lngLat;
  let b: Box = [...aoi];
  const mv = (m: maplibregl.MapMouseEvent | maplibregl.MapTouchEvent) => { const q = m.lngLat; b = [Math.min(o.lng, q.lng), Math.min(o.lat, q.lat), Math.max(o.lng, q.lng), Math.max(o.lat, q.lat)]; setData("aoi", poly(b)); };
  const up = () => { map.off("mousemove", mv); map.off("touchmove", mv); drawMode(false); if (b[2] - b[0] > 0.002 && b[3] - b[1] > 0.002) { aoi = b; fill(); $<HTMLSelectElement>("#preset").value = ""; void search(); } else setData("aoi", poly(aoi)); };
  map.on("mousemove", mv); map.on("touchmove", mv); map.once("mouseup", up); map.once("touchend", up);
};
map.on("mousedown", startDraw); map.on("touchstart", startDraw);
map.on("mousemove", (e) => { $("#cursor").textContent = `${num(e.lngLat.lat, 5)}° N  ${num(e.lngLat.lng, 5)}° E   ${dms(e.lngLat.lat, "N", "S")}  ${dms(e.lngLat.lng, "E", "O")}`; });
map.on("zoomend", stamp);
$("#gallery").onclick = (e) => { const c = (e.target as HTMLElement).closest<HTMLElement>(".card"); if (c) { closeSwipe(); select(passes[+c.dataset.i!]); } };
const pick = (e: Event) => { const g = (e.target as Element).closest<SVGGElement>(".mk"); if (g) { closeSwipe(); select(passes[+g.dataset.i!]); } };
$("#timeline").onclick = pick;
$("#timeline").onkeydown = (e) => { if (e.key === "Enter" || e.key === " ") { e.preventDefault(); pick(e); } };
document.addEventListener("keydown", (e) => {
  if (e.key === "Escape") { closeSwipe(); if (drawing) drawMode(false); }
});
$("#layers").addEventListener("input", (e) => {
  const t = e.target as HTMLInputElement, vis = (ids: string[], on: boolean) => ids.forEach((i) => map.getLayer(i) && map.setLayoutProperty(i, "visibility", on ? "visible" : "none"));
  if (t.id === "opacity") shown.forEach((i) => map.setPaintProperty(i, "raster-opacity", +t.value / 100));
  if (t.id === "l-img") vis(shown, t.checked);
  if (t.id === "l-foot") vis(["foot-line", "mark-line"], t.checked);
  if (t.id === "l-base") vis(baseIds, t.checked);
  if (t.id === "variant") { variant = t.value; drawImage(); }
});
document.querySelector("nav")!.onclick = (e) => { const t = (e.target as HTMLElement).dataset.tab; if (t) { tab = t; panel(); } };
$("#tab").onclick = (e) => {
  const id = (e.target as HTMLElement).id;
  if (id === "pin" && sel) { if (pins.has(sel.key)) pins.delete(sel.key); else pins.add(sel.key); panel(); $("#report").textContent = pins.size ? `Exporter le rapport PDF (${pins.size} ${pins.size > 1 ? "images" : "image"})` : "Exporter le rapport PDF"; }
  if (id === "zoomto" && sel) { const b = sel.main.source === "eumetsat" ? aoi : sel.items.map((a) => bounds(a.geometry)).reduce((x, y) => [Math.min(x[0], y[0]), Math.min(x[1], y[1]), Math.max(x[2], y[2]), Math.max(x[3], y[3])] as Box); map.fitBounds(b, { padding: 30 }); }
  if (id === "docmp") void doCompare();
  if (id === "retry") panel();
};
$("#report").onclick = () => void report();
new ResizeObserver(() => timeline()).observe($("#timeline"));
json<{ postgis: boolean }>("sante").then((s) => ($("#pg").textContent = s.postgis ? "Archive PostGIS active" : "Sans archive")).catch(() => {});
fill(); platforms();
void search();
if (import.meta.env.DEV) Object.assign(window, { map });
