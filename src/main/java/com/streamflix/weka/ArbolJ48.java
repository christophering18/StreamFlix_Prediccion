package com.streamflix.weka;

import com.streamflix.ia.ArbolID3;
import com.streamflix.ia.Ejemplo;
import weka.classifiers.Evaluation;
import weka.classifiers.trees.J48;
import weka.core.Attribute;
import weka.core.DenseInstance;
import weka.core.Instance;
import weka.core.Instances;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * MODELO PRINCIPAL DE PREDICCIÓN: árbol J48 de Weka (implementación de C4.5), como en la
 * Guía Práctica de la Semana 16 (Bloque IV, ModeloJ48.java).
 *
 * Igual que en la guía:
 *  1. La tabla de ejemplos se convierte a Instances de Weka (atributos nominales + la clase).
 *  2. Se configura J48: setUnpruned, setMinNumObj y setConfidenceFactor.
 *  3. buildClassifier(datos) entrena: Weka calcula la razón de ganancia (Gain Ratio),
 *     divide de forma recursiva y poda el árbol.
 *  4. classifyInstance / distributionForInstance predicen un registro nuevo.
 *
 * Además ofrece lo que usan la consola y la web: probabilidad de "Sí", el camino recorrido,
 * las líneas del árbol (para dibujarlo), cantidad de hojas, tamaño y profundidad.
 */
public final class ArbolJ48 {

    /** Valores por defecto de Weka (-C 0.25 -M 2). */
    public static final float CONFIANZA_DEFECTO = 0.25f;
    public static final int MIN_OBJ_DEFECTO = 2;

    private static final String CLASE = "le_gusto";
    private static final String SANGRIA = "|   ";

    /**
     * Una línea del árbol en texto de Weka, ya separada en partes. Ejemplos:
     * "coincidencia_genero = Una" (pregunta) o "|   duracion = Larga: Sí (40.0/12.0)" (hoja).
     * Si el árbol es una sola hoja, atributo y valor son null.
     */
    public static final class Linea {
        private final int nivel;
        private final String atributo;
        private final String valor;
        private final String hoja;
        private final String detalle;

        Linea(int nivel, String atributo, String valor, String hoja, String detalle) {
            this.nivel = nivel;
            this.atributo = atributo;
            this.valor = valor;
            this.hoja = hoja;
            this.detalle = detalle;
        }

        public int getNivel() { return nivel; }
        public String getAtributo() { return atributo; }
        public String getValor() { return valor; }
        /** "Sí" / "No" si la línea termina en hoja; null si es una pregunta. */
        public String getHoja() { return hoja; }
        public boolean isEsHoja() { return hoja != null; }
        /** Lo que Weka escribe entre paréntesis: "ejemplos" o "ejemplos/errores". */
        public String getDetalle() { return detalle; }
        public String getCondicion() { return atributo == null ? "(todas)" : atributo + " = " + valor; }
    }

    private final List<String> atributos;
    private final boolean podar;
    private final int minNumObj;
    private final float confianza;
    private final Instances estructura;
    private Instances datos;
    private J48 j48;
    private List<Linea> lineas;

    /**
     * @param atributos nombres de los atributos, en el orden de Ejemplo.valores()
     * @param dominios  valores posibles de cada atributo (Weka los necesita para atributos nominales)
     * @param podar     true = setUnpruned(false), el árbol se poda
     * @param minNumObj setMinNumObj: mínimo de ejemplos por hoja
     * @param confianza setConfidenceFactor: menor valor = poda más intensa
     */
    public ArbolJ48(List<String> atributos, Map<String, List<String>> dominios,
                    boolean podar, int minNumObj, float confianza) {
        this.atributos = List.copyOf(atributos);
        this.podar = podar;
        this.minNumObj = minNumObj;
        this.confianza = confianza;
        this.estructura = crearEstructura(atributos, dominios);
    }

    /** J48 con la configuración por defecto de Weka (con poda, -C 0.25 -M 2). */
    public ArbolJ48(List<String> atributos, Map<String, List<String>> dominios) {
        this(atributos, dominios, true, MIN_OBJ_DEFECTO, CONFIANZA_DEFECTO);
    }

    // ------------------------------------------------------------------ entrenamiento

