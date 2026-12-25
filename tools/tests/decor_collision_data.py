"""Read the server's packed geometry fixtures in authored coordinates relative to (0.5, 0, 0.5)."""
from dataclasses import dataclass
from functools import lru_cache
import gzip
import math
from pathlib import Path
import struct

ROOT = Path(__file__).resolve().parents[2]
PACK = ROOT / 'src/main/resources/data/daedalon/geometry/decor_collision.bin.gz'


@dataclass
class Grid:
    sizes: tuple
    low: tuple
    high: tuple
    data: bytes

    def contains(self, point, epsilon=1e-6):
        axes = []
        for coordinate, size, low, high in zip(point, self.sizes, self.low, self.high):
            if coordinate < low - epsilon or coordinate > high + epsilon:
                return False
            index = (coordinate - low) * size / (high-low)
            # At lattice seams either neighboring solid cell contains the point.
            reach = epsilon * size / (high-low)
            indices = [max(0, min(size-1, math.floor(index + delta))) for delta in (-reach, reach)]
            axes.append(set(indices))
        for x in axes[0]:
            for y in axes[1]:
                for z in axes[2]:
                    bit = (x*self.sizes[1]+y)*self.sizes[2]+z
                    if bit//8 < len(self.data) and self.data[bit//8] & (1 << (bit & 7)):
                        return True
        return False


@lru_cache(maxsize=1)
def grids():
    result = {}
    with gzip.open(PACK, 'rb') as stream:
        assert stream.read(4) == b'DCV1'
        while (length := struct.unpack('>H', stream.read(2))[0]):
            key = stream.read(length).decode('ascii')
            angle = stream.read(1)[0]
            axes = [struct.unpack('>Hdd', stream.read(18)) for _ in range(3)]
            bits = stream.read(struct.unpack('>I',stream.read(4))[0])
            result[key, angle] = Grid(*zip(*axes), bits)
    return result
