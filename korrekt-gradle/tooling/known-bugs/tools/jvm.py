#!/usr/bin/env python3
"""jvm.py [--kotlinc 'OPTIONS'] [--korrekt 'KEY=VALUE ...'] FILE.kt|FOLDER [-p PACKAGE] 'EXPR' ['EXPR' ...]: what the JVM says.

Compiles FILE (or the Kotlin and Java files of FOLDER) WITHOUT the korrekt plugin, the Java files with javac, and prints the value of
every Kotlin expression EXPR, or the exception that it throws, with its causes. EXPR is written in the package of FILE, or in PACKAGE
(needed for a folder). Every expression runs in a JVM of its own, so that a class whose initialisation failed for one expression does
not change what the next one shows.

--kotlinc 'OPTIONS' hands options to the Kotlin compiler for the program (not for the expressions), for example
--kotlinc '-jvm-target 11' or --kotlinc '-Xno-param-assertions'. Without it the program is compiled as lab.py compiles it (JVM target 17).

--korrekt 'KEY=VALUE ...' compiles the program WITH the korrekt plugin and these options of it, for example --korrekt 'boundary=total':
the classes are then those that a build with korrekt makes (with the checks that the plugin writes around a call of a `@Trusted`
function). The program has to be accepted by korrekt for that; what korrekt prints is not shown.

The classes of the program stand in front of korrekt's and Kotlin's on the class path, as they do in a build: a class of the program
with the name of a class of a library is the one that runs.

It uses lab.py of the repository that this file is in (only korrekt-gradle/build/lab is written); the environment variable KV names
another checkout."""
import importlib.util, os, re, subprocess, sys
from pathlib import Path
above = [*Path(__file__).absolute().parents, *Path(__file__).resolve().parents]
REPO = Path(os.environ['KV']) if os.environ.get('KV') else next((p for p in above if (p / '.claude/skills/korrekt-develop/scripts/lab.py').is_file()), None)
if REPO is None: sys.exit('jvm.py: no repository found above this file; set KV to the root of a checkout of korrekt')
spec = importlib.util.spec_from_file_location('lab', REPO / '.claude/skills/korrekt-develop/scripts/lab.py'); lab = importlib.util.module_from_spec(spec); spec.loader.exec_module(lab)
args = sys.argv[1:]
if not args or args[0] in ('-h', '--help'): sys.exit(__doc__)
kotlinc = []
korrekt = None
while args and args[0] in ('--kotlinc', '--korrekt'):
    if args.pop(0) == '--kotlinc': kotlinc += args.pop(0).split()
    else: korrekt = args.pop(0).split()
def compile_program(*a, **kw):
    """lab.compile_kotlin with the options of --kotlinc behind those of lab.py: the compiler takes the last value of an option."""
    plain = lab.run; lab.run = lambda cmd, **k: plain(list(cmd) + kotlinc, **k)
    try: return lab.compile_kotlin(*a, **kw)
    finally: lab.run = plain
target = Path(args.pop(0)).resolve(); package = None
if args and args[0] == '-p': args.pop(0); package = args.pop(0)
exprs = args
if package is None and target.is_file():
    pm = re.search(r'^package ([\w.]+)', target.read_text(), re.M); package = pm.group(1) if pm else None
name = 'kb_jvm_' + re.sub(r'\W', '_', target.parent.name + '_' + (target.stem if target.is_file() else target.name)) + ('_with_options' if kotlinc else '') + ('_with_korrekt' if korrekt is not None else '')
out = compile_program([target], name, plugin=False) if korrekt is None else compile_program([target], name, korrekt, package)
if lab.failed(out): sys.exit('the program does not compile:\n' + out[:3000])
_, api, _, std = lab.tools(); classes = lab.out_of(name) / 'classes'
java = sorted(target.rglob('*.java')) if target.is_dir() else []
if java:
    r = subprocess.run([str(Path(lab.java()).parent / 'javac'), '-nowarn', '-cp', f'{classes}:{api}:{std}', '-d', str(classes), *map(str, java)], capture_output=True, text=True)
    if r.returncode: sys.exit('javac fails:\n' + r.stdout + r.stderr)
main = lab.LAB / 'in' / name / 'KbMain.kt'; main.parent.mkdir(parents=True, exist_ok=True)
def lit(s): return '"' + s.replace('\\', '\\\\').replace('"', '\\"').replace('$', '\\$') + '"'
head = f'package {package}\n' if package else ''
main.write_text(head + 'fun kbShow(n: String, f: () -> Any?) { val r = try { f().toString() } catch (e: Throwable) { var t = "throws " + e::class.qualifiedName + (if (e.message != null) ": " + e.message else ""); var c = e.cause; while (c != null) { t += "  <- caused by " + c::class.qualifiedName + (if (c.message != null) ": " + c.message else ""); c = c.cause }; t }; println("JVM  $n  =  $r") }\n'
    'fun main(a: Array<String>) {\n    when (a[0].toInt()) {\n' + ''.join(f'        {i} -> kbShow({lit(e)}) {{ {e} }}\n' for i, e in enumerate(exprs)) + '    }\n}\n')
out = lab.compile_kotlin([main], name + '-main', classpath=[classes], plugin=False)
if lab.failed(out): sys.exit('the runner does not compile:\n' + out[:3000])
for i in range(len(exprs)):
    r = lab.run([lab.java(), '-cp', f'{classes}:{lab.out_of(name + "-main") / "classes"}:{api}:{std}', (package + '.' if package else '') + 'KbMainKt', str(i)])
    print(r.stdout, end='')
    if r.returncode: print(f'JVM  {exprs[i]}  =  the JVM ended with {r.returncode}:\n' + r.stderr[-1500:])
