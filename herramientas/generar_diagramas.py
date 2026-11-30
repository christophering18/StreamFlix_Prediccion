# -*- coding: utf-8 -*-
"""
Genera los 4 diagramas del proyecto en formato diagrams.net (.drawio) dentro de ../diagramas/

  1. Diagrama de Clases.drawio        UML 2.5 (2 hojas: datos y reglas / aprendizaje)
  2. Diagrama de flujo.drawio         simbolos ISO 5807 (terminal, datos, proceso, decision,
                                      proceso predefinido, documento, conector)
  3. Arbol de decision (reglas).drawio arbol de reglas del equipo, 4 etapas
  4. Arbol ID3 aprendido.drawio        el arbol ID3 que se compara con el J48 (con entropia y ganancia)

Los numeros del arbol ID3 son los que imprime PrediccionStreamFlix (salida/consola_prediccion.txt)
y que confirma por separado auditar_dataset.py. Si se cambia el dataset hay que actualizarlos aqui.
Uso: python generar_diagramas.py
"""
import html
import os
import xml.etree.ElementTree as ET

BASE = os.path.dirname(os.path.abspath(__file__))
SALIDA = os.path.join(BASE, "..", "diagramas")
os.makedirs(SALIDA, exist_ok=True)

FUENTE = "fontFamily=Helvetica;"


class Hoja:
    """Una pagina de un archivo .drawio."""

    def __init__(self, nombre, ancho, alto):
        self.nombre = nombre
        self.ancho = ancho
        self.alto = alto
        self.celdas = []
        self.n = 0

    def _id(self, pref):
        self.n += 1
        return f"{pref}{self.n}"

    def vertice(self, valor, x, y, w, h, estilo, id_=None, padre="1"):
        id_ = id_ or self._id("v")
        c = ET.Element("mxCell", id=id_, value=valor, style=estilo, vertex="1", parent=padre)
        ET.SubElement(c, "mxGeometry", x=str(x), y=str(y), width=str(w), height=str(h)).set("as", "geometry")
        self.celdas.append(c)
        return id_

    def arista(self, origen, destino, estilo, valor="", etiquetas=(), puntos=()):
        id_ = self._id("e")
        c = ET.Element("mxCell", id=id_, value=valor, style=estilo, edge="1", parent="1",
                       source=origen, target=destino)
        g = ET.SubElement(c, "mxGeometry", relative="1")
        g.set("as", "geometry")
        if puntos:
            arr = ET.SubElement(g, "Array")
            arr.set("as", "points")
            for px, py in puntos:
                ET.SubElement(arr, "mxPoint", x=str(px), y=str(py))
        self.celdas.append(c)
        # etiquetas en los extremos (multiplicidades / nombres de rol): (texto, posicion -1..1, desplazamiento y)
        for texto, pos, dy in etiquetas:
            e = ET.Element("mxCell", id=self._id("l"), value=texto, vertex="1", connectable="0", parent=id_,
                           style="edgeLabel;html=1;align=center;verticalAlign=middle;resizable=0;points=[];"
                                 "fontSize=11;labelBackgroundColor=#ffffff;" + FUENTE)
            gg = ET.SubElement(e, "mxGeometry", x=str(pos), y=str(dy), relative="1")
            gg.set("as", "geometry")
            ET.SubElement(gg, "mxPoint").set("as", "offset")
            self.celdas.append(e)
        return id_

    def xml(self):
        d = ET.Element("diagram", name=self.nombre, id=self.nombre.replace(" ", "_"))
        m = ET.SubElement(d, "mxGraphModel", dx="1400", dy="900", grid="1", gridSize="10", guides="1",
                          tooltips="1", connect="1", arrows="1", fold="1", page="1", pageScale="1",
                          pageWidth=str(self.ancho), pageHeight=str(self.alto), math="0", shadow="0")
        r = ET.SubElement(m, "root")
        ET.SubElement(r, "mxCell", id="0")
        ET.SubElement(r, "mxCell", id="1", parent="0")
        for c in self.celdas:
            r.append(c)
        return d


def guardar(nombre, hojas):
    raiz = ET.Element("mxfile", host="app.diagrams.net", type="device")
    for h in hojas:
        raiz.append(h.xml())
    ET.indent(raiz)
    ruta = os.path.join(SALIDA, nombre)
    ET.ElementTree(raiz).write(ruta, encoding="utf-8", xml_declaration=False)
    print("Creado:", os.path.normpath(ruta))


def esc(t):
    return html.escape(t, quote=False)


# =====================================================================================
# 1. DIAGRAMA DE CLASES (UML 2.5)
# =====================================================================================
ALTO_LINEA = 17
CABECERA = 30

COLOR = {
    "datos": ("#dae8fc", "#6c8ebf"),
    "modelo": ("#d5e8d4", "#82b366"),
    "reglas": ("#fff2cc", "#d6b656"),
    "ia": ("#e1d5e7", "#9673a6"),
    "weka": ("#f8cecc", "#b85450"),
    "app": ("#f5f5f5", "#666666"),
    "ref": ("#f5f5f5", "#999999"),
}


