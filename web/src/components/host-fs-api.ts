import { getToken } from "../api";
import { signedParams } from "../ticket";

export const HOSTFS_PREFIX = "hostfs:";

export interface HostFsShortcut {
  id: string;
  label: string;
  path: string;
}

export interface HostFsEntry {
  name: string;
  path: string;
  is_dir: boolean;
  is_symlink: boolean;
  type: string;
  size: number | null;
  modified: string | null;
  readable: boolean;
}

export interface HostFsListResponse {
  path: string;
  parent: string | null;
  read_only: boolean;
  shortcuts: HostFsShortcut[];
  entries: HostFsEntry[];
  total: number;
  truncated: boolean;
}

export interface HostFsTextResponse {
  path: string;
  name: string;
  size: number;
  binary: boolean;
  truncated: boolean;
  text: string;
}

export function isHostFsPath(path: string): boolean {
  return path.startsWith(HOSTFS_PREFIX);
}

export function stripHostFsPrefix(path: string): string {
  if (!isHostFsPath(path)) return path;
  const raw = path.slice(HOSTFS_PREFIX.length);
  return raw.startsWith("/") ? raw : `/${raw}`;
}

export function toHostFsPath(vpath: string): string {
  const norm = vpath.startsWith("/") ? vpath : `/${vpath}`;
  return `${HOSTFS_PREFIX}${norm}`;
}

async function hostFsGet<T>(url: string): Promise<T> {
  const token = getToken();
  const headers: Record<string, string> = {};
  if (token) headers.Authorization = `Bearer ${token}`;
  const res = await fetch(url, { headers });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    const detail = typeof data?.detail === "string" ? data.detail : `Request failed (${res.status})`;
    throw new Error(detail);
  }
  return data as T;
}

export function hostFsList(path = "/", showHidden = false, limit = 500): Promise<HostFsListResponse> {
  const params = new URLSearchParams({
    path,
    show_hidden: showHidden ? "true" : "false",
    limit: String(limit),
  });
  return hostFsGet<HostFsListResponse>(`/api/host-fs/list?${params.toString()}`);
}

export function hostFsText(vpath: string): Promise<HostFsTextResponse> {
  const params = new URLSearchParams({ path: vpath });
  return hostFsGet<HostFsTextResponse>(`/api/host-fs/text?${params.toString()}`);
}

export function hostFsRawUrl(vpath: string, download = false): string {
  const clean = vpath.replace(/^\/+/, "");
  const encoded = clean.split("/").map(encodeURIComponent).join("/");
  const apiPath = `/api/host-fs/raw/${encoded}`;
  const token = getToken();
  const params = token ? signedParams(token, apiPath) : new URLSearchParams();
  if (download) params.set("download", "1");
  const q = params.toString();
  return `${apiPath}${q ? `?${q}` : ""}`;
}
