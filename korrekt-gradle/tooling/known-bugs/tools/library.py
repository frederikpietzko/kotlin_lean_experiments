#!/usr/bin/env python3
"""library.py prove FOLDER -p PACKAGE [-n NAME] [KEY=VALUE ...]
library.py jvm FOLDER -p PACKAGE 'EXPR' ['EXPR' ...]

A core next to a library of the build that is compiled on its own, as another module of a Gradle build is.

FOLDER/lib/*.kt is the library. It is compiled first, WITHOUT the korrekt plugin, with the options for the Kotlin compiler that
FOLDER/lib.args has (if there is such a file, for example -Xallow-kotlin-package). FOLDER/core/*.kt is the core, in the package PACKAGE.
Its class path is korrekt's API, Kotlin's library, and behind them the classes of the library.

prove: the core is compiled with the korrekt plugin, as `lab.py prove` does it; KEY=VALUE are options of korrekt (translator=viper).
       The results are in korrekt-gradle/build/lab/out/NAME (default: kb_lib_ and the name of FOLDER).
jvm:   the core is compiled without the plugin, and the value of every Kotlin expression EXPR, written in PACKAGE, is printed, or the
       exception that it throws. Every expression runs in a JVM of its own.

It uses lab.py of the repository that this file is in (only korrekt-gradle/build/lab is written); the environment variable KV names
another checkout."""
import importlib.util, os, re, sys
from pathlib import Path
above = [*Path(__file__).absolute().parents, *Path(__file__).resolve().parents]
REPO = Path(os.environ['KV']) if os.environ.get('KV') else next((p for p in above if (p / '.claude/skills/korrekt-develop/scripts/lab.py').is_file()), None)
if REPO is None: sys.exit('library.py: no repository found above this file; set KV to the root of a checkout of korrekt')
spec = importlib.util.spec_from_file_location('lab', REPO / '.claude/skills/korrekt-develop/scripts/lab.py'); lab = importlib.util.module_from_spec(spec); spec.loader.exec_module(lab)
args = sys.argv[1:]
if len(args) < 2 or args[0] not in ('prove', 'jvm'): sys.exit(__doc__)
mode = args.pop(0); folder = Path(args.pop(0)).resolve(); package = None; name = None; rest = []
while args:
    a = args.pop(0)
    if a == '-p': package = args.pop(0)
    elif a == '-n': name = args.pop(0)
    else: rest.append(a)
if package is None or not (folder / 'lib').is_dir() or not (folder / 'core').is_dir(): sys.exit(__doc__)
tag = re.sub(r'\W', '_', folder.parent.name + '_' + folder.name); name = name or 'kb_lib_' + tag
more = (folder / 'lib.args').read_text().split() if (folder / 'lib.args').is_file() else []
def library():
    """The classes of FOLDER/lib, compiled with the options of lib.args behind those of lab.py."""
    plain = lab.run; lab.run = lambda cmd, **k: plain(list(cmd) + more, **k)
    try: out = lab.compile_kotlin([folder / 'lib'], name + '-lib', plugin=False)
    finally: lab.run = plain
    if lab.failed(out): sys.exit('the library does not compile:\n' + out[:3000])
    return lab.out_of(name + '-lib') / 'classes'
lib = library()
if mode == 'prove':
    out = lab.compile_kotlin([folder / 'core'], name, rest, package, classpath=[lib])
    if out.strip(): print(lab.short(out, folder / 'core').strip())
    report = lab.out_of(name) / 'report.txt'
    if report.exists(): print(report.read_text().strip())
    print(f'results in {lab.out_of(name)}'); sys.exit(lab.failed(out))
out = lab.compile_kotlin([folder / 'core'], name + '-jvm', classpath=[lib], plugin=False)
if lab.failed(out): sys.exit('the core does not compile:\n' + out[:3000])
_, api, _, std = lab.tools(); classes = lab.out_of(name + '-jvm') / 'classes'
main = lab.LAB / 'in' / name / 'KbMain.kt'; main.parent.mkdir(parents=True, exist_ok=True)
def lit(s): return '"' + s.replace('\\', '\\\\').replace('"', '\\"').replace('$', '\\$') + '"'
main.write_text(f'package {package}\n' + 'fun kbShow(n: String, f: () -> Any?) { val r = try { f().toString() } catch (e: Throwable) { "throws " + e::class.qualifiedName + (if (e.message != null) ": " + e.message else "") }; println("JVM  $n  =  $r") }\n'
    'fun main(a: Array<String>) {\n    when (a[0].toInt()) {\n' + ''.join(f'        {i} -> kbShow({lit(e)}) {{ {e} }}\n' for i, e in enumerate(rest)) + '    }\n}\n')
out = lab.compile_kotlin([main], name + '-main', classpath=[classes, lib], plugin=False)
if lab.failed(out): sys.exit('the runner does not compile:\n' + out[:3000])
for i in range(len(rest)):
    r = lab.run([lab.java(), '-cp', f'{classes}:{lab.out_of(name + "-main") / "classes"}:{api}:{std}:{lib}', package + '.KbMainKt', str(i)])
    print(r.stdout, end='')
    if r.returncode: print(f'JVM  {rest[i]}  =  the JVM ended with {r.returncode}:\n' + r.stderr[-1500:])