def clase(hoja, nombre, x, y, w, atributos, metodos, paquete, estereotipo=None, abstracta=False, ref=False):
    """Caja UML de 3 compartimentos: nombre / atributos / operaciones. Devuelve (id, alto)."""
    fondo, borde = COLOR["ref" if ref else paquete]
    titulo = ""
    if estereotipo:
        titulo += "«" + esc(estereotipo) + "»<br>"
    nombre_html = "<b>" + esc(nombre) + "</b>"
    if abstracta:
        nombre_html = "<i>" + nombre_html + "</i><br>{abstract}"
    titulo += nombre_html
    cab = CABECERA + (16 if estereotipo or abstracta else 0)
    if ref:
        alto = cab
        id_ = hoja.vertice(titulo, x, y, w, alto,
                           f"rounded=0;whiteSpace=wrap;html=1;dashed=1;fillColor={fondo};strokeColor={borde};"
                           f"fontColor=#555555;fontSize=11;{FUENTE}")
        return id_, alto
    h_atr = max(1, len(atributos)) * ALTO_LINEA + 8
    h_met = max(1, len(metodos)) * ALTO_LINEA + 8
    alto = cab + h_atr + h_met + 2
    id_ = hoja.vertice(titulo, x, y, w, alto,
                       "swimlane;html=1;fontStyle=0;childLayout=stackLayout;horizontal=1;"
                       f"startSize={cab};horizontalStack=0;resizeParent=1;resizeLast=0;collapsible=0;"
                       f"marginBottom=0;whiteSpace=wrap;fillColor={fondo};strokeColor={borde};swimlaneFillColor=#ffffff;"
                       f"fontSize=12;{FUENTE}")
    texto = "text;html=1;strokeColor=none;fillColor=none;align=left;verticalAlign=top;spacingLeft=6;" \
            f"spacingRight=4;overflow=hidden;rotatable=0;whiteSpace=wrap;fontSize=11;{FUENTE}"
    hoja.vertice("<br>".join(atributos) if atributos else "", 0, cab, w, h_atr, texto, padre=id_)
    hoja.vertice("", 0, cab + h_atr, w, 2,
                 f"line;strokeWidth=1;fillColor=none;align=left;verticalAlign=middle;spacingTop=-1;"
                 f"spacingLeft=3;spacingRight=3;rotatable=0;labelPosition=right;points=[];strokeColor={borde};",
                 padre=id_)
    hoja.vertice("<br>".join(metodos) if metodos else "", 0, cab + h_atr + 2, w, h_met, texto, padre=id_)
    return id_, alto


def L(*lineas):
    """Escapa cada miembro; los que vienen como <u>...</u> son estáticos y se muestran subrayados (UML)."""
    salida = []
    for l in lineas:
        if l.startswith("<u>") and "</u>" in l:
            cuerpo, resto = l[3:].split("</u>", 1)
            salida.append("<u>" + esc(cuerpo) + "</u>" + esc(resto))
        else:
            salida.append(esc(l))
    return salida


ASOC = f"endArrow=open;endFill=0;html=1;rounded=0;edgeStyle=orthogonalEdgeStyle;fontSize=11;{FUENTE}"
COMPOS = f"startArrow=diamondThin;startFill=1;startSize=14;endArrow=open;endFill=0;html=1;rounded=0;" \
         f"edgeStyle=orthogonalEdgeStyle;fontSize=11;{FUENTE}"
HERENCIA = f"endArrow=block;endFill=0;endSize=14;html=1;rounded=0;edgeStyle=orthogonalEdgeStyle;{FUENTE}"
REALIZA = f"endArrow=block;endFill=0;endSize=14;dashed=1;html=1;rounded=0;edgeStyle=orthogonalEdgeStyle;{FUENTE}"
DEPEND = f"endArrow=open;endFill=0;dashed=1;html=1;rounded=0;edgeStyle=orthogonalEdgeStyle;fontSize=11;" \
         f"fontColor=#555555;{FUENTE}"


def paquete(hoja, nombre, x, y, w, h, clave):
    _, borde = COLOR[clave]
    hoja.vertice("<b>" + esc(nombre) + "</b>", x, y, w, h,
                 f"shape=folder;fontStyle=0;spacingTop=4;tabWidth={max(110, 8 * len(nombre))};tabHeight=24;"
                 f"tabPosition=left;html=1;whiteSpace=wrap;align=left;verticalAlign=top;spacingLeft=10;"
                 f"fillColor=none;strokeColor={borde};dashed=0;fontSize=12;{FUENTE}")


def leyenda_uml(hoja, x, y, ancho=520, alto=165):
    hoja.vertice(
        "<b>Cómo leer este diagrama (UML 2.5)</b><br>"
        "Caja: nombre / atributos / operaciones. + público, - privado, <u>subrayado</u> = estático.<br>"
        "<i>Cursiva</i> + {abstract}: clase abstracta. «interface», «record», «biblioteca»: estereotipos.<br>"
        "Flecha abierta ——&gt; asociación navegable (con multiplicidad 1, 0..*, 4).<br>"
        "Rombo relleno ◆—— composición: la parte vive dentro del todo.<br>"
        "Triángulo hueco ——▷ herencia;  - - -▷ realiza (implementa) una interfaz.<br>"
        "Flecha discontinua - - -&gt; dependencia (usa / crea, sin guardar la referencia).<br>"
        "Una referencia también puede ir como atributo (p. ej. - usuario: Usuario en Caso).<br>"
        "Cajas grises discontinuas: clases que se detallan en la otra hoja o de una biblioteca.",
        x, y, ancho, alto,
        f"text;html=1;whiteSpace=wrap;align=left;verticalAlign=top;spacing=8;fillColor=#ffffff;"
        f"strokeColor=#999999;fontSize=11;{FUENTE}")


