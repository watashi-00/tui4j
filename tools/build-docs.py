#!/usr/bin/env python3
"""Build the tui4j documentation site.

Sources live in docs-src/*.md (small Markdown subset: headings, paragraphs,
lists, tables, code fences, links, images, inline code and bold).
Output is static HTML in docs/, served by GitHub Pages from docs/ on main.
No dependencies beyond the Python 3 standard library.

Usage: python3 tools/build-docs.py
"""
import html
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "docs-src"
OUT = ROOT / "docs"

PAGES = [
    ("index", "tui4j"),
    ("getting-started", "Getting started"),
    ("concepts", "Concepts"),
    ("widgets", "Widgets"),
    ("layout", "Layout and style"),
    ("testing", "Testing"),
    ("examples", "Examples"),
    ("migration", "Migration"),
]

CSS = """
:root{--bg:#121212;--surface:#1a1a1a;--surface2:#222;--text:#e6e6e6;--muted:#9a9a9a;
--border:#2c2c2c;--accent:#a855f7}
*{box-sizing:border-box}
body{margin:0;background:var(--bg);color:var(--text);
font-family:Inter,-apple-system,"Segoe UI",Roboto,Helvetica,Arial,sans-serif;line-height:1.65}
a{color:var(--accent);text-decoration:none}
a:hover{text-decoration:underline}
.layout{display:flex;min-height:100vh}
nav{width:240px;flex:none;background:var(--surface);border-right:1px solid var(--border);
padding:24px 18px;position:sticky;top:0;height:100vh}
nav .brand{font-weight:700;font-size:20px;color:var(--text)}
nav .brand span{color:var(--accent)}
nav .tag{color:var(--muted);font-size:13px;margin:4px 0 20px}
nav a{display:block;color:var(--muted);padding:6px 10px;border-radius:6px;font-size:15px}
nav a:hover{color:var(--text);text-decoration:none;background:var(--surface2)}
nav a.active{color:var(--text);background:var(--surface2);border-left:3px solid var(--accent)}
main{flex:1;min-width:0;max-width:860px;padding:40px 48px 80px}
h1{font-size:34px;margin:0 0 16px}
h2{font-size:24px;margin:36px 0 12px;border-bottom:1px solid var(--border);padding-bottom:6px}
h3{font-size:19px;margin:28px 0 8px}
p,li{color:#d4d4d4}
code{font-family:ui-monospace,SFMono-Regular,Menlo,Consolas,monospace;font-size:.92em;
background:var(--surface2);padding:1px 5px;border-radius:4px}
pre{background:#0d0d0d;border:1px solid var(--border);border-radius:8px;padding:16px;
overflow-x:auto;position:relative}
pre code{background:none;padding:0;font-size:14px;line-height:1.55;color:#e6e6e6}
.copy{position:absolute;top:8px;right:8px;background:var(--surface2);color:var(--muted);
border:1px solid var(--border);border-radius:6px;padding:3px 10px;cursor:pointer;font-size:12px}
.copy:hover{color:var(--text)}
img{max-width:100%;border:1px solid var(--border);border-radius:8px}
table{border-collapse:collapse;width:100%;margin:16px 0}
th,td{border:1px solid var(--border);padding:8px 12px;text-align:left;font-size:15px}
th{background:var(--surface)}
blockquote{border-left:3px solid var(--accent);margin:16px 0;padding:4px 16px;color:var(--muted)}
footer{color:var(--muted);font-size:13px;margin-top:60px;border-top:1px solid var(--border);padding-top:16px}
@media(max-width:820px){.layout{flex-direction:column}
nav{width:auto;height:auto;position:static;display:flex;flex-wrap:wrap;gap:4px;align-items:center}
nav .tag{width:100%}main{padding:24px 20px 60px}}
"""

JS = """
document.querySelectorAll('pre').forEach(function(pre){
  var b=document.createElement('button');b.className='copy';b.textContent='Copy';
  b.onclick=function(){navigator.clipboard.writeText(pre.innerText.replace(/Copy$/,'').trim());
    b.textContent='Copied';setTimeout(function(){b.textContent='Copy'},1500)};
  pre.appendChild(b)});
"""


