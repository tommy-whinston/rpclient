#!/usr/bin/env python3
"""Пересобирает manifest.json по содержимому папки client-files/.

Использование:
    python scripts/update_manifest.py

Для каждого файла в client-files/ (кроме .gitkeep) создаётся запись:
    path  — путь относительно папки игры (например, config/rpclient.json)
    url   — raw-ссылка GitHub (ветка main)
    sha1  — SHA-1 содержимого
    size  — размер в байтах
"""

from __future__ import annotations

import hashlib
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CLIENT_FILES = ROOT / "client-files"
MANIFEST = ROOT / "manifest.json"
RAW_BASE = "https://raw.githubusercontent.com/tommy-whinston/rpclient/main/client-files"

DEFAULT_HEADER = {
    "version": "0.1.0",
    "minecraft": "1.20.1",
    "loader": "fabric",
}


def sha1_of(path: Path) -> str:
    digest = hashlib.sha1()
    with path.open("rb") as file:
        for chunk in iter(lambda: file.read(64 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def main() -> None:
    header = dict(DEFAULT_HEADER)
    if MANIFEST.exists():
        try:
            existing = json.loads(MANIFEST.read_text(encoding="utf-8"))
            for key in DEFAULT_HEADER:
                if key in existing:
                    header[key] = existing[key]
        except (json.JSONDecodeError, OSError):
            pass

    files = []
    if CLIENT_FILES.exists():
        for path in sorted(CLIENT_FILES.rglob("*")):
            if not path.is_file() or path.name == ".gitkeep":
                continue
            rel = path.relative_to(CLIENT_FILES).as_posix()
            files.append(
                {
                    "path": rel,
                    "url": f"{RAW_BASE}/{rel}",
                    "sha1": sha1_of(path),
                    "size": path.stat().st_size,
                }
            )

    manifest = {**header, "files": files}
    MANIFEST.write_text(
        json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
    )
    print(f"manifest.json обновлён: {len(files)} файл(ов)")


if __name__ == "__main__":
    main()
