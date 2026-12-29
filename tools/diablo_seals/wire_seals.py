"""Writes the approved seal art into the mod textures."""
import os, sys
from PIL import Image, ImageFilter, ImageChops
src, dst = sys.argv[1], sys.argv[2]
def save(im, name):
    im.convert("RGBA").resize((512, 512), Image.LANCZOS).save(os.path.join(dst, name + ".png"))
# Cleaned Absolute Zero: keep the existing snowflake/hex design, lift its line work into cyan-white.
base = Image.open(os.path.join(dst, "absolute_zero.png")).convert("RGBA")
r, g, b, a = base.split()
lum = base.convert("L")
lines = lum.point(lambda v: 255 if v < 90 else 0)
lines = ImageChops.multiply(lines, a.point(lambda v: 255 if v > 128 else 0))
bright = lum.point(lambda v: 255 if v > 215 else 0)
mark = ImageChops.lighter(lines, ImageChops.multiply(bright, a))
glow = mark.filter(ImageFilter.GaussianBlur(base.width / 90))
alpha = ImageChops.lighter(mark, glow.point(lambda v: min(255, v * 2)))
alpha = ImageChops.lighter(alpha, a.point(lambda v: v // 5))
rgb = Image.composite(Image.new("RGB", base.size, (235, 255, 255)), Image.new("RGB", base.size, (40, 200, 255)), mark)
out = rgb.convert("RGBA"); out.putalpha(alpha)
save(out, "absolute_zero_clean")
for s, n in [("ref_drafts/cross_blizzard_seal_draft.png", "cross_blizzard"),
             ("lances_draft/annihilation_hexagram_seal_draft.png", "annihilation_hexagram"),
             ("ref_drafts/dark_arc_seek_sky_ring_draft.png", "dark_arc_seek_sky"),
             ("ref_drafts/black_hole_arrow_pentagram_draft.png", "black_hole_arrow_pentagram"),
             ("ref_drafts/gravity_abyss_hexagram_draft.png", "gravity_abyss_hexagram"),
             ("seals_v2_draft/shining_lance_v2.png", "shining_lance_v2"),
             ("seals_v2_draft/darkness_lance_v2.png", "darkness_lance_v2"),
             ("apocalypse_draft/apocalypse_sky_seal_draft.png", "apocalypse_sky"),
             ("apocalypse_draft/apocalypse_ground_seal_draft.png", "apocalypse_ground")]:
    save(Image.open(os.path.join(src, s)), n)
