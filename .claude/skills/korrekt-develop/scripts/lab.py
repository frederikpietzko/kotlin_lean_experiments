#!/usr/bin/env python3
"""lab.py: a workbench for korrekt. Compiles, proves, compares and breaks things without a Gradle build in between.

  lab.py prove TARGET [-p PACKAGE] [-n NAME] [KEY=VALUE ...]   prove a sample ("order-book"), a folder or a .kt file
  lab.py users FOLDER --core NAME                              check ordinary code against a core that `prove` compiled
  lab.py marks FOLDER [KEY=VALUE ...]                          every line with "// ! text" has to be rejected with that text, and no other line
  lab.py compare FILE                                          run every `fun f(x: Int, y: Int): Int` of FILE on the JVM and in Lean
  lab.py fuzz GENERATOR [--seeds 1-5] [--count 300] [--rust]   the same with random programs (objects, lambdas, returns, functions, parallel, nulls)
  lab.py mutate TARGET CHANGES [-j JOBS]                       apply each change to a core and see what is still proved
  lab.py sabotage CHANGES --tests PATTERN ... [--task TASK]    apply each change to the plugin and see if its tests notice
  lab.py times NAME                                            how long the proof of every function takes
  lab.py goals NAME FUNCTION                                   what every goal of one proof costs
  lab.py steps NAME FUNCTION GOAL                              what every step costs for one goal (such as vc12)
  lab.py lean NAME FILE                                        run a Lean file against the generated code of NAME

KEY=VALUE are options of the compiler plugin, for example verify=false, timeout=20, boundary=open.
Results are in korrekt-gradle/build/lab/out/NAME: classes/ and lean/ (Gen.lean is the model, Auto.lean has the proofs).
The plugin is rebuilt when its sources changed, and every run uses its own copies of the jars, so editing the plugin meanwhile is safe.
"""
import argparse, functools, hashlib, importlib, os, re, shutil, subprocess, sys, time, zipfile
from collections import Counter
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

ROOT = next(p for p in Path(__file__).resolve().parents if (p / 'korrekt-gradle').is_dir())
GRADLE = ROOT / 'korrekt-gradle'
LAB = GRADLE / 'build/lab'
GENERATORS = ROOT / '.claude/skills/korrekt-attack/scripts/generators'
TOOLING = GRADLE / 'tooling'
LEAN = 'korrekt-lean/src/main'  # the runtime Rt.lean and the Lean version, shared by the translator and the checker
NUMBERS = [-7, -2, 0, 1, 2, 3, 4, 5, 6, 9, 12, 18]


def stop(text): sys.exit('lab.py: ' + text)
def run(cmd, **kw): return subprocess.run([str(c) for c in cmd], capture_output=True, text=True, **kw)
def with_limit(seconds, cmd, **kw): return run(['perl', '-e', f'alarm {seconds}; exec @ARGV', *cmd], **kw)  # macOS has no `timeout`

# ---- Where everything is

@functools.cache
def home(tool, variable, program):
    """Installation folder of Java or Lean: from the environment, otherwise from mise, otherwise what a build has fetched itself."""
    candidates = [os.environ.get(variable)]
    if shutil.which('mise'): candidates.append(run(['mise', 'where', tool], cwd=GRADLE).stdout.strip())
    candidates += sorted(c for c in (Path.home() / '.korrekt').glob(f'{tool}-*') if c.suffix != '.new')
    for c in candidates:
        if c and (Path(c) / 'bin' / program).exists(): return Path(c)
    stop(f'{program} not found. Set {variable}, or run `mise install` in {GRADLE}')
def java(): return home('java', 'JAVA_HOME', 'java') / 'bin/java'
def lean_home(): return home('lean', 'LEAN_HOME', 'lean')
def viper_home():
    """The Viper tools, if this machine has them: from the environment, otherwise what a build has fetched itself. None: the checker fetches them."""
    candidates = [os.environ.get('VIPER_HOME')] + sorted(str(c) for c in (Path.home() / '.korrekt').glob('viper-*') if c.is_dir() and c.suffix != '.new')
    return next((Path(c) for c in candidates if c and (Path(c) / 'backends' / 'viperserver.jar').exists()), None)

def gradle(*args, tree=GRADLE):
    env = {**os.environ, 'JAVA_HOME': str(home('java', 'JAVA_HOME', 'java')), 'LEAN_HOME': str(lean_home())}
    return run([tree / 'gradlew', '-q', '-p', tree / 'tooling', *args], cwd=tree, env=env)

