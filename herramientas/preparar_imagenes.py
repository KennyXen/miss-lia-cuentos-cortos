#!/usr/bin/env python3
"""Prepara las imágenes de personajes y escenarios para empaquetarlas DENTRO de la app.

Qué hace
- Personajes (nico.png, kin.png, ...): si no tienen transparencia, quita el fondo magenta (#FF00FF)
  con borde suave, recorta al contenido y reduce a 1024 px como máximo por lado.
- Escenarios (casita.jpg, panaderia.png, ...): recorta al centro en cuadrado y reduce a 1024 x 1024.
- Escribe el resultado en  <destino>/characters/<id>.png  y  <destino>/scenes/<id>.jpg
  y muestra un informe de las 16 piezas (presente, tamaño, restos de magenta).

Uso (desde la raíz del proyecto, en PowerShell o terminal):
  pip install pillow numpy
  python herramientas/preparar_imagenes.py --origen assets_demo --destino app/src/main/assets/images

El nombre del archivo (sin extensión) debe ser el id: nico, kin, toby, coco, tita, rosi, luna, mia
y casita, panaderia, huerto, bosque, rio, arbol, sendero, cueva.
"""
import argparse
import os
import sys

import numpy as np
from PIL import Image, ImageOps

PERSONAJES = ["nico", "kin", "toby", "coco", "tita", "rosi", "luna", "mia"]
ESCENARIOS = ["casita", "panaderia", "huerto", "bosque", "rio", "arbol", "sendero", "cueva", "invernadero"]
EXT = (".png", ".jpg", ".jpeg", ".webp")
MAGENTA = np.array([255, 0, 255], float)


def buscar(origen, id_):
    for f in os.listdir(origen):
        base, ext = os.path.splitext(f)
        if base.lower() == id_ and ext.lower() in EXT:
            return os.path.join(origen, f)
    return None


def quitar_magenta(im):
    """Alfa suave por distancia al magenta y eliminación del tinte magenta en los bordes."""
    a = np.array(im.convert("RGB")).astype(float)
    d = np.sqrt(((a - MAGENTA) ** 2).sum(2))
    alfa = np.clip((d - 40) / (160 - 40), 0, 1)
    al = alfa[..., None]
    col = np.where(al > 0.02, (a - (1 - al) * MAGENTA) / np.maximum(al, 0.02), a)
    # Despill: en los píxeles semitransparentes el color solo puede venir de
    # mezclarse con el fondo magenta; se neutraliza el tinte rosa del borde.
    semi = alfa < 0.95
    col[..., 0] = np.where(semi, np.minimum(col[..., 0], col[..., 1]), col[..., 0])
    col[..., 2] = np.where(semi, np.minimum(col[..., 2], col[..., 1]), col[..., 2])
    col = np.clip(col, 0, 255)
    # El fondo transparente se deja blanco: así ningún reescalado posterior
    # arrastra magenta al contorno.
    col[alfa <= 0.02] = 255
    return Image.fromarray(np.dstack([col, alfa * 255]).astype(np.uint8), "RGBA")


def tiene_transparencia(im):
    """True si la imagen ya trae algún píxel transparente.

    Hay que convertir a RGBA antes de mirar el canal alfa: un PNG con paleta
    puede traer transparencia (tRNS) y su modo no es "RGBA".
    """
    if im.mode != "RGBA":
        im = im.convert("RGBA")
    return np.array(im)[..., 3].min() < 250


def recortar_contenido(im, margen=2):
    alfa = np.array(im)[..., 3]
    ys, xs = np.where(alfa > 10)
    if len(xs) == 0:
        return im
    x0, x1, y0, y1 = xs.min(), xs.max(), ys.min(), ys.max()
    return im.crop((max(0, x0 - margen), max(0, y0 - margen), min(im.width, x1 + 1 + margen), min(im.height, y1 + 1 + margen)))


def reducir(im, lado_max):
    if max(im.size) <= lado_max:
        return im
    k = lado_max / max(im.size)
    return im.resize((round(im.width * k), round(im.height * k)), Image.LANCZOS)


