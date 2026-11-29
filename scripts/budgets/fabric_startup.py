#!/usr/bin/env python3
"""Reads what scripts/budgets/fabric-startup.sh measured, checks each mod's startup against
gradle/perf-budgets.txt (fabric-startup-first-ms, fabric-startup-ms) and writes report.md and
results.json beside it. Exit 0 within budget, 1 over, 3 when the measurement can't be read.

    fabric_startup.py --out <folder> --budgets gradle/perf-budgets.txt --boots 3 mod.jar...

A mod's startup in one boot: async-profiler's CPU samples (200 us of CPU each) on the main thread
(where Fabric runs the mods' entrypoints) and the server thread (where what they queue runs as the
server starts), from the JVM's start to 2 s after "Done (", in stacks with a frame in the mod's
packages: its entrypoint's first three names (co.xenastudios.<id>, with its relocated core) and the
jar's other class packages (where R8 moved renamed classes: the mod's id). The median of the timed
boots. The first of our mods to log a line (each logs as it starts) is budgeted as the first,
which pays for the Kotlin stdlib's first classes, as on Paper.
"""
import argparse
import json
import os
import re
import statistics
import sys
import zipfile

SAMPLE_MS = 0.2
# The main thread is named DestroyJavaVM by the time the samples are written: its main() has
# returned, and the JVM waits on it for the server thread.
STARTUP_THREAD = re.compile(r"^\[(?:main|DestroyJavaVM|Server thread)(?: tid=\d+)?\];")


def read_budgets(path):
    budgets = {}
    for line in open(path):
        line = line.split("#", 1)[0].strip()
        if line:
            name, value = line.split()
            budgets[name] = float(value)
    return budgets


def mod_info(jar):
    """(name, packages, size) from the jar's fabric.mod.json and its classes."""
    with zipfile.ZipFile(jar) as z:
        descriptor = json.loads(z.read("fabric.mod.json").decode())
        classes = [n for n in z.namelist() if n.endswith(".class")]
    entry = descriptor["entrypoints"]["main"][0]
    main = entry["value"] if isinstance(entry, dict) else entry
    own = ".".join(main.split(".")[:3])
    others = sorted({n.rsplit("/", 1)[0].replace("/", ".") for n in classes
                     if "/" in n and not n.startswith(own.replace(".", "/") + "/")})
    return descriptor["name"], [own] + others, os.path.getsize(jar)


def startup_ms(path, packages):
    """{mod: ms} of CPU sampled on the startup threads in stacks through each mod's packages."""
    pattern = {m: re.compile(r"(?:^|[;/.])(?:" + "|".join(re.escape(q).replace(r"\.", r"[./]") for q in qs) + r")[./]")
               for m, qs in packages.items()}
    found = {m: 0 for m in packages}
    with open(path, errors="replace") as f:
        for line in f:
            line = line.rstrip("\n")
            if not STARTUP_THREAD.match(line):
                continue
            stack, _, n = line.rpartition(" ")
            for m in packages:
                if pattern[m].search(stack):
                    found[m] += int(n)
    return {m: count * SAMPLE_MS for m, count in found.items()}


def first_to_log(path, names):
    for line in open(path, errors="replace"):
        for name in names:
            if f"[{name}]" in line:
                return name
    return names[0]


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", required=True)
    ap.add_argument("--budgets", required=True)
    ap.add_argument("--boots", type=int, default=3)
    ap.add_argument("--version", default="")
    ap.add_argument("--report-only", default="")
    ap.add_argument("jars", nargs="+")
    args = ap.parse_args()
    budgets = read_budgets(args.budgets)
    report_only = {b for b in args.report_only.split(",") if b}
    mods = [mod_info(j) for j in args.jars]
    names = [m[0] for m in mods]
    packages = {m[0]: m[1] for m in mods}
    try:
        boots = [startup_ms(os.path.join(args.out, f"startup{b}.collapsed"), packages) for b in range(2, args.boots + 2)]
        first = first_to_log(os.path.join(args.out, "boot2.log"), names)
    except (OSError, ValueError) as e:
        print(f"MEASUREMENT FAILED: {e}", file=sys.stderr)
        sys.exit(3)

    checks, rows = [], {}
    for name in names:
        each = [round(b[name], 1) for b in boots]
        median = statistics.median(each)
        budget = "fabric-startup-first-ms" if name == first else "fabric-startup-ms"
        rows[name] = {"total": median, "boots": each, "first": name == first}
        checks.append({"what": f"{name} startup on Fabric {args.version}{' (first mod)' if name == first else ''}",
                       "value": median, "limit": budgets[budget], "unit": "ms", "budget": budget,
                       "ok": median <= budgets[budget], "report_only": budget in report_only})
    failed = [c for c in checks if not c["ok"] and not c["report_only"]]
    warned = [c for c in checks if not c["ok"] and c["report_only"]]

    md = [f"## Fabric startup budgets: {'PASS' if not failed else 'FAIL'}{' (with warnings)' if warned and not failed else ''}", ""]
    md.append(f"Fabric {args.version}. Mods: " + ", ".join(f"{n} ({size / 1024:.0f} KiB)" for n, _, size in mods))
    md.append("")
    md.append("| Budget | Measured | Limit | |")
    md.append("|---|--:|--:|---|")
    for c in checks:
        md.append(f"| {c['what']} | {c['value']:.4g} ms | {c['limit']:.4g} ms | "
                  f"{'ok' if c['ok'] else ('over (report only)' if c['report_only'] else '**over**')} |")
    md.append("")
    md.append(f"CPU time on the main and server threads in each mod's packages, from the JVM's start to 2 s after"
              f" the server was up; median of {len(boots)} boots: "
              + "; ".join(f"{n} {', '.join(str(v) for v in r['boots'])}" for n, r in rows.items()) + ".")
    report = "\n".join(md) + "\n"
    open(os.path.join(args.out, "report.md"), "w").write(report)
    json.dump({"pass": not failed, "checks": checks, "startup": rows}, open(os.path.join(args.out, "results.json"), "w"), indent=2)
    summary = os.environ.get("GITHUB_STEP_SUMMARY")
    if summary:
        open(summary, "a").write(report)
    print(report)
    for c in failed:
        print(f"OVER BUDGET: {c['what']}: {c['value']:.4g} ms, limit {c['limit']:.4g} ({c['budget']})", file=sys.stderr)
    for c in warned:
        print(f"OVER BUDGET (report only): {c['what']}: {c['value']:.4g} ms, limit {c['limit']:.4g} ({c['budget']})", file=sys.stderr)
    sys.exit(1 if failed else 0)


if __name__ == "__main__":
    main()
