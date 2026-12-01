import {
  ArrowLeft,
  AudioLines,
  CalendarDays,
  ChevronRight,
  Code2,
  Eye,
  EyeOff,
  File,
  FileImage,
  FileSpreadsheet,
  FileText,
  Film,
  Folder,
  Globe,
  HardDrive,
  Home,
  LibraryBig,
  Loader2,
  RefreshCw,
  Search,
  Sparkles,
  X,
} from "lucide-react";
import { useCallback, useEffect, useMemo, useState, type ReactNode } from "react";
import { api, fileUrl } from "../api";
import { relativeDay } from "../components/ChatsDrawer";
import {
  hostFsList,
  toHostFsPath,
  type HostFsEntry,
  type HostFsListResponse,
  type HostFsShortcut,
} from "../components/host-fs-api";
import { LoadError } from "../components/LoadError";
import { TabHeader } from "../components/TabHeader";
import { useT } from "../i18n";
import { useStore } from "../store";
import type { FileInfo } from "../types";
import { cx, fileKind } from "../util";

/** Media are what the eye takes in; everything else is an artifact — Muse's two-way split. */
const IMAGE_EXT = new Set(["png", "jpg", "jpeg", "gif", "webp", "svg", "heic"]);
const VIDEO_EXT = new Set(["mp4", "mov", "webm", "mkv"]);
const AUDIO_EXT = new Set(["mp3", "wav", "m4a", "ogg", "flac"]);
const MEDIA_EXT = new Set([...IMAGE_EXT, ...VIDEO_EXT, ...AUDIO_EXT]);

function extOf(name: string): string {
  return name.toLowerCase().split(".").pop() ?? "";
}
function isMedia(name: string): boolean {
  return MEDIA_EXT.has(extOf(name));
}

type LibraryMode = "host" | "workspace" | "images" | "videos" | "audio";

/**
 * Muse's Library: in Hermes mode, a two-column read-only host Linux file explorer (starting at `/`,
 * with quick shortcuts to Home, Hermes, Workspace, and Media); in native mode, the classic two-way
 * segmented list.
 */
export function LibraryScreen() {
  const { state } = useStore();
  if (state.engine === "hermes") {
    return <HermesFileExplorer />;
  }
  return <NativeLibraryScreen />;
}

