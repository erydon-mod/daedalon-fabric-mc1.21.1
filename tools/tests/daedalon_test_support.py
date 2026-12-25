from __future__ import annotations

import hashlib
import importlib.util
import json
import math
import struct
from collections import Counter
from pathlib import Path


REPO_ROOT = Path(__file__).resolve().parents[2]
RESOURCES = REPO_ROOT / "src/main/resources"
DAEDALON_ASSETS = RESOURCES / "assets/daedalon"
DAEDALON_DATA = RESOURCES / "data/daedalon"
MESH_ROOT = DAEDALON_ASSETS / "models/mesh"
JAVA_ROOT = REPO_ROOT / "src/main/java/com/oliver/daedalon"

GENERATOR_PATH = REPO_ROOT / "tools/generate_daedalon_assets.py"
SPEC = importlib.util.spec_from_file_location(
    "generate_daedalon_assets", GENERATOR_PATH
)
if SPEC is None or SPEC.loader is None:
    raise RuntimeError(f"Could not load {GENERATOR_PATH}")
GENERATOR = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(GENERATOR)


AUTHORED_UV_STATUE_FAMILIES = frozenset(
    {
        "aphrodite",
        "apollo",
        "ares",
        "artemis",
        "athena",
        "demeter",
        "dionysus",
        "helios",
        "hephaestus",
        "hera",
        "heracles",
        "hestia",
        "lion_couchant",
        "orpheus",
        "perseus",
        "phaeton",
        "poseidon",
        "theseus",
        "zeus",
    }
)


MESH_EXPECTATIONS = {
    "spartan": {
        "definition": "statue_spartan_promachos.json",
        "obj": "spartan_siplified.obj",
        "mtl": "spartan_siplified.mtl",
        "display": "statue_spartan_promachos_display.json",
        "vertices": 5173,
        "uvs": 40815,
        "normals": 13605,
        "faces": 13605,
        "face_sizes": {3},
        "face_index_styles": {"v/vt/vn"},
        "obj_sha256": "e2f4a7486a8a9f438cd3607b172ed27afd7bf1c54c50efd054f4ae935cd189d9",
        "mtl_sha256": "63927167d1de1932c470adef139a23ef333afafcb0b188aef5052f76b4d0eeec",
    },
    "zeus": {
        "definition": "zeus_statue.json",
        "obj": "zeus.obj",
        "mtl": None,
        "display": "zeus_statue_display.json",
        "vertices": 7300,
        "uvs": 8040,
        "normals": 0,
        "faces": 14601,
        "face_sizes": {3},
        "face_index_styles": {"v/vt"},
        "bounds": (
            (-0.373892, -0.950682, -0.280535),
            (0.371331, 0.948878, 0.280345),
        ),
        "obj_sha256": "65c89a0567c73d38641965b9b1b17bf1f5387ed27e9f1f2e9dfa0bfed1571064",
        "mtl_sha256": None,
    },
    "amphora": {
        "definition": "urn_amphora.json",
        "obj": "urn_amphora.obj",
        "mtl": "urn_amphora.mtl",
        "display": "urn_amphora_display.json",
        "vertices": 1598,
        "uvs": 0,
        "normals": 1598,
        "faces": 3200,
        "face_sizes": {3},
        "face_index_styles": {"v//vn"},
        "bounds": (
            (-0.366493, -0.951788, -0.367204),
            (0.365157, 0.95099, 0.364192),
        ),
        "obj_sha256": "bcddf999f98c153eb62592ea27dff23391f34244e5d3cc417d225b41dca8819a",
        "mtl_sha256": "bbaff126401a4c2f7497d513fedc67f945f37656d150536a869de512351b0378",
    },
    "konche": {
        "definition": "urn_konche.json",
        "obj": "urn_konche.obj",
        "mtl": "urn_konche.mtl",
        "display": "urn_konche_display.json",
        "vertices": 1602,
        "uvs": 0,
        "normals": 1602,
        "faces": 3200,
        "face_sizes": {3},
        "face_index_styles": {"v//vn"},
        "bounds": (
            (-0.945006, -0.949646, -0.949212),
            (0.951881, 0.948897, 0.948956),
        ),
        "obj_sha256": "7b8188c31c160981f251898e43e56a22a5747191ecbe714b429517e99e298de7",
        "mtl_sha256": "db660e6f5bf889e06e344feb23b97debbf55d63e42090fa4f93d712fa84c3b45",
    },
    "diota": {
        "definition": "urn_diota.json",
        "obj": "urn_diota.obj",
        "mtl": "urn_diota.mtl",
        "display": "urn_diota_display.json",
        "vertices": 2994,
        "uvs": 0,
        "normals": 12160,
        "faces": 5948,
        "face_sizes": {3},
        "face_index_styles": {"v//vn"},
        "bounds": ((-0.291116902, 0.0, -0.273990069),
                   (0.291116902, 1.0, 0.273990069)),
        "obj_sha256": "9420e4067593175b80c761e9aeb03a46a4648b8d17481e2ce6a615d9bb15722e",
        "mtl_sha256": "75618096def99806b8165aae7e6f39c75f8842caa39857b55a950476abfa9799",
    },
    "kylix": {
        "definition": "urn_kylix.json",
        "obj": "urn_kylix.obj",
        "mtl": "urn_kylix.mtl",
        "display": "urn_kylix_display.json",
        "vertices": 1600,
        "uvs": 0,
        "normals": 1600,
        "faces": 3200,
        "face_sizes": {3},
        "face_index_styles": {"v//vn"},
        "bounds": (
            (-0.949432, -0.632105, -0.954777),
            (0.946683, 0.630614, 0.951435),
        ),
        "obj_sha256": "27c94f8102022124bd629847f286973f4c43565494b38b914287b18625c4ec92",
        "mtl_sha256": "ced0dc2953fe351dd6b23baade320441cb68983a54b51417174385ecfc92899d",
    },
    "kalyx": {
        "definition": "urn_kalyx.json",
        "obj": "urn_kalyx.obj",
        "mtl": "urn_kalyx.mtl",
        "display": "urn_kalyx_display.json",
        "vertices": 1602,
        "uvs": 0,
        "normals": 1602,
        "faces": 3200,
        "face_sizes": {3},
        "face_index_styles": {"v//vn"},
        "bounds": (
            (-0.698057, -0.951528, -0.697721),
            (0.6968, 0.948126, 0.697794),
        ),
        "obj_sha256": "4de2bcf636bb142dd03907085b7558cc8f50811553170af1b477fab2148dff1f",
        "mtl_sha256": "ced0dc2953fe351dd6b23baade320441cb68983a54b51417174385ecfc92899d",
    },
    "lekythos": {
        "definition": "urn_lekythos.json",
        "obj": "urn_lekythos.obj",
        "mtl": "urn_lekythos.mtl",
        "display": "urn_lekythos_display.json",
        "vertices": 1600,
        "uvs": 0,
        "normals": 1600,
        "faces": 3200,
        "face_sizes": {3},
        "face_index_styles": {"v//vn"},
        "bounds": (
            (-0.317141, -0.952276, -0.277491),
            (0.316886, 0.951266, 0.276082),
        ),
        "obj_sha256": "f2144cd41250da57f76fab036b2219de30c79b45ff2f2454c4db9cbaa2a2dab9",
        "mtl_sha256": "bbaff126401a4c2f7497d513fedc67f945f37656d150536a869de512351b0378",
    },
    "pelike": {
        "definition": "urn_pelike.json",
        "obj": "urn_pelike.obj",
        "mtl": "urn_pelike.mtl",
        "display": "urn_pelike_display.json",
        "vertices": 1598,
        "uvs": 0,
        "normals": 1598,
        "faces": 3200,
        "face_sizes": {3},
        "face_index_styles": {"v//vn"},
        "bounds": (
            (-0.778876, -0.952037, -0.777004),
            (0.775397, 0.951986, 0.776125),
        ),
        "obj_sha256": "db65061de3ae1729c2b308197bcd2894f93fe3c66f1af071ce7eee762b9d8743",
        "mtl_sha256": "bbaff126401a4c2f7497d513fedc67f945f37656d150536a869de512351b0378",
    },
    "pithos": {
        "definition": "urn_pithos.json",
        "obj": "urn_pithos.obj",
        "mtl": "urn_pithos.mtl",
        "display": "urn_pithos_display.json",
        "vertices": 1602,
        "uvs": 0,
        "normals": 1602,
        "faces": 3200,
        "face_sizes": {3},
        "face_index_styles": {"v//vn"},
        "bounds": (
            (-0.664531, -0.95139, -0.663976),
            (0.664995, 0.951042, 0.661661),
        ),
        "obj_sha256": "6cbd8067609ae1a7ed93498d810e7072aa647db46638028e0f4eed427a98e627",
        "mtl_sha256": "bbaff126401a4c2f7497d513fedc67f945f37656d150536a869de512351b0378",
    },
    "rhabdos": {
        "definition": "urn_rhabdos.json",
        "obj": "urn_rhabdos.obj",
        "mtl": "urn_rhabdos.mtl",
        "display": "urn_rhabdos_display.json",
        "vertices": 1556,
        "uvs": 0,
        "normals": 1556,
        "faces": 3200,
        "face_sizes": {3},
        "face_index_styles": {"v//vn"},
        "bounds": (
            (-0.564418, -0.950307, -0.563154),
            (0.561274, 0.950447, 0.563732),
        ),
        "obj_sha256": "f8261a5e36cded729609b3fa500c995e9f1d5f35a1983e4c4e9b89beb95797bc",
        "mtl_sha256": "bbaff126401a4c2f7497d513fedc67f945f37656d150536a869de512351b0378",
    },
    "salpinx": {
        "definition": "urn_salpinx.json",
        "obj": "urn_salpinx.obj",
        "mtl": "urn_salpinx.mtl",
        "display": "urn_salpinx_display.json",
        "vertices": 1602,
        "uvs": 0,
        "normals": 1602,
        "faces": 3200,
        "face_sizes": {3},
        "face_index_styles": {"v//vn"},
        "bounds": (
            (-0.74165, -0.95116, -0.742804),
            (0.741099, 0.951052, 0.747363),
        ),
        "obj_sha256": "ed83f60d7b1a8c99fd3de3e4f1f6e2f66fcb77a531f5fb80bd27d19d0845d559",
        "mtl_sha256": "bbaff126401a4c2f7497d513fedc67f945f37656d150536a869de512351b0378",
    },
    "stamnos": {
        "definition": "urn_stamnos.json",
        "obj": "urn_stamnos.obj",
        "mtl": "urn_stamnos.mtl",
        "display": "urn_stamnos_display.json",
        "vertices": 1598,
        "uvs": 0,
        "normals": 1598,
        "faces": 3200,
        "face_sizes": {3},
        "face_index_styles": {"v//vn"},
        "bounds": (
            (-0.952926, -0.765532, -0.829152),
            (0.949709, 0.764707, 0.831972),
        ),
        "obj_sha256": "59653359311e684c11c378defedcf9194e240e7cbb0f896202b83c56822c6d80",
        "mtl_sha256": "bbaff126401a4c2f7497d513fedc67f945f37656d150536a869de512351b0378",
    },
}

