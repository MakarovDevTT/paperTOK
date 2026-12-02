# Python 3, CI only: turns a jadx output tree of a TikTok APK into a short markdown report.
# Usage: python3 tools/ci_analyze.py <jadx_out_dir> <report.md>
# Every section is independent: one failing section never stops the report.
import pathlib
import re
import subprocess
import sys

# UI texts (English resources) whose resource names lead to the classes that show them.
UI_TEXTS = [
    "Settings and privacy", "Following", "For You", "Friends", "Inbox", "Profile", "Home",
]
REGION_KEYS = r'"(sys_region|carrier_region|op_region|sim_region|app_region|account_region|region)"'
TELEPHONY = r"getSimCountryIso|getNetworkCountryIso|getSimOperator|getNetworkOperator"
MAX_LINES = 120
MAX_FILES = 15


def run_grep(args: list[str], cwd: pathlib.Path, limit: int) -> list[str]:
    try:
        res = subprocess.run(["grep", *args], cwd=cwd, capture_output=True, text=True, timeout=1800)
    except Exception as exc:
        return [f"(grep failed: {exc})"]
    lines = res.stdout.splitlines()
    return [ln[:220] for ln in lines[:limit]]


def read_text(path: pathlib.Path) -> str:
    try:
        return path.read_text(encoding="utf-8", errors="replace")
    except OSError:
        return ""


def section_manifest(root: pathlib.Path) -> list[str]:
    out = ["## Manifest"]
    manifest = root / "resources" / "AndroidManifest.xml"
    text = read_text(manifest)
    if not text:
        return out + ["AndroidManifest.xml not found under resources/"]
    for label, pattern in (
        ("package", r'package="([^"]+)"'),
        ("versionName", r'android:versionName="([^"]+)"'),
        ("versionCode", r'android:versionCode="([^"]+)"'),
        ("minSdk", r'android:minSdkVersion="([^"]+)"'),
        ("targetSdk", r'android:targetSdkVersion="([^"]+)"'),
    ):
        m = re.search(pattern, text)
        out.append(f"- {label}: {m.group(1) if m else 'unknown'}")
    activities = re.findall(r'<activity[^>]*?android:name="([^"]+)"', text)
    out.append(f"- activities total: {len(activities)}")
    interesting = [a for a in activities if re.search(r"(?i)setting|privacy|account|region", a)]
    out.append("")
    out.append("Activities matching setting|privacy|account|region:")
    out.extend(f"- `{a}`" for a in interesting[:60])
    return out


def string_names_for(root: pathlib.Path, text: str) -> list[str]:
    strings = read_text(root / "resources" / "res" / "values" / "strings.xml")
    pattern = r'<string name="([^"]+)"[^>]*>' + re.escape(text) + r"</string>"
    return re.findall(pattern, strings)


def resource_ids(root: pathlib.Path, names: list[str]) -> dict[str, str]:
    public = read_text(root / "resources" / "res" / "values" / "public.xml")
    found = {}
    for name in names:
        m = re.search(r'<public type="string" name="' + re.escape(name) + r'" id="(0x[0-9a-fA-F]+)"', public)
        if m:
            found[name] = m.group(1)
    return found


def section_ui_texts(root: pathlib.Path) -> list[str]:
    out = ["## Classes that use UI texts"]
    sources = root / "sources"
    if not sources.is_dir():
        return out + ["sources/ not found"]
    for text in UI_TEXTS:
        names = string_names_for(root, text)
        out.append(f"\n### \"{text}\"")
        if not names:
            out.append("string resource not found in values/strings.xml")
            continue
        ids = resource_ids(root, names)
        for name in names[:3]:
            patterns = [f"R.string.{name}"]
            if name in ids:
                patterns += [ids[name], str(int(ids[name], 16))]
            files = run_grep(["-rlIF", "--include=*.java", *sum((["-e", p] for p in patterns), []), "."],
                             sources, MAX_FILES)
            out.append(f"- resource `{name}` ({ids.get(name, 'id unknown')}):")
            out.extend(f"  - `{f}`" for f in files) if files else out.append("  - no references found")
    return out


def section_region(root: pathlib.Path) -> list[str]:
    out = ["## Region keys in code"]
    sources = root / "sources"
    if not sources.is_dir():
        return out + ["sources/ not found"]
    lines = run_grep(["-rnIE", "--include=*.java", REGION_KEYS, "."], sources, MAX_LINES)
    out.append(f"first {MAX_LINES} lines:")
    out.append("```")
    out.extend(lines or ["no matches"])
    out.append("```")
    return out


def section_telephony(root: pathlib.Path) -> list[str]:
    out = ["## Classes that read SIM / network info"]
    sources = root / "sources"
    if not sources.is_dir():
        return out + ["sources/ not found"]
    files = run_grep(["-rlIE", "--include=*.java", TELEPHONY, "."], sources, 60)
    out.extend(f"- `{f}`" for f in files) if files else out.append("no matches")
    return out


def main() -> int:
    if len(sys.argv) != 3:
        print(__doc__)
        return 2
    root = pathlib.Path(sys.argv[1])
    report = pathlib.Path(sys.argv[2])
    lines = ["# APK analysis report", f"source tree: `{root}`", ""]
    for section in (section_manifest, section_telephony, section_region, section_ui_texts):
        try:
            lines.extend(section(root))
        except Exception as exc:  # a broken section must not hide the others
            lines.append(f"({section.__name__} failed: {exc})")
        lines.append("")
    report.parent.mkdir(parents=True, exist_ok=True)
    report.write_text("\n".join(lines), encoding="utf-8")
    print(f"report written: {report} ({len(lines)} lines)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