function HermesFileExplorer() {
  const { state, openFile } = useStore();
  const t = useT();

  const [mode, setMode] = useState<LibraryMode>("host");
  const [hostPath, setHostPath] = useState<string>("/");
  const [showHidden, setShowHidden] = useState<boolean>(false);
  const [query, setQuery] = useState<string>("");

  const [hostData, setHostData] = useState<HostFsListResponse | null>(null);
  const [hostLoading, setHostLoading] = useState<boolean>(false);
  const [hostError, setHostError] = useState<string | null>(null);
  const [shortcuts, setShortcuts] = useState<HostFsShortcut[]>([]);

  const [wsFiles, setWsFiles] = useState<FileInfo[] | null>(null);
  const [wsError, setWsError] = useState<string | null>(null);
  const [reloadTick, setReloadTick] = useState<number>(0);

  const loadHost = useCallback((path: string, hidden: boolean) => {
    setHostLoading(true);
    setHostError(null);
    return hostFsList(path, hidden, 1000)
      .then((res) => {
        setHostData(res);
        if (res.shortcuts?.length) setShortcuts(res.shortcuts);
        setHostError(null);
      })
      .catch((e: Error) => {
        setHostError(e.message);
      })
      .finally(() => {
        setHostLoading(false);
      });
  }, []);

  useEffect(() => {
    if (mode !== "host") return;
    void loadHost(hostPath, showHidden);
  }, [mode, hostPath, showHidden, reloadTick, loadHost]);

  // Also load workspace/Hermes media files lazily when needed
  const version = Object.values(state.events).reduce((n, list) => n + list.length, 0);
  useEffect(() => {
    if (mode === "host") return;
    let alive = true;
    api.files(500)
      .then((d) => {
        if (!alive) return;
        setWsFiles(d);
        setWsError(null);
      })
      .catch((e: Error) => alive && setWsError(e.message));
    return () => {
      alive = false;
    };
  }, [mode, version, state.feedVersion, reloadTick]);

  const navigateHost = (targetPath: string) => {
    setMode("host");
    setHostPath(targetPath);
    setQuery("");
  };

  const breadcrumbs = useMemo(() => {
    if (hostPath === "/") return [{ label: "/", path: "/" }];
    const parts = hostPath.split("/").filter(Boolean);
    const out: Array<{ label: string; path: string }> = [{ label: "/", path: "/" }];
    let acc = "";
    for (const part of parts) {
      acc += `/${part}`;
      out.push({ label: part, path: acc });
    }
    return out;
  }, [hostPath]);

  const filteredHostEntries = useMemo(() => {
    const entries = hostData?.entries ?? [];
    const q = query.trim().toLowerCase();
    if (!q) return entries;
    return entries.filter((e) => e.name.toLowerCase().includes(q) || e.type.toLowerCase().includes(q));
  }, [hostData, query]);

  const filteredWsFiles = useMemo(() => {
    const list = wsFiles ?? [];
    const q = query.trim().toLowerCase();
    return list.filter((f) => {
      const ext = extOf(f.name);
      if (mode === "images" && !IMAGE_EXT.has(ext)) return false;
      if (mode === "videos" && !VIDEO_EXT.has(ext)) return false;
      if (mode === "audio" && !AUDIO_EXT.has(ext)) return false;
      if (mode === "workspace" && isMedia(f.name)) return false;
      return !q || f.path.toLowerCase().includes(q) || f.name.toLowerCase().includes(q);
    });
  }, [wsFiles, mode, query]);

  const activeTitle = useMemo(() => {
    if (mode === "workspace") return "Workspace";
    if (mode === "images") return "Images";
    if (mode === "videos") return "Videos";
    if (mode === "audio") return "Audio";
    if (hostPath === "/") return "System files";
    const matched = shortcuts.find((s) => s.path === hostPath);
    if (matched) return matched.label;
    return hostPath.split("/").filter(Boolean).pop() || "System files";
  }, [mode, hostPath, shortcuts]);

  const nonRootShortcuts = shortcuts.filter((s) => s.path !== "/");
  const navBtn = (active: boolean) =>
    cx(
      "flex w-full items-center gap-2.5 rounded-xl px-2.5 py-2 text-left text-[13.5px] transition-colors",
      active ? "bg-surface-2 font-medium text-fg" : "text-fg/75 hover:bg-surface-2/55 hover:text-fg",
    );

  return (
    <div className="flex h-full min-h-0 w-full flex-col wide:flex-row">
      {/* Desktop left panel (Muse Library style) */}
      <aside className="hidden h-full w-[236px] shrink-0 flex-col border-r border-border bg-surface/40 wide:flex">
        <div className="titlebar-room" />
        <div className="px-3 pb-2 pt-4">
          <label className="flex items-center gap-2 rounded-xl bg-surface-2 px-2.5 py-1.5 text-muted focus-within:ring-2 focus-within:ring-accent/40">
            <Search size={14} className="shrink-0" />
            <input
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder={t("Search")}
              aria-label={t("Search files")}
              className="min-w-0 flex-1 bg-transparent text-[13px] text-fg outline-none placeholder:text-muted"
            />
            {query && (
              <button type="button" onClick={() => setQuery("")} aria-label={t("Clear")} className="shrink-0 hover:text-fg">
                <X size={14} />
              </button>
            )}
          </label>
        </div>

        <div className="min-h-0 flex-1 overflow-y-auto px-2.5 py-1">
          <div className="px-2 pb-1 pt-2 text-[11px] font-semibold uppercase tracking-wider text-muted/80">Files</div>
          <div className="space-y-0.5">
            <button type="button" onClick={() => setMode("workspace")} className={navBtn(mode === "workspace")}>
              <FileText size={16} className="shrink-0 text-fg/65" />
              <span className="truncate">Workspace</span>
            </button>
            {nonRootShortcuts.map((sc) => (
              <button
                key={sc.id}
                type="button"
                onClick={() => navigateHost(sc.path)}
                className={navBtn(mode === "host" && hostPath === sc.path)}
              >
                {sc.id === "home" ? (
                  <Home size={16} className="shrink-0 text-fg/65" />
                ) : sc.id === "hermes" ? (
                  <Sparkles size={16} className="shrink-0 text-fg/65" />
                ) : (
                  <Folder size={16} className="shrink-0 text-fg/65" />
                )}
                <span className="truncate">{sc.label}</span>
              </button>
            ))}
          </div>

          <div className="px-2 pb-1 pt-5 text-[11px] font-semibold uppercase tracking-wider text-muted/80">Media</div>
          <div className="space-y-0.5">
            <button type="button" onClick={() => setMode("images")} className={navBtn(mode === "images")}>
              <FileImage size={16} className="shrink-0 text-fg/65" />
              <span className="truncate">Images</span>
            </button>
            <button type="button" onClick={() => setMode("videos")} className={navBtn(mode === "videos")}>
              <Film size={16} className="shrink-0 text-fg/65" />
              <span className="truncate">Videos</span>
            </button>
            <button type="button" onClick={() => setMode("audio")} className={navBtn(mode === "audio")}>
              <AudioLines size={16} className="shrink-0 text-fg/65" />
              <span className="truncate">Audio</span>
            </button>
          </div>
        </div>

        {/* Bottom pinned System files (/) button, matching Muse reference */}
        <div className="border-t border-border/60 p-2.5">
          <button
            type="button"
            onClick={() => navigateHost("/")}
            className={navBtn(mode === "host" && !nonRootShortcuts.some((s) => s.path === hostPath))}
          >
            <HardDrive size={16} className="shrink-0 text-fg/70" />
            <span className="truncate">System files</span>
          </button>
        </div>
      </aside>

      {/* Main right pane */}
      <div className="flex min-h-0 min-w-0 flex-1 flex-col bg-bg">
        {/* Mobile header + quick switcher */}
        <div className="wide:hidden">
          <TabHeader title={t("Library")} />
          <div className="flex items-center gap-1.5 overflow-x-auto px-4 pb-2">
            <Chip active={mode === "host" && hostPath === "/"} onClick={() => navigateHost("/")}>
              System files
            </Chip>
            {nonRootShortcuts.map((sc) => (
              <Chip key={sc.id} active={mode === "host" && hostPath === sc.path} onClick={() => navigateHost(sc.path)}>
                {sc.label}
              </Chip>
            ))}
            <Chip active={mode === "workspace"} onClick={() => setMode("workspace")}>
              Workspace
            </Chip>
            <Chip active={mode === "images"} onClick={() => setMode("images")}>
              Images
            </Chip>
          </div>
        </div>

        {/* Content header */}
        <div className="shrink-0 px-5 pb-3 pt-5 wide:px-10 wide:pt-8">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="flex min-w-0 items-center gap-2.5">
              {mode === "host" && hostData?.parent && (
                <button
                  type="button"
                  onClick={() => navigateHost(hostData.parent!)}
                  aria-label="Up one folder"
                  title="Up one folder"
                  className="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg text-muted transition hover:bg-surface-2 hover:text-fg"
                >
                  <ArrowLeft size={16} />
                </button>
              )}
              <h1 className="truncate text-[24px] font-semibold tracking-tight wide:text-[28px]">{activeTitle}</h1>
              {mode === "host" && (
                <span className="shrink-0 rounded-full bg-surface-2/80 px-2 py-0.5 text-[11px] font-medium text-muted">
                  Read-only
                </span>
              )}
            </div>

            <div className="flex items-center gap-1.5">
              {mode === "host" && (
                <button
                  type="button"
                  onClick={() => setShowHidden((v) => !v)}
                  className={cx(
                    "flex items-center gap-1.5 rounded-lg px-2.5 py-1.5 text-[12px] font-medium transition",
                    showHidden ? "bg-surface-2 text-fg" : "text-muted hover:bg-surface-2/60 hover:text-fg",
                  )}
                  title={showHidden ? "Hide dotfiles" : "Show dotfiles"}
                >
                  {showHidden ? <Eye size={14} /> : <EyeOff size={14} />}
                  <span>Hidden</span>
                </button>
              )}
              <button
                type="button"
                onClick={() => setReloadTick((n) => n + 1)}
                aria-label="Refresh"
                title="Refresh"
                className="flex h-8 w-8 items-center justify-center rounded-lg text-muted transition hover:bg-surface-2 hover:text-fg"
              >
                <RefreshCw size={14} className={cx(hostLoading && "animate-spin")} />
              </button>
            </div>
          </div>

          {/* Breadcrumb path bar in host mode */}
          {mode === "host" && (
            <nav aria-label="Breadcrumb" className="mt-2 flex flex-wrap items-center gap-0.5 text-[12.5px] text-muted">
              {breadcrumbs.map((crumb, idx) => (
                <span key={crumb.path} className="flex items-center gap-0.5">
                  {idx > 0 && <ChevronRight size={13} className="text-muted/50" />}
                  <button
                    type="button"
                    onClick={() => navigateHost(crumb.path)}
                    className={cx(
                      "rounded-md px-1.5 py-0.5 font-mono transition hover:bg-surface-2 hover:text-fg",
                      idx === breadcrumbs.length - 1 && "text-fg/90",
                    )}
                  >
                    {crumb.label}
                  </button>
                </span>
              ))}
              {hostData && (
                <span className="ml-2 text-[11.5px] text-muted/70">
                  {hostData.total} {hostData.total === 1 ? "item" : "items"}
                  {hostData.truncated ? " (showing first 1000)" : ""}
                </span>
              )}
            </nav>
          )}
        </div>

        {/* Table / list body */}
        <div className="min-h-0 flex-1 overflow-y-auto px-5 pb-8 wide:px-10">
          {mode === "host" ? (
            <>
              {hostError && <LoadError message={hostError} onRetry={() => setReloadTick((n) => n + 1)} />}
              {!hostError && hostLoading && !hostData && (
                <div className="flex justify-center py-12 text-muted">
                  <Loader2 className="animate-spin" size={20} />
                </div>
              )}
              {!hostError && hostData && (
                <div className="w-full">
                  <div className="grid grid-cols-[minmax(0,1fr)_110px] items-center gap-4 border-b border-border/70 px-2 pb-2 text-[12px] font-medium text-muted wide:grid-cols-[minmax(0,1fr)_130px_150px_96px]">
                    <span>Name</span>
                    <span>Type</span>
                    <span className="hidden wide:block">Last modified</span>
                    <span className="hidden text-right wide:block">Size</span>
                  </div>
                  {filteredHostEntries.length === 0 ? (
                    <div className="py-12 text-center text-[13.5px] text-muted">
                      {query ? t("No files match.") : "This folder is empty."}
                    </div>
                  ) : (
                    <ul className="divide-y divide-border/45">
                      {filteredHostEntries.map((entry) => (
                        <HostEntryRow
                          key={entry.path}
                          entry={entry}
                          onOpen={() => {
                            if (entry.is_dir) navigateHost(entry.path);
                            else openFile(toHostFsPath(entry.path));
                          }}
                        />
                      ))}
                    </ul>
                  )}
                </div>
              )}
            </>
          ) : (
            <>
              {wsFiles === null && wsError && <LoadError message={wsError} onRetry={() => setReloadTick((n) => n + 1)} />}
              {wsFiles === null && !wsError && (
                <div className="flex justify-center py-12 text-muted">
                  <Loader2 className="animate-spin" size={20} />
                </div>
              )}
              {wsFiles !== null && filteredWsFiles.length === 0 && (
                <div className="flex flex-col items-center px-8 pt-10 text-center">
                  <LibraryBig size={32} className="text-muted" />
                  <div className="mt-3 text-[15px] font-medium text-muted">
                    {query ? t("No files match.") : mode === "workspace" ? t("Nothing created yet") : t("No media yet")}
                  </div>
                </div>
              )}
              {wsFiles !== null && filteredWsFiles.length > 0 && (
                <ul className="divide-y divide-border/45">
                  {filteredWsFiles.map((f) => (
                    <li key={f.path}>
                      <FileRow file={f} onOpen={() => openFile(f.path)} />
                    </li>
                  ))}
                </ul>
              )}
            </>
          )}
        </div>
      </div>
    </div>
  );
}