def inline(text):
    text = html.escape(text)
    text = re.sub(r"!\[([^\]]*)\]\(([^)]+)\)", r'<img alt="\1" src="\2">', text)
    text = re.sub(r"\[([^\]]+)\]\(([^)]+)\)", r'<a href="\2">\1</a>', text)
    text = re.sub(r"`([^`]+)`", r"<code>\1</code>", text)
    text = re.sub(r"\*\*([^*]+)\*\*", r"<strong>\1</strong>", text)
    return text


def convert(md):
    out, lines, i = [], md.splitlines(), 0
    while i < len(lines):
        line = lines[i]
        if line.startswith("```"):
            i += 1
            code = []
            while i < len(lines) and not lines[i].startswith("```"):
                code.append(lines[i]); i += 1
            i += 1
            out.append("<pre><code>" + html.escape("\n".join(code)) + "</code></pre>")
        elif re.match(r"^#{1,3} ", line):
            level = len(line) - len(line.lstrip("#"))
            out.append(f"<h{level}>" + inline(line[level + 1:]) + f"</h{level}>")
            i += 1
        elif line.startswith("|") and i + 1 < len(lines) and re.match(r"^\|[\s:|-]+\|$", lines[i + 1]):
            head = [c.strip() for c in line.strip("|").split("|")]
            i += 2
            rows = []
            while i < len(lines) and lines[i].startswith("|"):
                rows.append([c.strip() for c in lines[i].strip("|").split("|")]); i += 1
            t = "<table><tr>" + "".join(f"<th>{inline(c)}</th>" for c in head) + "</tr>"
            for r in rows:
                t += "<tr>" + "".join(f"<td>{inline(c)}</td>" for c in r) + "</tr>"
            out.append(t + "</table>")
        elif re.match(r"^\s*[-*] ", line) or re.match(r"^\s*\d+\. ", line):
            ordered = bool(re.match(r"^\s*\d+\. ", line))
            items = []
            while i < len(lines) and (re.match(r"^\s*[-*] ", lines[i]) or re.match(r"^\s*\d+\. ", lines[i])):
                items.append(re.sub(r"^\s*([-*]|\d+\.) ", "", lines[i])); i += 1
            tag = "ol" if ordered else "ul"
            out.append(f"<{tag}>" + "".join(f"<li>{inline(x)}</li>" for x in items) + f"</{tag}>")
        elif line.startswith("> "):
            out.append("<blockquote>" + inline(line[2:]) + "</blockquote>"); i += 1
        elif line.strip() == "":
            i += 1
        else:
            para = [line]; i += 1
            while i < len(lines) and lines[i].strip() and not re.match(r"^(#|```|\||> |\s*[-*] |\s*\d+\. )", lines[i]):
                para.append(lines[i]); i += 1
            out.append("<p>" + inline(" ".join(para)) + "</p>")
    return "\n".join(out)


def page(slug, title, body):
    nav = "\n".join(
        f'<a href="{s}.html"{" class=active" if s == slug else ""}>{t}</a>'
        for s, t in PAGES)
    return f"""<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>{title} - tui4j</title>
<meta name="description" content="tui4j: Bubble Tea-style terminal UIs for Java 17+.">
<style>{CSS}</style>
</head>
<body>
<div class="layout">
<nav>
<div class="brand">tui<span>4</span>j</div>
<div class="tag">Terminal UIs for Java 17+</div>
{nav}
<a href="https://github.com/watashi-00/tui4j">GitHub</a>
<a href="https://central.sonatype.com/artifact/io.github.watashi-00/tui4j">Maven Central</a>
<a href="https://javadoc.io/doc/io.github.watashi-00/tui4j">API reference</a>
</nav>
<main>
{body}
<footer>tui4j 0.1.0 - MIT license. Documentation sources live in docs-src/ in the repository.</footer>
</main>
</div>
<script>{JS}</script>
</body>
</html>
"""


def main():
    OUT.mkdir(exist_ok=True)
    for slug, title in PAGES:
        md = (SRC / f"{slug}.md").read_text(encoding="utf-8")
        (OUT / f"{slug}.html").write_text(page(slug, title, convert(md)), encoding="utf-8")
        print("built", slug + ".html")


if __name__ == "__main__":
    main()
