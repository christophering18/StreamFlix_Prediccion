# StreamFlix – Código de predicción (J48 con Weka)

> **Cambio pedido por el profesor (Guía Práctica Semana 16):** el modelo que predice ahora es el árbol **J48 de Weka** (implementación de C4.5). El ID3 en Java puro se mantiene **solo para comparar** los dos árboles.

Proyecto nuevo, hecho **solo** con el material nuevo del curso:

- **Guía Práctica Semana 16: ID3 y J48 con NetBeans y Weka.** Configurar, entrenar, ejecutar e interpretar J48 (`setUnpruned`, `setMinNumObj`, `setConfidenceFactor`, `buildClassifier`, `classifyInstance`) y compararlo con ID3.
- **Guía Práctica: Árboles de Decisión (Algoritmo ID3).** Construir el árbol desde cero en Java puro (se conserva para la comparación).
- **Sesión 02.** Recursividad, árboles binarios, entropía, ganancia de información e ID3.
- **Canva "Avance 2".** Un solo archivo `streamflix.csv`, etiqueta `le_gusto`, árbol de reglas de 4 etapas y reglas de integridad.
- **Indicación del profesor.** El dataset **no lleva columnas de ID**. El usuario se identifica por `nombre_usuario`, la película por `titulo` y cada interacción por el par (`nombre_usuario`, `titulo`).
- **Diagramas del equipo.** Árbol de decisión, diagrama de flujo y diagrama de clases, ya corregidos.

## Cómo abrirlo y ejecutarlo en NetBeans

1. *File → Open Project* → elegir la carpeta `StreamFlix_Prediccion` (tiene el icono de Maven).
2. **Vista interactiva (frontend web):**
   - Opción A: clic derecho al proyecto → *Run Maven →* **Abrir frontend web**.
   - Opción B: abrir `src/main/java/com/streamflix/web/ServidorWeb.java` → clic derecho → **Run File** (`Shift+F6`).
   - Usa el servidor HTTP que ya trae el JDK (no necesita Tomcat ni librerías extra) y abre `http://localhost:8080/` en el navegador. Para detenerlo, presionar el botón **Stop** (cuadro rojo) en la ventana *Output* de NetBeans.
3. **Versión de consola:** clic derecho al proyecto → **Run** (`F6`). Ejecuta `com.streamflix.app.PrediccionStreamFlix`.
   - La primera vez Maven descarga Weka y JUnit, así que necesita internet.
4. Para ver solo el ejemplo de la guía, que usa los 10 clientes, abre `com/streamflix/guia/GuiaID3Puro.java` → clic derecho → **Run File**.
5. Para correr las pruebas: clic derecho al proyecto → **Test** (son 51 pruebas).

Necesita JDK 17 o superior. Funciona todo desde NetBeans sin configurar Tomcat.

## Qué hay en cada carpeta

| Carpeta / archivo | Contenido |
|---|---|
| `src/main/resources/data/streamflix.csv` | **El único dataset**: 1 569 interacciones, 60 usuarios, 120 películas, 376 positivos (le_gusto = 1) y 18 columnas **sin ID** (UTF-8 con BOM para que Excel muestre bien las tildes, separador `;`, géneros con `\|`). |
| `src/main/java/com/streamflix/modelo` | Clases `Usuario`, `Cuenta`, `Pelicula`, `Interaccion` y `EstadisticaPelicula`. |
| `src/main/java/com/streamflix/datos` | `DatasetManager`: carga y valida el CSV y reconstruye los objetos. |
| `src/main/java/com/streamflix/reglas` | Árbol de reglas del equipo: 4 etapas con `Nodo`, `NodoPregunta` y `NodoHoja`, y recorrido recursivo. |
| `src/main/java/com/streamflix/ia` | ID3 en Java puro (`ArbolID3`, para comparar), la tabla de ejemplos, la validación cruzada y las métricas. |
| `src/main/java/com/streamflix/weka` | **Modelo principal**: `ArbolJ48` (Weka J48: entrena, predice, probabilidad, camino, hojas) y `ModeloWekaJ48` (adaptador para la validación cruzada). |
| `src/main/java/com/streamflix/guia` | `GuiaID3Puro`: el código de la guía, corregido. |
| `src/main/java/com/streamflix/web` | **Frontend interactivo**: `ServidorWeb` (servidor HTTP embebido del JDK en `localhost:8080`), `ServicioPrediccion` (API JSON que reutiliza J48, ID3 y reglas) y `Json`. |
| `src/main/resources/web` | Interfaz web de usuario final (`index.html`, `estilos.css`, `app.js`) sin librerías externas: Inicio con recomendaciones personalizadas, Explorar catálogo, Mi historial, selector de perfiles y calificación (internamente usa J48 para recomendar y reentrenar). |
| `src/test/java` | 51 pruebas automáticas (incluye J48 y el servicio web). |
| `diagramas/` | 4 diagramas `.drawio` para abrir en https://app.diagrams.net. |
| `salida/` | Copia en texto de lo que imprime el programa. |
| `herramientas/` | `generar_dataset.py`, `auditar_dataset.py` (verificación independiente) y `generar_diagramas.py`. |