function HostEntryRow({ entry, onOpen }: { entry: HostFsEntry; onOpen: () => void }) {
  const icon = entry.is_dir ? (
    <span className="flex h-7 w-7 shrink-0 items-center justify-center rounded-lg bg-accent/12 text-accent">
      <Folder size={15} />
    </span>
  ) : (
    <span className="flex h-7 w-7 shrink-0 items-center justify-center rounded-lg bg-surface-2/80 text-muted">
      {entryIcon(entry.name)}
    </span>
  );

  return (
    <li>
      <button
        type="button"
        onClick={onOpen}
        className="grid w-full grid-cols-[minmax(0,1fr)_110px] items-center gap-4 rounded-lg px-2 py-2.5 text-left transition-colors hover:bg-surface-2/45 wide:grid-cols-[minmax(0,1fr)_130px_150px_96px]"
      >
        <span className="flex min-w-0 items-center gap-3">
          {icon}
          <span className="truncate text-[13.5px] font-normal text-fg/92">
            {entry.name}
            {entry.is_symlink && <span className="ml-1.5 text-[11px] text-muted">→</span>}
          </span>
        </span>
        <span className="truncate text-[12.5px] text-muted">{entry.type}</span>
        <span className="hidden truncate text-[12.5px] text-muted wide:block">
          {entry.modified ? relativeDay(entry.modified) : "—"}
        </span>
        <span className="hidden truncate text-right text-[12.5px] tabular-nums text-muted wide:block">
          {entry.is_dir || entry.size === null ? "" : formatSize(entry.size)}
        </span>
      </button>
    </li>
  );
}

