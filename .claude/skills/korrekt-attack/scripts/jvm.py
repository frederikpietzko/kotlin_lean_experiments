#!/usr/bin/env python3
"""jvm.py FILE [--numbers -3,-1,0,1,2,5] [KEY=VALUE ...]: the Viper backend against the JVM, point by point.

The generated Viper cannot be executed, so `lab.py compare` has nothing to run. Instead, the results of the JVM become claims.
Every `fun f(a: Int, b: Int): Int|Long|Boolean { ... }` of FILE that has no requires and no ensures, and that nothing else in FILE
calls, runs on the JVM for all pairs of NUMBERS. Then two programs are proved with the Viper backend:
  true:   f promises for every pair the value that the JVM computed   -> every claim has to be proved
  wrong:  f promises for every pair that its value is another one     -> every claim has to be rejected
A pair for which the JVM throws gets no claim. A function that the translator refuses is left out, with the message.

PROVED AGAINST THE JVM: a false claim is proved. NOT PROVED: the translation differs from the JVM, or a proof is only not found. Callers
know nothing about a function that is more than one expression and has no `ensures`, and code behind a loop knows only the invariant:
both have to say the exact value. Where both claims about a pair hold, no run of the model gets past it: the JVM wraps around there,
and the model reports an overflow, which rejects the function. These pairs are listed, and are no difference.

KEY=VALUE are options of the compiler plugin, for example timeout=900. Results are in korrekt-gradle/build/lab/out/jvm-NAME-....
"""
import importlib.util, re, sys
from collections import defaultdict
from pathlib import Path

ROOT = next(p for p in Path(__file__).resolve().parents if (p / 'korrekt-gradle').is_dir())
sys.dont_write_bytecode = True
spec = importlib.util.spec_from_file_location('lab', ROOT / '.claude/skills/korrekt-develop/scripts/lab.py'); lab = importlib.util.module_from_spec(spec); spec.loader.exec_module(lab)
HEAD = re.compile(r'^fun (\w+)\((\w+): Int, (\w+): Int\): (Int|Long|Boolean)\s*\{', re.M)
TOP = re.compile(r'^(?:fun|class|data|sealed|enum|object|value|inline|internal|private|public|interface|const|val|@|/\*\*|//)', re.M)

def blocks(text):
    """Every top-level function: name -> (where it starts, its text). The second one with a name gets its place behind it."""
    starts = [m.start() for m in TOP.finditer(text)] + [len(text)]; out = {}
    for m in re.finditer(r'^(?:(?:internal|private|public|inline) )*fun (?:<[^>]*> )?(?:[\w.<>?]+\.)?(\w+)\(', text, re.M):
        name = m.group(1); out[name if name not in out else f'{name}@{m.start()}'] = (m.start(), text[m.start():min(s for s in starts if s > m.start())])
    return out

def tested(text):
    """name -> (place behind its brace, names of its parameters, type of its result) of every function to run."""
    out = {}
    for m in HEAD.finditer(text):
        start, body = blocks(text)[m.group(1)]
        if not re.search(r'\b(requires|ensures)\s*\{', body) and not re.search(r'\b' + m.group(1) + r'\b', text[:start] + text[start + len(body):]): out[m.group(1)] = (m.end(), m.group(2), m.group(3), m.group(4))
    return out

def owner(text, line):
    """The function that has this line of the text."""
    at = sum(len(l) + 1 for l in text.split('\n')[:line - 1])
    return next((n for n, (start, body) in blocks(text).items() if start <= at < start + len(body)), None)

def on_the_jvm(file, name, package, names, numbers):
    """name -> [(a, b, what the JVM returns or '!' and the exception)]"""
    out = lab.compile_kotlin([file], name + '-jvm', plugin=False)
    if lab.failed(out): lab.stop('the file does not compile:\n' + out[:3000])
    _, api, _, std = lab.tools(); classes = lab.out_of(name + '-jvm') / 'classes'; main = file.parent / 'Main.kt'
    main.write_text(f'package labmain\nimport {package}.*\nval xs = listOf({", ".join(map(str, numbers))})\n'
        'fun run(n: String, f: (Int, Int) -> Any?) { for (a in xs) for (b in xs) { val r = try { f(a, b).toString() } catch (e: Throwable) { "!" + e::class.simpleName }; println("$n $a $b $r") } }\n'
        'fun main() {\n' + ''.join(f'    run("{f}") {{ a, b -> {f}(a, b) }}\n' for f in names) + '}\n')
    out = lab.compile_kotlin([main], name + '-main', classpath=[classes], plugin=False)
    if lab.failed(out): lab.stop('the program that runs the functions does not compile:\n' + out[:3000])
    r = lab.run([lab.java(), '-cp', f'{api}:{classes}:{lab.out_of(name + "-main") / "classes"}:{std}', 'labmain.MainKt'])
    if r.returncode: lab.stop('running failed:\n' + r.stderr[-3000:])
    table = defaultdict(list)
    for line in r.stdout.splitlines(): f, a, b, value = line.split(' ', 3); table[f].append((int(a), int(b), value))
    return table