def diagrama_clases():
    # ------------------------------------------------------------- hoja 1
    h = Hoja("1 Datos, modelo y reglas", 1700, 1650)
    paquete(h, "com.streamflix.datos", 20, 20, 1180, 330, "datos")
    paquete(h, "com.streamflix.modelo", 20, 370, 1660, 420, "modelo")
    paquete(h, "com.streamflix.reglas", 20, 810, 1660, 820, "reglas")

    dm, _ = clase(h, "DatasetManager", 40, 60, 360, L(
        "- usuarios: Map<String, Usuario>", "- peliculas: Map<String, Pelicula>",
        "- interacciones: List<Interaccion>", "- estadisticas: Map<String, EstadisticaPelicula>",
        "- version: int"), L(
        "<u>+ getInstancia(): DatasetManager</u>", "+ cargarTodo(): void",
        "+ buscarUsuario(nombreUsuario: String): Usuario", "+ buscarPelicula(titulo: String): Pelicula",
        "+ getInteracciones(): List<Interaccion>", "+ getEstadistica(titulo: String): EstadisticaPelicula"), "datos")
    calc, _ = clase(h, "CalculadoraEstadisticas", 470, 60, 400, [], L(
        "<u>+ calcular(peliculas, interacciones): Map<String, EstadisticaPelicula></u>"), "datos")
    exc, _ = clase(h, "DatasetInvalidoException", 470, 190, 280, L("- linea: int"), L("+ getLinea(): int"), "datos")
    rte, _ = clase(h, "RuntimeException", 900, 200, 180, [], [], "ref", ref=True)

    usu, _ = clase(h, "Usuario", 40, 410, 300, L(
        "- nombre: String", "- nombreUsuario: String {único}", "- edad: int",
        "- generosPreferidos: List<String>"), L(
        "+ puedeVer(pelicula: Pelicula): boolean", "+ registrar(i: Interaccion): void"), "modelo")
    cue, _ = clase(h, "Cuenta", 40, 640, 300, L(
        "- correo: String", "- contrasenaHash: String", "- estadoCuenta: String"), L(
        "+ consultarHistorial(): List<Interaccion>"), "modelo")
    inter, _ = clase(h, "Interaccion", 500, 440, 330, L(
        "<u>+ ESTRELLAS_LE_GUSTO: int = 4</u>", "- porcentajeVisto: int",
        "- estrellas: Integer", "- fecha: LocalDate"), L(
        "+ leGusto(): boolean", "+ isCalificada(): boolean"), "modelo")
    pel, _ = clase(h, "Pelicula", 990, 410, 320, L(
        "- titulo: String {único}", "- generos: List<String>", "- califEdad: int",
        "- duracionMin: int", "- anio: int", "- fechaAgregada: LocalDate", "- sinopsis: String"), L(
        "+ tieneGenero(genero: String): boolean"), "modelo")
    est, _ = clase(h, "EstadisticaPelicula", 1370, 410, 290, L(
        "- vistas: int", "- promedioVisto: double", "- promedioEstrellas: double",
        "- calificaciones: int", "- puesto: int"), [], "modelo")

    rec, _ = clase(h, "Recomendador", 40, 850, 360, [], L(
        "+ evaluarNoVistas(usuario: Usuario): List<Evaluacion>",
        "+ peliculasRecomendadas(usuario: Usuario): List<Evaluacion>",
        "+ evaluarVista(propia: Interaccion): Evaluacion"), "reglas")
    arb, _ = clase(h, "ArbolDecision", 470, 850, 300, [], L(
        "+ evaluar(caso: Caso): Evaluacion", "+ getEtapas(): List<EtapaArbol>", "+ contarNodos(): int"), "reglas")
    eta, _ = clase(h, "EtapaArbol", 850, 850, 320, L(
        "- nombre: String", "- descripcion: String", "- maximo: int"), L(
        "+ recorrer(caso: Caso, camino: List<Paso>): NodoHoja"), "reglas")
    nodo, _ = clase(h, "Nodo", 1300, 850, 260, L("- texto: String"), L(
        "+ esHoja(): boolean {abstract}", "+ contarNodos(): int {abstract}"), "reglas", abstracta=True)
    preg, _ = clase(h, "NodoPregunta", 1130, 1110, 270, L("- condicion: Predicate<Caso>"), L(
        "+ responder(caso: Caso): boolean", "+ getSi(): Nodo", "+ getNo(): Nodo"), "reglas")
    hojan, _ = clase(h, "NodoHoja", 1430, 1110, 230, L("- puntos: int", "- descarta: boolean"), L(
        "+ getPuntos(): int", "+ isDescarta(): boolean"), "reglas")
    caso, _ = clase(h, "Caso", 40, 1230, 360, L(
        "- usuario: Usuario", "- pelicula: Pelicula",
        "- coincidencias: int", "- apta: boolean", "- porcentajeVisto: double", "- estrellas: double",
        "- calificaciones: int", "- puesto: int", "- datosPropios: boolean"), L(
        "<u>+ noVista(u, p, gustos, est): Caso</u>", "<u>+ vista(u, p, gustos, propia, est): Caso</u>",
        "+ getCuartosRedondeados(): int", "+ getEstrellasRedondeadas(): int"), "reglas")
    eva, _ = clase(h, "Evaluacion", 470, 1110, 300, L(
        "<u>+ UMBRAL: int = 6</u>", "- descartada: boolean", "- puntosVisualizacion: int",
        "- puntosCalificacion: int", "- puntosPopularidad: int"), L(
        "+ getTotal(): int", "+ isRecomendada(): boolean", "+ getClasificacion(): String"), "reglas")
    paso, _ = clase(h, "Paso", 850, 1110, 230, L(
        "+ etapa: String", "+ texto: String", "+ respuesta: String", "+ hoja: boolean"), [], "reglas",
        estereotipo="record")
    gus, _ = clase(h, "GustosEfectivos", 110, 1000, 290, [], L(
        "<u>+ de(usuario, interacciones, excluir): Set<String></u>"), "reglas")
    mez, _ = clase(h, "OrdenamientoMezcla", 40, 1110, 400, [], L(
        "<u>+ ordenar(lista: List<T>, criterio: Comparator<T>): List<T></u>"), "reglas")

    # relaciones hoja 1 (rol y multiplicidad junto al extremo de destino)
    h.arista(dm, usu, ASOC, etiquetas=[("usuarios  0..*", 0.75, 40)], puntos=[(190, 330)])
    h.arista(dm, inter, ASOC, etiquetas=[("interacciones  0..*", 0.8, 0)], puntos=[(420, 230), (665, 400)])
    h.arista(dm, pel, ASOC, etiquetas=[("peliculas  0..*", 0.85, 0)], puntos=[(420, 290), (1150, 380)])
    h.arista(dm, est, ASOC, etiquetas=[("estadisticas  0..*", 0.9, 0)], puntos=[(420, 310), (1515, 395)])
    h.arista(dm, calc, DEPEND, valor="«usa»")
    h.arista(dm, exc, DEPEND, valor="«lanza»", puntos=[(420, 225)])
    h.arista(exc, rte, HERENCIA)
    h.arista(usu, cue, COMPOS, etiquetas=[("1", -0.75, 12), ("cuenta  1", 0.65, 12)])
    h.arista(cue, inter, ASOC, etiquetas=[("historial  0..*", 0.85, 0)], puntos=[(665, 700)])
    h.arista(inter, usu, ASOC, etiquetas=[("usuario  1", 0.7, -10)], puntos=[(420, 470), (420, 470)])
    h.arista(inter, pel, ASOC, etiquetas=[("pelicula  1", 0.7, -10)])
    h.arista(est, pel, ASOC, etiquetas=[("pelicula  1", 0.6, -10)], puntos=[(1340, 470)])

    h.arista(rec, dm, ASOC, etiquetas=[("dm  1", 0.9, 14)], puntos=[(28, 875), (28, 120)])
    h.arista(rec, arb, ASOC, etiquetas=[("arbol  1", 0.6, -10)])
    h.arista(rec, gus, DEPEND + "exitX=0.6;exitY=1;entryX=0.5;entryY=0;", valor="«usa»")
    h.arista(rec, mez, DEPEND + "exitX=0.05;exitY=1;entryX=0.05;entryY=0;", valor="«usa»")
    h.arista(arb, eta, COMPOS, etiquetas=[("etapas  4", 0.6, -12)])
    h.arista(arb, eva, DEPEND, valor="«crea»")
    h.arista(eta, nodo, ASOC, etiquetas=[("raiz  1", 0.6, -10)])
    h.arista(eta, paso, DEPEND, valor="«crea»")
    h.arista(preg, nodo, HERENCIA, puntos=[(1265, 1060), (1430, 1060)])
    h.arista(hojan, nodo, HERENCIA, puntos=[(1545, 1060), (1430, 1060)])
    h.arista(preg, nodo, ASOC + "exitX=0.18;exitY=0;entryX=0.15;entryY=1;",
             etiquetas=[("si, no  2", 0.8, -14)], puntos=[(1179, 1010), (1339, 1010)])
    h.arista(eva, caso, ASOC + "exitX=0;exitY=0.5;entryX=1;entryY=0.4;", etiquetas=[("caso  1", 0.8, -10)])
    h.arista(eva, paso, ASOC, etiquetas=[("pasos  0..*", 0.55, -10)])
    leyenda_uml(h, 1150, 1460)

    # ------------------------------------------------------------- hoja 2
    h2 = Hoja("2 Aprendizaje (J48 de Weka e ID3)", 2060, 1300)
    paquete(h2, "com.streamflix.ia", 20, 20, 1300, 1000, "ia")
    paquete(h2, "com.streamflix.weka  (modelo principal)", 1340, 20, 340, 1000, "weka")
    paquete(h2, "com.streamflix.app  /  com.streamflix.guia", 20, 1040, 1660, 240, "app")

    mp, _ = clase(h2, "ModeloPrediccion", 480, 60, 400, [], L(
        "+ getNombre(): String", "+ entrenar(peliculas, entrenamiento: List<Interaccion>): void",
        "+ predecirLeGusto(caso: Interaccion): boolean"), "ia", estereotipo="interface")
    may, _ = clase(h2, "ModeloMayoritario", 40, 260, 250, L("- respuesta: boolean"), [], "ia")
    mreg, _ = clase(h2, "ModeloReglas", 320, 260, 280, L(
        "- estadisticas: Map<String, EstadisticaPelicula>"), [], "ia")
    mid3, _ = clase(h2, "ModeloID3", 640, 260, 280, L(
        "- nombre: String", "- minEjemplos: int", "- minGanancia: double"), [], "ia")
    j48m, _ = clase(h2, "ModeloWekaJ48", 1360, 60, 300, L(
        "- nombre: String", "- podar: boolean", "- minNumObj: int", "- confianza: float"), L(
        "+ getArbol(): ArbolJ48"), "weka")
    aj48, _ = clase(h2, "ArbolJ48", 1360, 280, 300, L(
        "<u>+ CONFIANZA_DEFECTO: float = 0.25</u>", "<u>+ MIN_OBJ_DEFECTO: int = 2</u>",
        "- atributos: List<String>", "- podar: boolean", "- minNumObj: int", "- confianza: float",
        "- estructura: Instances"), L(
        "+ entrenar(ejemplos: List<Ejemplo>): void", "+ evaluarEnEntrenamiento(): Evaluation",
        "+ predecir(valores: String[]): String", "+ probabilidadSi(valores: String[]): double",
        "+ camino(valores: String[]): List<String>", "+ raiz(): String",
        "+ contarHojas(): int", "+ contarNodos(): int", "+ profundidad(): int",
        "+ imprimir(): String", "+ configuracion(): String"), "weka")
    j48, _ = clase(h2, "J48 (Weka 3.8.6)", 1400, 700, 220, [], [], "weka", estereotipo="biblioteca", ref=True)

    id3, _ = clase(h2, "ArbolID3", 640, 450, 400, L(
        "<u>+ SI: String = \"Sí\"</u>", "<u>+ NO: String = \"No\"</u>", "- atributos: List<String>",
        "- dominios: Map<String, List<String>>", "- minEjemplos: int", "- minGanancia: double"), L(
        "<u>+ calcularEntropia(datos: List<Ejemplo>): double</u>",
        "+ ganancia(datos, atributo: String): double",
        "+ elegirMejorAtributo(datos, candidatos): String",
        "+ entrenar(datos: List<Ejemplo>): void", "- construir(datos, disponibles, ...): NodoID3",
        "+ predecir(valores: String[]): String", "+ probabilidadSi(valores: String[]): double",
        "+ simplificar(): int"), "ia")
    nid3, _ = clase(h2, "ArbolID3.NodoID3", 1100, 640, 210, L(
        "- atributo: String", "- prediccion: String", "- cantSi: int", "- cantNo: int",
        "- entropia: double", "- ganancia: double", "- probabilidadSi: double", "- vacia: boolean"), L(
        "+ esHoja(): boolean"), "ia")
    ce, _ = clase(h2, "ConstructorEjemplos", 40, 450, 400, L(
        "<u>+ ATRIBUTOS: List<String></u>", "<u>+ DOMINIOS: Map<String, List<String>></u>"), L(
        "+ ejemplo(i: Interaccion): Ejemplo", "+ valores(u: Usuario, p: Pelicula): String[]"), "ia")
    ej, _ = clase(h2, "Ejemplo", 40, 650, 260, L("+ valores: String[]", "+ clase: String"),
                  L("+ valor(columna: int): String"), "ia", estereotipo="record")
    vc, _ = clase(h2, "ValidacionCruzada", 340, 800, 420, [], L(
        "<u>+ particionar(datos, k: int, semilla: long): List<List<Interaccion>></u>",
        "<u>+ evaluar(modelo, peliculas, pliegues): Resultado</u>"), "ia")
    mc, _ = clase(h2, "MatrizConfusion", 820, 800, 260, L(
        "- verdaderosPositivos: int", "- falsosPositivos: int", "- verdaderosNegativos: int",
        "- falsosNegativos: int"), L("+ exactitud(): double", "+ precision(): double",
                                     "+ sensibilidad(): double", "+ f1(): double"), "ia")

    r_inter, _ = clase(h2, "Interaccion  (hoja 1)", 340, 950, 200, [], [], "ref", ref=True)
    r_arbol, _ = clase(h2, "ArbolDecision  (hoja 1)", 60, 170, 200, [], [], "ref", ref=True)

    app, _ = clase(h2, "PrediccionStreamFlix", 60, 1080, 420, L(
        "<u>~ PLIEGUES: int = 5</u>", "<u>~ J48_MIN_OBJ: int = 2</u>", "<u>~ J48_CONFIANZA: float = 0.25</u>",
        "<u>~ MIN_EJEMPLOS: int = 60</u>", "<u>~ MIN_GANANCIA: double = 0.01</u>"), L(
        "<u>+ main(args: String[]): void</u>", "<u>~ nuevoJ48(): ArbolJ48</u>"), "app")
    guia, _ = clase(h2, "GuiaID3Puro", 1000, 1080, 640, [], L(
        "<u>+ calcularEntropia(datos: List<String[]>): double</u>",
        "<u>+ construirArbolID3(datos, atributos): Nodo</u>",
        "<u>+ predecir(nodo: Nodo, edad: String, descuento: String): String</u>",
        "<u>+ main(args: String[]): void</u>",
        "(réplica corregida del código de la Guía Práctica, con los 10 clientes)"), "app")

    for impl in (may, mreg, mid3):
        h2.arista(impl, mp, REALIZA, puntos=[])
    h2.arista(j48m, mp, REALIZA, puntos=[])
    h2.arista(mid3, id3, ASOC, etiquetas=[("arbol  1", 0.6, 14)])
    h2.arista(mid3, ce, ASOC, etiquetas=[("constructor  1", 0.6, -10)], puntos=[(780, 420), (240, 420)])
    h2.arista(j48m, ce, ASOC + "exitX=0;exitY=0.85;", etiquetas=[("constructor  1", 0.85, -10)],
              puntos=[(1330, 210), (1330, 435), (240, 435)])
    h2.arista(j48m, aj48, ASOC, etiquetas=[("arbol  1", 0.6, 14)])
    h2.arista(aj48, j48, ASOC, etiquetas=[("j48  1", 0.6, 14)])
    h2.arista(mreg, r_arbol, ASOC, etiquetas=[("arbol  1", 0.5, -10)])
    h2.arista(id3, nid3, COMPOS, etiquetas=[("raiz  1", 0.6, -10)])
    h2.arista(nid3, nid3, ASOC, etiquetas=[("ramas  0..*", 0.5, -12)],
              puntos=[(1330, 700), (1330, 600), (1205, 600)])
    h2.arista(id3, ej, DEPEND + "exitX=0;exitY=0.85;entryX=1;entryY=0.5;", valor="«usa»")
    h2.arista(ce, ej, DEPEND, valor="«crea»")
    h2.arista(ce, r_inter, DEPEND + "exitX=0;exitY=0.5;entryX=0;entryY=0.5;", valor="«lee»",
              puntos=[(28, 508), (28, 968)])
    h2.arista(vc, mp, DEPEND + "exitX=0.62;exitY=0;entryX=1;entryY=0.8;", valor="«usa»",
              puntos=[(600, 785), (1070, 785), (1070, 150)])
    h2.arista(vc, mc, DEPEND, valor="«crea»")
    h2.arista(app, vc, DEPEND, valor="«usa»", puntos=[(550, 1060)])
    leyenda_uml(h2, 1700, 20, 340, 300)
    guardar("Diagrama de Clases.drawio", [h, h2])