function entryIcon(name: string): ReactNode {
  const ext = extOf(name);
  if (IMAGE_EXT.has(ext)) return <FileImage size={15} />;
  if (VIDEO_EXT.has(ext)) return <Film size={15} />;
  if (AUDIO_EXT.has(ext)) return <AudioLines size={15} />;
  const kind = fileKind(name);
  if (kind === "html") return <Globe size={15} />;
  if (kind === "data") return <FileSpreadsheet size={15} />;
  if (kind === "code") return <Code2 size={15} />;
  if (kind === "text") return <FileText size={15} />;
  return <File size={15} />;
}

function Chip({ active, onClick, children }: { active: boolean; onClick: () => void; children: ReactNode }) {
  return (
    <button
      type="button"
      onClick={onClick}
      className={cx(
        "shrink-0 rounded-full px-3 py-1.5 text-[12.5px] font-medium transition",
        active ? "bg-surface-2 text-fg" : "bg-surface text-muted hover:bg-surface-2/60",
      )}
    >
      {children}
    </button>
  );
}

/**
 * Native nanoMuse Library: a two-way segmented control (artifacts / media) over what the agent made,
 * newest first, with Muse's empty states.
 */
function NativeLibraryScreen() {
  const { state, openFile } = useStore();
  const [files, setFiles] = useState<FileInfo[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [attempt, setAttempt] = useState(0);
  const [segment, setSegment] = useState<0 | 1>(0);
  const [query, setQuery] = useState("");
  const t = useT();

  const version = Object.values(state.events).reduce((n, list) => n + list.length, 0);
  useEffect(() => {
    let alive = true;
    api.files(500)
      .then((d) => {
        if (!alive) return;
        setFiles(d);
        setError(null);
      })
      .catch((e: Error) => alive && setError(e.message));
    return () => {
      alive = false;
    };
  }, [version, state.feedVersion, attempt]);

  const shown = useMemo(() => {
    const q = query.trim().toLowerCase();
    return (files ?? []).filter((f) => isMedia(f.name) === (segment === 1) && (!q || f.path.toLowerCase().includes(q)));
  }, [files, segment, query]);

  return (
    <div className="flex h-full flex-col">
      <TabHeader title={t("Library")} />
      <div className="shrink-0 px-4 pt-1 pb-2.5">
        <Segmented labels={[t("Artifacts"), t("Media")]} selected={segment} onSelect={(i) => setSegment(i as 0 | 1)} />
        {(files?.length ?? 0) > 8 && (
          <label className="mt-2.5 flex items-center gap-2 rounded-full bg-surface-2 px-3.5 py-2">
            <Search size={16} className="text-muted" />
            <input value={query} onChange={(e) => setQuery(e.target.value)} placeholder={t("Search files")} className="flex-1 bg-transparent text-[14.5px] outline-none" />
          </label>
        )}
      </div>

      <div className="flex-1 overflow-y-auto pb-6">
        {files === null && error && <LoadError message={error} onRetry={() => setAttempt((n) => n + 1)} />}
        {files === null && !error && (
          <div className="flex justify-center py-10 text-muted">
            <Loader2 className="animate-spin" size={20} />
          </div>
        )}
        {files !== null && shown.length === 0 && (
          <div className="flex flex-col items-center px-8 pt-9 text-center">
            <LibraryBig size={34} className="text-muted" />
            <div className="mt-3.5 text-[16px] font-medium text-muted">
              {query ? t("No files match.") : segment === 0 ? t("Nothing created yet") : t("No media yet")}
            </div>
            {!query && (
              <p className="mt-1 text-[12px] text-muted">
                {segment === 0 ? t("Documents, tables and pages I write for you will show up here.") : t("Photos, screenshots and recordings I produce will show up here.")}
              </p>
            )}
          </div>
        )}
        <ul>
          {shown.map((f) => (
            <li key={f.path}>
              <FileRow file={f} onOpen={() => openFile(f.path)} />
            </li>
          ))}
        </ul>
      </div>
    </div>
  );
}

/** Muse's pill-shaped two-way control: white track with a hairline, grey pill on the active side. */
export function Segmented({ labels, selected, onSelect }: { labels: string[]; selected: number; onSelect: (i: number) => void }) {
  return (
    <div role="tablist" className="flex h-12 w-full rounded-full border border-border bg-surface p-1">
      {labels.map((label, i) => (
        <button
          key={label}
          type="button"
          role="tab"
          aria-selected={i === selected}
          onClick={() => onSelect(i)}
          className={cx("flex-1 rounded-full text-[14px] font-semibold transition", i === selected ? "bg-surface-2" : "bg-transparent")}
        >
          {label}
        </button>
      ))}
    </div>
  );
}

/** One file the way Muse lists it: a tile (the picture itself for images, a glyph otherwise), the name, when · size · folder. */
function FileRow({ file, onOpen }: { file: FileInfo; onOpen: () => void }) {
  const kind = fileKind(file.name);
  const icon =
    kind === "html" ? (
      <Globe size={22} />
    ) : kind === "image" ? (
      <FileImage size={22} />
    ) : kind === "data" ? (
      <FileSpreadsheet size={22} />
    ) : kind === "code" ? (
      <Code2 size={22} />
    ) : kind === "event" ? (
      <CalendarDays size={22} />
    ) : (
      <FileText size={22} />
    );
  const dir = file.path.includes("/") ? file.path.slice(0, file.path.lastIndexOf("/")) : "";
  return (
    <button type="button" onClick={onOpen} className="flex w-full items-center gap-3.5 px-3 py-2 text-left transition hover:bg-surface-2/45 active:bg-surface-2/70 rounded-lg">
      <span className="flex h-[42px] w-[42px] shrink-0 items-center justify-center overflow-hidden rounded-[10px] bg-surface-2 text-muted">
        {kind === "image" ? <img src={fileUrl(file.path)} alt="" loading="lazy" className="h-full w-full object-cover" /> : icon}
      </span>
      <span className="min-w-0 flex-1 space-y-0.5">
        <span className="block truncate text-[14px] font-medium">{file.name}</span>
        <span className="block truncate text-[12px] text-muted">{[relativeDay(file.modified), formatSize(file.size), dir].filter(Boolean).join(" · ")}</span>
      </span>
    </button>
  );
}

function formatSize(n: number): string {
  if (n < 1024) return `${n} B`;
  if (n < 1024 * 1024) return `${(n / 1024).toFixed(n < 10 * 1024 ? 1 : 0)} KB`;
  if (n < 1024 * 1024 * 1024) return `${(n / 1024 / 1024).toFixed(1)} MB`;
  return `${(n / 1024 / 1024 / 1024).toFixed(2)} GB`;
}
