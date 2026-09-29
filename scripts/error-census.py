#!/usr/bin/env python3
"""Error census for a compileJava log.

Gradle prints every javac diagnostic twice (once live, once in the task failure summary), so the raw
`grep -c "error:"` figure is 2x the number of unique diagnostics. Both are reported; compare like with like.

    python3 scripts/error-census.py build/port-compile.log            # full report
    python3 scripts/error-census.py build/port-compile.log --summary  # counts + top families only
"""
import collections
import re
import sys

path = sys.argv[1]
summary = "--summary" in sys.argv
lines = open(path, encoding="utf-8", errors="replace").read().splitlines()

raw = sum(1 for l in lines if "error:" in l)
# The second copy of every diagnostic follows Gradle's failure header; only the live copy is parsed.
for cut, l in enumerate(lines):
    if l.startswith("* What went wrong:"):
        lines = lines[:cut]
        break
errs = []
for i, l in enumerate(lines):
    m = re.match(r"(/.*?\.java):(\d+): error: (.*)", l)
    if not m:
        continue
    f, ln, msg = m.groups()
    sym = ""
    for j in range(i + 1, min(i + 6, len(lines))):
        s = lines[j].strip()
        if s.startswith("symbol:"):
            sym = s[7:].strip()
        if s.startswith("location:"):
            break
    errs.append((f.split("src/main/java/")[-1], int(ln), msg, sym))


def top(title, counter, n):
    print(f"\n== {title}")
    for k, c in counter.most_common(n):
        print(f"{c:6d}  {k}")


print(f"raw 'error:' lines: {raw}")
print(f"unique diagnostics: {len(errs)}")
# A signature groups equal messages/symbols across sites; the site census keeps the owning file.
# Neither is javac's diagnostic count: multiple occurrences can share a signature or file.
print(f"normalized signatures (message, symbol): {len({(m, s) for _, _, m, s in errs})}")
print(f"normalized sites (file, message, symbol): {len({(f, m, s) for f, _, m, s in errs})}")
print(f"files with errors:  {len({e[0] for e in errs})}")
n = 15 if summary else 60
top("missing symbols", collections.Counter(s for _, _, _, s in errs if s), n)
top("messages (non cannot-find-symbol)",
    collections.Counter(m for _, _, m, _ in errs if "cannot find symbol" not in m), n)
if not summary:
    top("packages", collections.Counter("/".join(f.split("/")[:4]) for f, *_ in errs), 30)
    top("files", collections.Counter(f for f, *_ in errs), 40)