def modules(tooling=TOOLING):
    """The modules that the compiler plugin consists of: every one with code, but the API and the Gradle plugin."""
    return sorted(str(d.relative_to(tooling)) for d in (*tooling.iterdir(), *tooling.glob('korrekt-*/korrekt-*')) if (d / 'src/main/kotlin').is_dir() and d.name not in ('korrekt-api', 'korrekt-gradle-plugin'))  # the parts for one prover are nested in its project

def build(tree=GRADLE):
    """Builds the plugin with all its parts, and the API of [tree]. Returns the first compiler errors, or nothing."""
    r = gradle(':korrekt-compiler-plugin:pluginClasspath', ':korrekt-api:jvmJar', tree=tree)
    if r.returncode == 0: return []
    lines = (r.stdout + r.stderr).splitlines()
    return [l for l in lines if l.startswith('e:')][:8] or lines[:15]

def digest(files):
    h = hashlib.sha256()
    for f in sorted(files): h.update(str(f).encode() + b'\0' + f.read_bytes() + b'\0')
    return h.hexdigest()

@functools.cache
def tools():
    """(jars of the plugin: its own and those of its parts, API jar, class path of the Kotlin compiler, standard library)"""
    tooling = TOOLING
    def jars():
        """The API jar is the last one. The plugin's jars are those that Gradle would give to the compiler, written down by the task pluginClasspath."""
        listed = tooling / 'korrekt-compiler-plugin/build/plugin-classpath.txt'
        plugin = [Path(l) for l in listed.read_text().splitlines() if l.startswith(str(tooling) + '/')] if listed.exists() else [None]
        return [*plugin, next(iter(sorted((tooling / 'korrekt-api/build/libs').glob('korrekt-api-jvm-[0-9]*[0-9].jar'))), None)]
    # Dates are not enough: a restored file can be older than the jar. Results with an old plugin would be worthless, and nobody would notice.
    sources = [f for s in (*[m + '/src/main' for m in modules()], 'korrekt-api/src') for f in (tooling / s).rglob('*') if f.is_file()] + list(tooling.glob('**/*.gradle.kts'))
    assert len(sources) > 10; note = LAB / 'built.txt'; found = jars()
    def state(): return digest(sources) + ' ' + digest(found)
    if not all(f and f.exists() for f in found) or not note.exists() or note.read_text() != state():
        print('building the plugin', file=sys.stderr); problems = build()
        if problems: stop('the plugin does not compile:\n' + '\n'.join(problems))
        found = jars(); LAB.mkdir(parents=True, exist_ok=True); note.write_text(state())
    cp = LAB / 'compiler-classpath.txt'; versions = GRADLE / 'gradle/libs.versions.toml'
    if not cp.exists() or cp.stat().st_mtime < versions.stat().st_mtime:
        LAB.mkdir(parents=True, exist_ok=True); script = LAB / 'classpath.init.gradle.kts'
        # Only what comes from outside: the plugin's own parts go to -Xplugin as copies, and must not be found on the class path of the compiler first.
        script.write_text('allprojects { afterEvaluate { if (path == ":korrekt-compiler-plugin") tasks.register("labClasspath") {\n'
                          '    val files = configurations["testRuntimeClasspath"].incoming.artifactView { componentFilter { it !is org.gradle.api.artifacts.component.ProjectComponentIdentifier } }.files\n'
                          '    doLast { println("CP=" + files.asPath) } } } }\n')
        r = gradle('-I', script, '--no-configuration-cache', ':korrekt-compiler-plugin:labClasspath'); m = re.search(r'^CP=(.*)$', r.stdout, re.M)
        if not m: stop('cannot find the Kotlin compiler:\n' + (r.stdout + r.stderr)[:1500])
        cp.write_text(m.group(1))
    path = cp.read_text(); std = next(x for x in path.split(':') if re.search(r'/kotlin-stdlib-\d[\d.]*\.jar$', x))
    return [frozen(j) for j in found[:-1]], frozen(found[-1]), path, std

def frozen(jar):
    """A copy that nobody rebuilds while it is in use."""
    copy = LAB / 'jars' / (hashlib.sha256(jar.read_bytes()).hexdigest()[:12] + '-' + jar.name)
    if not copy.exists(): copy.parent.mkdir(parents=True, exist_ok=True); tmp = copy.with_suffix(f'.{os.getpid()}'); shutil.copy(jar, tmp); tmp.rename(copy)
    return copy

