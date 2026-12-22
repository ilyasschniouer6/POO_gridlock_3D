"""Générateur du guide explicatif Membre C (docs/GUIDE_MEMBRE_C.md et docs/GUIDE_MEMBRE_C.pdf).

Lit les vrais fichiers Java dans src/main/java/ma/estk/gridlock3d/, les découpe en blocs
(imports, attributs, constructeur, méthodes) avec leurs vrais numéros de ligne, injecte ces
blocs dans les repères {{code: chemin#bloc}} de docs/guide_c/*.md, assemble
docs/GUIDE_MEMBRE_C.md puis génère docs/GUIDE_MEMBRE_C.pdf avec table des matières,
coloration syntaxique (Pygments) et numéros de page via Edge headless.
"""
from __future__ import annotations

import html
import re
import subprocess
import tempfile
from pathlib import Path
import markdown
from pygments import highlight
from pygments.formatters import HtmlFormatter
from pygments.lexers import JavaLexer
from pypdf import PdfReader

ROOT = Path(__file__).resolve().parent.parent
JAVA_ROOT = ROOT / "src" / "main" / "java" / "ma" / "estk" / "gridlock3d"
CHAPTERS_DIR = ROOT / "docs" / "guide_c"
OUT_MD = ROOT / "docs" / "GUIDE_MEMBRE_C.md"
OUT_PDF = ROOT / "docs" / "GUIDE_MEMBRE_C.pdf"
EDGE_EXE = Path(r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe")

CODE_PATTERN = re.compile(r"\{\{code:\s*([^#\s}]+)#([^\s}]+)\}\}")


def extract_java_blocks(java_path: Path) -> dict[str, tuple[int, str]]:
    """Découpe un fichier Java en blocs nommés -> (ligne_début, texte)."""
    lines = java_path.read_text(encoding="utf-8").splitlines()
    blocks: dict[str, tuple[int, str]] = {}
    blocks["all"] = (1, "\n".join(lines))

    # Bloc imports : de package jusqu'au dernier import
    import_end = 0
    for idx, line in enumerate(lines):
        stripped = line.strip()
        if stripped.startswith("package ") or stripped.startswith("import "):
            import_end = idx + 1
    if import_end > 0:
        blocks["imports"] = (1, "\n".join(lines[:import_end]))

    class_name = java_path.stem
    depth = 0
    in_block_comment = False
    class_body_start = None
    member_start = None
    fields_lines: list[tuple[int, str]] = []
    constructor_blocks: list[tuple[int, str]] = []

    def strip_strings_and_comments(text: str) -> tuple[str, bool]:
        nonlocal in_block_comment
        out = []
        i = 0
        n = len(text)
        in_str = False
        in_char = False
        while i < n:
            c = text[i]
            nxt = text[i + 1] if i + 1 < n else ""
            if in_block_comment:
                if c == "*" and nxt == "/":
                    in_block_comment = False
                    i += 2
                else:
                    i += 1
                continue
            if not in_str and not in_char:
                if c == "/" and nxt == "/":
                    break
                if c == "/" and nxt == "*":
                    in_block_comment = True
                    i += 2
                    continue
                if c == '"':
                    in_str = True
                elif c == "'":
                    in_char = True
                elif c in "{}":
                    out.append(c)
            else:
                if c == "\\":
                    i += 2
                    continue
                if in_str and c == '"':
                    in_str = False
                elif in_char and c == "'":
                    in_char = False
            i += 1
        return "".join(out), in_block_comment

    for idx, line in enumerate(lines):
        line_no = idx + 1
        braces, _ = strip_strings_and_comments(line)
        prev_depth = depth
        for ch in braces:
            if ch == "{":
                depth += 1
            elif ch == "}":
                depth -= 1

        if class_body_start is None and depth >= 1:
            class_body_start = idx
            continue

        if class_body_start is None:
            continue

        # Membres au niveau 1 (à l'intérieur de la classe principale)
        if prev_depth == 1 and member_start is None:
            stripped = line.strip()
            if (not stripped or stripped.startswith("//") or stripped.startswith("/*")
                    or stripped.startswith("*") or stripped.endswith("*/")
                    or stripped.startswith("@")):
                continue
            if depth == 1 and "{" not in braces:
                # Ne garder dans #fields que les attributs / constantes (terminés par ; hors interface)
                # ou les constantes d'enum ; ignorer les signatures de méthodes multi-lignes
                is_enum_const = re.match(r"^[A-Z0-9_]+\s*\(", stripped) is not None
                if stripped.endswith(";") or is_enum_const or "interface " in "\n".join(lines[:idx]):
                    fields_lines.append((line_no, line))
                continue
            if depth >= 1 and "{" in braces:
                sig_start = idx
                while sig_start > 0:
                    prev_s = lines[sig_start - 1].strip()
                    if (prev_s and not prev_s.endswith(";") and not prev_s.endswith("}")
                            and not prev_s.endswith("{") and not prev_s.startswith("//")
                            and not prev_s.startswith("/*") and not prev_s.endswith("*/")
                            and not prev_s.startswith("*")):
                        sig_start -= 1
                    else:
                        break
                member_start = sig_start

        if member_start is not None and depth == 1:
            snippet = "\n".join(lines[member_start : idx + 1])
            start_ln = member_start + 1
            sig_lines = [l for l in lines[member_start : idx + 1][:4] if not l.strip().startswith(("/", "*"))]
            sig_line = " ".join(sig_lines).split("{", 1)[0]
            m_ctor = re.search(rf"\b{re.escape(class_name)}\s*\(", sig_line)
            m_method = re.search(r"\b([a-zA-Z_][a-zA-Z0-9_]*)\s*\(", sig_line)
            if m_ctor and "class " not in sig_line and "enum " not in sig_line:
                constructor_blocks.append((start_ln, snippet))
            elif m_method and "enum " not in sig_line and "interface " not in sig_line:
                name = m_method.group(1)
                if name not in blocks:
                    blocks[name] = (start_ln, snippet)
                else:
                    old_ln, old_code = blocks[name]
                    blocks[name] = (old_ln, old_code + "\n\n// --- Surcharge ---\n" + snippet)
            member_start = None

    if fields_lines:
        blocks["fields"] = (fields_lines[0][0], "\n".join(txt for _, txt in fields_lines))
    if constructor_blocks:
        blocks["constructor"] = (
            constructor_blocks[0][0],
            "\n\n".join(code for _, code in constructor_blocks),
        )
    return blocks


def format_numbered_md(start_line: int, code: str) -> str:
    """Formate un bloc Java avec ses vrais numéros de ligne en Markdown."""
    out = []
    for offset, line in enumerate(code.splitlines()):
        out.append(f"{start_line + offset:4d} | {line}")
    return "```java\n" + "\n".join(out) + "\n```"


def format_numbered_html(start_line: int, code: str) -> str:
    """Formate un bloc Java avec coloration Pygments et vrais numéros de ligne."""
    lexer = JavaLexer()
    formatter = HtmlFormatter(
        linenos="table",
        linenostart=start_line,
        cssclass="highlight",
        noclasses=False,
    )
    return highlight(code, lexer, formatter)


def load_all_blocks() -> dict[str, dict[str, tuple[int, str]]]:
    """Charge et découpe tous les fichiers Java du Membre C."""
    cache: dict[str, dict[str, tuple[int, str]]] = {}
    for java_file in sorted(JAVA_ROOT.rglob("*.java")):
        rel = java_file.relative_to(JAVA_ROOT).as_posix()
        cache[rel] = extract_java_blocks(java_file)
    return cache


def resolve_chapters(blocks_by_file: dict[str, dict[str, tuple[int, str]]]) -> tuple[str, str]:
    """Lit docs/guide_c/*.md, résout les repères {{code: ...}} et retourne (Markdown, HTML)."""
    chapter_files = sorted(CHAPTERS_DIR.glob("*.md"))
    if not chapter_files:
        raise FileNotFoundError(f"Aucun chapitre trouvé dans {CHAPTERS_DIR}")

    md_parts: list[str] = []
    html_parts: list[str] = []
    missing_refs: list[str] = []

    for ch_file in chapter_files:
        raw = ch_file.read_text(encoding="utf-8")

        def replace_md(match: re.Match[str]) -> str:
            rel_path, block_name = match.group(1), match.group(2)
            file_blocks = blocks_by_file.get(rel_path)
            if not file_blocks or block_name not in file_blocks:
                missing_refs.append(f"{ch_file.name}: {rel_path}#{block_name}")
                return f"```text\n[BLOC INTROUVABLE : {rel_path}#{block_name}]\n```"
            start_ln, code = file_blocks[block_name]
            return format_numbered_md(start_ln, code)

        md_resolved = CODE_PATTERN.sub(replace_md, raw)
        md_parts.append(md_resolved)

        # Pour le HTML/PDF, remplacer par des blocs Pygments colorés avec vrais numéros de ligne
        placeholders: dict[str, str] = {}

        def replace_for_html(match: re.Match[str]) -> str:
            rel_path, block_name = match.group(1), match.group(2)
            file_blocks = blocks_by_file.get(rel_path)
            token = f"PYGMENTS_BLOCK_{len(placeholders)}"
            if not file_blocks or block_name not in file_blocks:
                placeholders[token] = f"<pre>BLOC INTROUVABLE : {html.escape(rel_path)}#{html.escape(block_name)}</pre>"
            else:
                start_ln, code = file_blocks[block_name]
                placeholders[token] = format_numbered_html(start_ln, code)
            return f"\n\n<div class='code-token'>{token}</div>\n\n"

        pre_html_md = CODE_PATTERN.sub(replace_for_html, raw)
        converted = markdown.markdown(
            pre_html_md,
            extensions=["tables", "fenced_code"],
        )
        for token, snippet_html in placeholders.items():
            converted = converted.replace(f"<div class='code-token'>{token}</div>", snippet_html)
        html_parts.append(f"<section class='chapter'>{converted}</section>")

    if missing_refs:
        raise ValueError("Repères {{code: ...}} introuvables :\n  - " + "\n  - ".join(missing_refs))

    return "\n\n---\n\n".join(md_parts), "\n".join(html_parts)


def build_html_document(body_html: str) -> str:
    """Enveloppe le corps HTML avec CSS d'impression pro, TOC et styles Pygments."""
    pygments_css = HtmlFormatter(style="friendly").get_style_defs(".highlight")
    toc_items = re.findall(r"<h1[^>]*>(.*?)</h1>", body_html)
    toc_html = "".join(f"<li>{re.sub(r'<[^>]+>', '', title)}</li>" for title in toc_items)

    return f"""<!DOCTYPE html>
<html lang="fr">
<head>
<meta charset="utf-8">
<title>Gridlock 3D — Guide complet Membre C</title>
<style>
@page {{
    size: A4;
    margin: 18mm 15mm 18mm 15mm;
    @bottom-left {{
        content: "Gridlock 3D — Guide technique Membre C (« Monde 3D »)";
        font-family: "Segoe UI", Arial, sans-serif;
        font-size: 8.5pt;
        color: #64748b;
    }}
    @bottom-right {{
        content: "Page " counter(page) " / " counter(pages);
        font-family: "Segoe UI", Arial, sans-serif;
        font-size: 8.5pt;
        color: #334155;
        font-weight: 600;
    }}
}}
body {{
    font-family: "Segoe UI", Arial, sans-serif;
    font-size: 10pt;
    line-height: 1.48;
    color: #1e293b;
}}
h1 {{
    color: #0f3d2e;
    border-bottom: 2px solid #0f3d2e;
    padding-bottom: 4px;
    margin-top: 18px;
    page-break-before: always;
    font-size: 17pt;
}}
section.chapter:first-of-type h1 {{
    page-break-before: avoid;
}}
h2 {{
    color: #1e40af;
    margin-top: 14px;
    font-size: 12.5pt;
    border-left: 4px solid #3b82f6;
    padding-left: 8px;
    page-break-after: avoid;
}}
h3 {{
    color: #0f172a;
    margin-top: 10px;
    font-size: 10.8pt;
    page-break-after: avoid;
}}
table {{
    width: 100%;
    border-collapse: collapse;
    margin: 8px 0 12px 0;
    font-size: 9pt;
}}
th, td {{
    border: 1px solid #cbd5e1;
    padding: 5px 7px;
    text-align: left;
    vertical-align: top;
}}
th {{
    background-color: #f1f5f9;
    color: #0f172a;
    font-weight: 700;
}}
blockquote {{
    background: #f0fdf4;
    border-left: 4px solid #16a34a;
    margin: 8px 0;
    padding: 6px 10px;
    color: #14532d;
}}
code {{
    font-family: "Consolas", "Courier New", monospace;
    font-size: 8.8pt;
    background: #f1f5f9;
    padding: 1px 4px;
    border-radius: 3px;
}}
pre {{
    background: #f8fafc;
    border: 1px solid #cbd5e1;
    border-radius: 4px;
    padding: 6px 8px;
    font-family: "Consolas", monospace;
    font-size: 8.2pt;
    white-space: pre-wrap;
    word-break: break-word;
}}
.highlighttable {{
    width: 100%;
    border: 1px solid #cbd5e1;
    margin: 6px 0 10px 0;
    font-family: "Consolas", monospace;
    font-size: 8pt;
    page-break-inside: avoid;
}}
.highlighttable td.linenos {{
    width: 34px;
    background: #e2e8f0;
    color: #475569;
    text-align: right;
    padding: 4px 6px;
    border: none;
    user-select: none;
}}
.highlighttable td.code {{
    background: #f8fafc;
    padding: 4px 8px;
    border: none;
}}
.highlighttable pre {{
    border: none;
    background: transparent;
    margin: 0;
    padding: 0;
    font-size: 8pt;
    line-height: 1.32;
}}
.toc {{
    background: #f8fafc;
    border: 1px solid #cbd5e1;
    padding: 12px 18px;
    border-radius: 6px;
    margin: 14px 0;
    page-break-after: always;
}}
.toc h2 {{
    margin-top: 0;
    border: none;
    padding-left: 0;
}}
.toc ol {{
    margin: 6px 0;
    padding-left: 20px;
}}
{pygments_css}
</style>
</head>
<body>
<div class="toc">
  <h2>Table des matières</h2>
  <ol>{toc_html}</ol>
</div>
{body_html}
</body>
</html>
"""


def main() -> None:
    blocks_by_file = load_all_blocks()
    md_text, body_html = resolve_chapters(blocks_by_file)
    OUT_MD.write_text(md_text, encoding="utf-8")
    full_html = build_html_document(body_html)

    with tempfile.NamedTemporaryFile("w", suffix=".html", delete=False, encoding="utf-8") as tmp:
        tmp.write(full_html)
        tmp_path = Path(tmp.name)

    try:
        cmd = [
            str(EDGE_EXE),
            "--headless",
            "--disable-gpu",
            f"--print-to-pdf={OUT_PDF}",
            tmp_path.as_uri(),
        ]
        subprocess.run(cmd, check=True)
    finally:
        tmp_path.unlink(missing_ok=True)

    pages = len(PdfReader(str(OUT_PDF)).pages)
    print(f"Source Markdown générée : {OUT_MD}")
    print(f"PDF généré : {OUT_PDF} ({pages} pages)")


if __name__ == "__main__":
    main()
