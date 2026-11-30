#!/usr/bin/env python3
"""Uso: python3 tools/pictograms.py [--preview arquivo.png]"""
import json
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "data-src" / "pictogramas.json"

TORSO, NECK, UPPER, FORE, THIGH, SHIN = 27, 10, 14, 13, 17, 17
FLOOR = 90


def pt(origin, ang, length):
    r = math.radians(ang)
    return (origin[0] + math.cos(r) * length, origin[1] + math.sin(r) * length)


def pose(torso=-90, neck=None, a=(90, 90), b=None, la=(90, 90), lb=None, hip=(0, 0)):
    b = b or a
    lb = lb or la
    neck = torso if neck is None else neck
    sh = pt(hip, torso, TORSO)
    head = pt(sh, neck, NECK)
    ea = pt(sh, a[0], UPPER)
    ha = pt(ea, a[1], FORE)
    eb = pt(sh, b[0], UPPER)
    hb = pt(eb, b[1], FORE)
    ka = pt(hip, la[0], THIGH)
    fa = pt(ka, la[1], SHIN)
    kb = pt(hip, lb[0], THIGH)
    fb = pt(kb, lb[1], SHIN)
    return [head, sh, hip, ea, ha, eb, hb, ka, fa, kb, fb]


def ground(p, lift=0.0, include_head=True):
    idx = range(11) if include_head else range(1, 11)
    low = max(p[i][1] + (6.5 if i == 0 else 0) for i in idx)
    dy = FLOOR - low - lift
    return [(x, y + dy) for x, y in p]


def shift(p, dx=0, dy=0):
    return [(x + dx, y + dy) for x, y in p]


def finish(frames, props=()):
    if callable(props):
        props = props(frames)
    pts = [q for f in frames for q in f]
    xs = [x for x, _ in pts] + [x for pr in props for x in (pr[0], pr[2])]
    ys = [y for _, y in pts] + [y for pr in props for y in (pr[1], pr[3])]
    minx, maxx = min(xs) - 8, max(xs) + 8
    miny = min(ys) - 8
    w, h = maxx - minx, FLOOR - miny
    s = min(1.0, 92 / w, 84 / h)
    cx = (minx + maxx) / 2

    def tf(x, y):
        return (round(50 + (x - cx) * s, 1), round(FLOOR - (FLOOR - y) * s, 1))

    return {
        "frames": [[tf(x, y) for x, y in f] for f in frames],
        "props": [[*tf(p[0], p[1]), *tf(p[2], p[3])] for p in props],
        "scale": round(s, 3),
    }


BAR_Y = 20


def hang(p):
    hy = min(p[4][1], p[6][1])
    hx = (p[4][0] + p[6][0]) / 2
    return [(x - hx, y - hy + BAR_Y) for x, y in p]


def box(x1, x2, top):
    return [(x1, top, x2, top), (x1, top, x1, FLOOR), (x2, top, x2, FLOOR)]


def wall(x, top=FLOOR - 70):
    return [(x, top, x, FLOOR)]


STAND = dict(torso=-90, a=(95, 88), b=(85, 92), la=(92, 90), lb=(88, 90))
ARMS_UP = dict(a=(-100, -95), b=(-80, -85))


def stand(**kw):
    d = dict(STAND)
    d.update(kw)
    return ground(pose(**d))


def high_plank(**kw):
    d = dict(torso=-6, neck=-4, a=(88, 90), b=(92, 90), la=(174, 176), lb=(176, 178))
    d.update(kw)
    return ground(pose(**d))


def low_plank(**kw):
    d = dict(torso=-2, neck=0, a=(150, 60), b=(155, 65), la=(178, 179), lb=(179, 180))
    d.update(kw)
    return ground(pose(**d))


def forearm_plank(**kw):
    d = dict(torso=-8, neck=-6, a=(95, 0), b=(98, 2), la=(176, 177), lb=(177, 178))
    d.update(kw)
    return ground(pose(**d))


def squat(**kw):
    d = dict(torso=-58, neck=-70, a=(-5, -5), b=(0, 0), la=(5, 105), lb=(10, 108))
    d.update(kw)
    return ground(pose(**d))


def supine(**kw):
    d = dict(torso=0, neck=0, a=(180, 180), b=(178, 178), la=(180, 180), lb=(182, 182))
    d.update(kw)
    return ground(pose(**d))


def quadruped(**kw):
    d = dict(torso=-3, neck=-15, a=(90, 90), b=(92, 92), la=(92, 180), lb=(90, 178))
    d.update(kw)
    return ground(pose(**d))


def lunge(**kw):
    d = dict(torso=-90, a=(92, 90), b=(88, 90), la=(10, 95), lb=(115, 175))
    d.update(kw)
    return ground(pose(**d))