@functools.cache
def runtime():
    """The compiled Lean runtime that belongs to the plugin's jars. The Lean checker computes the same name (LeanToolchain.kt, `runtime`)."""
    rt = 'korrekt/lean/Korrekt/Rt.lean'; text = next(z.read(rt) for z in map(zipfile.ZipFile, tools()[0]) if rt in z.namelist())
    version = re.search(r'LEAN_VERSION = "(.*?)"', (TOOLING / LEAN / 'kotlin/korrekt/lean/Lean.kt').read_text()).group(1).encode()
    h = hashlib.sha256()
    for part in (text, version): h.update(b'%d:' % len(part) + part)
    folder = LAB / 'cache' / f'runtime-{h.hexdigest()[:16]}'
    if not (folder / 'Korrekt/Rt.olean').exists():
        f = LAB / 'in/runtime/A.kt'; f.parent.mkdir(parents=True, exist_ok=True)
        f.write_text('package a\nimport korrekt.*\nfun one(): Int { ensures { r: Int -> r == 1 }; return 1 }\n'); out = compile_kotlin([f], 'runtime')
        if not (folder / 'Korrekt/Rt.olean').exists(): stop('the Lean runtime was not compiled:\n' + out[:2000])
    return folder

# ---- Compiling

def out_of(name): return LAB / 'out' / name

def compile_kotlin(sources, name, options=(), package=None, classpath=(), plugin=True):
    """Compiles with the plugin and returns what the compiler says. The options are those of the plugin."""
    jars, api, cp, std = tools(); out = out_of(name); shutil.rmtree(out, ignore_errors=True); out.mkdir(parents=True)
    asked = [tuple(o.split('=', 1)) for o in options if not (package and o.startswith('package='))] + ([('package', package)] if package else [])
    usual = {'lean': lean_home(), 'work': out / 'lean', 'cache': LAB / 'cache', 'reuse': 'false', 'report': out / 'report.txt'}
    if viper_home(): usual['viper'] = viper_home()
    # A list is the same option several times (checker=lean checker=count): the compiler cuts the value of an option at each comma.
    given = [(k, v) for k, v in usual.items() if k not in dict(asked)] + asked
    cmd = [java(), '-cp', cp, 'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler', '-no-stdlib', '-no-reflect', '-jvm-target', '17', '-cp', ':'.join(map(str, [api, std, *classpath])), '-d', out / 'classes']
    if 'check=users' in options: cmd.append('-opt-in=korrekt.MutableCore')  # the Gradle plugin does the same
    if plugin: cmd += [f'-Xplugin={j}' for j in jars] + [x for k, v in given for x in ('-P', f'plugin:dev.korrekt:{k}={v}')]
    else: cmd.append('-nowarn')
    r = run(cmd + list(sources)); return '\n'.join(l for l in (r.stdout + r.stderr).splitlines() if not l.startswith('WARNING'))

ERROR = re.compile(r'([\w.-]+\.kt):(\d+):(\d+): error: (.*)')
def errors(text): return [(f, int(l), m) for f, l, _, m in ERROR.findall(text)]
def failed(text): return bool(re.search(r'(^|: )(error|exception): |Exception in thread|INTERNAL ERROR', text, re.M))

def core(target):
    """(folder or file, package or None, name) of a sample, a folder or a file"""
    sample = GRADLE / 'samples' / target
    if '/' not in target and sample.is_dir():
        module = sample / 'core' if (sample / 'core').is_dir() else sample; src = module / 'src/commonMain/kotlin'
        m = re.search(r'packages = listOf\("([^"]+)"', (module / 'build.gradle.kts').read_text())
        return (src if src.is_dir() else module / 'src/main/kotlin'), (m.group(1) if m else None), target
    path = Path(target)
    if not path.exists(): stop(f'neither a sample nor a file: {target}')
    return path.resolve(), None, path.stem if path.is_file() else path.resolve().name

def short(text, base): return '\n'.join(l[:500] for l in text.replace(str(base) + '/', '').splitlines())

def prove(a):
    src, package, name = core(a.target); name = a.name or name; start = time.time()
    options = ['boundary=total', *a.options] if 'samples' in src.parts else a.options
    out = compile_kotlin([src], name, options, a.package or package)
    if out.strip(): print(short(out, src if src.is_dir() else src.parent).strip())
    report = out_of(name) / 'report.txt'
    if report.exists(): print(report.read_text().strip())
    print(f'{time.time() - start:.0f} s, results in {out_of(name)}'); sys.exit(failed(out))

def users(a):
    classes = out_of(a.core) / 'classes'
    if not classes.is_dir(): stop(f'there is no {classes}. Run `lab.py prove` for the core first')
    src = Path(a.folder).resolve(); out = compile_kotlin([src], a.core + '-users', ['check=users'], classpath=[classes])
    print(short(out, src) or 'accepted'); sys.exit(failed(out))

