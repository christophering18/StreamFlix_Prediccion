# -*- coding: utf-8 -*-
"""
Genera el UNICO archivo de datos del proyecto: src/main/resources/data/streamflix.csv

Formato (definido en el Canva "Avance 2", diapositiva 7):
  - UTF-8 con BOM (para que Excel muestre bien tildes y ñ), separador punto y coma (;), generos separados por |
  - 18 columnas: interaccion, usuario y cuenta, pelicula (SIN columnas de ID, pedido del profesor:
    el usuario se identifica por nombre_usuario y la pelicula por titulo)
  - una fila por interaccion (usuario vio una pelicula); dataset plano desnormalizado

Reglas que cumple (diapositiva 9):
  - nombre_usuario y titulo unicos; un solo registro por par usuario-pelicula
  - los datos de un usuario / pelicula son identicos en todas sus filas
  - porcentaje_visto en {25, 50, 75, 100}
  - estrellas vacias o 1..5, y solo si porcentaje_visto = 100
  - le_gusto = 1 si estrellas es 4 o 5; 0 en cualquier otro caso
  - el usuario tiene edad suficiente para la pelicula (edad >= calif_edad)
  - la fecha de la interaccion no es anterior a la fecha en que se agrego la pelicula

Es reproducible: con la misma semilla siempre produce el mismo archivo.
Uso:  python generar_dataset.py
"""
import csv
import hashlib
import os
import random
from datetime import date, timedelta

SEMILLA = 2026
rnd = random.Random(SEMILLA)

BASE = os.path.dirname(os.path.abspath(__file__))
SALIDA = os.path.join(BASE, "..", "src", "main", "resources", "data", "streamflix.csv")

COLUMNAS = [
    "porcentaje_visto", "estrellas", "fecha", "le_gusto",
    "nombre", "nombre_usuario", "edad", "generos_preferidos", "correo",
    "contraseña_sha256", "estado_cuenta",
    "titulo", "generos", "calif_edad", "duracion_min", "año", "fecha_agregada", "sinopsis",
]

