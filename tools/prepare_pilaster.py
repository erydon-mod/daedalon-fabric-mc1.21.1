"""Transfer the engine contact verbatim; measure the seat against the real carvings."""
import argparse, hashlib, json
from pathlib import Path
import numpy as np
from shapely import constrained_delaunay_triangles, union_all
from shapely.affinity import rotate, scale, translate
from shapely.geometry import Point, Polygon
from shapely.geometry.polygon import orient
from measure_capital_shaft_fit import ASSETS, STYLES, load_source

OUT = ASSETS / "geometry/capital_pilaster.json"
BODY_FOOT = 1 / 64
COLLAR = ((0, None, 0), (1/32, 1/2, .5), (1/16, 1/2, 1),
          (3/32, 63/128, 1), (2/16, 15/32, 1))


def collar_ring(foot, radius, blend):
    if radius is None:
        return foot
    normalized = foot - [.5, 1]
    round_ring = normalized * (radius / np.linalg.norm(normalized, axis=1))[:, None] + [.5, 1]
    return (foot + blend * (round_ring - foot)).round(12)

def generate(path):
    raw = path.read_bytes()
    north = json.loads(raw)["north"]
    a = np.asarray(north, dtype=float)
    if a.ndim != 2 or a.shape[1] != 2 or len(a) < 4 or not np.isfinite(a).all():
        raise ValueError("Expected ordered north (x,z) pairs")
    foot = Polygon(north)  # implicit last-to-first straight rear
    if (north[0] != [1,1] or north[-1] != [0,1] or not foot.is_valid
            or foot.area <= 0 or foot.exterior.is_ccw
            or not np.allclose(foot.bounds, (0,.5,1,1), atol=1e-7, rtol=0)
            or foot.boundary.distance(Point(.5,.5)) > 1e-7):
        raise ValueError("Not the specified finished north seam")
    heights = [level for level, _, _ in COLLAR]
    rings = [collar_ring(a, radius, blend).tolist() for _, radius, blend in COLLAR]
    rows, masks = [], []
    def pt(p,y):
        return [p[0],y,p[1]]
    for lower, upper, y0, y1 in zip(rings, rings[1:], heights, heights[1:]):
        for i, p in enumerate(lower):
            j = (i + 1) % len(lower)
            # Clockwise in XZ, including the straight rear against the wall.
            rows.extend([pt(p,y0)+pt(lower[j],y0)+pt(upper[j],y1),
                         pt(p,y0)+pt(upper[j],y1)+pt(upper[i],y1)])
        middle = Polygon((np.array(lower) + np.array(upper)) * .5)
        masks.append("".join("1" if middle.covers(Point((x+.5)/32,(z+.5)/32)) else "0"
                             for z in range(32) for x in range(32)))
    floor = constrained_delaunay_triangles(foot).geoms
    if not union_all(list(floor)).equals(foot) or abs(sum(t.area for t in floor)-foot.area)>1e-10:
        raise ValueError("Invalid neck underside")
    bottoms = []
    for t in floor:
        v = list(orient(t,sign=1).exterior.coords)[:-1]  # CCW in XZ points down
        i = v.index(min(v))
        bottoms.append(sum((pt(p,0) for p in v[i:]+v[:i]), []))
    rows.extend(sorted(bottoms))
    # Measure the real lower carving separately from its placed height. The
    # retained foot must cover the narrower moulding at every relative turn.
    local = translate(Polygon(rings[-1]),yoff=-.5)
    target = union_all([rotate(local,i,origin=(.5,.5)) for i in range(0,360,45)]).buffer(.00002)
    fits = {}
    for style in STYLES:
        source,_ = load_source(style)
        section,_ = source.section(1, BODY_FOOT)
        for step in range(100,251):
            f = float(np.float32(step/100))
            if scale(section, xfact=f, yfact=f, origin=(.5,.5)).covers(target):
                fits[style] = step/100
                break
        else:
            raise ValueError("No seated fit: "+style)
    return json.dumps(dict(seam_sha256=hashlib.sha256(raw).hexdigest(), north=north,
                           body_foot=BODY_FOOT, heights=heights, triangles=rows,
                           masks=masks, fits=fits), separators=(",",":"))+"\n"

if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("seam",type=Path)
    ap.add_argument("--check",action="store_true")
    args = ap.parse_args()
    payload = generate(args.seam).encode("utf8")
    if args.check:
        if OUT.read_bytes() != payload:
            raise SystemExit("Stale pilaster resource")
    else:
        OUT.write_bytes(payload)