def bridge(**kw):
    d = dict(torso=160, neck=175, a=(165, 175), b=(168, 178), la=(-25, 95), lb=(-28, 92))
    d.update(kw)
    return ground(pose(**d))


def front_stand(**kw):
    d = dict(torso=-90, a=(100, 95), b=(80, 85), la=(95, 90), lb=(85, 90))
    d.update(kw)
    return ground(pose(**d))


P = {}

P["x_burpee"] = finish([high_plank(), ground(pose(torso=-90, a=(-130, -115), b=(-50, -65), la=(95, 92), lb=(88, 85)), lift=8)])
P["x_burpee_sem_salto"] = finish([stand(), high_plank()])
P["x_polichinelo"] = finish([front_stand(a=(95, 92), b=(85, 88), la=(92, 90), lb=(88, 90)),
                             front_stand(a=(-150, -110), b=(-30, -70), la=(115, 110), lb=(65, 70))])
P["x_corrida_estacionaria"] = finish([stand(a=(60, -40), b=(120, 60), la=(40, 120), lb=(95, 100)),
                                      stand(a=(120, 60), b=(60, -40), la=(95, 100), lb=(40, 120))])
P["x_skipping_alto"] = finish([ground(pose(torso=-92, a=(50, -60), b=(120, 70), la=(-5, 90), lb=(92, 90)), lift=3),
                               ground(pose(torso=-92, a=(120, 70), b=(50, -60), la=(92, 90), lb=(-5, 90)), lift=3)])
P["x_anfersen"] = finish([stand(a=(70, -30), b=(115, 60), la=(110, -60), lb=(90, 90)),
                          stand(a=(115, 60), b=(70, -30), la=(90, 90), lb=(110, -60))])
P["x_seal_jack"] = finish([front_stand(a=(180, 180), b=(0, 0), la=(92, 90), lb=(88, 90)),
                           front_stand(a=(10, 0), b=(170, 180), la=(110, 105), lb=(70, 75))])
P["x_prancha_toque_ombro"] = finish([high_plank(), high_plank(a=(88, 90), b=(160, -60))])
P["x_prancha_elevacao_perna"] = finish([forearm_plank(), forearm_plank(la=(176, 177), lb=(195, 195))])
P["x_prancha_dinamica"] = finish([forearm_plank(), high_plank()])
P["x_prancha_lateral_rotacao"] = finish([
    ground(pose(torso=-30, neck=-35, a=(95, 90), b=(-120, -120), la=(150, 150), lb=(152, 152))),
    ground(pose(torso=-30, neck=-10, a=(95, 90), b=(80, 160), la=(150, 150), lb=(152, 152)))])
P["x_hollow_hold"] = finish([supine(torso=-12, neck=-14, a=(-165, -170), b=(-163, -168), la=(198, 194), lb=(200, 196)),
                             supine(torso=-20, neck=-24, a=(-155, -160), b=(-153, -158), la=(206, 202), lb=(208, 204))])
fp = [stand(torso=-75, neck=-75, a=(-5, -5), b=(-2, -2), la=(105, 105), lb=(103, 103)),
      stand(torso=-62, neck=-60, a=(-55, 50), b=(-52, 52), la=(108, 108), lb=(106, 106))]
P["x_flexao_parede"] = finish([fp[0], shift(fp[1], fp[0][4][0] - fp[1][4][0], 0)], props=lambda f: wall(f[0][4][0] + 1))
P["x_flexao_joelhos"] = finish([high_plank(torso=-22, neck=-18, la=(160, 210), lb=(162, 212)),
                                low_plank(torso=-8, neck=-6, la=(168, 200), lb=(170, 202))])
P["x_flexao_arqueiro"] = finish([high_plank(a=(70, 70), b=(110, 110)), low_plank(a=(130, 30), b=(170, 175))])
P["x_flexao_pike"] = finish([ground(pose(torso=50, neck=70, a=(75, 80), b=(77, 82), la=(130, 132), lb=(132, 134))),
                             ground(pose(torso=38, neck=75, a=(150, 40), b=(152, 42), la=(128, 130), lb=(130, 132)))])
P["x_flexao_hindu"] = finish([ground(pose(torso=50, neck=70, a=(75, 80), b=(77, 82), la=(130, 132), lb=(132, 134))),
                              ground(pose(torso=-35, neck=-60, a=(95, 92), b=(97, 94), la=(178, 180), lb=(180, 182)))])
bul = [ground(pose(torso=-88, a=(92, 90), b=(88, 90), la=(85, 90), lb=(125, 195))),
       ground(pose(torso=-80, a=(92, 90), b=(88, 90), la=(15, 95), lb=(130, 182)))]
