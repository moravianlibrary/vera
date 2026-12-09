#!/usr/bin/env python3
"""Compare pg_dump schema-only output while ignoring order and Liquibase metadata."""

import difflib
import re
import sys
from pathlib import Path


def statements(text: str) -> list[str]:
    result = []
    start = 0
    quote = None
    i = 0
    while i < len(text):
        char = text[i]
        if quote == "single":
            if char == "'":
                if i + 1 < len(text) and text[i + 1] == "'":
                    i += 2
                    continue
                quote = None
        elif quote == "double":
            if char == '"':
                quote = None
        elif char == "'":
            quote = "single"
        elif char == '"':
            quote = "double"
        elif char == ";":
            statement = text[start : i + 1].strip()
            if statement:
                result.append(statement)
            start = i + 1
        i += 1
    return result


def compact(sql: str) -> str:
    output = []
    quote = None
    pending_space = False
    i = 0
    while i < len(sql):
        char = sql[i]
        if quote == "single":
            if pending_space:
                output.append(" ")
                pending_space = False
            output.append(char)
            if char == "'":
                if i + 1 < len(sql) and sql[i + 1] == "'":
                    output.append("'")
                    i += 1
                else:
                    quote = None
        elif quote == "double":
            output.append(char)
            if char == '"':
                quote = None
        elif char == "'":
            if pending_space and output:
                output.append(" ")
            pending_space = False
            output.append(char)
            quote = "single"
        elif char == '"':
            if pending_space and output:
                output.append(" ")
            pending_space = False
            output.append(char)
            quote = "double"
        elif char.isspace():
            pending_space = True
        else:
            if pending_space and output:
                output.append(" ")
            pending_space = False
            output.append(char)
        i += 1
    return "".join(output)


def normalize(path: str) -> list[str]:
    objects = []
    for sql in statements(Path(path).read_text()):
        sql = re.sub(r"(?m)^--.*(?:\n|$)", "", sql).strip()
        if not sql:
            continue
        if re.search(r"\b(databasechangelog|databasechangeloglock)\b", sql, re.I):
            continue
        if not re.match(
            r"(?is)^(CREATE\s+(TABLE|SEQUENCE|EXTENSION|(?:UNIQUE\s+)?INDEX)|"
            r"ALTER\s+(TABLE|SEQUENCE)|COMMENT\s+ON)\b",
            sql,
        ):
            continue
        objects.append(compact(sql))
    return sorted(objects)


def main() -> int:
    if len(sys.argv) != 3:
        print(f"usage: {sys.argv[0]} BEFORE.sql AFTER.sql", file=sys.stderr)
        return 2
    before = normalize(sys.argv[1])
    after = normalize(sys.argv[2])
    diff = list(
        difflib.unified_diff(
            before,
            after,
            fromfile="current-chain",
            tofile="single-schema",
            lineterm="",
        )
    )
    if diff:
        print("\n".join(diff))
        return 1
    print("Schema comparison: no differences (Liquibase metadata excluded).")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