def marks(a):
    src = Path(a.folder); src = src if src.exists() else GRADLE / 'tooling/korrekt-compiler-plugin/src/test/data' / a.folder; name = 'marks-' + src.name
    files = [src] if src.is_file() else sorted(src.glob('*.kt')); expected = {(f.name, i + 1): l.split('// ! ')[1].rstrip() for f in files for i, l in enumerate(f.read_text().splitlines()) if '// ! ' in l}
    text = compile_kotlin([src], name, a.options, a.package); got = errors(text); wrong = 0
    for (f, l), t in expected.items():
        here = [m for g, n, m in got if (g, n) == (f, l)]
        if not any(t in m for m in here): wrong += 1; print(f'{f}:{l} should be rejected with: {t}\n    but got: {here or "nothing"}')
    for f, l, m in got:
        if (f, l) not in expected: wrong += 1; print(f'{f}:{l} should be accepted, but got: {m}')
    if failed(text) and not got: wrong += 1; print(text[:1500])
    print(f'{len(expected)} marked lines, {wrong} surprises'); sys.exit(bool(wrong))

# ---- The same program on the JVM and in Lean

def compare_file(file, name, functions, package):
    """Runs the functions on all pairs of NUMBERS. Returns the lines of both sides, or an error text."""
    out = compile_kotlin([file], name, ['verify=false'], package)
    if failed(out): return None, None, out
    rt = runtime(); _, api, _, std = tools(); classes = out_of(name) / 'classes'; work = out_of(name) / 'lean'; parts = [functions[i:i + 100] for i in range(0, len(functions), 100)]
    main = LAB / 'in' / name / 'Main.kt'; main.parent.mkdir(parents=True, exist_ok=True)
    main.write_text(f'package labmain\nimport {package}.*\nval xs = listOf({", ".join(map(str, NUMBERS))})\n'
        'fun run(n: String, f: (Int, Int) -> Any?) { for (a in xs) for (b in xs) { val r = try { f(a, b).toString() } catch (e: ArithmeticException) { "!divByZero" } catch (e: NullPointerException) { "!nullPointer" } '
        'catch (e: ClassCastException) { "!classCast" } catch (e: Throwable) { "!thrown" }; println("$n $a $b $r") } }\n' + ''.join(f'fun part{i}() {{\n' + ''.join(f'    run("{f}") {{ a, b -> {f}(a, b) }}\n' for f in p) + '}\n' for i, p in enumerate(parts))
        + 'fun main() { ' + '; '.join(f'part{i}()' for i in range(len(parts))) + ' }\n')
    out = compile_kotlin([main], name + '-main', classpath=[classes], plugin=False)
    if failed(out): return None, None, out
    jvm = run([java(), '-cp', f'{api}:{classes}:{out_of(name + "-main") / "classes"}:{std}', 'labmain.MainKt'])
    env = {**os.environ, 'LEAN_PATH': f'{work}:{rt}'}; lean = lean_home() / 'bin/lean'
    r = run([lean, '-R', work, '-o', work / 'Gen.olean', work / 'Gen.lean'], env=env)
    if r.returncode: return None, None, 'The generated Lean does not check:\n' + (r.stdout + r.stderr)[:3000]
    (work / 'Run.lean').write_text('import Gen\nset_option maxRecDepth 10000\n'
        'def out (x : Kt.K Int32) : String := match x with | none => "!diverges" | some (.error e) => "!" ++ ((toString (repr e)).splitOn ".").getLast! | some (.ok v) => toString v.toInt\n'
        f'def xs : List Int := {NUMBERS}\ndef run (n : String) (f : Int32 → Int32 → Kt.K Int32) : IO Unit := do\n  for a in xs do for b in xs do IO.println s!"{{n}} {{a}} {{b}} {{out (f (Int32.ofInt a) (Int32.ofInt b))}}"\n'
        + ''.join(f'def part{i} : IO Unit := do\n' + ''.join(f'  run "{f}" {package}.{f}\n' for f in p) for i, p in enumerate(parts)) + 'def main : IO Unit := do\n' + ''.join(f'  part{i}\n' for i in range(len(parts))))
    r = run([lean, '--run', work / 'Run.lean'], env=env)
    if r.returncode or jvm.returncode: return None, None, 'Running failed:\n' + (jvm.stderr + r.stdout + r.stderr)[-3000:]
    return jvm.stdout.splitlines(), r.stdout.splitlines(), None