CLASSICAL_STATUE_MESHES = {
    "aphrodite": {
        "vertices": 7679,
        "uvs": 8095,
        "faces": 15362,
        "bounds": ((-0.272519, -0.950613, -0.27307), (0.270632, 0.949454, 0.270004)),
        "obj_sha256": "3a464219fa5d2b5972df0d4f5d40c54e9c938c9cb52e6cd07f0b6f9feb794b2f",
    },
    "apollo": {
        "vertices": 7712,
        "uvs": 8702,
        "faces": 15496,
        "bounds": ((-0.321803, -0.950264, -0.264836), (0.319405, 0.944923, 0.2613)),
        "obj_sha256": "c3bd3c0ef29c25a5870f898fbf5351bc4c35d3a75006c44ca009b25e8d4e97e2",
    },
    "ares": {
        "vertices": 7573,
        "uvs": 8436,
        "faces": 15194,
        "bounds": ((-0.351857, -0.950359, -0.320849), (0.34903, 0.948805, 0.318852)),
        "obj_sha256": "e6bb7f514f35e4a3085868dbbb6ae8b56399b188943514567beb2834f6b2b1fa",
    },
    "artemis": {
        "vertices": 7850,
        "uvs": 8922,
        "faces": 15764,
        "bounds": ((-0.363721, -0.950585, -0.309868), (0.371154, 0.946258, 0.306799)),
        "obj_sha256": "77e02ff29ee593853c6c66587692fc3304b1d4448c830e74101bec4f18f88e84",
    },
    "athena": {
        "vertices": 7478,
        "uvs": 8220,
        "faces": 14987,
        "bounds": ((-0.303702, -0.950659, -0.275005), (0.303663, 0.948371, 0.274812)),
        "obj_sha256": "d8604dc7237b5ae50c86b903c73e65d7508d12d680e7bd49c2a512e14b3eecb3",
    },
    "demeter": {
        "vertices": 7125,
        "uvs": 8060,
        "faces": 14322,
        "bounds": ((-0.302686, -0.950655, -0.30065), (0.300406, 0.938781, 0.300169)),
        "obj_sha256": "d4e025c1c380e7e45e7f43e03a22ffec75411b73ace20fb3e58342d2a7256dda",
    },
    "dionysus": {
        "vertices": 7101,
        "uvs": 8330,
        "faces": 14346,
        "bounds": ((-0.341604, -0.950216, -0.314931), (0.337469, 0.94937, 0.314225)),
        "obj_sha256": "5e23445fca7cf66ecc4e090a45cf171686a001d34bfe5af23ed55edb24ac8825",
    },
    "helios": {
        "vertices": 7959,
        "uvs": 8917,
        "faces": 15974,
        "bounds": ((-0.403177, -0.95067, -0.325507), (0.401184, 0.948828, 0.320855)),
        "obj_sha256": "bdfcfab9b25a10da36be6208e4a3f8f7715b5dcac9eb8e17455b0ff61a08d000",
    },
    "hera": {
        "vertices": 7742,
        "uvs": 8626,
        "faces": 15556,
        "bounds": ((-0.312313, -0.950644, -0.257301), (0.311414, 0.948554, 0.253257)),
        "obj_sha256": "2062e2c46bd205460a6b7508de418c93797fcd5b09d57d57d48850e34acdbcf0",
    },
    "phaeton": {
        "vertices": 8980,
        "uvs": 10188,
        "faces": 18019,
        "bounds": ((-0.360537, -0.95069, -0.378815), (0.358184, 0.948414, 0.375674)),
        "obj_sha256": "503f782384e579171344298c6e60d820ef0c9c633453556ee09808547c4eb73f",
    },
    "poseidon": {
        "vertices": 7860,
        "uvs": 8405,
        "faces": 15724,
        "bounds": ((-0.329095, -0.950656, -0.327778), (0.326036, 0.948942, 0.327283)),
        "obj_sha256": "4480a09093eedacb1db8d058b89daa4675779012867dd2d8f796abcc0e3a5361",
    },
    "bellerophon": {
        "vertices": 8306,
        "faces": 16664,
        "bounds": ((-0.652495, -0.950701, -0.567467), (0.651989, 0.948718, 0.567187)),
        "obj_sha256": "e1e3f7b4bccf18b988f2373d51b7186360fdb3024af2e829229a2471a678aa02",
    },
    "heracles": {
        "vertices": 7673,
        "uvs": 8400,
        "faces": 15362,
        "bounds": ((-0.482484, -0.950014, -0.336283), (0.478052, 0.948783, 0.333309)),
        "obj_sha256": "06d91d387367586c02c46a424c5f5afb92176083d5a38f6b7f299c8feab27436",
    },
    "orpheus": {
        "vertices": 7797,
        "uvs": 8723,
        "faces": 15654,
        "bounds": ((-0.332329, -0.950271, -0.279354), (0.333052, 0.949338, 0.27867)),
        "obj_sha256": "08f84e990bb343dc3ac4ff8e3f35e3e0a5771334d1f2b957f687ec5623f2823d",
    },
    "perseus": {
        "vertices": 7999,
        "uvs": 8709,
        "faces": 16006,
        "bounds": ((-0.606804, -0.950597, -0.304916), (0.602681, 0.948725, 0.3046)),
        "obj_sha256": "9f1053c4eecda2d2133728c25b65e08d5c9a0118cdc60a46c1e6bc667ebf24a1",
    },
    "theseus": {
        "vertices": 7168,
        "uvs": 7930,
        "faces": 14347,
        "bounds": ((-0.5429, -0.950655, -0.434966), (0.540717, 0.949612, 0.432257)),
        "obj_sha256": "f89d1bb990c41c0a4cecfcb88e1cf844ad6f76c56aec92ad4570578574242a6f",
    },
    "lion_couchant": {
        "vertices": 7125,
        "uvs": 7756,
        "faces": 14258,
        "bounds": ((-0.349328, -0.592257, -0.950861), (0.344386, 0.590737, 0.949143)),
        "obj_sha256": "f906dc612fef7ae056d3a3a6604e3369320ec8ecc31460c36ce78e6e1dd89a92",
    },
    "lion_statant": {
        "vertices": 7774,
        "faces": 15556,
        "bounds": ((-0.443836, -0.948623, -0.608577), (0.444001, 0.94977, 0.604723)),
        "obj_sha256": "840ffa27010fa40d727ddc0010fd366d5e90754d53063625487f89e130694a25",
    },
}

for _family, _mesh in CLASSICAL_STATUE_MESHES.items():
    _mtl = "theseus.mtl" if _family == "theseus" else None
    MESH_EXPECTATIONS[_family] = {
        "definition": f"{_family}_statue.json",
        "obj": f"{_family}.obj",
        "mtl": _mtl,
        "display": "zeus_statue_display.json",
        "vertices": _mesh["vertices"],
        "uvs": _mesh.get("uvs", 0),
        "normals": 0,
        "faces": _mesh["faces"],
        "face_sizes": {3},
        "face_index_styles": (
            {"v/vt"} if _family in AUTHORED_UV_STATUE_FAMILIES else {"v"}
        ),
        "bounds": _mesh["bounds"],
        "obj_sha256": _mesh["obj_sha256"],
        "mtl_sha256": (
            "13d13a0c2e863bd88ffb5225ecee4eee764de19c98ff11001d70fc7f5bd35ebc"
            if _mtl is not None
            else None
        ),
    }

