#!/usr/bin/env python3
"""Static audit of Create's mixin/accessor targets against the resolved 26.1.2 bytecode.

compileJava cannot see string-based mixin targets (method selectors, @At targets, @Accessor/@Invoker names);
a stale one only fails when Mixin applies the class at runtime. This resolves every target against the patched
Minecraft jar and the dependency jars with `javap -p -s` and reports what does not exist.

    scripts/mixin-audit.py               # human-readable report, exit 1 if anything is unresolved
    scripts/mixin-audit.py --summary     # one line per mixin

Checked: @Mixin target classes; @Inject/@Redirect/@Modify*/@Wrap* `method` selectors (name, and descriptor when
given); @At(target=...) member references (owner hierarchy searched); @Accessor/@Invoker names; @Shadow members.
Not checked: injection-point *ordinals* and local captures - those still need a runtime apply (mixin.env.audit).
"""
import glob
import os
import re
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MIXIN_DIR = os.path.join(ROOT, "src/main/java/com/simibubi/create/foundation/mixin")
GRADLE_HOME = os.environ.get("PORT_GRADLE_USER_HOME", "/tmp/create-cloud-gradle-home")


def java_home():
    return subprocess.check_output([os.path.join(ROOT, "scripts/ensure-jdk25.sh")], text=True).strip()


def classpath():
    jars = glob.glob(os.path.join(ROOT, "build/moddev/artifacts/minecraft-patched-*[0-9].jar"))
    jars += glob.glob(os.path.join(ROOT, "deps/maven/**/*.jar"), recursive=True)
    jars += [j for j in glob.glob(os.path.join(GRADLE_HOME, "caches/modules-2/files-2.1/**/*.jar"), recursive=True)
             if not j.endswith(("-sources.jar", "-javadoc.jar"))]
    if not jars or "minecraft-patched" not in jars[0]:
        sys.exit("patched Minecraft jar not found - run scripts/port-compile.sh first")
    return os.pathsep.join(jars)


_cache = {}


def javap(cls, jh, cp):
    """Returns (supers, members) for an internal or dotted class name, or None if it does not exist."""
    cls = cls.replace("/", ".")
    if cls in _cache:
        return _cache[cls]
    out = subprocess.run([os.path.join(jh, "bin/javap"), "-p", "-s", "-cp", cp, cls],
                         capture_output=True, text=True).stdout
    if not out.strip():
        _cache[cls] = None
        return None
    supers, members = [], []
    lines = out.splitlines()
    for i, line in enumerate(lines):
        line = line.strip()
        m = re.match(r".*\b(class|interface|enum|record)\s+([\w.$]+)(<.*?>)?(\s+extends\s+([^{]+?))?(\s+implements\s+([^{]+))?\s*\{", line)
        if m and not supers:
            for group in (m.group(5), m.group(7)):
                if group:
                    supers += [re.sub(r"<.*", "", s).strip() for s in re.split(r",(?![^<]*>)", group)]
            continue
        if line.startswith("descriptor:"):
            decl = lines[i - 1].strip()
            desc = line.split(":", 1)[1].strip()
            if decl.startswith("static {}"):
                members.append(("<clinit>", "()V"))
                continue
            name = re.search(r"([\w$<>]+)(\(|;)", decl.replace(cls + "(", "<init>("))
            if name:
                members.append((name.group(1), desc))
    _cache[cls] = (supers, members)
    return _cache[cls]


def hierarchy_has(cls, pred, jh, cp, seen=None):
    seen = seen or set()
    if cls in seen:
        return False
    seen.add(cls)
    info = javap(cls, jh, cp)
    if info is None:
        return False
    supers, members = info
    if any(pred(n, d) for n, d in members):
        return True
    return any(hierarchy_has(s, pred, jh, cp, seen) for s in supers)


def imports_of(src):
    return {m.group(2): m.group(1) for m in re.finditer(r"^import\s+([\w.]+\.(\w+));", src, re.M)}


def resolve(simple, imps, pkg):
    head, _, rest = simple.partition(".")
    if head in imps:
        base = imps[head]
        return base + ("$" + rest.replace(".", "$") if rest else "")
    return simple if "." in simple and simple[0].islower() else None


def strings(blob):
    return re.findall(r'"((?:[^"\\]|\\.)*)"', blob)


def selector_matches(selector, name, desc):
    m = re.match(r"^(?:L[\w/$]+;)?([\w$<>]+)(\*)?(\(.*)?$", selector)
    if not m:
        return False
    sel_name, sel_desc = m.group(1), m.group(3)
    if sel_name != name:
        return False
    return sel_desc is None or sel_desc == desc


