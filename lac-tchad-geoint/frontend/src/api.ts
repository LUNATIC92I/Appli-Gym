export interface Acq {
  id: string; source: string; source_name: string; platform: string; instrument: string; sensor: string; product: string; product_id: string;
  start: string; end: string; time_note: string; published: string | null; resolution_m: number; resolution_note: string; crs: string | null; cloud_cover: number | null;
  geometry: GeoJSON.Polygon | GeoJSON.MultiPolygon; aoi_coverage: number | null; official_url: string; catalog_url: string; download_url: string | null; download_access: string;
  display: string; display_note: string; variants: { key: string; label: string }[]; max_native_zoom: number; processing: string[]; notes: string[]; extra: Record<string, unknown>;
}
export interface Src { source: string; name: string; status: "ok" | "erreur" | "cle_manquante"; count: number; message: string }
export interface Result { acquisitions: Acq[]; sources: Src[]; message: string | null; haute_resolution: { nombre: number; message: string | null }; interroge_le: string }
export interface Check { key: string; label: string; state: string; detail: string }
export interface Cmp {
  mode: string; avertissement: string; a: { debut: string; plateformes: string[] }; b: { debut: string; plateformes: string[] }; image_a: string; image_b: string; ecarts?: string;
  limites: string[]; classes?: { nom: string; description: string; couleur: string; km2: number; part: number }[]; indicateurs?: { nom: string; valeur?: number; avant?: number; apres?: number }[]; part_comparable?: number; part_changee?: number; pas_m?: number;
}
let token = sessionStorage.getItem("jeton") ?? "";
export const headers = (): Record<string, string> => (token ? { "X-App-Token": token } : {});

async function call(path: string, body?: unknown, signal?: AbortSignal): Promise<Response> {
  const go = () => fetch("/api/" + path, { method: body ? "POST" : "GET", headers: { ...headers(), ...(body ? { "Content-Type": "application/json" } : {}) }, body: body ? JSON.stringify(body) : undefined, signal });
  let r = await go();
  if (r.status === 401) {
    token = prompt("Jeton d'accès de la plateforme") ?? "";
    sessionStorage.setItem("jeton", token);
    r = await go();
  }
  if (!r.ok) {
    const d = await r.json().catch(() => ({}));
    throw new Error(typeof d.detail === "string" ? d.detail : Array.isArray(d.detail) ? d.detail.map((x: { msg: string }) => x.msg.replace("Value error, ", "")).join(". ") : `Erreur ${r.status}`);
  }
  return r;
}
export const json = async <T>(p: string, b?: unknown, s?: AbortSignal): Promise<T> => (await call(p, b, s)).json();
export const blob = async (p: string, b?: unknown, s?: AbortSignal): Promise<Blob> => (await call(p, b, s)).blob();