# ---------------------------------------------------------------- peliculas
# Titulos y sinopsis inventados para el prototipo (no son peliculas reales).
# (titulo, generos, calif_edad, sinopsis)
PELICULAS = [
    ("El último satélite", "Ciencia ficción|Suspenso", 13, "Una ingeniera debe reparar el último satélite de comunicaciones antes de que caiga sobre Lima."),
    ("Ruta al Colca", "Aventura|Drama", 7, "Dos hermanos recorren el valle del Colca para cumplir la promesa que le hicieron a su abuelo."),
    ("La casa del fondo", "Terror", 16, "Una familia se muda a una casona antigua donde las puertas se abren solas cada medianoche."),
    ("Risas en la combi", "Comedia", 7, "Un cobrador y un chofer convierten cada viaje en una competencia de chistes improvisados."),
    ("Código Ámbar", "Acción|Suspenso", 16, "Una agente informática persigue a un grupo que roba datos de hospitales."),
    ("Pequeño dragón", "Animación|Familiar|Fantasía", 0, "Un dragón diminuto que no sabe volar busca su lugar en un pueblo de los Andes."),
    ("Cartas desde Cusco", "Romance|Drama", 13, "Dos desconocidos se enamoran escribiéndose cartas que dejan en una biblioteca."),
    ("Planeta sin sol", "Ciencia ficción|Aventura", 13, "Una tripulación naufraga en un planeta donde la noche dura veinte años."),
    ("El silencio del lago", "Suspenso|Drama", 16, "Una periodista vuelve a su pueblo para investigar una desaparición de hace diez años."),
    ("Los guardianes del bosque", "Animación|Aventura|Familiar", 0, "Un grupo de animales protege el bosque amazónico de una empresa minera."),
    ("Noche de máscaras", "Terror|Suspenso", 18, "Durante una fiesta de disfraces, los invitados descubren que uno de ellos no es humano."),
    ("Mi vecino el chef", "Comedia|Romance", 7, "Una repostera y su vecino cocinero compiten por el mismo concurso gastronómico."),
    ("Frontera roja", "Acción|Drama", 16, "Un policía de frontera debe elegir entre su deber y proteger a su hermano."),
    ("Océano de papel", "Documental", 0, "Un recorrido por la vida de los pescadores artesanales del litoral peruano."),
    ("La reina del ajedrez", "Drama", 7, "Una niña de Puno sorprende al mundo en un torneo internacional de ajedrez."),
    ("Robots de barrio", "Animación|Comedia|Familiar", 0, "Tres robots de limpieza deciden abrir un taller de reparaciones en su barrio."),
    ("Ecos del pasado", "Fantasía|Drama", 13, "Un relojero descubre que puede escuchar conversaciones de cien años atrás."),
    ("Asalto al tren andino", "Acción|Aventura", 13, "Una banda planea robar el tren que cruza la sierra, pero alguien más va a bordo."),
    ("El grito del pantano", "Terror", 18, "Unos estudiantes acampan junto a un pantano del que nadie ha regresado."),
    ("Amor en temporada de lluvias", "Romance|Comedia", 7, "Una fotógrafa queda atrapada en un pueblo de la selva durante la temporada de lluvias."),
    ("La última partida", "Suspenso", 13, "Seis jugadores de cartas descubren que la partida decidirá quién sale con vida del hotel."),
    ("Mundos paralelos", "Ciencia ficción|Fantasía", 13, "Un estudiante encuentra una puerta que lo lleva a versiones distintas de su ciudad."),
    ("Héroes de la cancha", "Drama|Familiar", 7, "Un equipo de fútbol infantil de un barrio humilde llega a la final nacional."),
    ("Detrás de la cumbre", "Documental|Aventura", 0, "Montañistas peruanos intentan escalar el Huascarán en pleno invierno."),
    ("El inventor distraído", "Comedia|Familiar", 0, "Un inventor olvida sus propios inventos y su nieta debe ordenarlos antes de una feria."),
    ("Sombras en la ciudad", "Acción|Suspenso", 16, "Un detective nocturno sigue la pista de un ladrón que nunca deja huellas."),
    ("Princesa de las nubes", "Animación|Fantasía|Familiar", 0, "Una princesa que vive en las nubes baja a la tierra para salvar a su reino."),
    ("Diario de una enfermera", "Drama", 13, "La vida de una enfermera rural durante un año en una posta de la sierra."),
    ("La maldición del espejo", "Terror|Fantasía", 16, "Un espejo heredado muestra el futuro de quien se mira en él."),
    ("Viaje a Marte", "Ciencia ficción|Aventura|Familiar", 7, "Una niña gana un concurso para viajar en la primera misión turística a Marte."),
    ("Boda accidentada", "Comedia|Romance", 13, "Todo lo que puede salir mal en una boda sale mal, y aún así los novios no se rinden."),
    ("El fugitivo", "Acción", 16, "Un hombre acusado injustamente escapa para demostrar su inocencia."),
    ("Raíces", "Documental|Drama", 7, "Tres generaciones de una familia cuentan cómo migraron del campo a la ciudad."),
    ("La isla del tesoro perdido", "Aventura|Familiar", 7, "Unos primos encuentran un mapa en el ático de su abuela y viajan a una isla."),
    ("Paranormal en la oficina", "Terror|Comedia", 13, "Los empleados de una oficina sospechan que el edificio está embrujado."),
    ("Corazón de robot", "Ciencia ficción|Romance", 13, "Un robot asistente aprende lo que significa enamorarse."),
    ("El pacto", "Suspenso|Drama", 16, "Cuatro amigos guardan un secreto durante veinte años hasta que uno decide hablar."),
    ("Carrera contra el tiempo", "Acción|Ciencia ficción", 13, "Una piloto tiene una hora para evitar que una bomba temporal cambie la historia."),
    ("Los colores del mercado", "Documental", 0, "Un día completo en el mercado más grande de la ciudad, contado por sus vendedores."),
    ("Aprendiz de mago", "Fantasía|Aventura|Familiar", 7, "Un chico torpe es elegido aprendiz del último mago de los Andes."),
    ("Sin señal", "Terror|Suspenso", 16, "Un grupo de amigos pierde la señal en una carretera donde ocurren cosas extrañas."),
    ("Primer amor", "Romance|Drama", 13, "Dos adolescentes viven su primer amor durante el último año del colegio."),
    ("Policías de pacotilla", "Comedia|Acción", 13, "Dos policías torpes resuelven por accidente el caso más importante del año."),
    ("El reino submarino", "Animación|Aventura|Familiar", 0, "Un pez payaso busca a su hermano perdido en las profundidades del océano."),
    ("La herencia", "Drama|Suspenso", 13, "Una familia se reúne para leer un testamento que esconde un misterio."),
    ("Galaxia rebelde", "Ciencia ficción|Acción", 13, "Una piloto rebelde enfrenta a un imperio que controla el agua de la galaxia."),
    ("El jardín encantado", "Fantasía|Familiar", 0, "Las plantas de un jardín cobran vida cuando la abuela se queda dormida."),
    ("Instinto", "Suspenso", 18, "Una psicóloga sospecha que su paciente conoce detalles de un crimen sin resolver."),
    ("Música del alma", "Drama|Romance", 7, "Un violinista callejero y una cantante de ópera se unen para salvar un teatro."),
    ("Expedición Amazonas", "Aventura|Documental", 0, "Biólogos registran especies nunca vistas en lo profundo de la selva."),
    ("El cuarto oscuro", "Terror", 18, "Un fotógrafo revela imágenes que muestran a personas que no estaban allí."),
    ("Mi perro es un genio", "Comedia|Familiar|Animación", 0, "Un perro aprende a hablar y se convierte en el asistente de tareas de su dueño."),
    ("Operación Cóndor", "Acción|Aventura", 16, "Un equipo de rescate debe sacar a unos turistas atrapados en la cordillera."),
    ("Tiempo de cosecha", "Drama|Familiar", 7, "Una familia de agricultores lucha por salvar su cosecha de una helada."),
    ("Inteligencia artificial", "Ciencia ficción|Suspenso", 13, "Una programadora descubre que la IA de su empresa toma decisiones por su cuenta."),
    ("Comedia de errores", "Comedia", 7, "Dos hermanos gemelos separados al nacer se encuentran por accidente en la misma ciudad."),
    ("La leyenda del lago", "Fantasía|Aventura", 7, "Un pescador busca la ciudad sumergida de la que hablan las leyendas del Titicaca."),
    ("Pesadilla en el internado", "Terror|Suspenso", 16, "Las alumnas de un internado reciben mensajes de una compañera desaparecida."),
    ("Bailando bajo la luna", "Romance|Comedia", 7, "Una profesora de baile y un ingeniero tímido se preparan para un concurso de marinera."),
    ("Voces del planeta", "Documental|Familiar", 0, "Niños de distintos países cuentan cómo cuidan el medio ambiente en su comunidad."),
    # ---- segunda parte del catalogo (120 peliculas en total, como pide el Canva)
    ("Horizonte de fuego", "Acción|Aventura", 13, "Un brigadista forestal debe sacar a su familia de un incendio que avanza sobre el valle."),
    ("El secreto de la abuela", "Drama|Familiar", 7, "Tres nietos descubren en un baúl las cartas que cambian la historia de su familia."),
    ("Noches de Barranco", "Romance|Drama", 13, "Un músico y una pintora se encuentran cada noche en el mismo puente durante un verano."),
    ("Invasión silenciosa", "Ciencia ficción|Suspenso", 13, "Los habitantes de un pueblo despiertan sin poder hablar y deben comunicarse por señas."),
    ("El payaso triste", "Comedia|Drama", 7, "Un payaso de circo intenta hacer reír a su hija después de la separación de sus padres."),
    ("La cripta", "Terror", 18, "Unos arqueólogos abren una cripta sellada y liberan algo que no debía salir."),
    ("Mi amigo el alienígena", "Animación|Ciencia ficción|Familiar", 0, "Un niño esconde en su habitación a un pequeño extraterrestre que perdió su nave."),
    ("Agentes dobles", "Acción|Suspenso", 16, "Dos espías de agencias rivales descubren que trabajan para el mismo jefe."),
    ("El canto de las ballenas", "Documental", 0, "Científicos siguen durante un año la migración de las ballenas jorobadas por el Pacífico."),
    ("Reino de hielo", "Fantasía|Aventura", 7, "Una princesa sin poderes viaja al norte para devolverle el sol a su reino congelado."),
    ("La casa de enfrente", "Suspenso|Drama", 16, "Una mujer en silla de ruedas observa algo extraño en la casa de sus nuevos vecinos."),
    ("Tacos y corazones", "Comedia|Romance", 7, "Dos dueños de puestos de comida rivales se enamoran durante una feria gastronómica."),
    ("Pilotos del mañana", "Aventura|Familiar", 7, "Un grupo de cadetes construye un avión para ganar una competencia escolar."),
    ("El último tren", "Drama", 13, "Un maquinista a punto de jubilarse hace su último recorrido por la sierra central."),
    ("Ciudad de neón", "Ciencia ficción|Acción", 16, "En una ciudad futurista, una detective persigue a un androide acusado de un crimen."),
    ("Susurros", "Terror|Suspenso", 16, "Una niña escucha voces en las paredes de su nueva casa y nadie le cree."),
    ("Los ninjas del barrio", "Animación|Acción|Familiar", 0, "Cuatro gatos callejeros aprenden artes marciales para defender su vecindario."),
    ("Un verano en Máncora", "Comedia|Romance", 13, "Un grupo de amigos pasa sus últimas vacaciones juntos antes de ir a la universidad."),
    ("La biblioteca mágica", "Fantasía|Familiar", 0, "Los personajes de los libros salen de noche y una niña debe ayudarlos a volver."),
    ("Sangre en la nieve", "Suspenso|Acción", 18, "Un guía de montaña queda atrapado con unos fugitivos durante una tormenta."),
    ("Mundial de barrio", "Comedia|Familiar", 7, "Los vecinos organizan su propio mundial de fútbol y todo sale de forma inesperada."),
    ("El astronauta perdido", "Ciencia ficción|Drama", 13, "Un astronauta pierde contacto con la Tierra y graba mensajes para su hijo."),
    ("Cumbia del corazón", "Romance|Comedia", 7, "Una orquesta de cumbia en decadencia busca una nueva cantante para salvarse."),
    ("La niebla", "Terror", 16, "Una niebla espesa cubre un pueblo costero y los que salen de casa no regresan."),
    ("Héroes sin capa", "Drama|Familiar", 7, "La historia real de los bomberos voluntarios de un pequeño distrito."),
    ("Dinosaurios en la ciudad", "Animación|Aventura|Familiar", 0, "Un experimento escolar trae de vuelta a un dinosaurio bebé que se escapa por Lima."),
    ("Operación rescate", "Acción", 13, "Un equipo de élite debe rescatar a un grupo de mineros atrapados bajo tierra."),
    ("El jardinero", "Suspenso", 16, "Un jardinero descubre que la familia para la que trabaja oculta un secreto peligroso."),
    ("Diario de viaje", "Documental|Aventura", 0, "Dos hermanos recorren Sudamérica en bicicleta y lo registran todo con su cámara."),
    ("La hechicera del bosque", "Fantasía|Aventura", 13, "Un joven leñador debe convencer a una hechicera de que salve su aldea."),
    ("Amor a segunda vista", "Romance", 13, "Dos exnovios se reencuentran diez años después en la boda de un amigo en común."),
    ("Los fantasmas del colegio", "Terror|Comedia", 13, "Unos estudiantes torpes intentan grabar fantasmas para hacerse famosos en internet."),
    ("Máquina del tiempo", "Ciencia ficción|Aventura|Familiar", 7, "Una inventora adolescente viaja al pasado y conoce a su abuela de joven."),
    ("La gran estafa", "Comedia|Acción", 13, "Un grupo de jubilados planea robarle al banco que les quitó sus ahorros."),
    ("Silencio en la sala", "Drama|Suspenso", 13, "Una jueza recibe amenazas durante el juicio más importante de su carrera."),
    ("El oso que no hibernaba", "Animación|Comedia|Familiar", 0, "Un oso que no puede dormir en invierno vive aventuras mientras todos descansan."),
    ("Selva oscura", "Aventura|Suspenso", 16, "Un grupo de turistas se pierde en la selva y empiezan a desaparecer uno por uno."),
    ("Mujeres de acero", "Drama", 13, "Tres mujeres levantan una pequeña fábrica de muebles en un barrio difícil."),
    ("Planeta océano", "Documental|Familiar", 0, "Un recorrido por los arrecifes de coral y las criaturas que viven en ellos."),
    ("El ladrón de sueños", "Fantasía|Suspenso", 13, "Un hombre que puede entrar en los sueños ajenos es contratado para un trabajo imposible."),
    ("Venganza", "Acción|Drama", 18, "Un exboxeador busca a los responsables del accidente que le quitó a su hermano."),
    ("Hermanos al rescate", "Aventura|Comedia", 7, "Dos hermanos que no se soportan deben buscar juntos a su perro perdido."),
    ("La llamada", "Terror|Suspenso", 18, "Todos los que contestan una llamada de un número desconocido sufren un accidente."),
    ("Estrellas del rock", "Comedia|Drama", 13, "Una banda de rock de los noventa se vuelve a juntar para un último concierto."),
    ("Colonia Marte", "Ciencia ficción", 13, "Los primeros colonos de Marte deben decidir si regresan a la Tierra o se quedan."),
    ("El príncipe y el zorro", "Animación|Fantasía|Familiar", 0, "Un príncipe se hace amigo de un zorro que puede hablar y juntos recorren el reino."),
    ("Bajo presión", "Acción|Suspenso", 16, "La tripulación de un submarino descubre un sabotaje a cientos de metros de profundidad."),
    ("Recetas de familia", "Comedia|Familiar", 7, "Una familia compite en un programa de cocina para salvar el restaurante del abuelo."),
    ("Cartas al cielo", "Drama|Romance", 13, "Una viuda encuentra las cartas que su esposo le escribió y nunca le entregó."),
    ("El espantapájaros", "Terror", 16, "Un espantapájaros cobra vida cada noche en un campo de maíz abandonado."),
    ("Exploradores del Amazonas", "Aventura|Documental", 0, "Un grupo de niños acompaña a biólogos en una expedición por el río Amazonas."),
    ("Inteligencia emocional", "Drama|Ciencia ficción", 13, "Un robot de compañía empieza a sentir celos de la familia a la que cuida."),
    ("La reina del baile", "Romance|Comedia", 7, "Una chica tímida aprende salsa para ganar un concurso y conquistar a su vecino."),
    ("El túnel", "Suspenso|Drama", 16, "Unos prisioneros cavan un túnel de escape mientras ocultan su plan a los guardias."),
    ("Guardianes de la galaxia perdida", "Ciencia ficción|Aventura", 13, "Una tripulación de mercenarios descubre un planeta que no aparece en los mapas."),
    ("Mascotas en apuros", "Animación|Comedia|Familiar", 0, "Las mascotas de un edificio se organizan para encontrar a un hámster escapado."),
    ("Puños de acero", "Acción", 16, "Una joven boxeadora entrena en secreto para enfrentar al campeón del barrio."),
    ("El castillo encantado", "Fantasía|Terror", 13, "Un grupo de amigos pasa la noche en un castillo donde los cuadros los observan."),
    ("Historias de la chacra", "Documental|Drama", 7, "Agricultores de la sierra cuentan cómo cambia su vida con el clima."),
    ("Viaje al centro del bosque", "Aventura|Fantasía|Familiar", 7, "Dos primos encuentran una puerta en un árbol que los lleva a un mundo diminuto."),
]