MESH_EXPECTATIONS['horse_standing'] = {'definition': 'horse_standing_statue.json',
 'obj': 'horse_standing.obj',
 'mtl': None,
 'display': 'zeus_statue_display.json',
 'obj_sha256': '94ef8ea0acc70170181842b8e7c8559d27bfb165f31faf37a06d7499b88d6ebd',
 'mtl_sha256': None,
 'vertices': 1992,
 'uvs': 0,
 'normals': 0,
 'faces': 4000,
 'face_sizes': {3},
 'face_index_styles': {'v'},
 'bounds': ((-0.330547184, 0.0, -0.761184633), (0.428079516, 1.691175461, 0.695099652))}

MESH_EXPECTATIONS['horse_rearing'] = {'definition': 'horse_rearing_statue.json',
 'obj': 'horse_rearing.obj',
 'mtl': None,
 'display': 'zeus_statue_display.json',
 'obj_sha256': 'cbe26baa38ca8ae1e1cdbdff2a9c3a39dacd3a5c74cbf3921f6b105f4fdcfc4b',
 'mtl_sha256': None,
 'vertices': 1724,
 'uvs': 0,
 'normals': 0,
 'faces': 3500,
 'face_sizes': {3},
 'face_index_styles': {'v'},
 'bounds': ((-0.2608938515, 0.0, -0.7592808008), (0.2284808606, 1.638213038, 0.7506331205))}

ARCHITECTURAL_MESHES = {
    "corbel_baroque": (2998, 2998, 6000, ((-0.603151, -0.951584, -0.415316), (0.602464, 0.949194, 0.413651)), "4abe249a782b62cf324edf4d4e048a70f50e8f71804eaddd576ce406d39907de"),
    "corbel_corinthian": (2927, 2927, 6000, ((-0.554186, -0.950371, -0.535875), (0.552583, 0.950332, 0.532099)), "215d986a2d1ee9eda1553a1800a5164d17eb9fe683371dd4594730757e2177ea"),
    "corbel_georgian": (3002, 2950, 6000, ((-0.419612, -0.952227, -0.278674), (0.418604, 0.950997, 0.277652)), "0d2462f882bf6955e202d9ebf50ad9c01cc9b292b82104cfac1ce4132dc894f0"),
    "corbel_ionic": (3002, 3002, 6000, ((-0.628039, -0.952134, -0.205662), (0.627682, 0.951118, 0.204273)), "77d3e65bfa8c9aa223e7988edb868e4de712cdb58c6fc42011b7c800f33a8bc5"),
    "corbel_renaissance": (3000, 3000, 6000, ((-0.721641, -0.951219, -0.360548), (0.720121, 0.950909, 0.343673)), "f9b2126ee3f46f94b02504cb4737c363cc9194c7474ef9ea230f87956f4d34f1"),
    "capital_byzantine": (6738, 6737, 17999, ((-0.844934, -0.949771, -0.844628), (0.844163, 0.946852, 0.844323)), "a0e565b4a6d0f71b3798b63eb0842a8597f0021df26b25767ccfcea267c7e943"),
    "capital_corinthian": (4981, 4981, 12000, ((-0.824838, -0.936864, -0.824684), (0.826304, 0.950031, 0.824666)), "a654a67e3589a393afd67f67bd4a4f7a0d8a67fc6fb493595d2f075382759386"),
    "capital_gothic": (2897, 2897, 5999, ((-0.868816, -0.944658, -0.867839), (0.868321, 0.947437, 0.867734)), "0d19a83fe836db5993efe5ee4c903ad0a1e4d7c181fa1680a5a232339f971f9f"),
    "capital_greek_ionic": (2954, 2954, 5999, ((-0.949489, -0.551712, -0.680649), (0.953366, 0.549951, 0.679622)), "aeb6a3385165b57adacc2de6a494746e6b51ac7e2aaa332e8bde0d532ccdf9a7"),
    "capital_roman_composite": (5216, 5216, 11999, ((-0.79035, -0.939774, -0.791866), (0.789086, 0.946814, 0.791622)), "39e7b39528fdd3d2373ce7bf4006d212fd2bd6ee51316fbe534419e540a4716f"),
    "capital_tuscan": (3002, 3002, 6000, ((-0.944664, -0.763193, -0.95193), (0.943608, 0.765774, 0.950844)), "29e9ace4c2b6391a32350d638710c63baee33187426138d5cf8868d0ccdb0fa0"),
}

for _stem, (_vertices, _normals, _faces, _bounds, _obj_sha256) in ARCHITECTURAL_MESHES.items():
    MESH_EXPECTATIONS[_stem] = {
        "definition": f"{_stem}.json",
        "obj": f"{_stem}.obj",
        "mtl": f"{_stem}.mtl",
        "display": "corbel_display.json" if _stem.startswith("corbel_") else "capital_display.json",
        "vertices": _vertices,
        "uvs": 0,
        "normals": _normals,
        "faces": _faces,
        "face_sizes": {3},
        "face_index_styles": {"v//vn"},
        "bounds": _bounds,
        "obj_sha256": _obj_sha256,
        "mtl_sha256": "bbaff126401a4c2f7497d513fedc67f945f37656d150536a869de512351b0378",
    }

BUST_MESHES = {
    "aphrodite": (3002, 6000, ((-0.842693, -0.950727, -0.515089), (0.841291, 0.949721, 0.513471)), "1e7fe0f624aa3c6899611c941f5594d803076d7275042c5d368e296bb8d0cd29"),
    "apollo": (2975, 6000, ((-0.821714, -0.95096, -0.489048), (0.829553, 0.952449, 0.476336)), "2a34f269622f259b3492a2be089a54338ae704904abbb2cc3caf6ca0d0af64e7"),
    "ares": (2993, 5999, ((-0.822448, -0.952453, -0.474176), (0.820868, 0.950176, 0.476073)), "6e36a1a6086e7795bc1928be2a967826a227e788e53803419ccee688edcb75d7"),
    "artemis": (3002, 6000, ((-0.884952, -0.95506, -0.554321), (0.882504, 0.951411, 0.55011)), "0dd97fde0d76e09cd5d2f78ae7532b6e730fc1fa1b18388335f5ac546fb4a115"),
    "athena": (2998, 6000, ((-0.814771, -0.952555, -0.52884), (0.813391, 0.951131, 0.521861)), "7d0c52ade1219c93c2d907c41cccccaf2b8fb4891cce6583fd7fb2ecbbd86767"),
    "demeter": (2933, 6000, ((-0.847711, -0.952149, -0.453596), (0.84948, 0.952731, 0.454698)), "59e3f35e518c392a0ba791c8313e63bb747355e8e5a125012cc396e490dff826"),
    "dionysus": (2747, 5999, ((-0.741655, -0.95053, -0.504331), (0.743257, 0.949631, 0.490514)), "c011890a5d09dec6cd097fa4f07d5f346ad8248b683fe5dd16e3bb129ae36bbc"),
    "hephaestus": (2996, 6000, ((-0.753923, -0.951627, -0.48797), (0.752224, 0.950533, 0.490868)), "a6bec87214262238b69cf17cdba981eb9e2555a6c4c0ddfeab96ddd638935fa1"),
    "hera": (2999, 5999, ((-0.736055, -0.952899, -0.416772), (0.732933, 0.952342, 0.416016)), "ab81048c96367f5c3e18a1fd267f7934d05d20bc91a1e419d8a4a0219f4d24cf"),
    "hermes": (2994, 6000, ((-0.85351, -0.95184, -0.53253), (0.850535, 0.95153, 0.529926)), "1b7ebf5011e169c3973d32ba4a00bbbe76a91e4dbe4269ad76ef99422e6d2c42"),
    "poseidon": (3001, 5999, ((-0.954798, -0.834358, -0.515363), (0.954915, 0.842417, 0.518941)), "f279c7e4b138706b361b184408a7baf7cac3446c38adf5a9b5f2ae3b70fe14b9"),
    "zeus": (2917, 6000, ((-0.846728, -0.953391, -0.505578), (0.844175, 0.953051, 0.501167)), "83f3c3b5cf6f2ab248277477523f9f964fce70b51cd38363af7f0c890899e508"),
}

for _subject, (_vertices, _faces, _bounds, _obj_sha256) in BUST_MESHES.items():
    _stem = f"bust_{_subject}"
    MESH_EXPECTATIONS[_stem] = {
        "definition": f"{_stem}.json",
        "obj": f"{_stem}.obj",
        "mtl": f"{_stem}.mtl",
        "display": "bust_display.json",
        "vertices": _vertices,
        "uvs": 0,
        "normals": _vertices,
        "faces": _faces,
        "face_sizes": {3},
        "face_index_styles": {"v//vn"},
        "bounds": _bounds,
        "obj_sha256": _obj_sha256,
        "mtl_sha256": "bbaff126401a4c2f7497d513fedc67f945f37656d150536a869de512351b0378",
    }

