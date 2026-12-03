#!/usr/bin/env python3
"""Generates a Mermaid classDiagram from Java sources and updates README.md."""

from pathlib import Path
import re
import sys

SRC_DIR = Path("reverseproxy/src")
README_PATH = Path("README.md")
START_MARKER = "<!-- CLASS_DIAGRAM_START -->"
END_MARKER = "<!-- CLASS_DIAGRAM_END -->"

TYPE_DECL_RE = re.compile(
    r"\b(?:public\s+|private\s+|protected\s+)?(?:final\s+|abstract\s+|sealed\s+)?"
    r"(class|interface|enum|record)\s+(\w+)(?:\s*\(([^)]*)\))?"
    r"(?:\s+extends\s+([\w.,\s<>]+))?"
    r"(?:\s+implements\s+([\w.,\s<>]+))?"
    r"\s*\{"
)

FIELD_RE = re.compile(
    r"^\s*(public|private|protected)\s+(?:(static)\s+)?(?:final\s+)?"
    r"([\w<>?,\[\]\s]+?)\s+(\w+)\s*(?:=|;)"
)

METHOD_RE = re.compile(
    r"^\s*(public|private|protected)?\s*(?:(static)\s+)?(?:final\s+)?"
    r"([\w<>?,\[\]]+)\s+(\w+)\s*\(([^)]*)\)\s*(?:throws\s+[\w,\s]+)?\s*(?:\{|;)"
)

VIS_MAP = {"public": "+", "private": "-", "protected": "#", None: "+"}


def strip_comments(source: str) -> str:
    source = re.sub(r"/\*.*?\*/", "", source, flags=re.DOTALL)
    source = re.sub(r"//.*", "", source)
    return source


def format_type(t: str) -> str:
    return re.sub(r"\s+", " ", t.strip()).replace("<", "~").replace(">", "~")


def parse_java_file(path: Path) -> dict | None:
    raw = strip_comments(path.read_text(encoding="utf-8"))
    match = TYPE_DECL_RE.search(raw)

    if match:
        kind, name, record_params, extends_raw, implements_raw = match.groups()
        body = raw[match.end():]
    else:
        # Handle Java 21+ implicit Main class (e.g. void main(String[] args))
        kind, name, record_params, extends_raw, implements_raw = "class", path.stem, None, None, None
        body = raw

    fields = []
    methods = []

    if record_params:
        for param in record_params.split(","):
            param = param.strip()
            if not param:
                continue
            parts = param.rsplit(" ", 1)
            if len(parts) == 2:
                fields.append(f"+{format_type(parts[0])} {parts[1]}")

    enum_constants = []
    if kind == "enum":
        first_semi = body.find(";")
        const_block = body[:first_semi] if first_semi != -1 else body
        for c in re.findall(r"\b([A-Z][A-Z0-9_]*)\b(?:\s*\([^)]*\))?", const_block):
            enum_constants.append(c)

    for line in body.splitlines():
        fm = FIELD_RE.match(line)
        if fm:
            vis, static, ftype, fname = fm.groups()
            if fname in {"class", "return", "new"}:
                continue
            suffix = "$" if static else ""
            fields.append(f"{VIS_MAP[vis]}{format_type(ftype)} {fname}{suffix}")
            continue

        mm = METHOD_RE.match(line)
        if mm:
            vis, static, rtype, mname, params = mm.groups()
            if mname in {"if", "for", "while", "switch", "catch", "try", "return", "new"}:
                continue
            if rtype in {"return", "new", "throw", "case"}:
                continue
            clean_params = ", ".join(
                re.sub(r"\bfinal\s+", "", p.strip()) for p in params.split(",") if p.strip()
            )
            clean_params = clean_params.replace("<", "~").replace(">", "~")
            suffix = "$" if static else ""
            methods.append(f"{VIS_MAP[vis]}{mname}({clean_params}) {format_type(rtype)}{suffix}")

    extends = [e.strip().split("<")[0] for e in (extends_raw or "").split(",") if e.strip()]
    implements = [i.strip().split("<")[0] for i in (implements_raw or "").split(",") if i.strip()]

    return {
        "kind": kind,
        "name": name,
        "fields": fields,
        "enum_constants": enum_constants,
        "methods": methods,
        "extends": extends,
        "implements": implements,
        "source": raw,
    }


def build_mermaid(types: list[dict]) -> str:
    lines = ["```mermaid", "classDiagram"]
    type_names = {t["name"] for t in types}

    for t in sorted(types, key=lambda x: x["name"]):
        lines.append(f"    class {t['name']} {{")
        if t["kind"] == "interface":
            lines.append("        <<interface>>")
        elif t["kind"] == "record":
            lines.append("        <<record>>")
        elif t["kind"] == "enum":
            lines.append("        <<enumeration>>")

        for c in t["enum_constants"]:
            lines.append(f"        {c}")
        for f in t["fields"]:
            lines.append(f"        {f}")
        for m in t["methods"]:
            lines.append(f"        {m}")
        lines.append("    }")

    relations = set()
    for t in types:
        for ext in t["extends"]:
            relations.add(f"    {ext} <|-- {t['name']}")
        for impl in t["implements"]:
            relations.add(f"    {impl} <|.. {t['name']}")
        for other in type_names:
            if other == t["name"]:
                continue
            if re.search(rf"\b{re.escape(other)}\b", t["source"]):
                if other not in t["extends"] and other not in t["implements"]:
                    relations.add(f"    {t['name']} ..> {other}")

    lines.extend(sorted(relations))
    lines.append("```")
    return "\n".join(lines)


def update_readme(diagram: str) -> None:
    content = README_PATH.read_text(encoding="utf-8")
    if START_MARKER not in content or END_MARKER not in content:
        print(f"Markers {START_MARKER} / {END_MARKER} not found in {README_PATH}", file=sys.stderr)
        sys.exit(1)

    pattern = re.compile(
        rf"{re.escape(START_MARKER)}.*?{re.escape(END_MARKER)}",
        flags=re.DOTALL,
    )
    replacement = f"{START_MARKER}\n{diagram}\n{END_MARKER}"
    updated = pattern.sub(replacement, content, count=1)
    README_PATH.write_text(updated, encoding="utf-8")


def main() -> None:
    java_files = sorted(SRC_DIR.rglob("*.java"))
    types = [t for f in java_files if (t := parse_java_file(f)) is not None]
    diagram = build_mermaid(types)
    update_readme(diagram)
    print(f"Updated {README_PATH} with {len(types)} types.")


if __name__ == "__main__":
    main()