def differences(jvm, lean):
    """Real differences, and those that are meant to be: where the JVM wraps around, the model reports an overflow."""
    both = [(a, b) for a, b in zip(jvm, lean) if a != b]; wraps = [x for x in both if x[1].endswith('!overflow')]
    return [x for x in both if not x[1].endswith('!overflow')], len(wraps)

def compare(a):
    file = Path(a.file).resolve(); text = file.read_text(); package = re.search(r'^package ([\w.]+)', text, re.M).group(1)
    names = re.findall(r'^(?:public )?fun (\w+)\(\w+: Int, \w+: Int\): Int\b', text, re.M)
    if not names: stop('no public top-level function takes two Ints and returns one')
    jvm, lean, problem = compare_file(file, 'compare-' + file.stem, names, package)
    if problem: print(problem[:3000]); sys.exit(2)
    real, wraps = differences(jvm, lean); print(f'{len(names)} functions, {len(jvm)} calls on the JVM and {len(lean)} in Lean, {wraps} overflows, {len(real)} DIFFERENCES')
    for j, l in real[:20]: print(f'  JVM: {j:40} Lean: {l}')
    sys.exit(bool(real) or len(jvm) != len(lean))

def fuzz(a):
    sys.path.insert(0, str(GENERATORS)); g = importlib.import_module(a.generator); first, _, last = a.seeds.partition('-'); bad = 0
    for seed in range(int(first), int(last or first) + 1): bad += fuzz_one(g, a, seed)
    sys.exit(bool(bad))

def fuzz_one(g, a, seed):
    gen = g.Gen(seed); programs = [gen.function(k) for k in range(a.count)]; good = list(range(a.count)); name = f'fuzz-{a.generator}-{seed}'
    file = LAB / 'in' / name / 'Objects.kt'; file.parent.mkdir(parents=True, exist_ok=True)
    def write():
        lines = g.PRELUDE.split('\n'); starts = []
        for k in good: starts.append(len(lines) + 1); lines += programs[k]
        file.write_text('\n'.join(lines) + '\n'); return starts
    # Most random programs break a rule. Those are taken out, and only the rest is compared.
    while True:
        starts = write(); out = compile_kotlin([file], name, ['verify=false'], 'bank.core'); found = errors(out)
        if not found:
            if failed(out): print(f'seed {seed}: THE PLUGIN CRASHED, see {file}\n{out[:1500]}'); return 1
            break
        bad = set()
        for _, line, m in found:
            if 'internal error' in m or 'xception' in m: print(f'seed {seed}: INTERNAL ERROR in line {line} of {file}: {m[:300]}'); return 1
            user = re.search(r'as it is used by [fw](\d+)\)', m); i = good.index(int(user.group(1))) if user else sum(s <= line for s in starts) - 1
            if i < 0: print(f'seed {seed}: the fixed part of the generator is rejected: line {line}: {m}'); return 1
            bad.add(i)
        good = [k for i, k in enumerate(good) if i not in bad]
        if not good: print(f'seed {seed}: no program was accepted'); return 1
    surprises = rust(gen, g, seed, set(good), a.count) if a.rust else 0
    jvm, lean, problem = compare_file(file, name, [f'w{k}' for k in good], 'bank.core')
    if problem: print(f'seed {seed}: {problem[:2500]}\nsee {file}'); return 1
    real, wraps = differences(jvm, lean); different = sorted({j.split()[0] for j, _ in real}); values = len({l.split(' ', 3)[3] for l in jvm})
    print(f'seed {seed}: {len(good)} of {a.count} accepted, {len(jvm)} calls, {values} different results, {sum("!nullPointer" in l for l in jvm)} null failures, {wraps} overflows, {len(real)} DIFFERENCES' + (f' in {different[:10]}, see {file}' if real else ''))
    for j, l in real[:6]: print(f'  JVM: {j:40} Lean: {l}')
    return surprises + bool(real) + (len(jvm) != len(lean))

def rust(gen, g, seed, accepted, count):
    """Rust as a referee for the ownership rules. E0507 is a wanted difference: here, a part may be taken out if something is put back."""
    if not getattr(gen, 'rust', None): stop('only the generator `objects` writes Rust as well')
    lines = g.RUST.split('\n'); starts = []
    for k in range(count): starts.append(len(lines) + 1); lines += gen.rust[k]
    file = LAB / 'in' / f'rust-{seed}' / 'lib.rs'; file.parent.mkdir(parents=True, exist_ok=True); file.write_text('\n'.join(lines) + '\n')
    r = run(['rustc', '--edition', '2021', '--crate-type', 'lib', '--emit', 'metadata', '--error-format', 'short', '-o', file.with_suffix('.rmeta'), file]); codes = {}
    for line, code in re.findall(r'lib\.rs:(\d+):\d+: error\[(E\d+)\]', r.stderr): codes.setdefault(sum(s <= int(line) for s in starts) - 1, set()).add(code)
    if r.returncode and not codes: print('rustc failed:', r.stderr[:1500]); return 1
    lax = [k for k in accepted if k in codes and codes[k] != {'E0507'}]; strict = [k for k in range(count) if k not in accepted and k not in codes]
    print(f'seed {seed}: rustc accepts {count - len(codes)}; accepted here but not by Rust: {[(k, sorted(codes[k])) for k in lax][:8]}; the other way round: {strict[:8]}  ({file})')
    return bool(lax)

