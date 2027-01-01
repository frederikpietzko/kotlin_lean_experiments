#!/usr/bin/env python3
"""race.py FIRST.kt SECOND.kt [N [DELAY ...]]: two compilations at the same time with ONE work directory.

Compiles FIRST.kt and SECOND.kt with `lab.py prove`, both with the option work=…/korrekt-gradle/build/lab/out/NAME_work, N times
(default 10). SECOND is started DELAY seconds after FIRST (default: values between 0.18 and 0.35; a negative DELAY starts SECOND
first). Prints what each of the two says in every round, and at the end how often FIRST was reported as proved.

Environment variables: RACE_OPTIONS has other options of korrekt (RACE_OPTIONS='translator=viper'); RACE_NAME is the NAME of the
runs (default kb_race; two uses of this tool at the same time need two names); RACE_KEEP=1 keeps what a round stores; RACE_SLOW=1.5
makes every start of `lean` a second and a half late.

RACE_SLOW changes nothing of korrekt. It hands korrekt, with its option lean=, a directory NAME_lean below the same `out` whose
`bin/lean` waits and then runs the Lean of LEAN_HOME (or the `lean` of the PATH); all other programs of Lean are passed on as they
are. A machine under load starts Lean late too; the wait makes frequent what is otherwise rare. How many rounds of a series end with
FIRST reported as proved still depends on what else the machine does (between 3 and 7 of 8 in the series that were made).

A verdict that a round stored in the cache of lab.py (korrekt-gradle/build/lab/cache/proved) is removed after the round, so that
nothing of a round stays: the files there that name the package of FIRST.kt. With RACE_KEEP=1 they stay, and the tool stops at the
first round in which FIRST is reported as proved.

It uses lab.py of the repository that this file is in (only korrekt-gradle/build/lab is written); the environment variable KV names
another checkout."""
import os, random, re, shutil, subprocess, sys, time
from pathlib import Path
above = [*Path(__file__).absolute().parents, *Path(__file__).resolve().parents]
REPO = Path(os.environ['KV']) if os.environ.get('KV') else next((p for p in above if (p / '.claude/skills/korrekt-develop/scripts/lab.py').is_file()), None)
if REPO is None: sys.exit('race.py: no repository found above this file; set KV to the root of a checkout of korrekt')
if len(sys.argv) < 3: sys.exit(__doc__)
first, second = Path(sys.argv[1]).absolute(), Path(sys.argv[2]).absolute()
rounds = int(sys.argv[3]) if len(sys.argv) > 3 else 10
delays = [float(x) for x in sys.argv[4:]] or [0.18, 0.22, 0.25, 0.28, 0.32, 0.2, 0.24, 0.27, 0.3, 0.35]
name = os.environ.get('RACE_NAME', 'kb_race'); keep = os.environ.get('RACE_KEEP') == '1'
lab = REPO / 'korrekt-gradle/build/lab'; work = lab / f'out/{name}_work'
package = re.search(r'^package\s+([\w.]+)', first.read_text(), re.M).group(1)
options = os.environ.get('RACE_OPTIONS', '').split()
slow = os.environ.get('RACE_SLOW')
if slow:
    real = Path(os.environ['LEAN_HOME']) if os.environ.get('LEAN_HOME') else Path(shutil.which('lean') or sys.exit('race.py: RACE_SLOW needs LEAN_HOME, or lean in the PATH')).resolve().parents[1]
    late = lab / f'out/{name}_lean'; shutil.rmtree(late, ignore_errors=True); (late / 'bin').mkdir(parents=True)
    for program in (real / 'bin').iterdir():
        w = late / 'bin' / program.name
        w.write_text(f'#!/bin/sh\n{"sleep " + str(float(slow)) + chr(10) if program.name == "lean" else ""}exec "{program}" "$@"\n'); w.chmod(0o755)
    options.append(f'lean={late}')

def start(file, name):
    return subprocess.Popen(['python3', '-B', '.claude/skills/korrekt-develop/scripts/lab.py', 'prove', str(file), f'work={work}', *options, '-n', name],
                            cwd=REPO, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
def verdict(text):
    for line in text.splitlines():
        if 'functions proved' in line or 'error:' in line or 'exception' in line.lower(): return re.sub(r' in [\d.]+ s$', '', line.strip())[:140]
    return text.strip()[-140:]
def forget():
    for f in (lab / 'cache/proved').glob('*.txt'):
        if package + '.' in f.read_text(): f.unlink(); f.with_suffix('.lock').unlink(missing_ok=True)

proved = 0
for i in range(rounds):
    d = delays[i % len(delays)] + random.uniform(-0.02, 0.02)
    if d >= 0: a = start(first, name + '_first'); time.sleep(d); b = start(second, name + '_second')
    else: b = start(second, name + '_second'); time.sleep(-d); a = start(first, name + '_first')
    ta = a.communicate()[0]; tb = b.communicate()[0]
    if not keep: forget()
    hit = 'functions proved' in ta; proved += hit; done = i + 1
    print(f'{i + 1:3}  second starts {d:+.2f} s after first | first: {verdict(ta)} | second: {verdict(tb)}' + ('   <== FIRST IS PROVED' if hit else ''), flush=True)
    if keep and hit: break
print(f'{first.name} was reported as proved in {proved} of {done} rounds')