bul[1] = shift(bul[1], bul[0][8][0] - bul[1][8][0], 0)
P["x_agachamento_bulgaro"] = finish(bul, props=lambda f: box(f[0][10][0] - 12, f[0][10][0] + 4, max(f[0][10][1], f[1][10][1]) + 2))
P["x_agachamento_sumo"] = finish([front_stand(a=(120, 60), b=(60, 120), la=(110, 95), lb=(70, 85)),
                                  front_stand(a=(120, 60), b=(60, 120), la=(165, 95), lb=(15, 85))])
cp = [ground(pose(torso=-90, a=(-5, -5), b=(0, 0), la=(0, 90), lb=(2, 92))),
      ground(pose(torso=-90, a=(80, 20), b=(85, 25), la=(0, 90), lb=(2, 92)))]
P["x_cadeira_parede"] = finish(cp, props=lambda f: wall(f[0][2][0] - 4))
P["x_afundo_lateral"] = finish([front_stand(a=(120, 60), b=(60, 120), la=(110, 95), lb=(70, 85)),
                                front_stand(torso=-80, a=(120, 60), b=(60, 120), la=(140, 95), lb=(40, 50))])
P["x_afundo_cruzado"] = finish([front_stand(), front_stand(a=(120, 60), b=(60, 120), la=(80, 95), lb=(115, 150))])
P["x_cossack_squat"] = finish([front_stand(a=(120, 60), b=(60, 120), la=(120, 85), lb=(60, 95)),
                               front_stand(torso=-75, a=(30, 30), b=(20, 20), la=(160, 70), lb=(30, 35))])
pis = [ground(pose(torso=-88, a=(-10, -5), b=(-5, 0), la=(88, 90), lb=(60, 80))),
       ground(pose(torso=-60, a=(-5, -5), b=(0, 0), la=(5, 105), lb=(-5, -2)))]
pis[1] = shift(pis[1], pis[0][8][0] - pis[1][8][0], 0)
P["x_pistol_assistido"] = finish(pis, props=lambda f: wall(max(f[0][4][0], f[1][4][0]) + 2))
STEP = 16
su = [ground(pose(torso=-90, a=(92, 90), b=(88, 90), la=(45, 100), lb=(90, 90))),
      ground(pose(torso=-92, a=(80, 60), b=(100, 120), la=(90, 90), lb=(-10, 90)), lift=STEP)]
su[1] = shift(su[1], su[0][8][0] - su[1][8][0], 0)
P["x_step_up_cadeira"] = finish(su, props=lambda f: box(f[0][8][0] - 10, f[0][8][0] + 12, FLOOR - STEP))
P["x_elevacao_pelvica_marchando"] = finish([bridge(), bridge(lb=(-60, 20))])
P["x_hidrante"] = finish([quadruped(), quadruped(lb=(160, 175))])
STEP2 = 8
pu = [ground(pose(torso=-90, a=(-20, 60), b=(-15, 60), la=(90, 92), lb=(110, 80)), lift=STEP2),
      ground(pose(torso=-90, a=(-20, 60), b=(-15, 60), la=(90, 92), lb=(110, 80)), lift=STEP2 + 5)]
P["x_panturrilha_unilateral"] = finish(pu, props=lambda f: box(f[0][8][0] - 6, f[0][8][0] + 10, FLOOR - STEP2) + wall(f[0][4][0] + 3))
P["x_bear_crawl"] = finish([quadruped(torso=-5, la=(60, 160), lb=(95, 150), a=(80, 85), b=(100, 95)),
                            quadruped(torso=-5, la=(95, 150), lb=(60, 160), a=(100, 95), b=(80, 85))])
P["x_caranguejo"] = finish([ground(pose(torso=-170, neck=-150, a=(100, 95), b=(110, 100), la=(-30, 95), lb=(-25, 90))),
                            ground(pose(torso=-165, neck=-150, a=(110, 100), b=(100, 95), la=(-25, 90), lb=(-40, 100)))])
bar = lambda f: [(-22, BAR_Y, 22, BAR_Y)]
P["x_negativa_barra"] = finish([hang(pose(torso=-90, neck=-90, a=(-150, -40), b=(-30, -140), la=(95, 100), lb=(85, 95))),
                                hang(pose(torso=-90, a=(-100, -95), b=(-80, -85), la=(95, 100), lb=(85, 95)))], props=bar)
P["x_dead_hang"] = finish([hang(pose(torso=-90, a=(-100, -95), b=(-80, -85), la=(95, 100), lb=(85, 95))),
                           hang(pose(torso=-92, a=(-102, -96), b=(-82, -86), la=(100, 110), lb=(80, 70)))], props=bar)
P["x_l_sit"] = finish([ground(pose(torso=-90, a=(95, 92), b=(97, 94), la=(-20, 80), lb=(-18, 82))),
                       ground(pose(torso=-92, a=(95, 92), b=(97, 94), la=(0, 0), lb=(2, 2)))])