# Supplemental intake: preserve the historical statue and bust batch locks above.
# Geometry-stream digests deliberately ignore UV indices so a safe authored UV
# result cannot silently change positions, normals, face order or references.
OLYMPIAN_COMPLETION_MESHES = {
    "hermes": {
        "vertices": 7330, "uvs": 0, "normals": 16507, "faces": 14748,
        "bounds": ((-0.369004, -0.950626, -0.317037), (0.363107, 0.948008, 0.319572)),
        "obj_sha256": "e1f86dff34997f29f3cbc90e54c9c5931877835d07b6577a428ceaff13650dd1",
        "position_stream_sha256": "dbd67973eede1ee662df2f061f98a78602f56f2852e31b83d69fe54cd85f6ebe",
        "normal_stream_sha256": "e72ca6bf724c9719af7b94fc6054ae65378cab024c7f56294bf79f02d214b1c7",
        "face_position_normal_stream_sha256": "40a60f9ef5991730e098f4c103caa3d15559865986c1ef5cadfc5c32278cdd92",
    },
    "hephaestus": {
        "vertices": 7645, "uvs": 8683, "normals": 16422, "faces": 15350,
        "bounds": ((-0.361118, -0.950441, -0.357865), (0.36315, 0.947902, 0.358974)),
        "obj_sha256": "8e62ea0222b9cf74645648cc8fc873ad6da8e72d3974e79fc1bd386aba619d71",
        "position_stream_sha256": "8ca3c947f0e6fc4dd993e101692d0053d5a4911dbaf8f2428e5c77493b42d545",
        "normal_stream_sha256": "7c093ace3f56a9bc64d838448053e1e02f48f01a2f8e29eac17557476a67d5c2",
        "face_position_normal_stream_sha256": "268c260bce0c29e161534bd17d522d3ba22d72446c416e951bbb013b1e120973",
    },
    "hestia": {
        "vertices": 7531, "uvs": 8401, "normals": 15945, "faces": 15094,
        "bounds": ((-0.334397, -0.950695, -0.3426), (0.335257, 0.947966, 0.344096)),
        "obj_sha256": "ec43452c1f05dbb9144a9d6554a43a71a1377e692bef0535baf4dade4298ac43",
        "position_stream_sha256": "0c3c2158df4aefb6e88fc37a2e7d17eb6c8b5c8cb4cdae960a1aa199ffd12274",
        "normal_stream_sha256": "5eaf49e09ad42aadb71d7810da68559527391a333d3ed2bd86cb3620a6aadbb1",
        "face_position_normal_stream_sha256": "2ac5d6cf2a9e6a4ee96491c627f3a79018b4a09b8418f83ea87fb8bda520cc81",
    },
    "bust_hestia": {
        "vertices": 8137, "uvs": 0, "normals": 8137, "faces": 16274,
        "bounds": ((-0.953054, -0.91879, -0.592399), (0.950516, 0.914841, 0.591126)),
        "obj_sha256": "2bca499b4e20a66452c5577d5c8c5d6c5832d3c9d196f9b3b714c116706051bb",
        "position_stream_sha256": "2093cdea41317988f97f34eb0ef52c08def9a1694efba00a1522e39287b315a6",
        "normal_stream_sha256": "8f9b4dcd359c668c35eb48a5f12e58a4c0207a5b8f30f8ccb2d50b5b1029a5d0",
        "face_position_normal_stream_sha256": "c7e9363bf9b19a2a25916fdfdb7c59db6783da32b67221059f17fda21dfedece",
    },
}

for _stem, _mesh in OLYMPIAN_COMPLETION_MESHES.items():
    MESH_EXPECTATIONS[_stem] = {
        **_mesh,
        "definition": f"{_stem}.json" if _stem.startswith("bust_") else f"{_stem}_statue.json",
        "obj": f"{_stem}.obj",
        "mtl": None,
        "display": ("bust_hestia_display.json" if _stem == "bust_hestia"
                    else "bust_display.json" if _stem.startswith("bust_")
                    else "statue_north_display.json" if _stem in {"hermes", "hephaestus", "hestia"}
                    else "zeus_statue_display.json"),
        "face_sizes": {3},
        "face_index_styles": {"v/vt/vn"} if _mesh["uvs"] else {"v//vn"},
        "mtl_sha256": None,
    }

DECOR_MESHES = {
    "finial_balanos": (4021, 19240, 8044, ((-0.247434869, 0.0, -0.247486025), (0.247434869, 1.0, 0.247486025)), "4dd62f48fc7a614e7d6c6bacac3a8d72df20b97f19530e1d08f9cf5ac094b326", "finial_display.json"),
    "finial_kynara": (6140, 24096, 12132, ((-0.260832429, 0.0, -0.290019393), (0.260832429, 1.0, 0.290019393)), "2df5eba5e08beaa855dd29ca623b5a5d82b85746815c764f381a9d505aa9a593", "finial_display.json"),
    "finial_phlox": (4970, 19992, 9928, ((-0.267598301, 0.0, -0.265762806), (0.267598301, 1.0, 0.265762806)), "b1e298f4bb31cb89212ec8d5902ba5ac57375f43d9f8077e314fe92b81daca5b", "finial_display.json"),
    "finial_sphaira": (2930, 11696, 5848, ((-0.330731243, 0.0, -0.331425816), (0.330731243, 1.0, 0.331425816)), "bf763cac032e0c8df8939838d964ccff084405ca83ac3fa5b06ff7b9b2f08e5b", "finial_display.json"),
    "finial_strobilos": (5398, 20584, 9944, ((-0.255406976, 0.0, -0.256798178), (0.255406976, 1.0, 0.256798178)), "b21a61b0080a466a50964df2d5486564349ad17ff0ae37a62bcc957b748e9c09", "finial_display.json"),
    "basin_louterion": (3002, 3002, 6000, ((-0.95149, -0.91206, -0.949226), (0.950185, 0.911247, 0.950938)), "5aeb049ff2827a053cb4e9491da60d5c6d7b60e496d609a5eab64f626a37d0d9", "decor_display.json"),
    "fountain_krene": (2993, 2993, 5999, ((-0.503117, -0.951196, -0.372632), (0.503461, 0.950475, 0.372531)), "746624bd8a541b56d0594b1dbce883d0bc5a89f8d2d372a60ee8d798b0bc2016", "krene_display.json"),
    "fountain_pege": (2707, 2707, 6000, ((-0.95222, -0.92886, -0.949882), (0.95496, 0.930623, 0.946094)), "c77bd3bb0fd4ae31e02dee40ba61386224209a4f1e013b69a8aa893ea6bdc1b1", "decor_display.json"),
    "monument_obeliskos": (3002, 2992, 6000, ((-0.241004, -0.951161, -0.241016), (0.240043, 0.95025, 0.240015)), "1c28aefbd5f9aea30981c6ed185baf50d572f85c8e42ba4c749754c711f18da2", "monument_display.json"),
}

FINIAL_RELIEF_UVS = {"finial_kynara": 6058, "finial_strobilos": 7450}
for _stem, (_vertices, _normals, _faces, _bounds, _obj_sha256, _display) in DECOR_MESHES.items():
    MESH_EXPECTATIONS[_stem] = {
        "definition": f"{_stem}.json",
        "obj": f"{_stem}.obj",
        "mtl": f"{_stem}.mtl",
        "display": _display,
        "vertices": _vertices,
        "uvs": FINIAL_RELIEF_UVS.get(_stem, 0),
        "normals": _normals,
        "faces": _faces,
        "face_sizes": {3},
        "face_index_styles": {"v//vn", "v/vt/vn"} if _stem in FINIAL_RELIEF_UVS else {"v//vn"},
        "bounds": _bounds,
        "obj_sha256": _obj_sha256,
        "mtl_sha256": "bbaff126401a4c2f7497d513fedc67f945f37656d150536a869de512351b0378",
    }

MESH_EXPECTATIONS["fountain_gothic_basin"] = {
    "definition": "fountain_gothic_basin.json",
    "obj": "fountain_gothic_basin.obj",
    "mtl": "fountain_gothic_basin.mtl",
    "display": "fountain_basin_display.json",
    "vertices": 7741,
    "uvs": 0,
    "normals": 15996,
    "faces": 15478,
    "face_sizes": {3},
    "face_index_styles": {"v//vn"},
    "bounds": (
        (-0.951454, -0.253745, -0.95256),
        (0.951396, 0.252452, 0.951481),
    ),
    "obj_sha256": "2a1db6419e34f01e67d1d888b51737873c9809b2ab16d18e157d6ed91cbdb538",
    "mtl_sha256": "ffa501e8db667fc486f2641f788f4c7bc96af4b565484aee6bf908f475e2a894",
}

MESH_EXPECTATIONS["fountain_gothic_bowl"] = {
    "definition": "fountain_gothic_bowl.json",
    "obj": "fountain_gothic_bowl.obj",
    "mtl": "fountain_gothic_bowl.mtl",
    "display": "fountain_bowl_display.json",
    "vertices": 7769,
    "uvs": 0,
    "normals": 15465,
    "faces": 15544,
    "face_sizes": {3},
    "face_index_styles": {"v//vn"},
    "bounds": (
        (-0.951358, -0.838856, -0.914638),
        (0.951068, 0.837209, 0.913117),
    ),
    "obj_sha256": "15c2b0875f90d8a7d036b1b9c4eba67f7f41c93e46f0de17d1bcd99c615a70e1",
    "mtl_sha256": "ffa501e8db667fc486f2641f788f4c7bc96af4b565484aee6bf908f475e2a894",
}

MESH_EXPECTATIONS["fountain_georgian_basin"] = {
    "definition": "fountain_georgian_basin.json",
    "obj": "fountain_georgian_basin.obj",
    "mtl": "fountain_georgian_basin.mtl",
    "display": "fountain_basin_display.json",
    "vertices": 7801,
    "uvs": 0,
    "normals": 18437,
    "faces": 15646,
    "face_sizes": {3},
    "face_index_styles": {"v//vn"},
    "bounds": (
        (-0.952662, -0.202356, -0.951337),
        (0.95055, 0.201956, 0.951408),
    ),
    "obj_sha256": "7274ec15a6fff258f98a234e718b297911e24b8869886a0f6e1d49519cbb2680",
    "mtl_sha256": "ffa501e8db667fc486f2641f788f4c7bc96af4b565484aee6bf908f475e2a894",
}

