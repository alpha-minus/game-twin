"""Generate the v1 video index after committing media to the public repository."""
import hashlib
import json
from pathlib import Path
import subprocess

root = Path(__file__).resolve().parents[1]
manifest = root / "app/src/main/assets/tutorials-v1.json"
entries = {}
for path in sorted((root / "tutorials/v1").glob("*.mp4")):
    relative = path.relative_to(root)
    revision = subprocess.check_output(
        ["git", "log", "-1", "--format=%H", "--", str(relative)], cwd=root, text=True
    ).strip()
    if not revision or subprocess.call(["git", "diff", "--quiet", revision, "--", str(relative)], cwd=root):
        raise SystemExit(f"Commit {relative} first")
    entries[path.stem] = dict(path=f"{revision}/{relative}", bytes=path.stat().st_size,
                              sha256=hashlib.sha256(path.read_bytes()).hexdigest())
    if path.stem.startswith("preview_"):
        # Refresh the Guides clip on updated installs without expiring the other previews.
        entries[path.stem]["series"] = (
            "metro-droid-v5" if path.stem == "preview_guides" else "metro-droid-v4"
        )
    if path.stem.startswith("tour_"):
        chapters = manifest.with_name(path.stem + ".tsv")
        entries[path.stem]["chapters"] = hashlib.sha256(chapters.read_bytes()).hexdigest()
if len(entries) != 11 or not {"tour_essentials", "tour_full_features"} <= entries.keys():
    raise SystemExit("Expected nine previews and both tours")
manifest.write_text(json.dumps(entries, indent=2) + "\n")