# "calidad" oculta de cada pelicula (no se guarda en el CSV): hace que unas gusten mas que otras
CALIDAD = [round(rnd.uniform(-1.0, 1.0), 2) for _ in PELICULAS]

# ---------------------------------------------------------------- usuarios
NOMBRES = [
    "Ana Quispe", "Luis Ramos", "María Flores", "Jorge Huamán", "Rosa Mendoza", "Carlos Vargas",
    "Lucía Torres", "Pedro Castillo", "Sofía Rojas", "Diego Chávez", "Valeria Paredes", "Miguel Sánchez",
    "Camila Gutiérrez", "José Ríos", "Andrea Salazar", "Fernando Cruz", "Gabriela Díaz", "Ricardo Medina",
    "Daniela Ortiz", "Alonso Herrera", "Fiorella León", "Martín Aguilar", "Paola Romero", "Renzo Navarro",
    "Ximena Vega", "Sebastián Campos", "Milagros Ponce", "Bruno Silva", "Natalia Soto", "Gonzalo Peña",
    "Mariana Cáceres", "Joaquín Delgado", "Alejandra Reyes", "Héctor Lozano", "Claudia Espinoza",
    "Mateo Benites", "Isabel Carrasco", "Rodrigo Palacios", "Elena Montes", "Tomás Villanueva",
    "Carolina Mejía", "Adrián Paz", "Patricia Núñez", "Óscar Zevallos", "Verónica Alarcón", "Emilio Cárdenas",
    "Lorena Vásquez", "Iván Tapia", "Rocío Bustamante", "Hugo Valverde", "Karina Salinas", "Raúl Mendívil",
    "Silvia Córdova", "Javier Arce", "Melissa Quiroz", "Álvaro Gamarra", "Pamela Ugarte", "Franco Olivares",
    "Gloria Pacheco", "Nicolás Sotomayor",
]
TOTAL_INTERACCIONES = 1569  # cifras del Canva (diapositiva 11): 60 usuarios, 120 peliculas,
TOTAL_POSITIVOS = 376       # 1 569 interacciones y 376 positivos (le_gusto = 1)
GENEROS = sorted({g for p in PELICULAS for g in p[1].split("|")})