MESH_EXPECTATIONS["fountain_georgian_bowl"] = {
    "definition": "fountain_georgian_bowl.json",
    "obj": "fountain_georgian_bowl.obj",
    "mtl": "fountain_georgian_bowl.mtl",
    "display": "fountain_bowl_display.json",
    "vertices": 7772,
    "uvs": 0,
    "normals": 15540,
    "faces": 15547,
    "face_sizes": {3},
    "face_index_styles": {"v//vn"},
    "bounds": (
        (-0.952811, -0.553131, -0.950689),
        (0.951579, 0.532418, 0.951586),
    ),
    "obj_sha256": "eddccd1cf5a00459b3b4d7a02a4da80516bca2e2a56545de4913ae7dd55d45d7",
    "mtl_sha256": "ffa501e8db667fc486f2641f788f4c7bc96af4b565484aee6bf908f475e2a894",
}

MESH_EXPECTATIONS["fountain_greek_basin"] = {
    "definition": "fountain_greek_basin.json",
    "obj": "fountain_greek_basin.obj",
    "mtl": "fountain_greek_basin.mtl",
    "display": "fountain_basin_display.json",
    "vertices": 7679,
    "uvs": 0,
    "normals": 14789,
    "faces": 15354,
    "face_sizes": {3},
    "face_index_styles": {"v//vn"},
    "bounds": (
        (-0.951701, -0.192355, -0.952107),
        (0.951798, 0.188789, 0.949897),
    ),
    "obj_sha256": "5510fb52cc2d073f1c697daa5326f7b70ee2af9b404ab7dbbc5e23e5543e7ac0",
    "mtl_sha256": "ffa501e8db667fc486f2641f788f4c7bc96af4b565484aee6bf908f475e2a894",
}

MESH_EXPECTATIONS["fountain_greek_bowl"] = {
    "definition": "fountain_greek_bowl.json",
    "obj": "fountain_greek_bowl.obj",
    "mtl": "fountain_greek_bowl.mtl",
    "display": "fountain_bowl_display.json",
    "vertices": 7754,
    "uvs": 0,
    "normals": 15455,
    "faces": 15516,
    "face_sizes": {3},
    "face_index_styles": {"v//vn"},
    "bounds": (
        (-0.952245, -0.615403, -0.951704),
        (0.951155, 0.599959, 0.949265),
    ),
    "obj_sha256": "f91b66b74ebbf62968f245300139616f790d251a893fe0e5793705f70312e903",
    "mtl_sha256": "ffa501e8db667fc486f2641f788f4c7bc96af4b565484aee6bf908f475e2a894",
}

PLINTH_MESHES = {
    "plinth_astragalos": (3410, 13664, 5856, ((-0.301554322, 0.0, -0.301474929), (0.301554322, 1.0, 0.301474929)), '0a9e29e05d932bcc58937d701f422376a5a8e5c33807403e72ca6e716c5c0408'),
    "plinth_bathron": (1024, 4064, 2044, ((-0.405893654, 0.0, -0.406017125), (0.405893654, 1.0, 0.406017125)), 'f1d03fd8dd489da678b11c0c41ab5434fef862ea09c5c28453f38b38bb9899ae'),
    "plinth_kion": (2870, 11976, 5736, ((-0.499477178, 0.0, -0.5), (0.499477178, 1.0, 0.5)), '674f26a9cb06dd994f5654c9ed51f499f7d420ed517de23b6037e82e8488c225'),
    "plinth_stephanos": (7994, 47997, 15999, ((-0.415971518, 0.0, -0.415967375), (0.415971518, 1.0, 0.415967375)), 'c772ccba681b1e1b8d11dec46e78d2c972b978f77de2ff26bf58590795254995'),
    "plinth_triphyllon": (11802, 55600, 23472, ((-0.478551775, 0.0, -0.486964047), (0.478551775, 1.0, 0.486964047)), '07dd6c76a3a350a21071d934e8f48307574d9a9db781ce76239200f96c1d3eed'),
}

for _stem, (_vertices, _normals, _faces, _bounds, _obj_sha256) in PLINTH_MESHES.items():
    MESH_EXPECTATIONS[_stem] = {
        "definition": f"{_stem}.json",
        "obj": f"{_stem}.obj",
        "mtl": f"{_stem}.mtl",
        "display": "plinth_display.json",
        "vertices": _vertices,
        "uvs": 0,
        "normals": _normals,
        "faces": _faces,
        "face_sizes": {3},
        "face_index_styles": {"v//vn"},
        "bounds": _bounds,
        "obj_sha256": _obj_sha256,
        "mtl_sha256": "bbaff126401a4c2f7497d513fedc67f945f37656d150536a869de512351b0378",
    }

for _width, _half_depth, _normals, _obj_sha256 in (
    (2, 0.5334, 15700, "40d1da3bea3391f80ff771af9936b6ff68f02440dec4331ec0d0f48ca319ca74"),
    (3, 0.8001, 15700, "2e9e21227eb1d785d9ff499ae1cb368337fdec0da8a929cd3cba6e59aa5b8354"),
    (4, 1.0668, 15700, "1bd7c5cc4fc6822784341e63569bb8e54f6de3615486a4e5bc1a0f1edcc860fa"),
):
    _name = f"exedra_{_width}m"
    MESH_EXPECTATIONS[_name] = {
        "definition": f"{_name}.json",
        "obj": f"{_name}.obj",
        "mtl": f"{_name}.mtl",
        "display": "exedra_display.json",
        "vertices": 7423,
        "uvs": 0,
        "normals": _normals,
        "faces": 14842,
        "face_sizes": {3},
        "face_index_styles": {"v//vn"},
        "bounds": ((-_width / 2, 0.0, -_half_depth), (_width / 2, 1.0, _half_depth)),
        "obj_sha256": _obj_sha256,
        "mtl_sha256": "ffa501e8db667fc486f2641f788f4c7bc96af4b565484aee6bf908f475e2a894",
    }


MESH_EXPECTATIONS["exedra_item"] = {
    "definition": "exedra_item.json",
    "obj": "exedra_item.obj",
    "mtl": "exedra_item.mtl",
    "display": "exedra_display.json",
    "vertices": 1002,
    "uvs": 0,
    "normals": 1112,
    "faces": 2000,
    "face_sizes": {3},
    "face_index_styles": {"v//vn"},
    "bounds": ((-1.505635, -0.000999, -0.800718), (1.502796, 0.997362, 0.799699)),
    "obj_sha256": "ff0a4914294ca6fc7107c34d70241e82a7f5f4ca6c11d7ea95e5af30c4f37b95",
    "mtl_sha256": "ffa501e8db667fc486f2641f788f4c7bc96af4b565484aee6bf908f475e2a894",
}


MESH_EXPECTATIONS["hedra_2m"] = {'definition': 'hedra_2m.json', 'obj': 'hedra_2m.obj', 'mtl': 'hedra_2m.mtl', 'display': 'hedra_display.json', 'vertices': 6508, 'uvs': 0, 'normals': 6833, 'faces': 13012, 'face_sizes': {3}, 'face_index_styles': {'v//vn'}, 'bounds': ((-1.0, 0.0, -0.258529), (1.0, 0.6, 0.258529)), 'obj_sha256': 'a8bf7b0f9a284510f7f8533367798e4fb063a05802d70f6574c7b613ea7d10dd', 'mtl_sha256': 'ffa501e8db667fc486f2641f788f4c7bc96af4b565484aee6bf908f475e2a894'}
MESH_EXPECTATIONS["hedra_3m"] = {'definition': 'hedra_3m.json', 'obj': 'hedra_3m.obj', 'mtl': 'hedra_3m.mtl', 'display': 'hedra_display.json', 'vertices': 6508, 'uvs': 0, 'normals': 6832, 'faces': 13012, 'face_sizes': {3}, 'face_index_styles': {'v//vn'}, 'bounds': ((-1.5, 0.0, -0.258529), (1.5, 0.6, 0.258529)), 'obj_sha256': 'b3dd98fc47b5311ed932922e0d359441c05ab0bb4f7503206198e5d7a9bea8b3', 'mtl_sha256': 'ffa501e8db667fc486f2641f788f4c7bc96af4b565484aee6bf908f475e2a894'}
MESH_EXPECTATIONS["hedra_4m"] = {'definition': 'hedra_4m.json', 'obj': 'hedra_4m.obj', 'mtl': 'hedra_4m.mtl', 'display': 'hedra_display.json', 'vertices': 6508, 'uvs': 0, 'normals': 6832, 'faces': 13012, 'face_sizes': {3}, 'face_index_styles': {'v//vn'}, 'bounds': ((-2.0, 0.0, -0.258529), (2.0, 0.6, 0.258529)), 'obj_sha256': '9032b9283d023b61890a8ebc1d6309d7d5292cfeefacc2982e4bfd89a2c19ba7', 'mtl_sha256': 'ffa501e8db667fc486f2641f788f4c7bc96af4b565484aee6bf908f475e2a894'}
MESH_EXPECTATIONS["hedra_item"] = {'definition': 'hedra_item.json', 'obj': 'hedra_item.obj', 'mtl': 'hedra_item.mtl', 'display': 'hedra_display.json', 'vertices': 1002, 'uvs': 0, 'normals': 1063, 'faces': 2000, 'face_sizes': {3}, 'face_index_styles': {'v//vn'}, 'bounds': ((-1.500083, 0.001095, -0.258656), (1.500315, 0.599764, 0.258711)), 'obj_sha256': '3d6ce5b562a6a5d5bd0a52aa3623e3432e8690021948e8048f3cf3e9e1a612c9', 'mtl_sha256': 'ffa501e8db667fc486f2641f788f4c7bc96af4b565484aee6bf908f475e2a894'}