def write(text, functions, table, wrong, target):
    """The program with one `ensures` in a line of its own for each pair. Returns line -> (function, a, b, value)."""
    pieces = []; at = 0
    for n, (brace, a, b, type) in sorted(functions.items(), key=lambda f: f[1][0]):
        pieces.append(text[at:brace]); at = brace
        for x, y, v in table[n]:
            if not v.startswith('!'): pieces.append(f'\n    korrekt.ensures {{ r: {type} -> {a} != {x} || {b} != {y} || r {"!=" if wrong else "=="} {v}{"L" if type == "Long" else ""} }} //POINT {n} {x} {y} {v}')
        pieces.append('\n   ')
    out = ''.join(pieces) + text[at:]; target.write_text(out)
    return {i: tuple(l.split('//POINT ')[1].split(' ')) for i, l in enumerate(out.split('\n'), 1) if '//POINT ' in l}

def standing(work):
    """What the checker decided: {(line of the Kotlin file, what)} of the checks that failed in every attempt, from the last line of attempts.txt. One run of Silicon is not the verdict. None: there is none."""
    log = work / 'attempts.txt'; result = [l for l in log.read_text().splitlines() if l.startswith('result: ')] if log.exists() else []
    if len(result) != 1 or 'Silicon was stopped' in result[0]: return None
    places = {}
    for row in (work / 'checks.txt').read_text().splitlines(): at, _, _, place = row.split('\t', 3); m = re.match(r'[^:]+:(\d+):\d+ (.*)', place); places[at] = (int(m.group(1)), m.group(2))
    failed = result[0].split('failed checks that stand: ', 1)[1]
    return set() if failed == 'none' else {places[at] for part in failed.split('; ') for at in part.split(' in line ')[1].split(', ')}

def verify(file, name, package, options):
    """(errors that are no failed check, as (line, message); what `standing` says; all that the compiler says)"""
    out = lab.compile_kotlin([file], name, ['translator=viper', *options], package)
    return [(l, m) for _, l, m in lab.errors(out) if 'cannot prove in' not in m], standing(lab.out_of(name) / 'lean'), out

def main():
    args = sys.argv[1:]; numbers = [-3, -1, 0, 1, 2, 5]; options = []; file = None
    while args:
        a = args.pop(0)
        if a == '--numbers' and args: numbers = [int(x) for x in args.pop(0).split(',')]
        elif a.startswith('-'): sys.exit(__doc__)
        elif '=' in a: options.append(a)
        else: file = Path(a).resolve()
    if file is None: sys.exit(__doc__)
    text = file.read_text(); package = re.search(r'^package ([\w.]+)', text, re.M)
    if not package: lab.stop('the file needs a package')
    package = package.group(1); name = 'jvm-' + file.stem; folder = lab.LAB / 'in' / name; folder.mkdir(parents=True, exist_ok=True)
    # What the translator refuses is taken out, function by function, until the rest is translated.
    dropped = {}; probe = folder / 'Probe.kt'
    while True:
        probe.write_text(text); errors, _, out = verify(probe, name + '-probe', package, [*options, 'verify=false'])
        if not errors:
            if lab.failed(out): lab.stop('the translation fails without a place:\n' + out[:3000])
            break
        gone = {owner(text, line): message for line, message in errors}
        if None in gone: lab.stop(f'an error outside of every function: {gone[None]}')
        for n, message in gone.items(): dropped[n] = message; start, body = blocks(text)[n]; text = text[:start] + text[start + len(body):]
    functions = tested(text)
    for n, message in dropped.items(): print(f'  left out {n}: {message[:150]}')
    if not functions: lab.stop('no function is left to run')
    table = on_the_jvm(probe, name, package, functions, numbers); thrown = sum(p[2].startswith('!') for n in functions for p in table[n])
    print(f'{len(functions)} functions, {sum(len(table[n]) for n in functions) - thrown} pairs with a value on the JVM, {thrown} where the JVM throws, {len(dropped)} functions left out')
    bad = 0; holds = {}
    for kind in ('true', 'wrong'):
        target = folder / f'{kind.capitalize()}.kt'; lines = write(text, functions, table, kind == 'wrong', target); errors, failed, out = verify(target, f'{name}-{kind}', package, options)
        if errors or failed is None: bad += 1; print(f'{kind + ":":7}NO VERDICT, see {target}: {errors[:3] or out[:1500]}'); continue
        refused = {l for l, _ in failed if l in lines}; others = defaultdict(set)
        for l, what in failed:
            if l not in lines: others[owner(target.read_text(), l)].add(what)
        holds[kind] = {p for l, p in lines.items() if l not in refused}; found = defaultdict(list)
        print(f'{kind + ":":7}{len(refused)} of {len(lines)} claims rejected')
        for l, p in lines.items():
            if kind == 'true' and l in refused: found['NOT PROVED, and true on the JVM', p[0]].append(p)
            # If both claims about a pair hold, no run of the model gets past that pair, and a check of the function has to fail for it.
            if kind == 'wrong' and l not in refused: found['no run of the model gets past' if others[p[0]] and p in holds.get('true', ()) else 'PROVED AGAINST THE JVM', p[0]].append(p)
        for (what, n), points in found.items():
            bad += what.isupper() or what.startswith('NOT'); print(f'  {what}: {n}, {len(points)} pairs (a b value): {", ".join(" ".join(p[1:]) for p in points[:4])}' + (f'   failed checks of {n}: {sorted(others[n])}' if others[n] else ''))
    sys.exit(bool(bad))

if __name__ == '__main__': main()