def sin_tildes(texto):
    tabla = str.maketrans("áéíóúñÁÉÍÓÚÑ", "aeiounAEIOUN")
    return texto.translate(tabla)


HASH_1234 = hashlib.sha256("1234".encode("utf-8")).hexdigest()  # contrasena de prueba para todos
usuarios = []
for i, nombre in enumerate(NOMBRES, start=1):
    # edades: algunos ninos, adolescentes, jovenes y adultos
    tramo = rnd.random()
    if tramo < 0.10:
        edad = rnd.randint(9, 12)
    elif tramo < 0.25:
        edad = rnd.randint(13, 17)
    elif tramo < 0.65:
        edad = rnd.randint(18, 30)
    else:
        edad = rnd.randint(31, 62)
    aptos = [g for g in GENEROS if edad >= 16 or g not in ("Terror",)]
    preferidos = sorted(rnd.sample(aptos, rnd.choice([2, 2, 3])))
    partes = sin_tildes(nombre).lower().split()
    usuario = partes[0] + "." + partes[1]
    usuarios.append({
        "id": i, "nombre": nombre, "nombre_usuario": usuario, "edad": edad,
        "preferidos": preferidos, "correo": usuario + "@streamflix.test",
        "hash": HASH_1234, "estado": "ACTIVA",
    })