## Cómo predice

**Pregunta que responde:** "¿le gustará esta película a este usuario?". Se considera que le gustó (`le_gusto` = 1) cuando le puso 4 o 5 estrellas.

**Atributos.** Son 7, todos conocidos **antes** de ver la película:

| Atributo | Valores |
|---|---|
| `coincidencia_genero` | Ninguna / Una / Varias |
| `grupo_edad` | Menor / Joven / Adulto |
| `popularidad` | Alta / Media / Baja |
| `valoracion_otros` | Estrellas promedio de los demás usuarios |
| `finalizacion_otros` | Porcentaje visto promedio de los demás usuarios |
| `duracion` | Corta / Media / Larga |
| `antiguedad` | Reciente / Antigua |

- No se usan las estrellas ni el porcentaje visto del propio usuario, porque de ahí sale la respuesta y sería hacer trampa.
- Los atributos que dependen de otros usuarios se calculan sin la propia fila (deja-uno-fuera) y, en la validación, solo con los datos de entrenamiento.

**Algoritmo principal: J48 (C4.5) de Weka**, como `ModeloJ48.java` de la guía de la Semana 16:

1. La tabla de ejemplos se convierte a `Instances` de Weka: 7 atributos nominales + la clase `le_gusto` (Sí / No).
2. Se configura J48: `setUnpruned(false)`, `setMinNumObj(2)`, `setConfidenceFactor(0.25f)` (opciones `-C 0.25 -M 2`, las de Weka por defecto).
   La guía usa `setMinNumObj(1)` porque tiene 10 registros; con 1 569 eso permite hojas de un solo ejemplo. La sección 5 del programa compara las dos configuraciones y otras más (Bloque V de la guía).
3. `buildClassifier` entrena: elige en cada nodo el atributo con mayor **razón de ganancia** (Gain Ratio), divide de forma recursiva y **poda** el árbol.
4. `classifyInstance` / `distributionForInstance` predicen y dan la probabilidad de "Sí". El camino recorrido se lee del árbol en texto de Weka.
5. Cuando la persona califica una película por teclado, se reentrena el J48 con el registro nuevo.

**Diferencia con el ID3 (comparación).** ID3 elige el atributo con mayor **ganancia de información** y no poda. J48 usa la razón de ganancia (solo entre los atributos con ganancia ≥ al promedio) y poda las ramas que no aportan. Por eso pueden salir árboles distintos con los mismos datos; la sección 3 del programa muestra las dos medidas y la sección 4 compara los dos árboles.

**ID3 en Java puro (se conserva para comparar).** Es el ID3 de la guía anterior: entropía H(S), ganancia de cada atributo, división recursiva y predicción recorriendo el árbol.

**Nota sobre el `Id3` de Weka.** La guía de la Semana 16 propone `weka.classifiers.trees.Id3`, pero en `weka-stable 3.8.6` (la versión del `pom.xml`) esa clase **no viene en el núcleo**: está en el paquete aparte *simpleEducationalLearningSchemes*. Por eso la comparación usa nuestro ID3 en Java puro, que hace el mismo cálculo y tiene pruebas.

**Correcciones que se le hicieron al código de la guía de ID3:**

- Sirve para cualquier lista de atributos.
- Crea una rama por cada valor posible. Una rama sin ejemplos se vuelve hoja con la mayoría del padre, como en Quinlan.
- Si llega un valor que el árbol no conoce, ya no lanza `NullPointerException`.
- Tiene prepoda opcional.

## Resultados (validación cruzada de 5 pliegues, los mismos para todos los modelos)

> Estas cifras son de la versión anterior. Las configuraciones nuevas de J48 ("config. guía -M 1" y "poda intensa -C 0.10") se imprimen en la sección 5 al ejecutar el programa: copiar aquí sus valores después de correrlo.

| Modelo | Exactitud | Precisión | Sensibilidad | F1 |
|---|---|---|---|---|
| Clase mayoritaria (línea base) | 76.0 % | – | 0 % | 0.000 |
| Árbol de reglas del equipo | 63.6 % | 37.1 % | 74.5 % | 0.495 |
| ID3 Java puro (sin poda) | 81.6 % | 62.0 % | 59.6 % | 0.608 |
| ID3 Java puro (con prepoda) | 84.3 % | 68.9 % | 62.5 % | 0.656 |
| **J48 principal (-C 0.25 -M 2)** | **83.9 %** | 67.5 % | 63.0 % | **0.652** |
| J48 sin poda (-U -M 2) | 81.8 % | 63.8 % | 55.3 % | 0.593 |

La prepoda (mínimo 60 ejemplos por nodo y ganancia mínima de 0.01) se eligió probando varios valores con validación cruzada y dos semillas: dio 84.3 % y 83.9 %.