MESH_EXPECTATIONS["monopteros_4m"] = {'definition': 'monopteros_4m.json', 'obj': 'monopteros_4m.obj', 'mtl': 'monopteros_4m.mtl', 'display': 'monopteros_display.json', 'vertices': 7602, 'uvs': 0, 'normals': 20199, 'faces': 15204, 'face_sizes': {3}, 'face_index_styles': {'v//vn'}, 'bounds': ((-2.0, 0.0, -1.999553), (2.0, 3.0, 1.999553)), 'obj_sha256': 'a5cb26d0d7e860578fa4d9ebb676103b8dc152c637e726fd5d916870e7a46f75', 'mtl_sha256': 'ffa501e8db667fc486f2641f788f4c7bc96af4b565484aee6bf908f475e2a894'}
MESH_EXPECTATIONS["monopteros_6m"] = {'definition': 'monopteros_6m.json', 'obj': 'monopteros_6m.obj', 'mtl': 'monopteros_6m.mtl', 'display': 'monopteros_display.json', 'vertices': 7602, 'uvs': 0, 'normals': 20187, 'faces': 15204, 'face_sizes': {3}, 'face_index_styles': {'v//vn'}, 'bounds': ((-3.0, 0.0, -2.99933), (3.0, 4.0, 2.99933)), 'obj_sha256': '4c5ea04bea5e71078e527a52a08e5ea4f22875a0c5113ba4eba7823561ef86a4', 'mtl_sha256': 'ffa501e8db667fc486f2641f788f4c7bc96af4b565484aee6bf908f475e2a894'}
MESH_EXPECTATIONS["monopteros_8m"] = {'definition': 'monopteros_8m.json', 'obj': 'monopteros_8m.obj', 'mtl': 'monopteros_8m.mtl', 'display': 'monopteros_display.json', 'vertices': 7602, 'uvs': 0, 'normals': 20174, 'faces': 15204, 'face_sizes': {3}, 'face_index_styles': {'v//vn'}, 'bounds': ((-4.0, 0.0, -3.999106), (4.0, 5.0, 3.999106)), 'obj_sha256': 'cfa7131c5813a48e6b0eb50a9db8f53ea114401c687a7c976adc574c217758fe', 'mtl_sha256': 'ffa501e8db667fc486f2641f788f4c7bc96af4b565484aee6bf908f475e2a894'}

MESH_EXPECTATIONS['anthophoros_2m'] = {'definition': 'anthophoros_2m.json', 'obj': 'anthophoros_2m.obj', 'mtl': 'anthophoros_2m.mtl', 'display': 'anthophoros_display.json', 'vertices': 44991, 'uvs': 0, 'normals': 22290, 'faces': 14997, 'face_sizes': {3}, 'face_index_styles': {'v//vn'}, 'bounds': ((-1.0, 0.0, -0.594243), (1.0, 1.0, 0.594243)), 'obj_sha256': 'c73712cab451b094645becd17af07468b941c01e1035f24d7e29887b6ccd1f6a', 'mtl_sha256': 'ffa501e8db667fc486f2641f788f4c7bc96af4b565484aee6bf908f475e2a894'}
MESH_EXPECTATIONS['anthophoros_3m'] = {'definition': 'anthophoros_3m.json', 'obj': 'anthophoros_3m.obj', 'mtl': 'anthophoros_3m.mtl', 'display': 'anthophoros_display.json', 'vertices': 44994, 'uvs': 0, 'normals': 25291, 'faces': 14998, 'face_sizes': {3}, 'face_index_styles': {'v//vn'}, 'bounds': ((-1.5, 0.0, -0.594243), (1.5, 1.0, 0.594243)), 'obj_sha256': '9c9ae9ae075db638d860d19965152d8bef0cb5a27085086c416beddf8fcc795c', 'mtl_sha256': 'ffa501e8db667fc486f2641f788f4c7bc96af4b565484aee6bf908f475e2a894'}
MESH_EXPECTATIONS['anthophoros_4m'] = {'definition': 'anthophoros_4m.json', 'obj': 'anthophoros_4m.obj', 'mtl': 'anthophoros_4m.mtl', 'display': 'anthophoros_display.json', 'vertices': 44994, 'uvs': 0, 'normals': 19362, 'faces': 14998, 'face_sizes': {3}, 'face_index_styles': {'v//vn'}, 'bounds': ((-2.0, 0.0, -0.594243), (2.0, 1.0, 0.594243)), 'obj_sha256': '2679d4de3f05f09fa53c91028d3adaf37a6cd318ac9fd112cff50e898a4972f4', 'mtl_sha256': 'ffa501e8db667fc486f2641f788f4c7bc96af4b565484aee6bf908f475e2a894'}
MESH_EXPECTATIONS['anthophoros_item'] = {'definition': 'anthophoros_item.json', 'obj': 'anthophoros_item.obj', 'mtl': 'anthophoros_item.mtl', 'display': 'anthophoros_display.json', 'vertices': 5991, 'uvs': 0, 'normals': 4124, 'faces': 1997, 'face_sizes': {3}, 'face_index_styles': {'v//vn'}, 'bounds': ((-1.5, 0.0, -0.594243), (1.5, 1.0, 0.594243)), 'obj_sha256': '846dcac3f2e6333f4b77f3e0133acebc41dcfa3927dbbbd8209ab3d87260da96', 'mtl_sha256': 'ffa501e8db667fc486f2641f788f4c7bc96af4b565484aee6bf908f475e2a894'}


MESH_EXPECTATIONS["corinthian_frieze"] = {'vertices': 45895, 'uvs': 0, 'normals': 74406, 'faces': 127739, 'face_sizes': {3}, 'face_index_styles': {'v//vn'}, 'bounds': ((-1e-07, 0.0, -1e-07), (1.0, 1.0, 1.0)), 'definition': 'corinthian_frieze.json', 'obj': 'corinthian_frieze.obj', 'mtl': 'corinthian_frieze.mtl', 'display': 'corinthian_frieze_display.json', 'obj_sha256': '5f58fb7aa73bff5277154c699995214c4bf2da49cb81bc6a88fd4e278cb81800', 'mtl_sha256': '6440a6b04ede85ee1b6226258debb33ccec536d86aa2f3bcdbac1180a597ea2e'}
MESH_EXPECTATIONS["ionic_frieze"] = {'vertices': 36109, 'uvs': 0, 'normals': 50710, 'faces': 96331, 'face_sizes': {3}, 'face_index_styles': {'v//vn'}, 'bounds': ((0.0, 0.0, 0.0), (1.0, 1.0, 1.0)), 'definition': 'ionic_frieze.json', 'obj': 'ionic_frieze.obj', 'mtl': 'ionic_frieze.mtl', 'display': 'ionic_frieze_display.json', 'obj_sha256': '9b5a3f14127ce077e906a0dd5cf7486d17534d3e22d4a1ee5ac65eccb7f82e63', 'mtl_sha256': '6440a6b04ede85ee1b6226258debb33ccec536d86aa2f3bcdbac1180a597ea2e'}


MESH_EXPECTATIONS["gothic_frieze"] = {'vertices': 29483, 'uvs': 0, 'normals': 64297, 'faces': 83595, 'face_sizes': {3}, 'face_index_styles': {'v//vn'}, 'bounds': ((0.0, 0.0, 0.0), (1.0, 1.0, 1.0)), 'definition': 'gothic_frieze.json', 'obj': 'gothic_frieze.obj', 'mtl': 'gothic_frieze.mtl', 'display': 'gothic_frieze_display.json', 'obj_sha256': '3b392a6491d9856d952f86694eddf25db2974eab8ea6705599caffd0ba8478c8', 'mtl_sha256': '6440a6b04ede85ee1b6226258debb33ccec536d86aa2f3bcdbac1180a597ea2e'}

MESH_EXPECTATIONS["byzantine_frieze"] = {'vertices': 58678, 'uvs': 0, 'normals': 70317, 'faces': 174555, 'face_sizes': {3}, 'face_index_styles': {'v//vn'}, 'bounds': ((-1e-07, 0.0, -1e-07), (1.0, 1.0, 1.0)), 'definition': 'byzantine_frieze.json', 'obj': 'byzantine_frieze.obj', 'mtl': 'byzantine_frieze.mtl', 'display': 'byzantine_frieze_display.json', 'obj_sha256': 'ba23e075f6db3e17dcdd001959ea9c4d6d82b6f690a231a932e79e67862d1db8', 'mtl_sha256': '6440a6b04ede85ee1b6226258debb33ccec536d86aa2f3bcdbac1180a597ea2e'}

def load_json(path: Path) -> object:
    return json.loads(path.read_text(encoding="utf-8-sig"))