rt = [ground(pose(torso=-120, neck=-110, a=(-5, 0), b=(-2, 2), la=(65, 65), lb=(63, 63))),
      ground(pose(torso=-100, neck=-95, a=(150, -20), b=(152, -18), la=(78, 78), lb=(76, 76)))]
rt[1] = shift(rt[1], rt[0][8][0] - rt[1][8][0], 0)
P["x_remada_toalha"] = finish(rt, props=lambda f: wall(max(f[0][4][0], f[1][4][0]) + 2))
P["x_sprawl"] = finish([stand(a=(30, -30), b=(35, -25)), low_plank(torso=0, la=(182, 182), lb=(183, 183))])
P["x_squat_thrust"] = finish([squat(a=(80, 90), b=(85, 92), torso=-40), high_plank()])
P["x_shadow_boxing"] = finish([stand(torso=-85, a=(150, -60), b=(120, -80), la=(70, 95), lb=(115, 95)),
                               stand(torso=-80, a=(-10, -5), b=(130, -80), la=(70, 95), lb=(115, 95))])
P["x_escalador_cruzado"] = finish([high_plank(), high_plank(la=(176, 178), lb=(110, 170))])
P["x_rotacao_toracica"] = finish([quadruped(b=(150, -20)), quadruped(neck=-60, b=(-110, -60))])
P["x_mobilidade_90_90"] = finish([ground(pose(torso=-90, a=(70, 80), b=(110, 100), la=(0, 90), lb=(170, 90))),
                                  ground(pose(torso=-50, neck=-40, a=(20, 60), b=(30, 70), la=(0, 90), lb=(170, 90)))])
P["x_alongamento_cobra"] = finish([ground(pose(torso=0, neck=0, a=(160, 20), b=(162, 22), la=(180, 180), lb=(181, 181))),
                                   ground(pose(torso=-35, neck=-55, a=(95, 90), b=(97, 92), la=(180, 180), lb=(181, 181)))])
P["x_pombo"] = finish([ground(pose(torso=-90, neck=-90, a=(95, 90), b=(97, 92), la=(5, 170), lb=(175, 178))),
                       ground(pose(torso=-15, neck=-5, a=(10, 0), b=(12, 2), la=(5, 170), lb=(175, 178)))])


def main():
    OUT.write_text(json.dumps(P, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    print(f"{len(P)} pictogramas -> {OUT.relative_to(ROOT)}")
    if "--preview" in sys.argv:
        preview(sys.argv[sys.argv.index("--preview") + 1] if len(sys.argv) > sys.argv.index("--preview") + 1 else "preview.png")


BONES = [(0, 1, 0), (1, 2, 0), (1, 3, 1), (3, 4, 1), (1, 5, 2), (5, 6, 2), (2, 7, 1), (7, 8, 1), (2, 9, 2), (9, 10, 2)]


def preview(path):
    from PIL import Image, ImageDraw
    cell = 150
    ids = list(P)
    cols = 6
    rows = math.ceil(len(ids) / cols)
    img = Image.new("RGB", (cols * cell * 2, rows * (cell + 16)), (22, 24, 29))
    d = ImageDraw.Draw(img)
    k = cell / 100
    for n, ex in enumerate(ids):
        ox, oy = (n % cols) * cell * 2, (n // cols) * (cell + 16)
        d.text((ox + 4, oy + 2), ex[2:], fill=(200, 200, 200))
        for fi, fr in enumerate(P[ex]["frames"]):
            bx = ox + fi * cell
            d.line([(bx + 6, oy + 16 + FLOOR * k), (bx + cell - 6, oy + 16 + FLOOR * k)], fill=(70, 75, 85), width=2)
            for pr in P[ex]["props"]:
                d.line([(bx + pr[0] * k, oy + 16 + pr[1] * k), (bx + pr[2] * k, oy + 16 + pr[3] * k)], fill=(120, 125, 140), width=4)
            for a, b, layer in sorted(BONES, key=lambda t: -t[2]):
                col = (255, 107, 44) if layer != 2 else (150, 70, 35)
                if a == 0:
                    continue
                pa, pb = fr[a], fr[b]
                d.line([(bx + pa[0] * k, oy + 16 + pa[1] * k), (bx + pb[0] * k, oy + 16 + pb[1] * k)], fill=col, width=7)
            hx, hy = fr[0]
            r = 6.5 * k * P[ex]["scale"]
            d.ellipse([bx + hx * k - r, oy + 16 + hy * k - r, bx + hx * k + r, oy + 16 + hy * k + r], fill=(255, 107, 44))
    img.save(path)
    print("preview:", path)


if __name__ == "__main__":
    main()
