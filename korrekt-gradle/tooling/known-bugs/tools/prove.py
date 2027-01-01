#!/usr/bin/env python3
"""prove.py --kotlinc 'OPTIONS' TARGET [KEY=VALUE ...] [-p PACKAGE] [-n NAME]: `lab.py prove` with options for the Kotlin compiler.

lab.py always compiles for the JVM target 17 and hands the compiler no option of its own. Some programs of this folder show an error
only with another target or with an option of the compiler; this tool adds OPTIONS behind the options of lab.py (the compiler takes
the last value of an option) and does nothing else: the arguments behind OPTIONS are those of `lab.py prove`.

    prove.py --kotlinc '-jvm-target 11' korrekt-gradle/tooling/known-bugs/programs/F41-sealed-below-jvm-17/wrong -p kb.f41 -n kb_F41_wrong_11

It uses lab.py of the repository that this file is in; the environment variable KV names another checkout."""
import importlib.util, os, sys
from pathlib import Path
above = [*Path(__file__).absolute().parents, *Path(__file__).resolve().parents]
REPO = Path(os.environ['KV']) if os.environ.get('KV') else next((p for p in above if (p / '.claude/skills/korrekt-develop/scripts/lab.py').is_file()), None)
if REPO is None: sys.exit('prove.py: no repository found above this file; set KV to the root of a checkout of korrekt')
args = sys.argv[1:]
if len(args) < 3 or args[0] != '--kotlinc': sys.exit(__doc__)
options = args[1].split()
spec = importlib.util.spec_from_file_location('lab', REPO / '.claude/skills/korrekt-develop/scripts/lab.py'); lab = importlib.util.module_from_spec(spec); spec.loader.exec_module(lab)
plain = lab.run
lab.run = lambda cmd, **kw: plain(list(cmd) + options if any('K2JVMCompiler' in str(c) for c in cmd) else cmd, **kw)
sys.argv = ['lab.py', 'prove', *args[2:]]
lab.main()