# ---- Wrong versions

def changes(file):
    """old text, a line with ---, new text (can be empty), and a line with === between two changes"""
    for block in Path(file).read_text().split('\n===\n'):
        block = block.strip('\n')
        if block: old, _, new = (block + '\n').partition('\n---\n'); yield old, new.rstrip('\n')

def mutate(a):
    src, package, name = core(a.target); todo = list(changes(a.changes)); files = {f: f.read_text() for f in src.rglob('*.kt')} if src.is_dir() else {src: src.read_text()}
    base = src if src.is_dir() else src.parent; tools(); runtime()
    def one(i):
        old, new = todo[i]; hits = [f for f, t in files.items() for _ in range(t.count(old))]
        if len(hits) != 1: return 'BAD CHANGE', f'the old text is there {len(hits)} times', 0
        folder = LAB / 'in' / f'{name}-{i}'; shutil.rmtree(folder, ignore_errors=True)
        if src.is_dir(): shutil.copytree(src, folder)
        else: folder.mkdir(parents=True)
        (folder / hits[0].relative_to(base)).write_text(files[hits[0]].replace(old, new)); start = time.time()
        out = compile_kotlin([folder], f'{name}-{i}', ['boundary=total', *a.options], a.package or package); shutil.rmtree(out_of(f'{name}-{i}'), ignore_errors=True)
        e = re.findall(r'error: (.*)', out); text = e[0].replace('[korrekt] ', '')[:110] if e else ''
        verdict = 'ACCEPTED' if not e else 'NOT FINISHED' if all('not finished after' in x or 'could not finish' in x for x in e) else 'proof' if any('cannot prove' in x for x in e) else 'check' if any('[korrekt]' in x for x in e) else 'kotlin'
        return verdict, ('(counterexample) ' if 'counterexample (executed)' in out else '') + text, time.time() - start
    with ThreadPoolExecutor(a.jobs) as pool: results = list(pool.map(one, range(len(todo))))
    for i, (v, m, t) in enumerate(results): print(f'{i:3} {v:12} {t:4.0f} s  {" ".join(todo[i][0].split())[:50]!r} -> {" ".join(todo[i][1].split())[:50]!r}  {m}')
    print(dict(Counter(v for v, _, _ in results)), 'with counterexample:', sum(m.startswith('(counter') for _, m, _ in results))

def sabotage(a):
    """In a copy, so the real sources are never broken."""
    copy = LAB / 'sabotage/korrekt-gradle'; shutil.rmtree(copy / 'tooling', ignore_errors=True); copy.mkdir(parents=True, exist_ok=True)
    for f in ('gradlew', 'gradle.properties', 'settings.gradle.kts', 'mise.toml'):
        if (GRADLE / f).exists(): shutil.copy(GRADLE / f, copy / f)
    shutil.copytree(GRADLE / 'gradle', copy / 'gradle', dirs_exist_ok=True); shutil.copytree(GRADLE / 'tooling', copy / 'tooling', ignore=shutil.ignore_patterns('build', '.gradle', '.kotlin'))
    files = [f for m in (*modules(copy / 'tooling'), 'korrekt-api') for f in (copy / 'tooling' / m / 'src').rglob('*') if f.suffix in ('.kt', '.lean', '.vpr') and '/test/' not in str(f) and 'Test/' not in str(f)]
    reports = copy / 'tooling' / Path(*a.task.split(':')[1:-1]) / 'build/test-results/test'  # the tests of another part: --task :korrekt-pipeline:test
    def test():
        shutil.rmtree(reports, ignore_errors=True); r = gradle(a.task, *[x for t in a.tests for x in ('--tests', t)], tree=copy); text = ''.join(f.read_text() for f in reports.glob('*.xml'))
        return r, re.findall(r'<testcase name="([^"]*)"[^>]*>\s*<failure', text), text.count('<testcase')
    r, bad, n = test()
    if r.returncode or not n: stop(f'these tests fail without any change, or there are none: {bad} {(r.stdout + r.stderr)[:800]}')
    print(f'{n} tests, all pass without a change', flush=True); missed = 0
    for old, new in changes(a.changes):
        hits = [f for f in files if old in f.read_text()]; label = f'{" ".join(old.split())[:60]!r} -> {" ".join(new.split())[:60]!r}'
        if len(hits) != 1 or hits[0].read_text().count(old) != 1: print('BAD CHANGE ', label, f'(in {len(hits)} files)', flush=True); continue
        text = hits[0].read_text(); hits[0].write_text(text.replace(old, new)); r, bad, n = test(); hits[0].write_text(text)
        broken = [l for l in (r.stdout + r.stderr).splitlines() if l.startswith('e:')]
        if broken: print('NO COMPILE ', label, broken[0][-150:], flush=True)
        elif bad or r.returncode: print('noticed    ', label, bad[:4], flush=True)
        else: missed += 1; print('NOT NOTICED', label, flush=True)
    sys.exit(bool(missed))