# ---------------------------------------------------------------- fechas de las peliculas
INICIO_CATALOGO = date(2024, 6, 1)
fechas_agregada = [INICIO_CATALOGO + timedelta(days=rnd.randint(0, 540)) for _ in PELICULAS]
anios = [rnd.randint(1998, 2025) for _ in PELICULAS]
duraciones = [rnd.randint(82, 158) for _ in PELICULAS]
FIN = date(2026, 11, 20)

# ---------------------------------------------------------------- interacciones
# cuantas peliculas ve cada usuario: al azar, sin pasar las que puede ver por su edad,
# y ajustado para que el total sea exactamente TOTAL_INTERACCIONES
aptas_por_usuario = [[j for j, p in enumerate(PELICULAS) if u["edad"] >= p[2]] for u in usuarios]
cantidades = [min(len(a), rnd.randint(18, 34)) for a in aptas_por_usuario]
while sum(cantidades) != TOTAL_INTERACCIONES:
    k = rnd.randrange(len(usuarios))
    if sum(cantidades) < TOTAL_INTERACCIONES and cantidades[k] < len(aptas_por_usuario[k]):
        cantidades[k] += 1
    elif sum(cantidades) > TOTAL_INTERACCIONES and cantidades[k] > 12:
        cantidades[k] -= 1