    /** PASO 1 a 4 de la guía: arma las Instances, configura J48 y llama a buildClassifier. */
    public void entrenar(List<Ejemplo> ejemplos) {
        Instances nuevosDatos = new Instances(estructura, ejemplos.size());
        for (Ejemplo e : ejemplos) {
            nuevosDatos.add(instancia(e.valores(), e.clase()));
        }
        try {
            J48 nuevo = new J48();
            nuevo.setUnpruned(!podar);
            nuevo.setMinNumObj(minNumObj);
            if (podar) {
                nuevo.setConfidenceFactor(confianza);
            }
            nuevo.buildClassifier(nuevosDatos);
            datos = nuevosDatos;
            j48 = nuevo;
            lineas = null;
        } catch (Exception e) {
            throw new IllegalStateException("Weka no pudo entrenar J48: " + e.getMessage(), e);
        }
    }

    /**
     * PASO 6 de la guía: exactitud sobre los MISMOS datos de entrenamiento.
     * Solo mide el ajuste; para datos nuevos se usa la validación cruzada.
     */
    public Evaluation evaluarEnEntrenamiento() {
        exigirEntrenado();
        try {
            Evaluation evaluacion = new Evaluation(datos);
            evaluacion.evaluateModel(j48, datos);
            return evaluacion;
        } catch (Exception e) {
            throw new IllegalStateException("Weka no pudo evaluar J48: " + e.getMessage(), e);
        }
    }

    // ------------------------------------------------------------------ predicción

    /** PASO 8 de la guía: devuelve "Sí" o "No". */
    public String predecir(String[] valores) {
        exigirEntrenado();
        try {
            double indice = j48.classifyInstance(instancia(valores, null));
            return estructura.classAttribute().value((int) indice);
        } catch (Exception e) {
            throw new IllegalStateException("Weka no pudo clasificar: " + e.getMessage(), e);
        }
    }

    /** Probabilidad de "Sí" según la hoja a la que llega el registro (distributionForInstance). */
    public double probabilidadSi(String[] valores) {
        exigirEntrenado();
        try {
            double[] distribucion = j48.distributionForInstance(instancia(valores, null));
            return distribucion[estructura.classAttribute().indexOfValue(ArbolID3.SI)];
        } catch (Exception e) {
            throw new IllegalStateException("Weka no pudo clasificar: " + e.getMessage(), e);
        }
    }

    /**
     * Preguntas que se recorren desde la raíz hasta la hoja, por ejemplo
     * ["coincidencia_genero = Una", "finalizacion_otros = Alta"].
     */
    public List<String> camino(String[] valores) {
        List<String> condiciones = new ArrayList<>();
        for (int k : recorrer(valores).indices()) {
            if (lineas().get(k).getAtributo() != null) {
                condiciones.add(lineas().get(k).getCondicion());
            }
        }
        return condiciones;
    }

    /** Posiciones, dentro de lineas(), de las líneas que recorre el registro (sirve para resaltarlas). */
    public List<Integer> indicesDelCamino(String[] valores) {
        return recorrer(valores).indices();
    }

    /** Clase escrita en la hoja a la que llega el registro (debe coincidir con predecir). */
    String etiquetaHoja(String[] valores) {
        return recorrer(valores).hoja();
    }

    private record Recorrido(List<Integer> indices, String hoja) { }

    /** Lee el árbol de arriba hacia abajo: en cada nivel entra solo a la rama que coincide con el registro. */
    private Recorrido recorrer(String[] valores) {
        List<Integer> indices = new ArrayList<>();
        List<Linea> ls = lineas();
        int nivel = 0;
        for (int k = 0; k < ls.size(); k++) {
            Linea l = ls.get(k);
            if (l.getAtributo() == null) { // el árbol es una sola hoja
                indices.add(k);
                return new Recorrido(indices, l.getHoja());
            }
            if (l.getNivel() != nivel) {
                continue; // pertenece a otra rama
            }
            int columna = atributos.indexOf(l.getAtributo());
            if (columna >= 0 && l.getValor().equals(valores[columna])) {
                indices.add(k);
                if (l.isEsHoja()) {
                    return new Recorrido(indices, l.getHoja());
                }
                nivel++;
            }
        }
        return new Recorrido(indices, predecir(valores));
    }

    // ------------------------------------------------------------------ información del árbol

    /** Atributo elegido como raíz (o "(hoja única)" si J48 no dividió). */
    public String raiz() {
        List<Linea> ls = lineas();
        return ls.isEmpty() || ls.get(0).getAtributo() == null ? "(hoja única)" : ls.get(0).getAtributo();
    }

    public int contarHojas() {
        exigirEntrenado();
        return (int) j48.measureNumLeaves();
    }

    /** Nodos totales (preguntas + hojas), lo que Weka llama "Size of the tree". */
    public int contarNodos() {
        exigirEntrenado();
        return (int) j48.measureTreeSize();
    }