# =====================================================================================
# 2. DIAGRAMA DE FLUJO (ISO 5807)
# =====================================================================================
TERMINAL = f"rounded=1;whiteSpace=wrap;html=1;arcSize=50;fillColor=#d5e8d4;strokeColor=#82b366;fontSize=12;{FUENTE}"
PROCESO = f"rounded=0;whiteSpace=wrap;html=1;fillColor=#dae8fc;strokeColor=#6c8ebf;fontSize=12;{FUENTE}"
PREDEF = f"shape=process;whiteSpace=wrap;html=1;backgroundOutline=1;size=0.07;fillColor=#e1d5e7;" \
         f"strokeColor=#9673a6;fontSize=12;{FUENTE}"
DECISION = f"rhombus;whiteSpace=wrap;html=1;fillColor=#fff2cc;strokeColor=#d6b656;fontSize=12;{FUENTE}"
DATOS = f"shape=parallelogram;perimeter=parallelogramPerimeter;whiteSpace=wrap;html=1;fixedSize=1;size=18;" \
        f"fillColor=#f5f5f5;strokeColor=#666666;fontSize=12;{FUENTE}"
DOCUMENTO = f"shape=document;whiteSpace=wrap;html=1;boundedLbl=1;size=0.2;fillColor=#f5f5f5;" \
            f"strokeColor=#666666;fontSize=12;{FUENTE}"
