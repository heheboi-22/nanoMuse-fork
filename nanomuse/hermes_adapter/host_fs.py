"""Read-only host Linux filesystem browser for Hermes mode."""

from __future__ import annotations

import os
import posixpath
import stat
from datetime import UTC, datetime
from pathlib import Path
from typing import Any

_MAX_TEXT_BYTES = 2 * 1024 * 1024  # 2 MiB preview cap
_VIRTUAL_PREFIXES = ("/proc", "/sys", "/dev")

_EXT_TYPES: dict[str, str] = {
    ".md": "Markdown",
    ".txt": "Text",
    ".log": "Log",
    ".json": "JSON",
    ".jsonl": "JSONL",
    ".yaml": "YAML",
    ".yml": "YAML",
    ".toml": "TOML",
    ".ini": "Config",
    ".cfg": "Config",
    ".conf": "Config",
    ".env": "Env",
    ".py": "Python",
    ".ts": "TypeScript",
    ".tsx": "TSX",
    ".js": "JavaScript",
    ".jsx": "JSX",
    ".go": "Go",
    ".rs": "Rust",
    ".kt": "Kotlin",
    ".java": "Java",
    ".sh": "Shell",
    ".bash": "Shell",
    ".zsh": "Shell",
    ".css": "CSS",
    ".html": "HTML",
    ".xml": "XML",
    ".sql": "SQL",
    ".db": "SQLite",
    ".sqlite": "SQLite",
    ".sqlite3": "SQLite",
    ".csv": "CSV",
    ".pdf": "PDF",
    ".png": "PNG Image",
    ".jpg": "JPEG Image",
    ".jpeg": "JPEG Image",
    ".webp": "WebP Image",
    ".gif": "GIF Image",
    ".svg": "SVG Image",
    ".mp4": "MP4 Video",
    ".webm": "WebM Video",
    ".mkv": "MKV Video",
    ".mov": "MOV Video",
    ".mp3": "MP3 Audio",
    ".wav": "WAV Audio",
    ".ogg": "OGG Audio",
    ".flac": "FLAC Audio",
    ".m4a": "M4A Audio",
    ".zip": "ZIP Archive",
    ".tar": "TAR Archive",
    ".gz": "GZIP Archive",
}


def _iso_mtime(ts: float | None) -> str | None:
    if ts is None or ts <= 0:
        return None
    try:
        return datetime.fromtimestamp(ts, tz=UTC).isoformat(timespec="seconds")
    except (OSError, OverflowError, ValueError):
        return None


def _file_type_label(name: str, is_dir: bool) -> str:
    if is_dir:
        return "Folder"
    ext = Path(name).suffix.lower()
    if ext in _EXT_TYPES:
        return _EXT_TYPES[ext]
    if ext and len(ext) <= 8:
        return ext[1:].upper()
    return "File"


def _is_virtual_fs(vpath: str) -> bool:
    return any(vpath == p or vpath.startswith(p + "/") for p in _VIRTUAL_PREFIXES)


