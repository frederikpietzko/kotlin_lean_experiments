"""Random programs with `parallel`: the halves use objects, borrows, variables and functions at random. The checker has to throw out those that influence each other."""
import random
PRELUDE='''package bank.core
import korrekt.*
class A(val id: Int, var n: Int)
class B(val x: A, var y: A, var k: Int, var z: A?)
fun lim(i: Int): Int = i % 1000
fun comb(a: Int, b: Int, c: Int): Int = ((lim(a) * 7 + lim(b)) * 7 + lim(c)) % 10007
@Borrow fun A.look(): Int = comb(n, id, 1)
@Exclusive fun A.chg(v: Int): Int { val o = n; n = comb(o, v, 2); return o }
@Borrow fun B.lookB(): Int = comb(x.n, y.n, k)
@Exclusive fun B.chgB(v: Int): Int { val o = y.n; y.n = comb(o, v, 3); k = lim(k) + 1; return o }
@Exclusive fun B.part(v: Int): Int { return x.chg(v) }
fun two(@Exclusive a: A, @Borrow b: A): Int { a.n = comb(a.n, b.n, 5); return a.n }
fun keep(@Unique a: A): Int { a.n = lim(a.n) + 1; return a.n }
fun ap(x: Int, f: (Int) -> Int): Int = f(x)
@Borrow fun B.sum(): Int { val q = z; return 1 }
'''.replace('@Borrow fun B.sum(): Int { val q = z; return 1 }\n','')
class Gen:
    def __init__(s,seed): s.r=random.Random(seed)
    def fresh(s,p): s.c+=1; return f'{p}{s.c}'
    def function(s,k):
        r=s.r; s.c=0; s.depth=0; s.ints=['x','y']; s.vars=['h0','h1']; s.As=['a0','a1','b0.x','b0.y','b1.x']; s.Bs=['b0','b1']; s.bv=[]
        b=['var h0 = 1','var h1 = 2','val a0 = A(1, x)','val a1 = A(2, y)','var a2 = A(3, 5)','val b0 = B(A(4, x), A(5, y), 6, null)','val b1 = B(A(6, 1), A(7, 2), y, A(8, x))']
        s.As.append('a2')
        for _ in range(r.randint(0,2)):
            q=r.random()
            if q<.4: v=s.fresh('v'); b.append(f'@Borrow var {v} = {r.choice(s.As)}'); s.As.append(v); s.bv.append(v)
            elif q<.6: v=s.fresh('e'); b.append(f'@Exclusive val {v} = {r.choice(["b0.x","b0.y","b1.y","a0"])}'); s.As.append(v)
            elif q<.8: v=s.fresh('w'); b.append(f'@Borrow val {v} = if (x > y) {r.choice(s.As)} else {r.choice(s.As)}'); s.As.append(v)
            else: v=s.fresh('u'); b.append(f'@Borrow val {v} = {r.choice(["b0","b1"])}'); s.Bs.append(v)
        for _ in range(r.randint(0,1)): b+=s.stmt()
        for _ in range(r.randint(1,2)): b+=s.par()
        for _ in range(r.randint(0,1)): b+=s.stmt()
        live='a0.look(), a1.look(), b0.lookB()' 
        return [f'fun w{k}(x: Int, y: Int): Int {{']+['    '+l for l in b]+[f'    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))','}']
    def split(s):
        """Half of the time each side gets its own things, with a chance to touch a foreign one."""
        r=s.r; pool=['a0','a1','a2','b0','b1','h0','h1']; r.shuffle(pool); cut=r.randint(2,5); return set(pool[:cut]),set(pool[cut:])
    def par(s):
        r=s.r; s.depth+=1
        try:
            old=(s.As,s.Bs,s.vars); sides=s.split(); hs=[]
            for side in sides:
                if r.random()<.93:
                    root=lambda v: v.split('.')[0]
                    s.As=[v for v in old[0] if root(v) in side or v[0] in 'vew' and r.random()<.25]
                    s.Bs=[v for v in old[1] if root(v) in side or v[0]=='u' and r.random()<.25]; s.vars=[v for v in old[2] if v in side]
                n=r.randint(1,2); keep=(list(s.ints),list(s.As),list(s.Bs),list(s.vars)); body=[]
                for _ in range(n): body+=s.par() if s.depth<2 and r.random()<.12 else s.stmt()
                res=s.int_(); s.ints,s.As,s.Bs,s.vars=keep; hs.append((body,res)); s.As,s.Bs,s.vars=old
            if r.random()<.5: return [f'parallel({{ {"; ".join(hs[0][0])} }}, {{ {"; ".join(hs[1][0])} }})']
            p,q,v=s.fresh('p'),s.fresh('q'),s.fresh('i'); out=[f'val {v} = parallel({{ {"; ".join(hs[0][0]+[hs[0][1]])} }}, {{ {"; ".join(hs[1][0]+[hs[1][1]])} }}) {{ {p}, {q} -> comb({p}, {q}, {r.randint(0,9)}) }}']
            s.ints.append(v); return out
        finally: s.depth-=1
    def int_(s):
        r=s.r; o=[str(r.randint(-9,30))]+s.ints+s.vars*2
        for a in s.As: o+=[f'{a}.n',f'{a}.id',f'{a}.look()']
        for b in s.Bs: o+=[f'{b}.k',f'{b}.x.n',f'{b}.x.id',f'{b}.y.n',f'{b}.lookB()',f'(if ({b}.z == null) 3 else 4)',f'({b}.z?.n ?: 5)']
        if r.random()<.25: return f'comb({s.int1(o)}, {s.int1(o)}, {r.randint(0,9)})'
        if r.random()<.08: return f'ap({s.int1(o)}) {{ it % 50 + {s.int1(o)} % 50 }}'
        return r.choice(o)
    def int1(s,o): return s.r.choice(o)
    def stmt(s):
        r=s.r; o=[]; e=s.int_()
        for v in s.vars: o+=[f'{v} = lim({e})']*2
        for a in s.As:
            o+=[f'{a}.n = lim({e})',f'{a}.chg({e})']
            for c in s.As:
                if c!=a: o.append(f'two(@Exclusive {a}, @Borrow {c})')
        for b in s.Bs: o+=[f'{b}.k = lim({e})',f'{b}.chgB({e})',f'{b}.part({e})',f'{b}.y = A(9, lim({e}))',f'{b}.z = null',f'{b}.z = A(10, lim({e}))']
        for v in s.bv: o+=[f'{v} = {a}' for a in s.As if a!=v]
        if 'a2' in s.As: o+=[f'a2 = A(11, lim({e}))',f'keep(a2)'+f'; a2 = A(12, 1)']
        k=r.random()
        if k<.2 or not o: v=s.fresh('i'); s.ints.append(v); return [f'val {v} = {e}']
        x=r.choice(o)
        if k<.35: return [f'if ({s.int_()} > {s.int_()}) {{ {x} }}']
        if k<.45: return [f'repeat(2) {{ {x} }}']
        if k<.55 and s.As: return [f'{r.choice(s.As)}.also {{ it.n = lim({e}) }}'] if r.random()<.5 else [f'{r.choice(s.As)}.let {{ q -> q.chg({e}) }}']
        return [x]
