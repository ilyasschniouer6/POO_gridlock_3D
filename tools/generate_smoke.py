"""Génère la texture de fumée assets/Textures/fx/smoke.png (disque flou RGBA 64x64)."""
from pathlib import Path
import math
from PIL import Image


def main() -> None:
    out_path = Path(__file__).resolve().parent.parent / "assets" / "Textures" / "fx" / "smoke.png"
    out_path.parent.mkdir(parents=True, exist_ok=True)
    size = 64
    center = (size - 1) / 2.0
    img = Image.new("RGBA", (size, size), (255, 255, 255, 0))
    pixels = img.load()

    for y in range(size):
        for x in range(size):
            dist = math.hypot(x - center, y - center) / center
            alpha = max(0.0, 1.0 - dist)
            smooth_alpha = int((alpha * alpha) * 210)
            pixels[x, y] = (235, 235, 235, smooth_alpha)

    img.save(out_path)
    print(f"Texture générée : {out_path}")


if __name__ == "__main__":
    main()
