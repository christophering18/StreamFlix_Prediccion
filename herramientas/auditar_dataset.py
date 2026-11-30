# -*- coding: utf-8 -*-
"""
Auditoria INDEPENDIENTE (otra implementacion, en Python) del dataset y de los calculos del ID3.
Sirve para comprobar que el codigo Java no tiene errores: si los dos dan lo mismo, esta bien.

Uso:  python auditar_dataset.py
"""
import csv
import math
import os
import re
from collections import Counter, defaultdict

BASE = os.path.dirname(os.path.abspath(__file__))
CSV = os.path.join(BASE, "..", "src", "main", "resources", "data", "streamflix.csv")

COLUMNAS = ["porcentaje_visto", "estrellas", "fecha",
            "le_gusto", "nombre", "nombre_usuario", "edad", "generos_preferidos", "correo",
            "contraseña_sha256", "estado_cuenta", "titulo", "generos", "calif_edad", "duracion_min",
            "año", "fecha_agregada", "sinopsis"]
USUARIO = ["nombre", "nombre_usuario", "edad", "generos_preferidos", "correo", "contraseña_sha256", "estado_cuenta"]
PELICULA = ["titulo", "generos", "calif_edad", "duracion_min", "año", "fecha_agregada", "sinopsis"]

errores = []


def fecha(v):
    """AAAA-MM-DD o D/M/AAAA (asi guarda Excel las fechas)."""
    from datetime import date, datetime
    try:
        return date.fromisoformat(v)
    except ValueError:
        return datetime.strptime(v, "%d/%m/%Y").date()

with open(CSV, encoding="utf-8-sig", newline="") as fh:
    lector = csv.reader(fh, delimiter=";")
    encabezado = next(lector)
    filas = [dict(zip(encabezado, f)) for f in lector if f]

if encabezado != COLUMNAS:
    errores.append("encabezado distinto")
pares, usuarios, peliculas = set(), {}, {}
if any(c.startswith("id") for c in encabezado):
    errores.append("hay columnas de ID (el profesor pidio que no haya)")
for n, f in enumerate(filas, start=2):
    if len(f) != 18:
        errores.append(f"linea {n}: columnas")
    par = (f["nombre_usuario"], f["titulo"])
    if par in pares:
        errores.append(f"linea {n}: par repetido")
    pares.add(par)
    u = tuple(f[c] for c in USUARIO)
    if usuarios.setdefault(f["nombre_usuario"], u) != u:
        errores.append(f"linea {n}: usuario contradictorio")
    p = tuple(f[c] for c in PELICULA)
    if peliculas.setdefault(f["titulo"], p) != p:
        errores.append(f"linea {n}: pelicula contradictoria")
    if f["porcentaje_visto"] not in ("25", "50", "75", "100"):
        errores.append(f"linea {n}: porcentaje")
    est = f["estrellas"]
    if est and (not est.isdigit() or not 0 <= int(est) <= 5 or f["porcentaje_visto"] != "100"):
        errores.append(f"linea {n}: estrellas")
    if f["le_gusto"] != ("1" if est and int(est) >= 4 else "0"):
        errores.append(f"linea {n}: le_gusto incoherente")
    if int(f["edad"]) < int(f["calif_edad"]):
        errores.append(f"linea {n}: no apta para su edad")
    if fecha(f["fecha"]) < fecha(f["fecha_agregada"]):
        errores.append(f"linea {n}: fecha anterior a fecha_agregada")
    if not re.fullmatch(r"[0-9a-f]{64}", f["contraseña_sha256"]):
        errores.append(f"linea {n}: hash")
    if not f["correo"].endswith("@streamflix.test"):
        errores.append(f"linea {n}: correo no ficticio")

print("=== 1. REGLAS DEL DATASET")
print(f"Filas: {len(filas)} | Usuarios: {len(usuarios)} | Peliculas: {len(peliculas)} | Columnas: {len(encabezado)}")
pos = sum(f["le_gusto"] == "1" for f in filas)
print(f"le_gusto=1: {pos} | le_gusto=0: {len(filas) - pos} | sin calificar: {sum(not f['estrellas'] for f in filas)}")
print("Errores encontrados:", len(errores))
for e in errores[:20]:
    print("  ", e)

# ------------------------------------------------------------------ atributos (implementacion propia)
acum = defaultdict(lambda: [0, 0, 0, 0])  # vistas, suma visto, calificaciones, suma estrellas
for f in filas:
    a = acum[f["titulo"]]
    a[0] += 1
    a[1] += int(f["porcentaje_visto"])
    if f["estrellas"]:
        a[2] += 1
        a[3] += int(f["estrellas"])


def puesto(titulo, vistas):
    # mas vistas primero; empate: titulo en orden alfabetico (igual que el Java)
    return 1 + sum(1 for otra, a in acum.items() if otra != titulo and (
        a[0] > vistas or (a[0] == vistas and otra < titulo)))


