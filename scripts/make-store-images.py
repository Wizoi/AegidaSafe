"""Makes the Play store screenshots and the feature graphic from real emulator captures (docs/play-listing-aso.md).

    python -I scripts/make-store-images.py

Reads design/store-screenshots/raw/*.png: 1080 x 2160 captures from the emulator (Aegida36, light theme, 100% font, demo
status bar), made-up names only, never a real person, bank or brand. guardian-ntfy.png is the free ntfy app (F-Droid build
1.25.2) on the emulator, subscribed to a throwaway channel and showing two real notes Aegida sent through ntfy.sh (Dec 7). Writes:

  app/src/main/play/listings/en-US/graphics/phone-screenshots/1-...7-*.png  1080 x 2160 each
  app/src/main/play/listings/en-US/graphics/feature-graphic/feature-graphic.png  1024 x 500

Each screenshot is the real screen under a short caption on Aegida's teal (Google: real app screens first, a tagline at most
20% of the image, no device frame, a clean status bar; the status bar is cut off). Captions follow the app's words: never
"safe", nothing Aegida does not do. Segoe UI from Windows, like the icon script used before.
"""
import pathlib

from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
RAW = ROOT / "design/store-screenshots/raw"
GRAPHICS = ROOT / "app/src/main/play/listings/en-US/graphics"
SHOTS = GRAPHICS / "phone-screenshots"
CREAM, TEAL = "#FFF4CC", "#0F6B73"
FONTS = pathlib.Path("C:/Windows/Fonts")

W, H = 1080, 2160
BAND = 400  # 18.5% of the height: Google's limit for a tagline is 20%
STATUS_BAR = 110  # the top of each capture, cut off
CAPTION = ImageFont.truetype(str(FONTS / "segoeuib.ttf"), 76)

# (file written, capture, caption). The order is the order on the store page.
SCREENS = [
    ("1-fake-website-alerts.png", "website.png", "Hides fake virus alerts that websites send"),
    ("2-new-apps.png", "new-app.png", "Asks about apps from outside the Play Store"),
    ("3-nothing-found.png", "home.png", "Says so when it finds nothing"),
    ("4-what-you-will-see.png", "all-set.png", "Explains what to expect, in big words"),
    ("5-one-person-you-trust.png", "guardian-step.png", "If you choose, tells one person you trust"),
    ("6-what-your-family-sees.png", "guardian-ntfy.png", "What your family sees in the free ntfy app"),
    ("7-five-minute-setup.png", "welcome.png", "Set up in about five minutes"),
]


def lines_of(draw: ImageDraw.ImageDraw, text: str, font: ImageFont.FreeTypeFont, width: int) -> list[str]:
    """Wraps by words so no line is wider than [width]; captions are written to fit in two lines."""
    out, line = [], ""
    for word in text.split():
        trial = f"{line} {word}".strip()
        if draw.textlength(trial, font=font) <= width:
            line = trial
        else:
            out.append(line)
            line = word
    out.append(line)
    return out


def screenshot(capture: pathlib.Path, caption: str, out: pathlib.Path) -> None:
    img = Image.new("RGB", (W, H), TEAL)
    draw = ImageDraw.Draw(img)
    lines = lines_of(draw, caption, CAPTION, W - 140)
    assert len(lines) <= 2, f"caption too long for two lines: {caption}"
    step = 92
    y = (BAND - step * len(lines)) // 2 + 6
    for line in lines:
        draw.text(((W - draw.textlength(line, font=CAPTION)) / 2, y), line, font=CAPTION, fill=CREAM)
        y += step
    shot = Image.open(capture).convert("RGB")
    assert shot.size == (W, H), f"{capture.name} is {shot.size}, expected {W}x{H}"
    shot = shot.crop((0, STATUS_BAR, W, H))
    height = H - BAND - 40
    width = round(shot.width * height / shot.height)
    shot = shot.resize((width, height), Image.LANCZOS)
    mask = Image.new("L", (width, height), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, width - 1, height - 1], radius=44, fill=255)
    img.paste(shot, ((W - width) // 2, BAND), mask)
    img.save(out)


def feature_graphic() -> None:
    """1024 x 500: the name and one line, with the Home screen beside them; not the icon again (Google's advice)."""
    scale = 4
    w, h = 1024 * scale, 500 * scale
    img = Image.new("RGB", (w, h), TEAL)
    draw = ImageDraw.Draw(img)
    name = ImageFont.truetype(str(FONTS / "segoeuib.ttf"), 120 * scale)
    line = ImageFont.truetype(str(FONTS / "segoeui.ttf"), 46 * scale)
    x = 90 * scale
    draw.text((x, 120 * scale), "Aegida", font=name, fill=CREAM)
    draw.text((x + 6 * scale, 290 * scale), "Scam alerts in big,", font=line, fill=CREAM)
    draw.text((x + 6 * scale, 350 * scale), "plain words.", font=line, fill=CREAM)
    home = Image.open(RAW / "home.png").convert("RGB").crop((0, STATUS_BAR, W, 1250))
    tile_h = 440 * scale
    tile_w = round(home.width * tile_h / home.height)
    home = home.resize((tile_w, tile_h), Image.LANCZOS)
    mask = Image.new("L", (tile_w, tile_h), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, tile_w - 1, tile_h - 1], radius=36 * scale, fill=255)
    img.paste(home, (w - tile_w - 90 * scale, (h - tile_h) // 2), mask)
    out = GRAPHICS / "feature-graphic/feature-graphic.png"
    img.resize((1024, 500), Image.LANCZOS).save(out)
    print("wrote", out.relative_to(ROOT))


if __name__ == "__main__":
    for old in SHOTS.glob("*.png"):
        old.unlink()
    for name, capture, caption in SCREENS:
        screenshot(RAW / capture, caption, SHOTS / name)
        print("wrote", (SHOTS / name).relative_to(ROOT))
    feature_graphic()