class HermesHostFS:
    """Read-only browser mapped to the host Linux root (``/host/fs`` in Docker or ``/``)."""

    def __init__(self, host_root: Path | None = None):
        if host_root is not None:
            self.host_root = host_root.resolve()
        else:
            env_root = os.environ.get("HERMES_HOST_ROOT", "").strip()
            if env_root and Path(env_root).is_dir():
                self.host_root = Path(env_root).resolve()
            elif Path("/host/fs").is_dir():
                self.host_root = Path("/host/fs").resolve()
            else:
                self.host_root = Path("/")

    def normalize_virtual_path(self, raw_path: str | None) -> str:
        raw = (raw_path or "/").strip().replace("\\", "/")
        if not raw.startswith("/"):
            raw = "/" + raw
        norm = posixpath.normpath(raw)
        if not norm.startswith("/"):
            norm = "/" + norm
        return norm

    def resolve(self, raw_path: str | None) -> tuple[str, Path]:
        vpath = self.normalize_virtual_path(raw_path)
        if vpath == "/":
            return "/", self.host_root
        rel = vpath.lstrip("/")
        target = self.host_root / rel
        return vpath, target

    def _safe_stat(self, target: Path, *, follow_symlinks: bool = True) -> os.stat_result | None:
        try:
            return os.stat(target, follow_symlinks=follow_symlinks)
        except OSError:
            return None

    def shortcuts(self) -> list[dict[str, str]]:
        """Return quick-jump host shortcuts that exist on this host."""
        items: list[dict[str, str]] = []
        # Detect host home directory (prefer explicit env or /home/aorus or first user in /home)
        candidates: list[str] = []
        env_home = os.environ.get("HERMES_HOST_HOME", "").strip()
        if env_home:
            candidates.append(env_home)
        for name in ("aorus", os.environ.get("USER", "")):
            if name:
                candidates.append(f"/home/{name}")
        home_dir = self.host_root / "home"
        if home_dir.is_dir():
            try:
                for child in sorted(home_dir.iterdir(), key=lambda p: p.name):
                    if child.is_dir() and not child.name.startswith("."):
                        candidates.append(f"/home/{child.name}")
            except OSError:
                pass

        chosen_home = ""
        for cand in candidates:
            _, p = self.resolve(cand)
            if p.is_dir():
                chosen_home = self.normalize_virtual_path(cand)
                break

        if chosen_home:
            items.append({"id": "home", "label": "Home", "path": chosen_home})
            hermes_cand = posixpath.join(chosen_home, ".hermes")
            _, hp = self.resolve(hermes_cand)
            if hp.is_dir():
                items.append({"id": "hermes", "label": "Hermes", "path": hermes_cand})
            ws_cand = posixpath.join(chosen_home, "nanoMuse")
            _, wp = self.resolve(ws_cand)
            if wp.is_dir():
                items.append({"id": "nanomuse", "label": "nanoMuse", "path": ws_cand})

        items.append({"id": "root", "label": "System files", "path": "/"})
        return items

    def list_dir(
        self,
        raw_path: str | None = "/",
        *,
        show_hidden: bool = False,
        limit: int = 500,
    ) -> dict[str, Any]:
        vpath, target = self.resolve(raw_path)
        st = self._safe_stat(target, follow_symlinks=True)
        if st is None or not stat.S_ISDIR(st.st_mode):
            raise FileNotFoundError(f"directory not found: {vpath}")

        entries: list[dict[str, Any]] = []
        try:
            with os.scandir(target) as it:
                for de in it:
                    name = de.name
                    if not show_hidden and name.startswith("."):
                        continue
                    child_vpath = "/" + name if vpath == "/" else f"{vpath}/{name}"
                    try:
                        is_link = de.is_symlink()
                    except OSError:
                        is_link = False

                    # Avoid dereferencing potentially hazardous /dev or /proc entries
                    follow = not _is_virtual_fs(child_vpath)
                    try:
                        lst = de.stat(follow_symlinks=follow)
                    except OSError:
                        try:
                            lst = de.stat(follow_symlinks=False)
                        except OSError:
                            lst = None

                    is_dir = bool(lst and stat.S_ISDIR(lst.st_mode))
                    size = int(lst.st_size) if (lst and not is_dir and stat.S_ISREG(lst.st_mode)) else None
                    modified = _iso_mtime(lst.st_mtime) if lst else None
                    readable = lst is not None and (is_dir or stat.S_ISREG(lst.st_mode))

                    entries.append({
                        "name": name,
                        "path": child_vpath,
                        "is_dir": is_dir,
                        "is_symlink": is_link,
                        "type": _file_type_label(name, is_dir),
                        "size": size,
                        "modified": modified,
                        "readable": readable,
                    })
        except PermissionError as exc:
            raise PermissionError(f"permission denied: {vpath}") from exc

        entries.sort(key=lambda e: (0 if e["is_dir"] else 1, e["name"].lower()))
        total = len(entries)
        truncated = total > limit
        if truncated:
            entries = entries[:limit]

        parent = None if vpath == "/" else posixpath.dirname(vpath)
        return {
            "path": vpath,
            "parent": parent,
            "read_only": True,
            "shortcuts": self.shortcuts(),
            "entries": entries,
            "total": total,
            "truncated": truncated,
        }

    def resolve_raw_file(self, raw_path: str) -> tuple[str, Path]:
        vpath, target = self.resolve(raw_path)
        if vpath.startswith("/dev/"):
            raise PermissionError("device files cannot be read")
        st = self._safe_stat(target, follow_symlinks=True)
        if st is None:
            raise FileNotFoundError(f"file not found: {vpath}")
        if stat.S_ISDIR(st.st_mode):
            raise IsADirectoryError(f"path is a directory: {vpath}")
        if not stat.S_ISREG(st.st_mode):
            raise PermissionError("only regular files can be read")
        return vpath, target

    def read_text(self, raw_path: str, *, max_bytes: int = _MAX_TEXT_BYTES) -> dict[str, Any]:
        vpath, target = self.resolve_raw_file(raw_path)
        st = self._safe_stat(target, follow_symlinks=True)
        file_size = int(st.st_size) if st else 0
        try:
            with open(target, "rb") as fh:
                chunk = fh.read(max_bytes + 1)
        except PermissionError as exc:
            raise PermissionError(f"permission denied: {vpath}") from exc
        except OSError as exc:
            raise OSError(f"cannot read {vpath}: {exc}") from exc

        truncated = len(chunk) > max_bytes
        if truncated:
            chunk = chunk[:max_bytes]

        if b"\x00" in chunk[:8192]:
            return {
                "path": vpath,
                "name": posixpath.basename(vpath),
                "size": file_size,
                "binary": True,
                "truncated": truncated,
                "text": "",
            }

        return {
            "path": vpath,
            "name": posixpath.basename(vpath),
            "size": file_size,
            "binary": False,
            "truncated": truncated,
            "text": chunk.decode("utf-8", errors="replace"),
        }