def audit_file(path, jh, cp):
    src = open(path).read()
    imps = imports_of(src)
    problems, checked = [], 0
    mixin = re.search(r"@Mixin\s*\((.*?)\)\s*(?:public|abstract|class|interface|@)", src, re.S)
    if not mixin:
        return [], [], 0
    args = mixin.group(1)
    targets = [resolve(c, imps, None) or c for c in re.findall(r"([\w.]+)\.class", args)]
    targets += [t.replace("/", ".") for t in re.findall(r'targets\s*=\s*\{?\s*"([^"]+)"', args)]
    for t in targets:
        checked += 1
        if javap(t, jh, cp) is None:
            problems.append(f"target class missing: {t}")
    if not targets:
        problems.append("no resolvable @Mixin target")
        return targets, problems, checked
    has = lambda pred: any(hierarchy_has(t, pred, jh, cp) for t in targets)
    declares = lambda pred: any(javap(t, jh, cp) and any(pred(n, d) for n, d in javap(t, jh, cp)[1]) for t in targets)

    for ann in re.finditer(r"@(Inject|Redirect|ModifyArg|ModifyArgs|ModifyVariable|ModifyConstant|WrapOperation|WrapWithCondition|"
                           r"ModifyExpressionValue|ModifyReturnValue|ModifyReceiver)\s*\(", src):
        depth, i = 1, ann.end()
        while depth and i < len(src):
            depth += {"(": 1, ")": -1}.get(src[i], 0)
            i += 1
        body = src[ann.end():i - 1]
        meth = re.search(r"method\s*=\s*(\{[^}]*\}|\"[^\"]*\")", body)
        for sel in strings(meth.group(1)) if meth else []:
            checked += 1
            if not declares(lambda n, d, s=sel: selector_matches(s, n, d)):
                problems.append(f"@{ann.group(1)} method not found: {sel}")
        for tgt in re.findall(r'target\s*=\s*"([^"]+)"', body):
            ref = re.match(r"^L([\w/$]+);([\w$<>]+)(?::(.+)|(\(.*))$", tgt)
            if not ref:
                continue
            checked += 1
            owner, name, fdesc, mdesc = ref.groups()
            if javap(owner, jh, cp) is None:
                problems.append(f"@At owner missing: {tgt}")
            elif not hierarchy_has(owner.replace("/", "."), lambda n, d: n == name and d == (fdesc or mdesc), jh, cp):
                problems.append(f"@At target not found: {tgt}")

    for kind, val, decl in re.findall(r'@(Accessor|Invoker)\s*(?:\(\s*(?:value\s*=\s*)?"([^"]+)"[^)]*\))?\s*(?:@\w+(?:\([^)]*\))?\s*)*'
                                      r'(?:public\s+|static\s+|abstract\s+)*[\w<>?,\[\]. $]+\s+([\w$]+)\s*\(', src):
        name = val or re.sub(r"^(get|set|is|call|invoke)", "", decl)
        if not val and not name.isupper():
            name = name[:1].lower() + name[1:]
        checked += 1
        if kind == "Accessor" and not has(lambda n, d: n == name and not d.startswith("(")):
            problems.append(f"@Accessor field not found: {name}")
        if kind == "Invoker" and not has(lambda n, d: n == name and d.startswith("(")):
            problems.append(f"@Invoker method not found: {name}")

    for m in re.finditer(r"@Shadow(?:\s*@\w+(?:\([^)]*\))?)*\s+((?:(?:public|protected|private|static|final|abstract)\s+)*)"
                         r"[\w<>?,\[\]. $]+?\s+([\w$]+)\s*(\(|;|=)", src):
        name, is_method = m.group(2), m.group(3) == "("
        checked += 1
        if not has(lambda n, d: n == name and d.startswith("(") == is_method):
            problems.append(f"@Shadow {'method' if is_method else 'field'} not found: {name}")
    return targets, problems, checked


def main():
    jh, cp = java_home(), classpath()
    total_problems = 0
    for path in sorted(glob.glob(os.path.join(MIXIN_DIR, "**/*.java"), recursive=True)):
        rel = os.path.relpath(path, MIXIN_DIR)
        if rel == "CreateMixinPlugin.java":
            continue
        targets, problems, checked = audit_file(path, jh, cp)
        total_problems += len(problems)
        status = "OK " if not problems else "BAD"
        if "--summary" in sys.argv or not problems:
            print(f"{status} {rel} ({checked} refs) -> {', '.join(targets)}")
        else:
            print(f"{status} {rel} -> {', '.join(targets)}")
            for p in problems:
                print(f"      {p}")
    print(f"\n{total_problems} unresolved reference(s)")
    sys.exit(1 if total_problems else 0)


if __name__ == "__main__":
    main()