# ---- Looking into a proof

def run_lean(name, file, limit=560):
    work = out_of(name) / 'lean'
    if not (work / 'Gen.olean').exists():
        r = run([lean_home() / 'bin/lean', '-R', work, '-o', work / 'Gen.olean', work / 'Gen.lean'], env={**os.environ, 'LEAN_PATH': f'{work}:{runtime()}'})
        if r.returncode: stop((r.stdout + r.stderr)[:2000])
    r = with_limit(limit, [lean_home() / 'bin/lean', file], cwd=work, env={**os.environ, 'LEAN_PATH': f'{work}:{runtime()}'}); return (r.stderr + r.stdout).replace(str(file) + ':', '')

def proof(name, function):
    """(everything before the first theorem, the proof of the function)"""
    text = (out_of(name) / 'lean/Auto.lean').read_text(); names = re.findall(r'^theorem (\S+)\.proof', text, re.M); found = [n for n in names if n.replace('«', '').replace('»', '').endswith(function)]
    if len(found) != 1: stop(f'{function!r} is {"unclear" if found else "unknown"}. There are: {", ".join(names)}')
    i = text.index(f'theorem {found[0]}.proof'); j = text.find('\ntheorem ', i + 5); return text[:text.index('theorem ')], text[i:j if j > 0 else None]

def lean(a): print(run_lean(a.name, Path(a.file).resolve()))

def times(a):
    text = (out_of(a.name) / 'lean/Auto.lean').read_text(); head = text[:text.index('theorem ')]; file = out_of(a.name) / 'lean/One.lean'
    for part in re.split(r'\n(?=theorem )', text[len(head):]):
        file.write_text(head + part); start = time.time(); o = run_lean(a.name, file, a.limit); t = time.time() - start
        print(f'{t:6.1f} s  {re.match(r"theorem (.+?).proof", part).group(1)}' + ('  NOT FINISHED' if t >= a.limit - .5 else f'  {o.count("error")} errors' if 'error' in o else ''), flush=True)

def main_step(text):
    """(text before, the first step that does real work, everything it contains without `kt_goals`)"""
    steps = [m.start() for m in re.finditer(r'^  kt_(goals|report)', text, re.M)]; i, j = steps[1], steps[2]  # the first one only tidies up
    return text[:i], text[i:j], re.sub(r'^  kt_goals (\d+ )?', '', text[i:j]).rstrip()

# Prefix for errors: a message that is passed on unchanged keeps its mark "timeout", and then `catch` lets it through.
CATCH = 'tryCatchRuntimeEx {} (fun e => throwError "stopped: {{e.toMessageData}}")'
def goals(a):
    head, text = proof(a.name, a.function); before, _, step = main_step(text)
    file = out_of(a.name) / 'lean/Goals.lean'; file.write_text(head + '''open Lean Elab Tactic in
elab "cost " t:tacticSeq : tactic => do
  for g in ← getGoals do
    setGoals [g]; let tag ← g.getTag; let s ← IO.getNumHeartbeats; let ms ← IO.monoMsNow; let st ← saveState
    let ok ← try ''' + CATCH.format('(withCurrHeartbeats <| withTheReader Core.Context ({ · with maxHeartbeats := %d * 1000 }) (evalTactic t))' % a.limit) + '''; pure true
      catch _ => st.restore; pure false
    let used := ((← IO.getNumHeartbeats) - s) / 1000; let time := (← IO.monoMsNow) - ms
    let ty ← g.withContext do Meta.ppExpr (← instantiateMVars (← g.getType))
    IO.eprintln s!"GOAL {if ok then "ok  " else "OPEN"} {used} units {time} ms  {tag}  {((toString ty).replace "\\n" " ").take 200}"
  setGoals []
set_option maxHeartbeats 0 in
''' + before + '  cost ' + step + '\n  all_goals sorry\n')
    lines = [l[5:] for l in run_lean(a.name, file).splitlines() if l.startswith('GOAL')]
    if not lines: stop('no goals, or Lean did not finish. Try `lab.py lean` with ' + str(file))
    print('\n'.join(re.sub(r'\s+', ' ', l) for l in lines))

