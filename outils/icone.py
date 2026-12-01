#!/usr/bin/env python3
"""Icône, écran de démarrage et visuels de Colliers de perles, dessinés en SVG puis rendus par Chromium.

    python3 outils/icone.py     # régénère les icônes Android et iOS (déterministe)

L'icône est Awa, la pintade perlière mascotte, son collier au cou (le même dessin que dans le jeu,
voir ui/components/Mascot.kt) : pas de texte, lisible à 48 px. La variante de saison (vitrine/icone-saison-*)
lui noue un foulard de fête et pose une étoile sur son casque.
"""
import json
import math
import pathlib
import subprocess
import sys
import tempfile

from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parent.parent
RES = ROOT / "androidApp/src/main/res"
IOS = ROOT / "iosApp/iosApp/Assets.xcassets"
VITRINE = ROOT / "vitrine"

INK = "#4A2B1A"
BODY = "#46546A"
BODY_DARK = "#2C3544"
NECK = "#9FC1D6"
FACE = "#CFE3EE"
CASQUE = "#C9A15A"
WATTLE = "#D8402E"
BEAK = "#F2D9A0"
BEAK_LINE = "#9C7A3C"
LEG = "#7A8FA0"
ACTION = "#006D5B"
ACTION_LIGHT = "#3FA88F"
# Les sept perles du jeu (palette du moteur), dans l'ordre des sortes, et leur contour.
PERLES = [
    ("#E2553F", "#9E2E1C"),
    ("#2B3F9E", "#17235E"),
    ("#F7C31E", "#A87C00"),
    ("#2E9E5B", "#16613A"),
    ("#B03A8C", "#6E1D57"),
    ("#5CC8E8", "#1F7E9C"),
    ("#7A4A26", "#4A2A12"),
]


def perle(i: int, x: float, y: float, d: float) -> str:
    """Une perle de la sorte [i], avec sa forme (ronde, losange, carrée, triangle, goutte, six pans, fleur)."""
    fill, line = PERLES[i % len(PERLES)]
    h = d / 2
    style = f'fill="{fill}" stroke="{line}" stroke-width="{d * 0.08:.2f}" stroke-linejoin="round"'
    if i == 0:
        return f'<circle cx="{x}" cy="{y}" r="{h * 0.92:.2f}" {style}/>'
    if i == 1:
        return f'<path d="M{x} {y - h}L{x + h * 0.9} {y}L{x} {y + h}L{x - h * 0.9} {y}Z" {style}/>'
    if i == 2:
        s = h * 0.82
        return f'<rect x="{x - s:.2f}" y="{y - s:.2f}" width="{2 * s:.2f}" height="{2 * s:.2f}" rx="{h * 0.22:.2f}" {style}/>'
    if i == 3:
        return f'<path d="M{x} {y - h * 0.95}L{x + h * 0.98} {y + h * 0.75}L{x - h * 0.98} {y + h * 0.75}Z" {style}/>'
    if i == 4:
        return (
            f'<path d="M{x} {y - h}C{x + h * 0.3} {y - h * 0.55} {x + h * 0.78} {y} {x + h * 0.78} {y + h * 0.35}'
            f'C{x + h * 0.78} {y + h} {x - h * 0.78} {y + h} {x - h * 0.78} {y + h * 0.35}'
            f'C{x - h * 0.78} {y} {x - h * 0.3} {y - h * 0.55} {x} {y - h}Z" {style}/>'
        )
    if i == 5:
        pts = " ".join(
            f"{x + math.cos(-math.pi / 2 + k * math.pi / 3) * h * 0.95:.2f},{y + math.sin(-math.pi / 2 + k * math.pi / 3) * h * 0.95:.2f}"
            for k in range(6)
        )
        return f'<polygon points="{pts}" {style}/>'
    petals = "".join(
        f'<circle cx="{x + math.cos(-math.pi / 2 + k * 2 * math.pi / 5) * h * 0.52:.2f}" '
        f'cy="{y + math.sin(-math.pi / 2 + k * 2 * math.pi / 5) * h * 0.52:.2f}" r="{h * 0.42:.2f}" {style}/>'
        for k in range(5)
    )
    return petals + f'<circle cx="{x}" cy="{y}" r="{h * 0.45:.2f}" fill="{fill}"/>'


