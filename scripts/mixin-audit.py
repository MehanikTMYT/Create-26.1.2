#!/usr/bin/env python3
"""Static audit of Create's mixin/accessor targets against the resolved 26.1.2 bytecode.

compileJava cannot see string-based mixin targets (method selectors, @At targets, @Accessor/@Invoker names);
a stale one only fails when Mixin applies the class at runtime. This resolves every target against the patched
Minecraft jar and the dependency jars with `javap -p -s` and reports what does not exist.

    scripts/mixin-audit.py               # human-readable report, exit 1 if anything is unresolved
    scripts/mixin-audit.py --summary     # one line per mixin

Checked: @Mixin target classes; @Inject/@Redirect/@Modify*/@Wrap* `method` selectors (name, and descriptor when
given); @At(target=...) member references (owner hierarchy searched); @Accessor/@Invoker names; @Shadow members.
With --code: also disassembles each injector's target method and checks that every @At(INVOKE/FIELD) target
occurs in it at least ordinal+1 times (slices are not narrowed; that remains a runtime check).
Not checked: local captures and slice bounds - those still need a runtime apply (mixin.env.audit).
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
_code_cache = {}


def method_code(cls, jh, cp):
    """{(name, desc): [referenced member strings 'owner.name:desc']} from javap -c, for one class."""
    cls = cls.replace("/", ".")
    if cls in _code_cache:
        return _code_cache[cls]
    out = subprocess.run([os.path.join(jh, "bin/javap"), "-c", "-p", "-s", "-cp", cp, cls],
                         capture_output=True, text=True).stdout
    methods, current = {}, None
    lines = out.splitlines()
    for i, line in enumerate(lines):
        stripped = line.strip()
        if stripped.startswith("descriptor:") and i > 0 and not lines[i - 1].strip().startswith("//"):
            decl = lines[i - 1].strip()
            desc = stripped.split(":", 1)[1].strip()
            if decl.startswith("static {}"):
                current = ("<clinit>", "()V")
            else:
                m = re.search(r"([\w$<>]+)\(", decl.replace(cls + "(", "<init>("))
                current = (m.group(1), desc) if m else None
            if current:
                methods[current] = []
            continue
        if current is None:
            continue
        ref = re.search(r"// (Method|InterfaceMethod|Field) ([\w/$]+)\.([\w$<>\"]+):(\S+)", stripped)
        if ref:
            name = ref.group(3).strip('"')
            methods[current].append((ref.group(2), name, ref.group(4)))
        elif re.search(r"// (Method|InterfaceMethod|Field) ([\w$<>\"]+):(\S+)", stripped):
            r2 = re.search(r"// (Method|InterfaceMethod|Field) ([\w$<>\"]+):(\S+)", stripped)
            methods[current].append((cls.replace(".", "/"), r2.group(2).strip('"'), r2.group(3)))
    _code_cache[cls] = methods
    return methods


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


PRIMS = {"void": "V", "boolean": "Z", "byte": "B", "char": "C", "short": "S", "int": "I", "long": "J", "float": "F",
         "double": "D"}


def erase(t):
    while re.search(r"<[^<>]*>", t):
        t = re.sub(r"<[^<>]*>", "", t)
    return t


def java_desc(t, imps, own_pkg):
    """Descriptor for a Java source type, or None when it cannot be resolved (type variables, unknown simple names)."""
    t = erase(t.strip()).replace("final ", "").strip()
    t = re.sub(r"@\w+(\([^)]*\))?\s*", "", t).strip()
    dims = t.count("[]") + (1 if t.endswith("...") else 0)
    base = t.replace("[]", "").replace("...", "").strip()
    if base in PRIMS:
        return "[" * dims + PRIMS[base]
    head, _, rest = base.partition(".")
    if head in imps:
        fq = imps[head]
        parts = fq.split(".")
        # nested classes: every segment after the first capitalised one is an inner class
        idx = next((i for i, p in enumerate(parts) if p[:1].isupper()), len(parts) - 1)
        name = "/".join(parts[:idx + 1]) + "".join("$" + p for p in parts[idx + 1:])
        if rest:
            name += "$" + rest.replace(".", "$")
    elif base in ("String", "Object", "Integer", "Long", "Boolean", "Float", "Double", "Class", "Iterable", "Runnable",
                  "Void", "Character", "Byte", "Short", "Number", "Enum", "Record", "Thread"):
        name = "java/lang/" + base
    elif "." in base and base[0].islower():
        name = base.replace(".", "/")
    else:
        return None
    return "[" * dims + "L" + name + ";"


def split_params(params):
    out, depth, cur = [], 0, ""
    for ch in params:
        depth += ch == "<"
        depth -= ch == ">"
        if ch == "," and depth == 0:
            out.append(cur)
            cur = ""
        else:
            cur += ch
    if cur.strip():
        out.append(cur)
    # drop parameter names (last token)
    return [re.sub(r"\s+[\w$]+\s*$", "", p.strip()) for p in out]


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
        if ann.group(1) == "Inject" and meth:
            handler = re.match(r"\s*(?:@\w+(?:\([^)]*\))?\s*)*(?:(?:public|protected|private|static|final)\s+)*"
                               r"[\w<>?,\[\]. $]+?\s+[\w$]+\s*\(([^)]*)\)", src[i:])
            if handler:
                hparams = split_params(handler.group(1))
                hdescs = [java_desc(p, imps, None) for p in hparams]
                for sel in strings(meth.group(1)):
                    descs = {d for t in targets if javap(t, jh, cp) for n, d in javap(t, jh, cp)[1]
                             if selector_matches(sel, n, d) and d.startswith("(")}
                    if len(descs) != 1:
                        continue
                    args = re.findall(r"\[*(?:L[^;]+;|[ZBCSIJFD])", next(iter(descs))[1:].split(")")[0])
                    checked += 1
                    got = hdescs[:len(args)]
                    only_ci = hparams and hparams[0].split()[-1].startswith("CallbackInfo")
                    if not only_ci and (len(hparams) < len(args) + 1
                                        or any(g is not None and g != w for g, w in zip(got, args))):
                        problems.append(f"@Inject handler for {sel} does not start with the target's args {args}")
        if "--code" in sys.argv and meth:
            for at in re.finditer(r'@At\s*\(\s*value\s*=\s*"(INVOKE|FIELD|INVOKE_ASSIGN)"\s*,\s*target\s*=\s*"([^"]+)"([^)]*)\)', body):
                ref = re.match(r"^L([\w/$]+);([\w$<>]+)(?::(.+)|(\(.*))$", at.group(2))
                if not ref:
                    continue
                owner, name, fdesc, mdesc = ref.groups()
                ordinal = re.search(r"ordinal\s*=\s*(\d+)", at.group(3))
                need = int(ordinal.group(1)) + 1 if ordinal else 1
                for sel in strings(meth.group(1)):
                    best = 0
                    for t in targets:
                        for (mn, md), refs in method_code(t, jh, cp).items():
                            if not selector_matches(sel, mn, md):
                                continue
                            hits = sum(1 for o, n, d in refs if n == name and d == (fdesc or mdesc))
                            best = max(best, hits)
                    checked += 1
                    if best < need:
                        problems.append(f"@{ann.group(1)} in {sel}: {at.group(2)} occurs {best}x, needs {need}")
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

    for acc in re.finditer(r'@(Accessor|Invoker)\s*(?:\(\s*(?:value\s*=\s*)?"([^"]+)"[^)]*\))?\s*(?:@\w+(?:\([^)]*\))?\s*)*'
                           r'(?:public\s+|static\s+|abstract\s+)*([\w<>?,\[\]. $]+)\s+([\w$]+)\s*\(([^)]*)\)', src):
        kind, val, rtype, decl, params = acc.groups()
        ptypes = [java_desc(p, imps, None) for p in split_params(params)]
        rtoks = erase(rtype).split()
        rdesc = java_desc(rtoks[-1], imps, None) if rtoks else None
        if kind == "Invoker" and rdesc and all(ptypes):
            want = "(" + "".join(ptypes) + ")" + rdesc
        elif kind == "Accessor":
            want = (ptypes[0] if ptypes else rdesc) if (ptypes and all(ptypes)) or (not ptypes and rdesc) else None
        else:
            want = None
        name = val or re.sub(r"^(get|set|is|call|invoke)", "", decl)
        if not val and not name.isupper():
            name = name[:1].lower() + name[1:]
        checked += 1
        if kind == "Accessor" and not has(lambda n, d: n == name and not d.startswith("(")):
            problems.append(f"@Accessor field not found: {name}")
        elif kind == "Accessor" and want and not has(lambda n, d: n == name and d == want):
            problems.append(f"@Accessor field {name} has no member of type {want}")
        if kind == "Invoker" and not has(lambda n, d: n == name and d.startswith("(")):
            problems.append(f"@Invoker method not found: {name}")
        elif kind == "Invoker" and want and name != "<init>" and not has(lambda n, d: n == name and d == want):
            problems.append(f"@Invoker {name} has no overload {want}")

    for m in re.finditer(r"@Shadow(?:\s*@\w+(?:\([^)]*\))?)*\s+((?:(?:public|protected|private|static|final|abstract)\s+)*)"
                         r"[\w<>?,\[\]. $]+?\s+([\w$]+)\s*(\(|;|=)", src):
        name, is_method = m.group(2), m.group(3) == "("
        checked += 1
        if not has(lambda n, d: n == name and d.startswith("(") == is_method):
            problems.append(f"@Shadow {'method' if is_method else 'field'} not found: {name}")
    for m in re.finditer(r"@Shadow(?:\s*@\w+(?:\([^)]*\))?)*\s+(?:(?:public|protected|private|static|final|abstract)\s+)*"
                         r"(?:<[^>]*>\s*)?([\w<>?,\[\]. $]+?)\s+([\w$]+)\s*\(([^)]*)\)", src):
        rtype, name, params = m.groups()
        ptypes = [java_desc(p, imps, None) for p in split_params(params)]
        rtoks = erase(rtype).split()
        rdesc = java_desc(rtoks[-1], imps, None) if rtoks else None
        if not rdesc or not all(ptypes):
            continue
        want = "(" + "".join(ptypes) + ")" + rdesc
        checked += 1
        if has(lambda n, d: n == name and d.startswith("(")) and not has(lambda n, d: n == name and d == want):
            problems.append(f"@Shadow method {name} has no overload {want}")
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
