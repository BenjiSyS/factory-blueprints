"""Writes the download page from the GitHub releases and CHANGELOG.md.

    gh api repos/BenjiSyS/factory-blueprints/releases --paginate --slurp > releases.json
    python site/build.py releases.json out
"""
import json
import re
import shutil
import sys
from datetime import datetime
from html import escape
from pathlib import Path

SITE = Path(__file__).resolve().parent
REPO = "https://github.com/BenjiSyS/factory-blueprints"
JAR = re.compile(r"factory-blueprints-[\d.]+\+(\d+(?:\.\d+)+)\.jar")


def number(version):
    return tuple(int(part) for part in version.split("."))


def changes(changelog, version):
    """The bold first words of every point of one version."""
    part = re.search(rf"^## {re.escape(version)} - .+?$(.*?)(?=^## |\Z)", changelog, re.M | re.S)
    if not part:
        return []
    texts, kind = [], ""
    for heading, point in re.findall(r"^(?:\*\*(\w+)\*\*\s*$|- \*\*(.+?)\*\*)", part[1], re.M):
        kind = heading or kind
        if point:
            text = re.sub(r"\[(.+?)\]\(.+?\)", r"\1", point).rstrip(".")
            texts.append(f"Fixed: {text}" if kind == "Fixed" else text)
    return texts


def files(release):
    found = []
    for asset in release["assets"]:
        name = JAR.fullmatch(asset["name"])
        if name:
            found.append((name[1], asset["browser_download_url"], asset["name"]))
    return sorted(found, key=lambda f: number(f[0]), reverse=True)


def links(jars, label):
    items = "\n".join(
        f'<li><a href="{escape(url)}" aria-label="Download {escape(name)}">{mc}{label}</a></li>' for mc, url, name in jars
    )
    return f'<ul class="files">\n{items}\n</ul>'


def points(texts):
    return "".join(f"<li>{escape(t)}</li>" for t in texts)


def build(pages, changelog):
    releases = [r for page in pages for r in page if not r["draft"] and not r["prerelease"] and files(r)]
    releases.sort(key=lambda r: number(r["tag_name"].lstrip("v")), reverse=True)
    if not releases:
        sys.exit("No release with jars found")
    parts = []
    for release in releases:
        version = release["tag_name"].lstrip("v")
        day = datetime.fromisoformat(release["published_at"].replace("Z", "+00:00"))
        date = f"{day.day} {day:%B %Y}"
        texts = changes(changelog, version)
        jars = files(release)
        if not parts:
            latest = jars[0]
            parts.append(f"""<section class="release" id="latest">
<h2>Version {version}</h2>
<p>The latest, from {date}. Pick the Minecraft version you play on.</p>
{links(jars, "<span>Download</span>")}
<div class="below">
<div>
<h3>How to install</h3>
<ol>
<li>Install <a href="https://fabricmc.net/use/installer/">Fabric Loader</a>.</li>
<li>Put <a href="https://modrinth.com/mod/fabric-api">Fabric API</a> and the file from here in your <code>mods</code> folder.</li>
<li>Delete the older Factory Blueprints file if you have one.</li>
<li>Start the game and press F7.</li>
</ol>
</div>
<div>
<h3>New in {version}</h3>
<ul>{points(texts)}</ul>
</div>
</div>
</section>""")
        else:
            parts.append(f"""<section class="old">
<div>
<h2>Version {version}</h2>
<p>{date}</p>
</div>
<ul class="changes">{points(texts)}</ul>
<h3>Download for Minecraft</h3>
{links(jars, "")}
</section>""")
    page = (SITE / "page.html").read_text("utf-8")
    for key, value in {"REPO": REPO, "MC": latest[0], "JAR": escape(latest[1]), "RELEASES": "\n".join(parts)}.items():
        page = page.replace("{{" + key + "}}", value)
    assert "{{" not in page
    return page


if __name__ == "__main__":
    source, out = Path(sys.argv[1]), Path(sys.argv[2])
    html = build(json.loads(source.read_text("utf-8")), (SITE.parent / "CHANGELOG.md").read_text("utf-8"))
    out.mkdir(parents=True, exist_ok=True)
    (out / "index.html").write_text(html, "utf-8")
    for name in ("style.css", "familjen-grotesk.woff2", "FONT-LICENSE.txt", "half-built.webp"):
        shutil.copy(SITE / name, out / name)