CONECTOR = f"ellipse;whiteSpace=wrap;html=1;aspect=fixed;fillColor=#ffffff;strokeColor=#000000;fontSize=12;{FUENTE}"
NOTA = f"shape=note;whiteSpace=wrap;html=1;size=14;align=left;spacingLeft=8;fillColor=#ffffff;" \
       f"strokeColor=#999999;fontSize=11;{FUENTE}"
FLECHA = f"endArrow=block;endFill=1;html=1;rounded=0;edgeStyle=orthogonalEdgeStyle;fontSize=12;{FUENTE}"


def diagrama_flujo():
    h = Hoja("Flujo del programa de prediccion", 1100, 1900)
    cx = 430  # eje central
    W, H = 300, 60

    def caja(texto, y, estilo, w=W, hh=H, x=None):
        return h.vertice(texto, (x if x is not None else cx - w // 2), y, w, hh, estilo)

    ini = caja("<b>Inicio</b>", 20, TERMINAL, 160, 44)
    leer = caja("Leer <b>streamflix.csv</b><br>(único archivo: 18 columnas, sin ID, separador ;)", 100, DATOS, 320, 64)
    valido = caja("¿Todas las filas<br>cumplen las reglas?", 200, DECISION, 200, 110)
    error = h.vertice("Mostrar la línea y<br>el motivo del error", 720, 215, 220, 80, DOCUMENTO)
    fin_err = h.vertice("<b>Fin</b>", 760, 340, 140, 44, TERMINAL)
    rec = caja("Reconstruir objetos: 1 Usuario por nombre_usuario, 1 Película por título;<br>"
               "historial de cada Cuenta; estadísticas y ranking", 350, PROCESO, 380, 70)
    ejem = caja("Construir la tabla de ejemplos:<br>7 atributos conocidos antes de ver la película<br>"
                "+ clase le_gusto (Sí si 4-5 estrellas)", 460, PROCESO, 380, 80)
    ent = caja("Calcular entropía H(S), ganancia (ID3)<br>y razón de ganancia (J48) de cada atributo", 580, PROCESO, 380, 64)
    id3 = caja("<b>Entrenar el árbol J48</b> con Weka (buildClassifier)<br>y compararlo con el ID3", 685, PREDEF, 380, 64)
    vc = caja("<b>Validación cruzada</b> de 5 pliegues:<br>línea base, reglas, ID3 y configuraciones de J48", 790, PREDEF, 380, 64)
    met = h.vertice("Tabla de exactitud,<br>precisión, sensibilidad, F1", 720, 790, 240, 70, DOCUMENTO)
    usu = caja("Elegir el usuario a recomendar", 895, DATOS, 300, 56)
    hay = caja("¿Quedan películas<br>no vistas?", 990, DECISION, 200, 110)
    apta = caja("¿Es apta para<br>su edad?", 1140, DECISION, 180, 100)
    prob = caja("J48: recorrer el árbol con sus 7 atributos<br>→ P(le gustará) y predicción Sí/No",
                1280, PROCESO, 380, 64)
    reg = caja("<b>Árbol de reglas</b>: 4 etapas, total 0-10<br>ver «Arbol de decision (reglas)»",
               1380, PREDEF, 380, 64)
    a_con = h.vertice("A", cx - 20, 1475, 40, 40, CONECTOR)
    orden = h.vertice("Ordenar candidatas por P(Sí)<br>(mayor primero)", 700, 1015, 260, 60, PROCESO)
    mostrar = h.vertice("Lista de recomendaciones<br>J48 + decisión de reglas", 700, 1120, 260, 70, DOCUMENTO)
    nuevos = h.vertice("Predecir <b>datos nuevos</b>: usuario y película<br>que no están en el CSV (J48 + reglas)", 690, 1230, 280, 70, PROCESO)
    fin = h.vertice("<b>Fin</b>", 760, 1345, 140, 44, TERMINAL)
    a_con2 = h.vertice("A", 160, 1010, 40, 40, CONECTOR)
    excl = h.vertice("Descartar<br>(no se recomienda)", 90, 1160, 180, 60, PROCESO)

    h.arista(ini, leer, FLECHA)
    h.arista(leer, valido, FLECHA)
    h.arista(valido, error, FLECHA, valor="No")
    h.arista(error, fin_err, FLECHA)
    h.arista(valido, rec, FLECHA, valor="Sí")
    h.arista(rec, ejem, FLECHA)
    h.arista(ejem, ent, FLECHA)
    h.arista(ent, id3, FLECHA)
    h.arista(id3, vc, FLECHA)
    h.arista(vc, met, FLECHA)
    h.arista(vc, usu, FLECHA)
    h.arista(usu, hay, FLECHA)
    h.arista(hay, apta, FLECHA, valor="Sí")
    h.arista(apta, prob, FLECHA, valor="Sí")
    h.arista(apta, excl, FLECHA, valor="No")
    h.arista(excl, a_con2, FLECHA)
    h.arista(prob, reg, FLECHA)
    h.arista(reg, a_con, FLECHA)
    h.arista(a_con2, hay, FLECHA)
    h.arista(hay, orden, FLECHA, valor="No")
    h.arista(orden, mostrar, FLECHA)
    h.arista(mostrar, nuevos, FLECHA)
    h.arista(nuevos, fin, FLECHA)

    h.vertice("<b>Conector A</b>: el círculo A de abajo continúa en el círculo A de arriba "
              "(vuelve a preguntar si quedan películas).", 60, 1480, 300, 60, NOTA)
    h.vertice("<b>Símbolos ISO 5807</b><br>Óvalo: inicio / fin<br>Paralelogramo: entrada de datos<br>"
              "Rectángulo: proceso<br>Rombo: decisión (Sí / No)<br>Rectángulo con barras: proceso predefinido "
              "(tiene su propio diagrama)<br>Documento (borde ondulado): salida impresa o archivo<br>"
              "Círculo: conector", 700, 1450, 330, 170, NOTA)
    h.vertice("<b>Filtros</b>: aquí solo se pasan películas aptas para la edad (nunca se ofrece una no apta). "
              "Dentro del árbol de reglas el orden es el de su diagrama: 1.º género en común, 2.º edad. "
              "El J48 no descarta: estima la probabilidad.", 60, 1570, 300, 110, NOTA)
    guardar("Diagrama de flujo.drawio", [h])


# =====================================================================================
# 3. ARBOL DE DECISION DEL EQUIPO (REGLAS)
# =====================================================================================
PREGUNTA = f"rhombus;whiteSpace=wrap;html=1;fillColor=#fff2cc;strokeColor=#d6b656;fontSize=11;{FUENTE}"
HOJA_PTS = f"rounded=1;whiteSpace=wrap;html=1;fillColor=#d5e8d4;strokeColor=#82b366;fontSize=12;fontStyle=1;{FUENTE}"
HOJA_NO = f"rounded=1;whiteSpace=wrap;html=1;fillColor=#f8cecc;strokeColor=#b85450;fontSize=12;fontStyle=1;{FUENTE}"
HOJA_SI = f"rounded=1;whiteSpace=wrap;html=1;fillColor=#60a917;strokeColor=#2D7600;fontColor=#ffffff;fontSize=13;fontStyle=1;{FUENTE}"
RAIZ = f"rounded=1;whiteSpace=wrap;html=1;fillColor=#dae8fc;strokeColor=#6c8ebf;fontSize=12;fontStyle=1;{FUENTE}"
ETAPA = f"rounded=0;whiteSpace=wrap;html=1;fillColor=none;dashed=1;strokeColor=#999999;verticalAlign=top;" \
        f"align=left;spacingLeft=8;fontSize=12;fontStyle=1;{FUENTE}"
RAMA = f"endArrow=block;endFill=1;html=1;rounded=0;edgeStyle=orthogonalEdgeStyle;fontSize=11;fontStyle=1;{FUENTE}"
SUMA_ETAPA = "endArrow=block;endFill=1;endSize=5;html=1;rounded=0;edgeStyle=orthogonalEdgeStyle;" \
             "strokeColor=#82b366;"


def diagrama_reglas():
    h = Hoja("Arbol de reglas del equipo", 1150, 1250)
    h.vertice("ETAPA 1 — FILTROS", 250, 90, 640, 330, ETAPA)
    raiz = h.vertice("Película que el usuario aún no vio", 420, 20, 300, 50, RAIZ)
    g = h.vertice("¿Tiene al menos un género<br>en común con sus gustos?", 470, 110, 200, 100, PREGUNTA)
    a = h.vertice("¿Es apta para<br>su edad?", 480, 240, 180, 90, PREGUNTA)
    ng = h.vertice("No recomendar", 730, 135, 140, 50, HOJA_NO)
    na = h.vertice("No recomendar", 730, 260, 140, 50, HOJA_NO)
    pasa = h.vertice("Pasa los filtros", 500, 360, 140, 44, RAIZ)
    h.arista(raiz, g, RAMA)
    h.arista(g, a, RAMA, valor="Sí")
    h.arista(g, ng, RAMA, valor="No")
    h.arista(a, na, RAMA, valor="No")
    h.arista(a, pasa, RAMA, valor="Sí")
    h.vertice("<b>Entradas</b> (película no vista):<br>• Gustos = géneros preferidos + géneros de lo que le gustó<br>"
              "• Visualización y estrellas = promedio de los demás usuarios<br>• Puesto = ranking por vistas",
              20, 110, 220, 150, NOTA)

    def columna(x0, titulo, preguntas, puntos_si, puntos_no, maximo):
        h.vertice(titulo, x0 - 10, 450, 350, 600, ETAPA)
        ids = []
        y = 490
        for texto in preguntas:
            ids.append(h.vertice(texto, x0, y, 190, 80, PREGUNTA))
            y += 105
        hojas_si = []
        for k, idp in enumerate(ids):
            hs = h.vertice("+" + str(puntos_si[k]), x0 + 240, 505 + 105 * k, 60, 50, HOJA_PTS)
            h.arista(idp, hs, RAMA, valor="Sí")
            hojas_si.append(hs)
        for k in range(len(ids) - 1):
            h.arista(ids[k], ids[k + 1], RAMA, valor="No")
        cero = h.vertice("+" + str(puntos_no), x0 + 65, y, 60, 44, HOJA_PTS)
        h.arista(ids[-1], cero, RAMA, valor="No")
        aporte = h.vertice(f"Aporte: 0 a {maximo} puntos", x0 + 20, 995, 230, 36, RAIZ)
        # cada hoja de puntos termina en el aporte de su etapa
        for hs in hojas_si:
            h.arista(hs, aporte, SUMA_ETAPA + "exitX=1;exitY=0.5;entryX=1;entryY=0.5;")
        h.arista(cero, aporte, SUMA_ETAPA + "exitX=0.5;exitY=1;entryX=0.4;entryY=0;")
        return ids, hojas_si, cero, aporte

    v_ids, _, _, v_ap = columna(40, "ETAPA 2 — VISUALIZACIÓN",
                                ["¿Cuartos redondeados = 4?", "¿Cuartos redondeados = 3?",
                                 "¿Cuartos redondeados = 2?", "¿Cuartos redondeados = 1?"], [4, 3, 2, 1], 0, 4)
    c_ids, _, _, c_ap = columna(410, "ETAPA 3 — CALIFICACIÓN",
                                ["¿Estrellas redondeadas<br>son 4 o 5?", "¿Estrellas redondeadas<br>son 2 o 3?",
                                 "¿Estrellas redondeadas<br>son 1?"], [3, 2, 1], 0, 3)
    p_ids, _, _, p_ap = columna(780, "ETAPA 4 — POPULARIDAD",
                                ["¿Está entre las<br>3 más vistas?", "¿Está entre las<br>10 más vistas?"], [3, 2], 0, 3)
    for primero in (v_ids[0], c_ids[0], p_ids[0]):
        h.arista(pasa, primero, RAMA)
    suma = h.vertice("Sumar visualización + calificación + popularidad (0 a 10)", 330, 1070, 480, 40, RAIZ)
    h.arista(v_ap, suma, RAMA + "exitX=0.5;exitY=1;entryX=0;entryY=0.5;")
    h.arista(c_ap, suma, RAMA + "exitX=0.5;exitY=1;entryX=0.5;entryY=0;")
    h.arista(p_ap, suma, RAMA + "exitX=0.5;exitY=1;entryX=1;entryY=0.5;")
    umbral = h.vertice("¿Total ≥ 6?", 495, 1130, 150, 80, PREGUNTA)
    h.arista(suma, umbral, RAMA)
    si = h.vertice("Recomendar", 720, 1145, 150, 50, HOJA_SI)
    no = h.vertice("No recomendar", 270, 1145, 150, 50, HOJA_NO)
    h.arista(umbral, si, RAMA, valor="Sí")
    h.arista(umbral, no, RAMA, valor="No")
    h.vertice("<b>Redondeo</b> (Java Math.round, la mitad sube):<br>cuartos = round(% visto / 25)<br>"
              "estrellas = round(promedio); sin calificaciones = 0<br><b>Ejemplo</b>: 90 % → 3.6 → 4 (+4); "
              "3.5★ → 4 (+3); puesto 25 (+0) = 7 → Recomendar<br><b>Tamaño</b>: 26 nodos = 11 preguntas + 15 hojas",
              880, 1080, 260, 150, NOTA)
    guardar("Arbol de decision (reglas).drawio", [h])


# =====================================================================================
# 4. ARBOL ID3 APRENDIDO (resultado del programa con streamflix.csv)
# =====================================================================================
NODO_ID3 = f"rounded=1;whiteSpace=wrap;html=1;fillColor=#dae8fc;strokeColor=#6c8ebf;fontSize=11;{FUENTE}"
HOJA_ID3_SI = f"rounded=1;whiteSpace=wrap;html=1;fillColor=#d5e8d4;strokeColor=#82b366;fontSize=11;{FUENTE}"
HOJA_ID3_NO = f"rounded=1;whiteSpace=wrap;html=1;fillColor=#f8cecc;strokeColor=#b85450;fontSize=11;{FUENTE}"
RAMA_ID3 = f"endArrow=block;endFill=1;html=1;rounded=0;fontSize=11;fontStyle=1;{FUENTE}"
TABLA = f"text;html=1;whiteSpace=wrap;align=left;verticalAlign=top;spacing=8;fillColor=#ffffff;" \
        f"strokeColor=#999999;fontSize=11;{FUENTE}"


def diagrama_id3():
    h = Hoja("Arbol ID3 aprendido", 1420, 1100)

    def nodo(pregunta, si, no, hh, gan, x, y):
        return h.vertice(f"<b>{pregunta}</b><br>Sí {si} / No {no}<br>H = {hh:.3f} · ganancia = {gan:.3f}",
                         x, y, 210, 66, NODO_ID3)

    def hoja(resp, si, no, x, y):
        estilo = HOJA_ID3_SI if resp == "Sí" else HOJA_ID3_NO
        return h.vertice(f"<b>{resp}</b><br>Sí {si} / No {no}<br>P(Sí) = {(si + 1) / (si + no + 2):.0%}",
                         x, y, 120, 62, estilo)

    def vacia(resp, x, y):
        estilo = HOJA_ID3_SI if resp == "Sí" else HOJA_ID3_NO
        return h.vertice(f"<b>{resp}</b><br>sin ejemplos<br>(mayoría del padre)", x, y, 120, 62,
                         estilo + "dashed=1;")

    raiz = nodo("¿coincidencia_genero?", 376, 1193, 0.794, 0.197, 560, 40)
    ninguna = hoja("No", 35, 767, 150, 200)
    una = nodo("¿finalizacion_otros?", 270, 402, 0.972, 0.162, 400, 200)
    varias = nodo("¿finalizacion_otros?", 71, 24, 0.815, 0.083, 960, 200)
    u_alta = hoja("Sí", 158, 71, 100, 370)
    u_media = nodo("¿popularidad?", 102, 220, 0.901, 0.025, 280, 370)
    u_baja = hoja("No", 10, 111, 520, 370)
    u_sin = vacia("No", 660, 370)
    v_alta = hoja("Sí", 29, 10, 840, 370)
    v_media = hoja("Sí", 35, 5, 980, 370)
    v_baja = hoja("No", 7, 9, 1120, 370)
    v_sin = vacia("Sí", 1260, 370)
    p_alta = hoja("No", 0, 2, 100, 540)
    p_media = nodo("¿duracion?", 39, 47, 0.994, 0.065, 280, 540)
    p_baja = hoja("No", 63, 171, 520, 540)
    d_corta = hoja("No", 7, 13, 160, 710)
    d_media = hoja("No", 17, 28, 315, 710)
    d_larga = hoja("Sí", 15, 6, 470, 710)
    for o, d, t in [(raiz, ninguna, "Ninguna"), (raiz, una, "Una"), (raiz, varias, "Varias"),
                    (una, u_alta, "Alta"), (una, u_media, "Media"), (una, u_baja, "Baja"), (una, u_sin, "SinDatos"),
                    (varias, v_alta, "Alta"), (varias, v_media, "Media"), (varias, v_baja, "Baja"),
                    (varias, v_sin, "SinDatos"),
                    (u_media, p_alta, "Alta"), (u_media, p_media, "Media"), (u_media, p_baja, "Baja"),
                    (p_media, d_corta, "Corta"), (p_media, d_media, "Media"), (p_media, d_larga, "Larga")]:
        h.arista(o, d, RAMA_ID3, valor=t)

    h.vertice("<b>Ganancia en la raíz</b> (1 569 ejemplos, H(S) = 0.7944 bits)<br>"
              "<table cellpadding='2'><tr><td><b>Atributo</b></td><td><b>H después</b></td><td><b>Ganancia</b></td></tr>"
              "<tr><td>coincidencia_genero</td><td>0.5979</td><td><b>0.1965</b> ← raíz</td></tr>"
              "<tr><td>finalizacion_otros</td><td>0.7390</td><td>0.0554</td></tr>"
              "<tr><td>valoracion_otros</td><td>0.7585</td><td>0.0360</td></tr>"
              "<tr><td>popularidad</td><td>0.7800</td><td>0.0144</td></tr>"
              "<tr><td>duracion</td><td>0.7905</td><td>0.0040</td></tr>"
              "<tr><td>grupo_edad</td><td>0.7935</td><td>0.0010</td></tr>"
              "<tr><td>antiguedad</td><td>0.7942</td><td>0.0003</td></tr></table>",
              20, 830, 400, 230, TABLA)
    h.vertice("<b>Cómo se obtuvo</b><br>• ID3 en Java puro (ArbolID3) con las 1 569 interacciones de streamflix.csv "
              "(60 usuarios, 120 películas, 376 positivos, 18 columnas sin ID).<br>"
              "• Prepoda: no dividir nodos con menos de 60 ejemplos ni con ganancia &lt; 0.01.<br>"
              "• Se juntan ramas que responden lo mismo (no cambia ninguna predicción).<br>"
              "• Resultado: 18 nodos, 13 hojas, profundidad 4 (sin poda serían 514 nodos).<br>"
              "• P(Sí) con Laplace: (Sí + 1) / (total + 2).<br>"
              "• Validación cruzada 5 pliegues: 84.3 % de exactitud<br>"
              "&nbsp;&nbsp;(línea base 76.0 %, reglas 63.6 %, J48 principal 83.9 %).<br>"
              "• Este árbol es la COMPARACIÓN: el modelo que predice es J48 (Weka).",
              440, 830, 430, 220, TABLA)
    h.vertice("<b>Leyenda</b><br>Azul: pregunta (atributo elegido por mayor ganancia)<br>"
              "Verde: hoja «le gustará» (Sí)<br>Rojo: hoja «no le gustará» (No)<br>"
              "Texto de la flecha: valor del atributo<br>H: entropía del nodo en bits<br>Borde discontinuo: rama sin ejemplos", 890, 830, 280, 150, TABLA)
    guardar("Arbol ID3 aprendido.drawio", [h])


if __name__ == "__main__":
    diagrama_clases()
    diagrama_flujo()
    diagrama_reglas()
    diagrama_id3()