def awa(saison: bool = False) -> str:
    """Awa la pintade dans un repère de 100 x 100 (mêmes cotes que Mascot.kt, humeur joyeuse)."""
    hy = 33
    dots = ""
    for row in range(4):
        y = 60 + row * 7
        x = 26 + (4 if row % 2 else 0)
        while x < 75:
            if (x - 50) ** 2 / 900 + (y - 66) ** 2 / 420 < 1:
                dots += f'<circle cx="{x}" cy="{y}" r="1.6" fill="#fff" opacity=".9"/>'
            x += 8
    legs = "".join(
        f'<path d="M{x} 82V93M{x} 93l-4 2M{x} 93l4 2" stroke="{LEG}" stroke-width="2.6" stroke-linecap="round" fill="none"/>'
        for x in (42, 58)
    )
    collier = "".join(perle(i, 36 + i / 6 * 28, hy + 15 + 4 * (1 - (2 * i / 6 - 1) ** 2), 6.8) for i in range(7))
    eyes = "".join(
        f'<circle cx="{x}" cy="{hy - 2}" r="4.6" fill="#fff"/><circle cx="{x}" cy="{hy - 2}" r="2.6" fill="{INK}"/>'
        f'<circle cx="{x - 0.9}" cy="{hy - 3.1}" r=".9" fill="#fff"/>'
        for x in (43.5, 56.5)
    )
    chapeau = ""
    if saison:
        # Fin d'année : un foulard de fête noué sur le casque et une étoile dorée.
        chapeau = (
            f'<path d="M36 {hy - 9}Q50 {hy - 22} 64 {hy - 9}Q50 {hy - 13} 36 {hy - 9}Z" fill="#AE1D24"/>'
            f'<path d="M62 {hy - 11}l7 -3l-2 6Z" fill="#AE1D24"/>'
            f'<path d="M50 {hy - 26}l2 4.2 4.6.6-3.4 3.2.9 4.6-4.1-2.3-4.1 2.3.9-4.6-3.4-3.2 4.6-.6Z" fill="#FFC53D" stroke="#C98A0B" stroke-width=".8"/>'
        )
    return (
        '<ellipse cx="50" cy="94" rx="31" ry="3.5" fill="#301808" opacity=".2"/>'
        + legs
        + f'<ellipse cx="17" cy="64" rx="10" ry="15" fill="{BODY_DARK}"/><ellipse cx="83" cy="64" rx="10" ry="15" fill="{BODY_DARK}"/>'
        f'<ellipse cx="50" cy="66" rx="34" ry="25" fill="{BODY_DARK}"/><ellipse cx="50" cy="65" rx="32" ry="23" fill="{BODY}"/>'
        + dots
        + f'<ellipse cx="50" cy="{hy + 12}" rx="9" ry="8" fill="{NECK}"/>'
        f'<circle cx="50" cy="{hy}" r="15" fill="{FACE}"/>'
        f'<path d="M44 {hy - 12}Q50 {hy - 28} 56 {hy - 12}Z" fill="{CASQUE}"/>'
        + chapeau
        + collier
        + eyes
        + f'<ellipse cx="45.5" cy="{hy + 10}" rx="2.5" ry="3.5" fill="{WATTLE}"/><ellipse cx="54.5" cy="{hy + 10}" rx="2.5" ry="3.5" fill="{WATTLE}"/>'
        f'<path d="M46 {hy + 2}H54L50 {hy + 8}Z" fill="{BEAK}" stroke="{BEAK_LINE}" stroke-width=".8"/>'
    )


def fond(shape: str) -> str:
    """Fond émeraude en dégradé, avec un halo clair derrière Awa."""
    return (
        '<defs><radialGradient id="g" cx="50%" cy="42%" r="70%">'
        f'<stop offset="0" stop-color="{ACTION_LIGHT}"/><stop offset="1" stop-color="{ACTION}"/></radialGradient></defs>'
        + shape
    )


def svg(inner: str) -> str:
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100">{inner}</svg>'


def pose(scale: float, saison: bool = False, dy: float = 0.0) -> str:
    """Awa centrée, à l'échelle [scale] du canevas."""
    off = 50 * (1 - scale)
    return f'<g transform="translate({off} {off + dy}) scale({scale})">{awa(saison)}</g>'


def icone(saison: bool = False) -> str:
    return svg(fond('<rect width="100" height="100" rx="22" fill="url(#g)"/>') + pose(0.86, saison, 1.5))


def premier_plan() -> str:
    """Icône adaptative : Awa dans la zone sûre (66 % du canevas), fond fourni par le système."""
    return svg(pose(0.56, dy=0.8))


def arriere_plan() -> str:
    return svg(fond('<rect width="100" height="100" fill="url(#g)"/>'))


def demarrage() -> str:
    """Écran de démarrage du système : Awa seule, dans le disque central du canevas."""
    return svg(pose(0.5, dy=0.8))


def plein(inner_scale: float = 0.78) -> str:
    """Icône iOS : carré plein (le système arrondit les coins)."""
    return svg(fond('<rect width="100" height="100" fill="url(#g)"/>') + pose(inner_scale, dy=1.5))


def rendre(jobs: list[tuple[str, int, pathlib.Path]]) -> None:
    with tempfile.TemporaryDirectory() as tmp:
        plan = []
        for i, (markup, size, out) in enumerate(jobs):
            plan.append({"svg": markup, "taille": size, "sortie": f"{tmp}/{i}.png"})
        spec = pathlib.Path(tmp) / "travaux.json"
        spec.write_text(json.dumps(plan))
        subprocess.run(["node", str(ROOT / "outils/rendre.js"), str(spec)], check=True)
        for i, (_, _, out) in enumerate(jobs):
            out.parent.mkdir(parents=True, exist_ok=True)
            image = Image.open(f"{tmp}/{i}.png").convert("RGBA")
            if out.suffix == ".webp":
                image.save(out, "WEBP", quality=92, method=6)
            elif out.name.startswith("AppIcon"):
                flat = Image.new("RGB", image.size, ACTION)
                flat.paste(image, mask=image.split()[3])
                flat.save(out, "PNG", optimize=True)
            else:
                image.save(out, "PNG", optimize=True)


DENSITIES = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}

if __name__ == "__main__":
    jobs = []
    for name, k in DENSITIES.items():
        jobs.append((premier_plan(), round(108 * k), RES / f"mipmap-{name}/ic_launcher_foreground.webp"))
        jobs.append((demarrage(), round(288 * k), RES / f"drawable-{name}/splash_icon.webp"))
    jobs.append((plein(), 1024, IOS / "AppIcon.appiconset/AppIcon-512@2x.png"))
    for i, size in enumerate((200, 400, 600), start=1):
        jobs.append((svg(pose(0.9)), size, IOS / f"Splash.imageset/splash-{i}x.png"))
    jobs.append((icone(), 512, VITRINE / "icone-512.png"))
    jobs.append((icone(), 48, VITRINE / "icone-48.png"))
    jobs.append((icone(saison=True), 512, VITRINE / "icone-saison-512.png"))
    jobs.append((icone(saison=True), 48, VITRINE / "icone-saison-48.png"))
    rendre(jobs)
    print(f"{len(jobs)} images écrites")