filas = []
for u, aptas, cantidad in zip(usuarios, aptas_por_usuario, cantidades):
    # elige peliculas: mas probable si coincide con sus gustos o si es buena (popularidad)
    pesos = []
    for j in aptas:
        coinc = len(set(PELICULAS[j][1].split("|")) & set(u["preferidos"]))
        pesos.append(1.0 + 2.2 * coinc + 1.2 * (CALIDAD[j] + 1.0))
    elegidas = []
    disponibles = list(zip(aptas, pesos))
    for _ in range(cantidad):
        total = sum(w for _, w in disponibles)
        r = rnd.uniform(0, total)
        acum = 0.0
        for k, (j, w) in enumerate(disponibles):
            acum += w
            if acum >= r:
                elegidas.append(j)
                disponibles.pop(k)
                break
    for j in elegidas:
        titulo, gen, calif, sinopsis = PELICULAS[j]
        coinc = len(set(gen.split("|")) & set(u["preferidos"]))
        # utilidad latente: gustos + calidad + edad + ruido (el ruido hace que no sea 100 % predecible)
        util = 1.3 * min(coinc, 2) + 1.4 * CALIDAD[j] + rnd.gauss(0, 0.55) - 1.0
        if u["edad"] < 18 and ("Animación" in gen or "Familiar" in gen):
            util += 0.5   # a los menores les gustan mas las peliculas animadas y familiares
        if util > 0.6:
            porcentaje = 100
        elif util > 0.0:
            porcentaje = rnd.choice([75, 100, 100])
        elif util > -0.7:
            porcentaje = rnd.choice([25, 50, 75])
        else:
            porcentaje = rnd.choice([25, 25, 50])
        estrellas = ""
        if porcentaje == 100 and rnd.random() < 0.88:
            if util > 1.1:
                estrellas = 5
            elif util > 0.45:
                estrellas = 4
            elif util > -0.1:
                estrellas = 3
            elif util > -0.7:
                estrellas = 2
            else:
                estrellas = 1
        desde = max(fechas_agregada[j], date(2025, 1, 1))
        fecha = desde + timedelta(days=rnd.randint(0, (FIN - desde).days))
        filas.append({
            "_usuario": u["id"], "_pelicula": j + 1,  # solo para ordenar; no se escriben en el CSV
            "_util": util,  # solo para fijar los positivos; no se escribe en el CSV
            "porcentaje_visto": porcentaje, "estrellas": estrellas, "fecha": fecha.isoformat(),
            "nombre": u["nombre"], "nombre_usuario": u["nombre_usuario"], "edad": u["edad"],
            "generos_preferidos": "|".join(u["preferidos"]), "correo": u["correo"],
            "contraseña_sha256": u["hash"], "estado_cuenta": u["estado"],
            "titulo": titulo, "generos": gen, "calif_edad": calif, "duracion_min": duraciones[j],
            "año": anios[j], "fecha_agregada": fechas_agregada[j].isoformat(), "sinopsis": sinopsis,
        })

