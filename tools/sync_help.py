"""Update only the generated user guide in Complete_Details.md."""
from pathlib import Path
import sys

root = Path(__file__).resolve().parents[1]
doc = root / "Complete_Details.md"
source = root / "app/src/main/assets/help.md"
start, end = "<!-- HELP-BEGIN -->", "<!-- HELP-END -->"
before = doc.read_text(encoding="utf-8")
if before.count(start) != 1 or before.count(end) != 1 or before.index(start) > before.index(end):
    raise SystemExit("Missing or invalid help boundaries")
updated = (before.split(start)[0] + start + "\n\n" + source.read_text(encoding="utf-8").strip()
           + "\n\n" + end + before.split(end)[1])
if "--check" in sys.argv:
    if updated != before:
        raise SystemExit("Run python3 tools/sync_help.py to refresh the manual")
else:
    doc.write_text(updated, encoding="utf-8")