def atributos(f):
    a = list(acum[f["titulo"]])
    a[0] -= 1  # deja-uno-fuera
    a[1] -= int(f["porcentaje_visto"])
    if f["estrellas"]:
        a[2] -= 1
        a[3] -= int(f["estrellas"])
    coinc = len(set(f["generos"].split("|")) & set(f["generos_preferidos"].split("|")))
    edad = int(f["edad"])
    pu = puesto(f["titulo"], a[0])
    dur = int(f["duracion_min"])
    return {
        "coincidencia_genero": "Ninguna" if coinc == 0 else "Una" if coinc == 1 else "Varias",
        "grupo_edad": "Menor" if edad < 18 else "Joven" if edad <= 30 else "Adulto",
        "popularidad": "Alta" if pu <= 10 else "Media" if pu <= 30 else "Baja",
        "valoracion_otros": "SinDatos" if a[2] == 0 else ("Alta" if a[3] / a[2] >= 3.5 else "Media" if a[3] / a[2] >= 2.5 else "Baja"),
        "finalizacion_otros": "SinDatos" if a[0] == 0 else ("Alta" if a[1] / a[0] >= 75 else "Media" if a[1] / a[0] >= 50 else "Baja"),
        "duracion": "Corta" if dur < 100 else "Media" if dur <= 130 else "Larga",
        "antiguedad": "Reciente" if int(f["año"]) >= 2016 else "Antigua",
    }


def H(clases):
    n = len(clases)
    if n == 0:
        return 0.0
    return -sum((c / n) * math.log2(c / n) for c in Counter(clases).values())


datos = [(atributos(f), f["le_gusto"]) for f in filas]
clases = [c for _, c in datos]
print("\n=== 2. ENTROPIA Y GANANCIA EN LA RAIZ (calculo independiente)")
print(f"H(S) = {H(clases):.4f}")
for attr in sorted(datos[0][0], key=lambda a: -(H(clases) - sum(
        len(g) / len(datos) * H(g) for g in [[c for x, c in datos if x[a] == v] for v in {x[a] for x, _ in datos}]))):
    grupos = defaultdict(list)
    for x, c in datos:
        grupos[x[attr]].append(c)
    despues = sum(len(g) / len(datos) * H(g) for g in grupos.values())
    print(f"  {attr:20s} H despues = {despues:.4f}  ganancia = {H(clases) - despues:.4f}")

print("\n=== 3. ARBOL ID3 (implementacion independiente: prepoda min 60 ejemplos, ganancia 0.01, simplificado)")
ATRS = ["coincidencia_genero", "grupo_edad", "popularidad", "valoracion_otros", "finalizacion_otros", "duracion", "antiguedad"]
DOM = {"coincidencia_genero": ["Ninguna", "Una", "Varias"], "grupo_edad": ["Menor", "Joven", "Adulto"],
       "popularidad": ["Alta", "Media", "Baja"], "valoracion_otros": ["Alta", "Media", "Baja", "SinDatos"],
       "finalizacion_otros": ["Alta", "Media", "Baja", "SinDatos"], "duracion": ["Corta", "Media", "Larga"],
       "antiguedad": ["Reciente", "Antigua"]}
MIN_EJ, MIN_GAN = 60, 0.01


def mayoria(cl):
    return "Si" if cl.count("1") >= cl.count("0") else "No"


def ganancia(dat, a):
    cl = [c for _, c in dat]
    desp = 0.0
    for v in DOM[a]:
        sub = [c for x, c in dat if x[a] == v]
        if sub:
            desp += len(sub) / len(dat) * H(sub)
    return H(cl) - desp


def construir(dat, attrs, may_padre):
    if not dat:
        return {"hoja": may_padre, "si": 0, "no": 0}
    cl = [c for _, c in dat]
    nodo = {"hoja": mayoria(cl), "si": cl.count("1"), "no": cl.count("0")}
    if H(cl) == 0 or not attrs or len(dat) < MIN_EJ:
        return nodo
    mejor, gmej = attrs[0], -1.0
    for a in attrs:
        g = ganancia(dat, a)
        if g > gmej + 1e-12:
            mejor, gmej = a, g
    if gmej < MIN_GAN:
        return nodo
    resto = [a for a in attrs if a != mejor]
    nodo["attr"], nodo["gan"] = mejor, gmej
    nodo["ramas"] = {v: construir([(x, c) for x, c in dat if x[mejor] == v], resto, nodo["hoja"]) for v in DOM[mejor]}
    return nodo


def simplificar(n):
    if "ramas" not in n:
        return
    for h in n["ramas"].values():
        simplificar(h)
    hijos = list(n["ramas"].values())
    if all("ramas" not in h for h in hijos) and len({h["hoja"] for h in hijos}) == 1 and hijos[0]["hoja"] == n["hoja"]:
        del n["ramas"], n["attr"], n["gan"]


def mostrar(n, sangria=""):
    for v, h in n["ramas"].items():
        if "ramas" in h:
            print(f"{sangria}{n['attr']} = {v}  [Si {h['si']} / No {h['no']}, ganancia de {h['attr']}={h['gan']:.3f}]")
            mostrar(h, sangria + "|   ")
        else:
            extra = "(sin ejemplos)" if h["si"] + h["no"] == 0 else f"(Si {h['si']} / No {h['no']})"
            print(f"{sangria}{n['attr']} = {v}  ->  {h['hoja']}  {extra}")


def contar(n):
    return 1 + sum(contar(h) for h in n.get("ramas", {}).values())


arbol = construir(datos, ATRS, mayoria(clases))
simplificar(arbol)
print(f"Raiz: {arbol['attr']}  [Si {arbol['si']} / No {arbol['no']}, ganancia={arbol['gan']:.3f}]  | nodos: {contar(arbol)}")
mostrar(arbol)