    /** Niveles de preguntas desde la raíz hasta la hoja más profunda. */
    public int profundidad() {
        int max = 0;
        for (Linea l : lineas()) {
            if (l.getAtributo() != null) {
                max = Math.max(max, l.getNivel() + 1);
            }
        }
        return max;
    }

    /** Árbol aprendido, en el formato de texto de Weka (System.out.println(arbolJ48) en la guía). */
    public String imprimir() {
        return j48 == null ? "(sin entrenar)" : j48.toString();
    }

    /** Opciones de Weka usadas, por ejemplo "-C 0.25 -M 2" o "-U -M 2". */
    public String configuracion() {
        return podar ? String.format(Locale.ROOT, "-C %.2f -M %d", confianza, minNumObj) : "-U -M " + minNumObj;
    }

    public boolean isPodar() { return podar; }
    public int getMinNumObj() { return minNumObj; }
    public float getConfianza() { return confianza; }
    public List<String> getAtributos() { return atributos; }
    public J48 getJ48() { return j48; }

    /** Líneas del árbol (sin el encabezado "J48 pruned tree" ni el resumen final), en el orden de Weka. */
    public List<Linea> lineas() {
        exigirEntrenado();
        if (lineas == null) {
            List<Linea> nuevas = new ArrayList<>();
            for (String linea : j48.toString().split("\\R")) {
                if (linea.replace(SANGRIA, "").contains(" = ") || linea.startsWith(": ")) {
                    nuevas.add(analizar(linea));
                }
            }
            lineas = Collections.unmodifiableList(nuevas);
        }
        return lineas;
    }

    // ------------------------------------------------------------------ Weka

    /** Cabecera de Weka: atributos nominales con sus valores posibles + la clase le_gusto (Sí / No). */
    static Instances crearEstructura(List<String> atributos, Map<String, List<String>> dominios) {
        ArrayList<Attribute> lista = new ArrayList<>();
        for (String a : atributos) {
            lista.add(new Attribute(a, new ArrayList<>(dominios.get(a))));
        }
        lista.add(new Attribute(CLASE, new ArrayList<>(List.of(ArbolID3.SI, ArbolID3.NO))));
        Instances estructura = new Instances("streamflix_" + CLASE, lista, 0);
        estructura.setClassIndex(lista.size() - 1);
        return estructura;
    }

    /** Un registro para Weka; clase null = desconocida (setMissing), como el nuevoCliente de la guía. */
    private Instance instancia(String[] valores, String clase) {
        DenseInstance inst = new DenseInstance(estructura.numAttributes());
        inst.setDataset(estructura);
        for (int k = 0; k < valores.length; k++) {
            inst.setValue(k, valores[k]);
        }
        if (clase == null) {
            inst.setMissing(estructura.classIndex());
        } else {
            inst.setValue(estructura.classIndex(), clase);
        }
        return inst;
    }

    /** Separa "|   atributo = valor: Sí (40.0/12.0)" en nivel, atributo, valor, hoja y detalle. */
    private static Linea analizar(String linea) {
        int nivel = profundidad(linea);
        String resto = linea.substring(nivel * SANGRIA.length());
        if (resto.startsWith(":")) {
            return new Linea(nivel, null, null, etiqueta(resto.substring(1)), detalle(resto));
        }
        String condicion = resto;
        String hoja = null;
        String detalle = null;
        int dosPuntos = resto.indexOf(": ");
        if (dosPuntos >= 0) {
            hoja = etiqueta(resto.substring(dosPuntos + 1));
            detalle = detalle(resto.substring(dosPuntos + 1));
            condicion = resto.substring(0, dosPuntos);
        }
        int igual = condicion.indexOf(" = ");
        return new Linea(nivel, condicion.substring(0, igual), condicion.substring(igual + 3), hoja, detalle);
    }

    private static int profundidad(String linea) {
        int n = 0;
        while (linea.startsWith(SANGRIA, n * SANGRIA.length())) {
            n++;
        }
        return n;
    }

    /** De " Sí (60.0/10.0)" saca "Sí". */
    private static String etiqueta(String texto) {
        String t = texto.trim();
        int parentesis = t.indexOf(" (");
        return parentesis >= 0 ? t.substring(0, parentesis) : t;
    }

    /** De " Sí (60.0/10.0)" saca "60.0/10.0". */
    private static String detalle(String texto) {
        int abre = texto.indexOf('(');
        int cierra = texto.lastIndexOf(')');
        return abre >= 0 && cierra > abre ? texto.substring(abre + 1, cierra) : "";
    }

    private void exigirEntrenado() {
        if (j48 == null) {
            throw new IllegalStateException("Primero hay que entrenar el árbol J48");
        }
    }
}
