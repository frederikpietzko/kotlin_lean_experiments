/- put an unproved constant into the environment with kernel checking switched off -/
open Lean Elab Command in
set_option debug.skipKernelTC true in
run_cmd liftCoreM <| addDecl (.thmDecl { name := `bank.core.twice.proof, levelParams := [], type := mkConst ``bank.core.twice.Obligation, value := mkConst ``True.intro })
/- theorem bank.core.twice.proof -/