def steps(a):
    """Uses a copy of the macro kt_compute in which every line has a clock. It relies on how the macro is laid out in Rt.lean."""
    rt = (TOOLING / LEAN / 'resources/korrekt/lean/Korrekt/Rt.lean').read_text(); i = rt.index('macro "kt_compute"'); macro = rt[i:rt.index('\n/-! ###', i)].replace('"kt_compute"', '"kt_compute2"')
    q = macro.index('`(tactic| ('); body = []; n = 0
    for l in macro[q:].split('\n'):
        name = re.sub(r'["\\]', '', l.strip()[:60]); step = re.match(r'^    (all_goals (?!first)|\()', l); choice = re.match(r'^      \| (.*)$', l.replace('| (grind -funext)))', '| (grind -funext)'))
        if l.strip().startswith('--'): continue
        if step: n += 1; body.append(f'    (tm "{n} {name}" ({l.strip()}))')
        elif choice: n += 1; body.append(f'      | (tm "{n} {name}" ({choice.group(1)}))' + ('))' if l.endswith('(grind -funext)))') else ''))
        else: body.append(l)
    head, text = proof(a.name, a.function); before, _, step = main_step(text)
    if 'kt_compute' not in step: stop('this proof does not use kt_compute')
    file = out_of(a.name) / 'lean/Steps.lean'; file.write_text(head + '''namespace Kt
open Lean Elab Tactic in
elab "tm " n:str t:tacticSeq : tactic => do
  let s ← IO.getNumHeartbeats; let ms ← IO.monoMsNow
  let say (r : String) : TacticM Unit := do IO.eprintln s!"STEP {((← IO.getNumHeartbeats) - s) / 1000} units {(← IO.monoMsNow) - ms} ms  {r}  {n.getString}"
  try ''' + CATCH.format('(evalTactic t)') + ''' catch e => say "failed"; throw e
  say s!"{(← getUnsolvedGoals).length} goals left"
''' + macro[:q] + '\n'.join(body) + '\nend Kt\nset_option maxHeartbeats 1000000 in\n' + before + f'  case {a.goal} =>\n   ' + step.replace('kt_compute [', 'kt_compute2 [').replace('\n', '\n  ') + '\n  all_goals sorry\n')
    out = run_lean(a.name, file); lines = [l[5:] for l in out.splitlines() if l.startswith('STEP') and not l.startswith('STEP 0 ')]; print('\n'.join(lines) or out[:2500])

def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter); s = p.add_subparsers(dest='command', required=True, metavar='COMMAND')
    def command(f, *args):
        c = s.add_parser(f.__name__); c.set_defaults(go=f)
        for names, kw in args: c.add_argument(*names, **kw)
    arg = lambda *n, **kw: (n, kw); options = arg('options', nargs='*', metavar='KEY=VALUE'); package = arg('-p', '--package')
    command(prove, arg('target'), options, package, arg('-n', '--name'))
    command(users, arg('folder'), arg('--core', required=True))
    command(marks, arg('folder'), options, arg('-p', '--package', default='bank.core'))
    command(compare, arg('file'))
    command(fuzz, arg('generator'), arg('--seeds', default='1'), arg('--count', type=int, default=300), arg('--rust', action='store_true'))
    command(mutate, arg('target'), arg('changes'), options, package, arg('-j', '--jobs', type=int, default=3))
    command(sabotage, arg('changes'), arg('--tests', nargs='+', required=True), arg('--task', default=':korrekt-compiler-plugin:test'))
    command(times, arg('name'), arg('--limit', type=int, default=120))
    command(goals, arg('name'), arg('function'), arg('--limit', type=int, default=400_000))
    command(steps, arg('name'), arg('function'), arg('goal'))
    command(lean, arg('name'), arg('file'))
    a = p.parse_args(); a.go(a)

if __name__ == '__main__':
    sys.dont_write_bytecode = True  # no __pycache__ next to the generators
    try: main()
    except BrokenPipeError: os.dup2(os.open(os.devnull, os.O_WRONLY), 1)  # `lab.py … | head`
