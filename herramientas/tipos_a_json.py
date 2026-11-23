#!/usr/bin/env python3
"""Pasa la hoja Tipos (exportada a CSV) a la clave "menu" de src/main/resources/tablas-originales.json.

Uso: python3 herramientas/tipos_a_json.py herramientas/Tipos.csv src/main/resources/tablas-originales.json
"""
import csv, json, re, sys

NOMBRES = [
    ("Tirada larga con final rápido", "LARGA_FINAL_RAPIDO"),
    ("Rodaje de recuperación", "RECUPERACION"),
    ("Rodaje base", "FUNDACION"),
    ("Tirada larga", "LARGA"),
    ("Final rápido", "FINAL_RAPIDO"),
    ("Tempo", "TEMPO"),
    ("Intervalos cruise", "CRUCERO"),
    ("Intervalos cortos", "SERIES_CORTAS"),
    ("Intervalos largos", "SERIES_LARGAS"),
]
NUM = lambda s: float(s.replace(",", "."))


def duracion(texto):
    """5' -> (5, None); 1'30" -> (1.5, None); 1,6 km -> (None, 1.6)."""
    texto = texto.strip()
    m = re.fullmatch(r"([\d,]+)\s*km", texto)
    if m:
        return None, NUM(m.group(1))
    m = re.fullmatch(r"(\d+)'(?:(\d+)\")?", texto)
    if not m:
        raise ValueError("duración desconocida: " + texto)
    return int(m.group(1)) + (int(m.group(2)) / 60 if m.group(2) else 0), None


def tramo(texto):
    d, z = texto.strip().rsplit(" Z", 1)
    minutos, km = duracion(d)
    return minutos, km, int(z)


def bloque(texto):
    m = re.fullmatch(r"(\d+)×\((.+) / (.+)\)", texto.strip())
    b = {}
    if m:
        mi, km, z = tramo(m.group(2))
        mp, kp, zp = tramo(m.group(3))
        b = {"zona": z, "repeticiones": int(m.group(1)), "zonaPausa": zp, "minutosPausa": mp}
    else:
        mi, km, z = tramo(texto)
        b = {"zona": z, "repeticiones": 1}
    if mi is not None:
        b["minutos"] = mi
    else:
        b["km"] = km
    return b


def menu(csv_path):
    res = {}
    for fila in csv.reader(open(csv_path, encoding="utf-8")):
        if len(fila) < 4 or not re.search(r" \d+$", fila[0]):
            continue
        nombre, nivel = fila[0].rsplit(" ", 1)
        tipo = next(t for n, t in NOMBRES if nombre == n or nombre.lower() == n.lower())
        bloques = [bloque(p) for p in fila[3].split("·")]
        res.setdefault(tipo, []).append({"nivel": int(nivel), "bloques": bloques})
    return res


if __name__ == "__main__":
    datos = json.load(open(sys.argv[2], encoding="utf-8"))
    datos["menu"] = menu(sys.argv[1])
    json.dump(datos, open(sys.argv[2], "w", encoding="utf-8"), ensure_ascii=False, indent=2)
    print({k: len(v) for k, v in datos["menu"].items()})