def reducir_rgba(im, lado_max):
    """Reescala RGBA con alfa premultiplicado.

    Pillow reescala los canales por separado; con alfa recto el color del fondo
    transparente se filtra al borde. Premultiplpicar evita ese halo.
    """
    if max(im.size) <= lado_max:
        return im
    k = lado_max / max(im.size)
    destino = (round(im.width * k), round(im.height * k))
    a = np.asarray(im.convert("RGBA"), dtype=np.float32) / 255.0
    prem = a.copy()
    prem[..., :3] *= a[..., 3:4]
    canales = []
    for canal in prem.transpose(2, 0, 1):
        ch = Image.fromarray(canal, mode="F").resize(destino, Image.LANCZOS)
        canales.append(np.asarray(ch))
    out = np.stack(canales, axis=2)
    alfa = np.clip(out[..., 3:4], 0, 1)
    rgb = np.divide(out[..., :3], alfa, out=np.ones_like(out[..., :3]), where=alfa > 1e-4)
    out = np.concatenate([np.clip(rgb, 0, 1), alfa], axis=2)
    return Image.fromarray((out * 255).round().astype(np.uint8), "RGBA")


def preparar_personaje(im, lado_max):
    """Devuelve (imagen RGBA, nota) lista para guardar.

    Si el dibujo no trae transparencia se reduce ANTES de quitar el magenta: así
    el recorte de alfa no se reescala y no aparecen halos rosas en el contorno.
    """
    if tiene_transparencia(im):
        return recortar_contenido(reducir_rgba(im.convert("RGBA"), lado_max)), "ya tenía transparencia"
    return recortar_contenido(quitar_magenta(reducir(im.convert("RGB"), lado_max))), "fondo magenta quitado"


def magenta_residual(im):
    a = np.array(im).astype(int)
    vis = a[..., 3] > 10
    return int((vis & (a[..., 0] > 200) & (a[..., 2] > 200) & (a[..., 1] < 120)).sum())


def recortar_cuadrado(im, lado_max):
    """Centro cuadrado, sin ampliar: un recorte pequeño no debe pixelarse."""
    if im.mode in ("RGBA", "LA") or (im.mode == "P" and "transparency" in im.info):
        im = im.convert("RGBA")
        fondo = Image.new("RGBA", im.size, (255, 255, 255, 255))
        im = Image.alpha_composite(fondo, im)
    im = im.convert("RGB")
    lado = min(im.size)
    x, y = (im.width - lado) // 2, (im.height - lado) // 2
    im = im.crop((x, y, x + lado, y + lado))
    return reducir(im, lado_max)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--origen", default="assets_demo")
    ap.add_argument("--destino", default="app/src/main/assets/images")
    ap.add_argument("--lado-personaje", type=int, default=1024)
    ap.add_argument("--lado-escenario", type=int, default=1024)
    a = ap.parse_args()

    if not os.path.isdir(a.origen):
        print(f"No existe la carpeta de origen: {a.origen}")
        sys.exit(2)

    os.makedirs(os.path.join(a.destino, "characters"), exist_ok=True)
    os.makedirs(os.path.join(a.destino, "scenes"), exist_ok=True)
    faltan, ok = [], 0
    print(f"{'pieza':<12}{'resultado':<34}{'tamaño':<12}{'magenta residual'}")
    for id_ in PERSONAJES:
        ruta = buscar(a.origen, id_)
        if not ruta:
            faltan.append(id_)
            print(f"{id_:<12}FALTA")
            continue
        im = ImageOps.exif_transpose(Image.open(ruta))
        im, nota = preparar_personaje(im, a.lado_personaje)
        im.save(os.path.join(a.destino, "characters", f"{id_}.png"), optimize=True)
        r = magenta_residual(im)
        tamano = f"{im.width}x{im.height}"
        print(f"{id_:<12}{nota:<34}{tamano:<12}{r}" + ("   <-- revisar" if r > 50 else ""))
        ok += 1
    for id_ in ESCENARIOS:
        ruta = buscar(a.origen, id_)
        if not ruta:
            faltan.append(id_)
            print(f"{id_:<12}FALTA")
            continue
        im = recortar_cuadrado(ImageOps.exif_transpose(Image.open(ruta)), a.lado_escenario)
        im.save(os.path.join(a.destino, "scenes", f"{id_}.jpg"), quality=88, optimize=True)
        print(f"{id_:<12}{'recortado a cuadrado':<34}{im.width}x{im.height}")
        ok += 1
    tam = sum(os.path.getsize(os.path.join(d, f)) for d, _, fs in os.walk(a.destino) for f in fs)
    total = len(PERSONAJES) + len(ESCENARIOS)
    print(f"\n{ok} de {total} piezas listas en {a.destino} ({tam / 1e6:.1f} MB en total).")
    if faltan:
        print("Faltan:", ", ".join(faltan))
        sys.exit(1)


if __name__ == "__main__":
    main()