# Exactamente TOTAL_POSITIVOS filas con 4-5 estrellas: entre las vistas calificadas, las de mayor
# utilidad (las que mas le gustaron al usuario) reciben 4 o 5; el resto recibe 1, 2 o 3 segun su utilidad.
calificadas = sorted((f for f in filas if f["estrellas"] != ""), key=lambda f: -f["_util"])
if len(calificadas) < TOTAL_POSITIVOS:
    raise SystemExit("No hay suficientes calificaciones para %d positivos" % TOTAL_POSITIVOS)
for k, f in enumerate(calificadas):
    if k < TOTAL_POSITIVOS:
        f["estrellas"] = 5 if k < TOTAL_POSITIVOS * 0.45 else 4
    else:
        f["estrellas"] = 3 if f["_util"] > -0.1 else 2 if f["_util"] > -0.7 else 1
for f in filas:
    f["le_gusto"] = 1 if f["estrellas"] != "" and f["estrellas"] >= 4 else 0

# orden cronologico (como un registro real de actividad)
filas.sort(key=lambda f: (f["fecha"], f["_usuario"], f["_pelicula"]))

os.makedirs(os.path.dirname(SALIDA), exist_ok=True)
with open(SALIDA, "w", encoding="utf-8-sig", newline="") as fh:  # con BOM: Excel muestra bien las tildes
    w = csv.DictWriter(fh, fieldnames=COLUMNAS, delimiter=";", lineterminator="\n",
                       quoting=csv.QUOTE_MINIMAL, extrasaction="ignore")
    w.writeheader()
    w.writerows(filas)

vistas = {}
for f in filas:
    vistas[f["titulo"]] = vistas.get(f["titulo"], 0) + 1
pos = sum(f["le_gusto"] for f in filas)
calif = sum(1 for f in filas if f["estrellas"] != "")
print("Archivo:", os.path.normpath(SALIDA))
print("Usuarios:", len(usuarios), "| Peliculas:", len(PELICULAS), "| Interacciones:", len(filas))
print("Peliculas con al menos una vista:", len(vistas))
print("le_gusto=1:", pos, "| le_gusto=0:", len(filas) - pos, "| sin calificar:", len(filas) - calif)
print("Generos:", ", ".join(GENEROS))