def sha256(path: Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


def png_dimensions(path: Path) -> tuple[int, int]:
    header = path.read_bytes()[:24]
    if len(header) != 24 or header[:8] != b"\x89PNG\r\n\x1a\n":
        raise AssertionError(f"Not a PNG: {path}")
    if header[12:16] != b"IHDR":
        raise AssertionError(f"PNG lacks an IHDR header: {path}")
    return struct.unpack(">II", header[16:24])


def all_block_ids() -> list[str]:
    return [
        block_id
        for family in GENERATOR.ALL_FAMILIES
        for block_id in GENERATOR.family_block_ids(family)
    ] + list(GENERATOR.ADDITIONAL_BLOCK_IDS)


def parse_obj(path: Path) -> dict[str, object]:
    positions = 0
    position_values: list[tuple[float, float, float]] = []
    texture_coordinates = 0
    normals = 0
    faces = 0
    face_sizes: set[int] = set()
    face_index_styles: set[str] = set()
    material_faces: Counter[str] = Counter()
    current_material = ""

    for raw_line in path.read_text(encoding="utf-8").splitlines():
        line = raw_line.strip()
        if line.startswith("v "):
            values = tuple(float(value) for value in line.split()[1:])
            if len(values) != 3 or not all(math.isfinite(value) for value in values):
                raise AssertionError(f"Invalid vertex in {path}: {line}")
            positions += 1
            position_values.append(values)
        elif line.startswith("vt "):
            values = tuple(float(value) for value in line.split()[1:])
            if len(values) != 2 or not all(math.isfinite(value) for value in values):
                raise AssertionError(f"Invalid texture coordinate in {path}: {line}")
            texture_coordinates += 1
        elif line.startswith("vn "):
            values = tuple(float(value) for value in line.split()[1:])
            if len(values) != 3 or not all(math.isfinite(value) for value in values):
                raise AssertionError(f"Invalid normal in {path}: {line}")
            normals += 1
        elif line.startswith("usemtl "):
            current_material = line.split(maxsplit=1)[1]
        elif line.startswith("f "):
            tokens = line.split()[1:]
            faces += 1
            face_sizes.add(len(tokens))
            material_faces[current_material] += 1
            for token in tokens:
                indices = token.split("/")
                if len(indices) > 3 or not indices[0]:
                    raise AssertionError(f"Invalid OBJ face index in {path}: {line}")
                if len(indices) == 1:
                    face_index_styles.add("v")
                elif len(indices) == 2 and indices[1]:
                    face_index_styles.add("v/vt")
                elif len(indices) == 3 and indices[1] and indices[2]:
                    face_index_styles.add("v/vt/vn")
                elif len(indices) == 3 and not indices[1] and indices[2]:
                    face_index_styles.add("v//vn")
                else:
                    raise AssertionError(
                        f"Incomplete OBJ face index in {path}: {line}"
                    )
                position_index = int(indices[0])
                if not 1 <= position_index <= positions:
                    raise AssertionError(f"Position index out of range in {path}: {line}")
                if len(indices) >= 2 and indices[1]:
                    texture_index = int(indices[1])
                    if not 1 <= texture_index <= texture_coordinates:
                        raise AssertionError(f"UV index out of range in {path}: {line}")
                if len(indices) == 3 and indices[2]:
                    normal_index = int(indices[2])
                    if not 1 <= normal_index <= normals:
                        raise AssertionError(
                            f"Normal index out of range in {path}: {line}"
                        )

    bounds = (
        tuple(min(values[index] for values in position_values) for index in range(3)),
        tuple(max(values[index] for values in position_values) for index in range(3)),
    )

    return {
        "vertices": positions,
        "uvs": texture_coordinates,
        "normals": normals,
        "faces": faces,
        "face_sizes": face_sizes,
        "face_index_styles": face_index_styles,
        "material_faces": material_faces,
        "bounds": bounds,
    }


def minimum_horizontal_mesh_clearance(
    path: Path,
    model_scale: float,
    surface_y: float,
    half_width: float,
    bevel: float,
) -> float:
    """Measure an octagonal surface against the first mesh wall around it."""
    vertices: list[tuple[float, float, float]] = []
    faces: list[tuple[int, int, int]] = []
    for line in path.read_text(encoding="utf-8").splitlines():
        if line.startswith("v "):
            _, x, y, z = line.split()[:4]
            vertices.append((float(x), float(y), float(z)))
        elif line.startswith("f "):
            indices = tuple(int(value.split("/")[0]) - 1 for value in line.split()[1:])
            if len(indices) != 3:
                raise AssertionError(f"Expected a triangulated OBJ: {path}")
            faces.append(indices)

    minimum = tuple(min(vertex[axis] for vertex in vertices) for axis in range(3))
    maximum = tuple(max(vertex[axis] for vertex in vertices) for axis in range(3))
    fit_scale = 1.0 / max(maximum[axis] - minimum[axis] for axis in range(3))
    center_x = (minimum[0] + maximum[0]) * 0.5
    center_z = (minimum[2] + maximum[2]) * 0.5
    placed = [
        (
            0.5 + (x - center_x) * fit_scale * model_scale,
            (y - minimum[1]) * fit_scale * model_scale,
            0.5 + (z - center_z) * fit_scale * model_scale,
        )
        for x, y, z in vertices
    ]

    sections: list[tuple[tuple[float, float], tuple[float, float]]] = []
    for face in faces:
        triangle = [placed[index] for index in face]
        cuts: list[tuple[float, float]] = []
        for start_index, end_index in ((0, 1), (1, 2), (2, 0)):
            start = triangle[start_index]
            end = triangle[end_index]
            start_delta = start[1] - surface_y
            end_delta = end[1] - surface_y
            if start_delta * end_delta < 0.0:
                fraction = (surface_y - start[1]) / (end[1] - start[1])
                cuts.append(
                    (
                        start[0] - 0.5 + fraction * (end[0] - start[0]),
                        start[2] - 0.5 + fraction * (end[2] - start[2]),
                    )
                )
        if len(cuts) == 2:
            sections.append((cuts[0], cuts[1]))

    def cross(left: tuple[float, float], right: tuple[float, float]) -> float:
        return left[0] * right[1] - left[1] * right[0]

    def inner_wall_radius(x: float, z: float) -> float:
        radius = math.hypot(x, z)
        direction = (x / radius, z / radius)
        intersections: list[float] = []
        for start, end in sections:
            edge = (end[0] - start[0], end[1] - start[1])
            denominator = cross(direction, edge)
            if abs(denominator) < 1.0e-8:
                continue
            distance = cross(start, edge) / denominator
            fraction = cross(start, direction) / denominator
            if distance >= 0.0 and -1.0e-6 <= fraction <= 1.0 + 1.0e-6:
                intersections.append(distance)
        if not intersections:
            raise AssertionError(f"No mesh wall found from ({x}, {z}) in {path}")
        return min(intersections)

    outline = (
        (-bevel, -half_width),
        (bevel, -half_width),
        (half_width, -bevel),
        (half_width, bevel),
        (bevel, half_width),
        (-bevel, half_width),
        (-half_width, bevel),
        (-half_width, -bevel),
    )
    clearances: list[float] = []
    for index, start in enumerate(outline):
        end = outline[(index + 1) % len(outline)]
        for step in range(33):
            fraction = step / 32.0
            x = start[0] + fraction * (end[0] - start[0])
            z = start[1] + fraction * (end[1] - start[1])
            clearances.append(inner_wall_radius(x, z) - math.hypot(x, z))
    return min(clearances)


def expected_material_texture_names(
    prefix: str = "", suffix: str = ""
) -> set[str]:
    names: set[str] = set()
    for material in GENERATOR.MATERIALS:
        stem = f"{prefix}{material}{suffix}"
        names.update(
            {
                f"{stem}.png",
                f"{stem}_aged.png",
                f"{stem}_aged_n.png",
                f"{stem}_s.png",
            }
        )
    return names

MESH_EXPECTATIONS["gothic_panel"] = {'vertices': 6985, 'uvs': 0, 'normals': 26644, 'faces': 15510, 'face_sizes': {3}, 'face_index_styles': {'v//vn'}, 'bounds': ((0.0, 0.0, 0.0), (1.0, 1.0, 0.0902173)), 'definition': 'gothic_panel.json', 'obj': 'gothic_panel.obj', 'mtl': 'gothic_panel.mtl', 'display': 'gothic_panel_display.json', 'obj_sha256': 'a4ffa391c5db984aa44c3f163c8fb25c3c423768b26f4ea55722cb8279c7b11a', 'mtl_sha256': '6440a6b04ede85ee1b6226258debb33ccec536d86aa2f3bcdbac1180a597ea2e'}

# Full approved lantern bodies: all three mounts share one OBJ per design.
# The fourth OBJ supplies both stock sizes of the reusable suspension.
MESH_EXPECTATIONS['lantern_georgian'] = {'vertices': 17390, 'uvs': 51, 'normals': 14023, 'faces': 34550, 'face_sizes': {3}, 'face_index_styles': {'v/vt/vn', 'v//vn'}, 'bounds': ((-0.321240813, 0.0, -0.278202713), (0.321240813, 1.0, 0.319776624)), 'definition': 'lantern_georgian.json', 'obj': 'lantern_georgian.obj', 'mtl': None, 'display': 'lantern_display.json', 'obj_sha256': 'c5545e6d86f1fa2f96ca30696d1b5040c7ba9b71e1259e6f427e78aec2f5fdef', 'mtl_sha256': None}
MESH_EXPECTATIONS['lantern_gothic'] = {'vertices': 57788, 'uvs': 65, 'normals': 62183, 'faces': 95998, 'face_sizes': {3}, 'face_index_styles': {'v/vt/vn', 'v//vn'}, 'bounds': ((-0.192500651, 0.0, -0.222045302), (0.192500651, 1.0, 0.32060051)), 'definition': 'lantern_gothic.json', 'obj': 'lantern_gothic.obj', 'mtl': None, 'display': 'lantern_display.json', 'obj_sha256': 'e127a7893d4823326107b20933c9f9ef2444332c89dc38823b87efefb5c61772', 'mtl_sha256': None}
MESH_EXPECTATIONS['lantern_byzantine'] = {'vertices': 49982, 'uvs': 49, 'normals': 54773, 'faces': 99604, 'face_sizes': {3}, 'face_index_styles': {'v/vt/vn', 'v//vn'}, 'bounds': ((-0.262054712, 0.0, -0.227206454), (0.262054712, 1.0, 0.386550039)), 'definition': 'lantern_byzantine.json', 'obj': 'lantern_byzantine.obj', 'mtl': None, 'display': 'lantern_display.json', 'obj_sha256': '906d79994e0fa2730aa4ef72ad864af08a6128dbddb6a6df246559f3364e1d4a', 'mtl_sha256': None}
MESH_EXPECTATIONS['lantern_suspension'] = {'vertices': 42943, 'uvs': 0, 'normals': 29211, 'faces': 86384, 'face_sizes': {3}, 'face_index_styles': {'v//vn'}, 'bounds': ((-0.070452154, -0.05152471, -0.070452154), (0.070452154, 1.014458418, 0.070452154)), 'definition': 'lantern_suspension.json', 'obj': 'lantern_suspension.obj', 'mtl': None, 'display': 'lantern_display.json', 'obj_sha256': 'e22306a47b622b51adc92aad6e77361c98c9fe400e6020bf96ccc1c2bbcf4006', 'mtl_sha256': None}

# Face-efficient coffered panels authored from Oliver's four approved references.
MESH_EXPECTATIONS['corinthian_panel'] = {'vertices': 4687, 'uvs': 0, 'normals': 8570, 'faces': 5996, 'face_sizes': {3}, 'face_index_styles': {'v//vn'}, 'bounds': ((0.0, 0.0, 0.0), (1.0, 1.0, 0.0874)), 'definition': 'corinthian_panel.json', 'obj': 'corinthian_panel.obj', 'mtl': 'corinthian_panel.mtl', 'display': 'gothic_panel_display.json', 'obj_sha256': 'fb57a7e8a0e725b1bacaa4fad290c2b0949e120c0bb8300a3fa8874e0b23c2d2', 'mtl_sha256': '6440a6b04ede85ee1b6226258debb33ccec536d86aa2f3bcdbac1180a597ea2e'}
MESH_EXPECTATIONS['byzantine_panel'] = {'vertices': 4019, 'uvs': 0, 'normals': 4834, 'faces': 6000, 'face_sizes': {3}, 'face_index_styles': {'v//vn'}, 'bounds': ((0.0, 0.0, 0.0), (1.0, 1.0, 0.075)), 'definition': 'byzantine_panel.json', 'obj': 'byzantine_panel.obj', 'mtl': 'byzantine_panel.mtl', 'display': 'gothic_panel_display.json', 'obj_sha256': 'acdf79a87b6ee73e64c504a9f32a1de4fff5ff3031d77bb26b174fb509299229', 'mtl_sha256': '6440a6b04ede85ee1b6226258debb33ccec536d86aa2f3bcdbac1180a597ea2e'}
MESH_EXPECTATIONS['georgian_panel'] = {'vertices': 4441, 'uvs': 0, 'normals': 17464, 'faces': 5984, 'face_sizes': {3}, 'face_index_styles': {'v//vn'}, 'bounds': ((0.0, 0.0, 0.0), (1.0, 1.0, 0.055)), 'definition': 'georgian_panel.json', 'obj': 'georgian_panel.obj', 'mtl': 'georgian_panel.mtl', 'display': 'gothic_panel_display.json', 'obj_sha256': '05e7e1095ffe1b528dd45bbc11994046de1bc188f963685061f065473f125184', 'mtl_sha256': '6440a6b04ede85ee1b6226258debb33ccec536d86aa2f3bcdbac1180a597ea2e'}
MESH_EXPECTATIONS['renaissance_panel'] = {'vertices': 3136, 'uvs': 0, 'normals': 10725, 'faces': 5988, 'face_sizes': {3}, 'face_index_styles': {'v//vn'}, 'bounds': ((0.0, 0.0049467, 0.0), (1.0, 0.9950533, 0.0885)), 'definition': 'renaissance_panel.json', 'obj': 'renaissance_panel.obj', 'mtl': 'renaissance_panel.mtl', 'display': 'gothic_panel_display.json', 'obj_sha256': 'cc011b9127b395e72aece117c5a5f97418f85182041605faf2d1ee7ced48404e', 'mtl_sha256': '6440a6b04ede85ee1b6226258debb33ccec536d86aa2f3bcdbac1180a597ea2e'}


# Final Glaux pilot outputs, independently parsed and checked against
# docs/evidence/glaux-source.json. All six share the authored whole-owl UV
# space and one display model; animation/LOD does not create material variants.
MESH_EXPECTATIONS["glaux_body_lower"] = {
    "definition": "glaux_body_lower.json",
    "obj": "glaux_body_lower.obj",
    "mtl": None,
    "display": "glaux_display.json",
    "vertices": 32813,
    "uvs": 32813,
    "normals": 32813,
    "faces": 34982,
    "face_sizes": {3},
    "face_index_styles": {"v/vt/vn"},
    "authored_uvs": True,
    "bounds": ((-0.1749856, 0.0012146, -0.124536), (1.1738403, 1.0, 1.118035)),
    "obj_sha256": "78dbe740123be0516f80dd9bdb91ddfae8d079ffd77d7cbdc20a988fba2c0de8",
    "mtl_sha256": None,
}
MESH_EXPECTATIONS["glaux_body_upper"] = {
    "definition": "glaux_body_upper.json",
    "obj": "glaux_body_upper.obj",
    "mtl": None,
    "display": "glaux_display.json",
    "vertices": 21343,
    "uvs": 21343,
    "normals": 21343,
    "faces": 23386,
    "face_sizes": {3},
    "face_index_styles": {"v/vt/vn"},
    "authored_uvs": True,
    "bounds": ((-0.0102617, 0.0, -0.0363333), (1.1762764, 0.450979, 1.124536)),
    "obj_sha256": "28ee03ad5209a062e7505af89a1b5547d78245f87d769a0b0a52fa42f878b258",
    "mtl_sha256": None,
}
MESH_EXPECTATIONS["glaux_head_near"] = {
    "definition": "glaux_head_near.json",
    "obj": "glaux_head_near.obj",
    "mtl": None,
    "display": "glaux_display.json",
    "vertices": 15709,
    "uvs": 15709,
    "normals": 15709,
    "faces": 16725,
    "face_sizes": {3},
    "face_index_styles": {"v/vt/vn"},
    "authored_uvs": True,
    "bounds": ((-0.4700021, -0.0929303, -0.4332758), (0.4440047, 0.5997568, 0.4871089)),
    "obj_sha256": "75a2e1d561d4879f447c1f8e2aace6695bf43c2c8b582238679121d8357f5aa5",
    "mtl_sha256": None,
}
MESH_EXPECTATIONS["glaux_head_mid"] = {
    "definition": "glaux_head_mid.json",
    "obj": "glaux_head_mid.obj",
    "mtl": None,
    "display": "glaux_display.json",
    "vertices": 3701,
    "uvs": 3701,
    "normals": 3701,
    "faces": 2940,
    "face_sizes": {3},
    "face_index_styles": {"v/vt/vn"},
    "authored_uvs": True,
    "bounds": ((-0.4700021, -0.0929303, -0.4313763), (0.4419951, 0.596108, 0.4809293)),
    "obj_sha256": "7383a6075a024aa853064591263632d3efdf94931c0f8553908edafd5782d6de",
    "mtl_sha256": None,
}
MESH_EXPECTATIONS["glaux_head_far"] = {
    "definition": "glaux_head_far.json",
    "obj": "glaux_head_far.obj",
    "mtl": None,
    "display": "glaux_display.json",
    "vertices": 607,
    "uvs": 607,
    "normals": 607,
    "faces": 438,
    "face_sizes": {3},
    "face_index_styles": {"v/vt/vn"},
    "authored_uvs": True,
    "bounds": ((-0.4671907, -0.09293, -0.3638345), (0.4348003, 0.5917102, 0.4744196)),
    "obj_sha256": "076563bda601a03cb2cf36d6e15616b1d3a9bea926ccd229a96ff04ec12c9573",
    "mtl_sha256": None,
}
MESH_EXPECTATIONS["glaux_item"] = {
    "definition": "glaux_item.json",
    "obj": "glaux_item.obj",
    "mtl": None,
    "display": "glaux_display.json",
    "vertices": 7041,
    "uvs": 7041,
    "normals": 7041,
    "faces": 5979,
    "face_sizes": {3},
    "face_index_styles": {"v/vt/vn"},
    "authored_uvs": True,
    "bounds": ((-0.1720335, 0.0120896, -0.1090289), (1.1708516, 1.997478, 1.1164491)),
    "obj_sha256": "3529fa7c13b7aecab38a87bc6d907df6cbc4004aea240e1e65fb668b7e52779f",
    "mtl_sha256": None,
}