**Árbol ID3 aprendido (comparación)** (18 nodos, ver `diagramas/Arbol ID3 aprendido.drawio`). La raíz es `coincidencia_genero`, con ganancia de 0.197 bits:

- **Ninguna → No**
- **Una →** se pregunta cuánto la terminaron de ver otros usuarios (`finalizacion_otros`):
  - **Alta → Sí**
  - **Baja → No**
  - **Media →** se pregunta por la popularidad:
    - **Alta → No**
    - **Baja → No**
    - **Media →** se pregunta por la duración: **Corta → No**, **Media → No**, **Larga → Sí**
- **Varias →** se pregunta por `finalizacion_otros`: **Alta → Sí**, **Media → Sí**, **Baja → No**

## Errores del material que se encontraron y corrigieron

1. **Sesión 02, diapositiva 37.** Dice que la ganancia de "Edad" es 0.00. En realidad es **0.03**: Joven tiene 3 Sí y 2 No, Adulto tiene 2 Sí y 3 No, así que H después = 0.971. El árbol final no cambia, porque "Descuento" gana con 0.61.
2. **Código de la guía.**
   - `predecir()` lanzaba `NullPointerException` si llegaba un valor que no estaba en los datos.
   - Las columnas "Edad"/"Descuento" estaban escritas a mano, así que no servía para otro dataset.
3. **Diagrama de flujo anterior.** Filtraba primero por edad y después por género, al revés que el árbol. Ahora los dos diagramas son coherentes.
4. **Diagrama de clases anterior.**
   - Faltaba la clase `Caso`.
   - Faltaban las clases del aprendizaje.
   - `EstadisticaPelicula` no tenía quién la calculara.
   - No marcaba bien la herencia ni las interfaces según UML.
5. **"ConstructorEjemplos: 8 atributos".** No estaba definido en ningún lado. Ahora son 7 atributos, documentados uno por uno.
6. **Canva.**
   - La diapositiva 13 tenía un diagrama de ejemplo ("Quiero café").
   - Hay errores de escritura: "LINCK" y "ARBOLDE DESICIÓN".
   - Las cifras de la diapositiva 11 (60 usuarios, 120 películas, 1 569 interacciones, 376 positivos) ya coinciden con este dataset.
   - Las diapositivas 7 y 9 todavía mencionan las columnas `id_interaccion`, `id_usuario` e `id_pelicula`, y la regla de "IDs no positivos". Hay que cambiarlas: ahora son 18 columnas sin ID y las claves son `nombre_usuario` y `titulo`.

## Cómo se verificó

- **48 pruebas JUnit** (las 6 de J48 aún no se corrieron: hay que ejecutar **Test** en NetBeans).
  - Números de la guía: 1.00, 0.61 y 0.03.
  - Que el CSV no tenga columnas de ID y el rechazo de CSV inválidos (fila repetida usuario-película, datos contradictorios, etc.).
  - Tamaño del árbol de reglas: 26 nodos, 11 preguntas y 15 hojas.
  - Ejemplo del Canva: 90 % y 3.5 estrellas dan 7 puntos, Recomendar.
  - Límite del umbral: 5 puntos no recomienda, 6 sí.
  - Pliegues sin repetidos y sin trampa.
  - Que el ID3 supera a la línea base.
  - J48 con los 10 clientes de la guía de la Semana 16: la raíz es `TieneDescuento` y todo cliente con descuento compra.
  - J48 con StreamFlix: el camino leído del árbol llega a la misma clase que `classifyInstance`, y J48 supera a la línea base.
- **`herramientas/auditar_dataset.py`.** Recalcula en Python, de forma independiente, las reglas del CSV, la entropía, las 7 ganancias y los conteos del árbol. Da exactamente lo mismo que el Java.
- **Diagramas.**
  - Los `.drawio` son XML válido: ningún id repetido y ninguna flecha apunta a una caja inexistente.
  - Cada clase y cada método del diagrama de clases existe en el código.

## Normas usadas para los diagramas

- **Diagrama de clases (UML 2.5).**
  - Cada caja tiene 3 compartimentos: nombre, atributos y operaciones.
  - Visibilidad: `+` público, `-` privado.
  - Lo estático va subrayado; lo abstracto va en cursiva con `{abstract}`.
  - Flechas: herencia con triángulo hueco, realización de interfaz con triángulo y línea discontinua, composición con rombo relleno, dependencia con línea discontinua, y multiplicidades en las asociaciones.
- **Diagrama de flujo (ISO 5807).**
  - Óvalo: inicio y fin.
  - Paralelogramo: entrada de datos.
  - Rectángulo: proceso.
  - Rombo: decisión.
  - Rectángulo con barras: proceso predefinido.
  - Documento: salida.
  - Círculo: conector.
- **Árboles de decisión.**
  - Raíz arriba.
  - Preguntas en los nodos internos.
  - El valor del atributo escrito en cada rama.
  - Hojas con la clase y los conteos.
