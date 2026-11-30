/* StreamFlix · interfaz de usuario final.
 * Internamente el servidor Java usa el árbol J48 (Weka) para ordenar recomendaciones
 * y actualizar el modelo cuando el usuario califica una película. */
"use strict";

const $ = (s, el = document) => el.querySelector(s);
const $$ = (s, el = document) => [...el.querySelectorAll(s)];
const esc = t => String(t ?? "").replace(/[&<>"']/g, c => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
const pct = x => Math.round(100 * x) + " %";

// Arte cinematográfico SVG por género (100 % offline, único por título)
const CACHE_ARTE = new Map();
const TEMAS_GENERO = {
    "Ciencia ficción": { bg: ["#071326", "#0e294b", "#040812"], acento: "#38bdf8", brillo: "#7dd3fc" },
    "Terror":          { bg: ["#140609", "#2e0b12", "#070305"], acento: "#e11d48", brillo: "#fda4af" },
    "Acción":          { bg: ["#1c1008", "#3b1d0c", "#0c0705"], acento: "#f97316", brillo: "#fdba74" },
    "Aventura":        { bg: ["#081c1a", "#134039", "#050d0c"], acento: "#2dd4bf", brillo: "#99f6e4" },
    "Animación":       { bg: ["#0f1d3a", "#26467a", "#0b1326"], acento: "#fbbf24", brillo: "#fde68a" },
    "Familiar":        { bg: ["#122138", "#27496d", "#0b1424"], acento: "#60a5fa", brillo: "#bae6fd" },
    "Comedia":         { bg: ["#24162b", "#4a2545", "#120a16"], acento: "#f59e0b", brillo: "#fde047" },
    "Drama":           { bg: ["#121622", "#242c42", "#090b12"], acento: "#94a3b8", brillo: "#e2e8f0" },
    "Suspenso":        { bg: ["#0b1116", "#1b2833", "#05080b"], acento: "#64748b", brillo: "#cbd5e1" },
    "Romance":         { bg: ["#26101b", "#4d1f35", "#12080d"], acento: "#fb7185", brillo: "#fecdd3" },
    "Fantasía":        { bg: ["#150e2b", "#2e1f5e", "#090614"], acento: "#a78bfa", brillo: "#ddd6fe" },
    "Documental":      { bg: ["#0b1a14", "#193b2d", "#050d0a"], acento: "#34d399", brillo: "#a7f3d0" }
};

const estado = {
    usuarios: [],
    peliculas: [],
    generos: [],
    recomendadas: [],
    historial: [],
    generosAprendidos: [],
    perfil: null,
    perfilNuevo: { edad: 22, generos: ["Acción", "Ciencia ficción"] },
    peliAbierta: null,
    porcentaje: 100,
    estrellas: 0
};

// =================================================================== API y utilidades

async function api(ruta, params = {}, post = false) {
    const cuerpo = new URLSearchParams(params).toString();
    const url = "/api/" + ruta + (!post && cuerpo ? "?" + cuerpo : "");
    const resp = await fetch(url, post ? {
        method: "POST", body: cuerpo, headers: { "Content-Type": "application/x-www-form-urlencoded; charset=UTF-8" }
    } : {});
    const datos = await resp.json();
    if (!resp.ok) throw new Error(datos.error || "Error " + resp.status);
    return datos;
}

function aviso(texto, error = false) {
    const t = $("#toast");
    t.textContent = texto;
    t.className = "toast visible" + (error ? " error" : "");
    clearTimeout(aviso.timer);
    aviso.timer = setTimeout(() => t.classList.remove("visible"), error ? 4500 : 3200);
}

async function conCarga(texto, fn) {
    $("#textoCargando").textContent = texto;
    $("#cargando").classList.remove("oculto");
    try { return await fn(); }
    catch (e) { aviso(e.message, true); }
    finally { $("#cargando").classList.add("oculto"); }
}

function hash(texto) {
    let h = 0;
    for (const c of texto) h = (h * 31 + c.charCodeAt(0)) | 0;
    return Math.abs(h);
}

function escenaSvg(genero, h, t) {
    const dx = (h % 70) - 35;
    const dy = ((h >> 4) % 24) - 12;
    const flip = (h & 1) ? ' transform="translate(400 0) scale(-1 1)"' : "";
    switch (genero) {
        case "Ciencia ficción": {
            const cx = 270 + dx * 0.6, cy = 85 + dy;
            return `<g>
                <circle cx="${cx}" cy="${cy}" r="42" fill="url(#glow)" opacity=".9"/>
                <ellipse cx="${cx}" cy="${cy + 3}" rx="78" ry="15" fill="none" stroke="${t.brillo}" stroke-width="1.6" opacity=".55" transform="rotate(-14 ${cx} ${cy})"/>
                <circle cx="70" cy="44" r="1.4" fill="#fff" opacity=".8"/><circle cx="135" cy="28" r="1.1" fill="#fff" opacity=".6"/>
                <circle cx="195" cy="56" r="1.5" fill="#fff" opacity=".7"/><circle cx="345" cy="36" r="1.2" fill="#fff" opacity=".75"/>
                <circle cx="96" cy="96" r="1" fill="#fff" opacity=".5"/><circle cx="362" cy="112" r="1.3" fill="#fff" opacity=".6"/>
                <path d="M0 198 Q180 142 400 186 L400 250 L0 250 Z" fill="#030712" opacity=".85"/>
                <path d="M0 198 Q180 142 400 186" fill="none" stroke="${t.acento}" stroke-width="1.4" opacity=".6"/>
            </g>`;
        }
        case "Terror": {
            const mx = 290 + dx * 0.5, my = 68 + dy * 0.5;
            return `<g${flip}>
                <circle cx="${mx}" cy="${my}" r="36" fill="${t.brillo}" opacity=".22"/>
                <circle cx="${mx}" cy="${my}" r="24" fill="${t.brillo}" opacity=".75"/>
                <path d="M0 175 Q110 150 220 178 T400 168 L400 250 L0 250 Z" fill="${t.acento}" opacity=".14"/>
                <path d="M40 250 L54 145 L68 250 M82 250 L102 120 L122 250 M138 250 L152 155 L166 250 M310 250 L330 132 L350 250" fill="#060204" opacity=".9"/>
                <rect x="0" y="205" width="400" height="45" fill="#050204"/>
            </g>`;
        }
        case "Acción": {
            return `<g${flip}>
                <polygon points="${160 + dx},0 ${250 + dx},0 ${130 + dx},250 ${60 + dx},250" fill="${t.acento}" opacity=".18"/>
                <polygon points="${260 + dx},0 ${310 + dx},0 ${210 + dx},250 ${175 + dx},250" fill="${t.brillo}" opacity=".11"/>
                <path d="M0 250 L0 165 L32 165 L32 132 L66 132 L66 175 L94 175 L94 108 L134 108 L134 162 L168 162 L168 122 L208 122 L208 172 L245 172 L245 96 L286 96 L286 154 L322 154 L322 128 L364 128 L364 168 L400 168 L400 250 Z" fill="#080504" opacity=".88"/>
                <line x1="0" y1="185" x2="400" y2="120" stroke="${t.brillo}" stroke-width="1.2" opacity=".35"/>
            </g>`;
        }
        case "Aventura": {
            const sx = 285 + dx * 0.5;
            return `<g${flip}>
                <circle cx="${sx}" cy="76" r="28" fill="${t.brillo}" opacity=".65"/>
                <path d="M0 210 L85 118 L165 182 L255 98 L345 175 L400 142 L400 250 L0 250 Z" fill="#0a2420" opacity=".85"/>
                <path d="M0 230 L120 148 L210 202 L315 135 L400 198 L400 250 L0 250 Z" fill="#04100e" opacity=".95"/>
            </g>`;
        }
        case "Animación":
        case "Familiar": {
            const sx = 285 + dx * 0.5;
            return `<g${flip}>
                <circle cx="${sx}" cy="74" r="32" fill="${t.brillo}" opacity=".75"/>
                <circle cx="${sx}" cy="74" r="56" fill="${t.acento}" opacity=".18"/>
                <path d="M45 96 Q60 76 82 86 Q96 70 118 84 Q134 86 130 100 L42 100 Z" fill="#fff" opacity=".18"/>
                <path d="M195 62 Q208 48 224 55 Q236 45 250 56 L192 64 Z" fill="#fff" opacity=".15"/>
                <path d="M0 195 Q110 148 225 186 T400 172 L400 250 L0 250 Z" fill="#13294b" opacity=".75"/>
                <path d="M0 218 Q145 176 285 212 T400 204 L400 250 L0 250 Z" fill="#091529" opacity=".92"/>
            </g>`;
        }
        case "Comedia": {
            return `<g>
                <circle cx="${95 + dx * 0.5}" cy="${75 + dy}" r="52" fill="${t.acento}" opacity=".22"/>
                <circle cx="${290 - dx * 0.4}" cy="${110 - dy}" r="66" fill="${t.brillo}" opacity=".15"/>
                <circle cx="${210 + dx * 0.3}" cy="${55 + dy}" r="30" fill="#f472b6" opacity=".2"/>
                <circle cx="${330 + dx * 0.2}" cy="58" r="18" fill="${t.brillo}" opacity=".35"/>
                <path d="M0 200 Q200 165 400 200 L400 250 L0 250 Z" fill="#0d0710" opacity=".82"/>
            </g>`;
        }
        case "Romance": {
            const sx = 200 + dx * 0.6;
            return `<g>
                <circle cx="${sx}" cy="138" r="46" fill="${t.brillo}" opacity=".45"/>
                <circle cx="${sx}" cy="138" r="28" fill="${t.brillo}" opacity=".8"/>
                <rect x="0" y="156" width="400" height="94" fill="#14070e" opacity=".82"/>
                <ellipse cx="${sx}" cy="172" rx="68" ry="6" fill="${t.acento}" opacity=".38"/>
                <ellipse cx="${sx}" cy="190" rx="44" ry="4" fill="${t.brillo}" opacity=".26"/>
                <ellipse cx="${sx}" cy="206" rx="24" ry="3" fill="${t.brillo}" opacity=".18"/>
            </g>`;
        }
        case "Fantasía": {
            const mx = 275 + dx * 0.5;
            return `<g${flip}>
                <circle cx="${mx}" cy="70" r="26" fill="${t.brillo}" opacity=".8"/>
                <circle cx="${mx + 10}" cy="64" r="22" fill="${t.bg[1]}"/>
                <circle cx="88" cy="56" r="2" fill="${t.brillo}" opacity=".9"/>
                <circle cx="152" cy="88" r="1.5" fill="${t.brillo}" opacity=".7"/>
                <circle cx="215" cy="42" r="1.8" fill="${t.brillo}" opacity=".85"/>
                <circle cx="342" cy="96" r="1.4" fill="${t.brillo}" opacity=".65"/>
                <path d="M0 212 L72 154 L125 186 L186 112 L202 82 L218 112 L262 178 L335 138 L400 194 L400 250 L0 250 Z" fill="#090517" opacity=".92"/>
            </g>`;
        }
        case "Suspenso": {
            return `<g${flip}>
                <polygon points="${310 + dx * 0.4},0 400,0 ${210 + dx * 0.4},250 ${95 + dx * 0.4},250" fill="${t.brillo}" opacity=".14"/>
                <line x1="0" y1="36" x2="400" y2="36" stroke="#000" stroke-width="8" opacity=".28"/>
                <line x1="0" y1="68" x2="400" y2="68" stroke="#000" stroke-width="8" opacity=".24"/>
                <line x1="0" y1="100" x2="400" y2="100" stroke="#000" stroke-width="8" opacity=".2"/>
                <line x1="0" y1="132" x2="400" y2="132" stroke="#000" stroke-width="8" opacity=".16"/>
                <path d="M0 198 Q180 175 400 205 L400 250 L0 250 Z" fill="#040609" opacity=".88"/>
            </g>`;
        }
        case "Documental": {
            const cx = 290 + dx * 0.4;
            return `<g>
                <circle cx="${cx}" cy="115" r="72" fill="none" stroke="${t.acento}" stroke-width="1.2" opacity=".32"/>
                <circle cx="${cx}" cy="115" r="48" fill="none" stroke="${t.brillo}" stroke-width="1" opacity=".25"/>
                <ellipse cx="${cx}" cy="115" rx="34" ry="72" fill="none" stroke="${t.acento}" stroke-width="1" opacity=".25"/>
                <path d="M0 175 Q95 142 195 168 T400 154" fill="none" stroke="${t.brillo}" stroke-width="1.4" opacity=".35"/>
                <path d="M0 196 Q110 165 215 188 T400 178" fill="none" stroke="${t.acento}" stroke-width="1.2" opacity=".3"/>
                <path d="M0 218 Q130 192 250 212 T400 205 L400 250 L0 250 Z" fill="#040b08" opacity=".85"/>
            </g>`;
        }
        default: { // Drama
            return `<g${flip}>
                <polygon points="${230 + dx * 0.4},0 ${365 + dx * 0.4},0 ${225 + dx * 0.4},250 ${95 + dx * 0.4},250" fill="${t.brillo}" opacity=".12"/>
                <rect x="${248 + dx * 0.3}" y="38" width="76" height="104" rx="2" fill="none" stroke="${t.brillo}" stroke-width="1.5" opacity=".28"/>
                <line x1="${286 + dx * 0.3}" y1="38" x2="${286 + dx * 0.3}" y2="142" stroke="${t.brillo}" stroke-width="1.2" opacity=".22"/>
                <line x1="${248 + dx * 0.3}" y1="90" x2="${324 + dx * 0.3}" y2="90" stroke="${t.brillo}" stroke-width="1.2" opacity=".22"/>
                <path d="M0 202 Q200 182 400 202 L400 250 L0 250 Z" fill="#07090f" opacity=".88"/>
            </g>`;
        }
    }
}

function fondoPoster(p) {
    const titulo = typeof p === "string" ? p : p.titulo;
    const genero = typeof p === "object" && p.generos?.length ? p.generos[0] : "Drama";
    const clave = titulo + "|" + genero;
    if (!CACHE_ARTE.has(clave)) {
        const h = hash(titulo);
        const t = TEMAS_GENERO[genero] || TEMAS_GENERO["Drama"];
        const gx = 20 + (h % 60), gy = 18 + ((h >> 3) % 30);
        const svg = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 400 250" preserveAspectRatio="xMidYMid slice">
            <defs>
                <linearGradient id="bg" x1="0" y1="0" x2="1" y2="1">
                    <stop offset="0%" stop-color="${t.bg[0]}"/>
                    <stop offset="55%" stop-color="${t.bg[1]}"/>
                    <stop offset="100%" stop-color="${t.bg[2]}"/>
                </linearGradient>
                <radialGradient id="glow" cx="${gx}%" cy="${gy}%" r="65%">
                    <stop offset="0%" stop-color="${t.acento}" stop-opacity=".42"/>
                    <stop offset="100%" stop-color="${t.acento}" stop-opacity="0"/>
                </radialGradient>
            </defs>
            <rect width="400" height="250" fill="url(#bg)"/>
            <rect width="400" height="250" fill="url(#glow)"/>
            ${escenaSvg(genero, h, t)}
        </svg>`;
        CACHE_ARTE.set(clave, `background-image:url("data:image/svg+xml,${encodeURIComponent(svg)}");background-size:cover;background-position:center`);
    }
    return CACHE_ARTE.get(clave);
}

function iniciales(texto) {
    return texto.split(/\s+/).filter(Boolean).slice(0, 2).map(p => p[0]).join("").toUpperCase() || "U";
}

function paramsPerfil() {
    const p = estado.perfil;
    return p.tipo === "dataset" ? { usuario: p.usuario } : { edad: p.edad, generos: p.generos.join(",") };
}

function vistasSet() {
    return new Set(estado.historial.map(h => h.titulo));
}

function edadApta(p) {
    return !estado.perfil || estado.perfil.edad >= p.califEdad;
}

// =================================================================== navegación

function irA(seccion) {
    if (!["inicio", "explorar", "historial"].includes(seccion)) seccion = "inicio";
    $$(".seccion").forEach(s => s.classList.toggle("visible", s.id === seccion));
    $$("#menu a").forEach(a => a.classList.toggle("activo", a.dataset.seccion === seccion));
    window.scrollTo({ top: 0 });
}
window.addEventListener("hashchange", () => irA(location.hash.slice(1)));

// =================================================================== tarjetas

function tarjeta(p, opciones = {}) {
    const { mostrarMatch = false, historial = false } = opciones;
    const vistas = vistasSet();
    const matchHtml = mostrarMatch && p.probabilidad >= 0.5
        ? `<span class="pill match">${pct(p.probabilidad)} para ti</span>`
        : vistas.has(p.titulo) && !historial
            ? `<span class="pill">Vista</span>`
            : "";

    let pieHtml;
    if (historial) {
        const est = p.estrellas ? `<span class="estrellas-mini">${"★".repeat(p.estrellas)}</span>` : "<span>Sin calificar</span>";
        pieHtml = `<div class="peli-pie"><span>Visto ${p.porcentajeVisto} %</span>${est}</div>
                   <div class="progreso"><i style="width:${p.porcentajeVisto}%"></i></div>`;
    } else {
        const rating = p.calificaciones ? `★ ${p.promedioEstrellas.toFixed(1)}` : "Estreno";
        pieHtml = `<div class="peli-pie"><span>${p.anio} · ${p.duracion} min</span><span>${rating}</span></div>`;
    }

    return `
    <article class="peli" data-titulo="${esc(p.titulo)}">
        <div class="poster" style='${fondoPoster(p)}'>
            <span class="edad">${p.califEdad ? "+" + p.califEdad : "ATP"}</span>
            <span class="titulo-poster">${esc(p.titulo)}</span>
            ${matchHtml}
        </div>
        <div class="peli-cuerpo">
            <b>${esc(p.titulo)}</b>
            <small>${esc(p.generos.join(" · "))}</small>
            ${pieHtml}
        </div>
    </article>`;
}

// =================================================================== inicio

function pintarInicio() {
    const rec = estado.recomendadas;
    const destacada = rec[0] || estado.peliculas.find(edadApta);

    if (destacada) {
        const match = destacada.probabilidad !== undefined && destacada.probabilidad >= 0.5
            ? `<span class="match-txt">${pct(destacada.probabilidad)} para ti</span><span class="sep">·</span>`
            : "";
        $("#hero").setAttribute("style", fondoPoster(destacada));
        $("#hero").innerHTML = `
            <div class="hero-contenido">
                <span class="hero-etiqueta">Destacada para ti</span>
                <h1>${esc(destacada.titulo)}</h1>
                <div class="hero-meta">
                    ${match}
                    <span>${destacada.anio}</span><span class="sep">·</span>
                    <span>${destacada.duracion} min</span><span class="sep">·</span>
                    <span class="badge edad">${destacada.califEdad ? "+" + destacada.califEdad : "ATP"}</span><span class="sep">·</span>
                    <span>${esc(destacada.generos.join(", "))}</span>
                </div>
                <p class="hero-sinopsis">${esc(destacada.sinopsis || "")}</p>
                <div class="hero-acciones">
                    <button class="btn" id="btnHeroVer">
                        <svg viewBox="0 0 16 16" aria-hidden="true"><polygon points="4,2 14,8 4,14" fill="currentColor"/></svg>
                        Ver y calificar
                    </button>
                    <button class="btn secundario" id="btnHeroInfo">Más información</button>
                </div>
            </div>`;
        $("#btnHeroVer").onclick = () => abrirPelicula(destacada.titulo, true);
        $("#btnHeroInfo").onclick = () => abrirPelicula(destacada.titulo, false);
    }

    const nombre = estado.perfil.tipo === "dataset" ? estado.perfil.nombre.split(" ")[0] : "ti";
    const aprendidos = estado.generosAprendidos || [];
    $("#tituloParaTi").textContent = `Recomendadas para ${nombre}`;
    $("#subtituloParaTi").textContent = aprendidos.length
        ? `Basado en tus gustos (${estado.perfil.generos.join(", ")}) y lo que te gustó recientemente (${aprendidos.join(", ")})`
        : `Basado en tus gustos: ${estado.perfil.generos.join(", ")}`;
    $("#gridParaTi").innerHTML = rec.slice(0, 10).map(p => tarjeta(p, { mostrarMatch: true })).join("")
        || `<div class="vacio">No encontramos recomendaciones nuevas para este perfil.</div>`;

    // Bloque por género: si descubrió un género nuevo en su historial, se destaca ese primero
    const generoFav = aprendidos[0] || estado.perfil.generos[0];
    const vistas = vistasSet();
    if (generoFav) {
        const delGenero = estado.peliculas
            .filter(p => edadApta(p) && !vistas.has(p.titulo) && p.generos.includes(generoFav))
            .sort((a, b) => (a.puesto ?? 999) - (b.puesto ?? 999))
            .slice(0, 10);
        $("#bloqueGenero").classList.toggle("oculto", delGenero.length === 0);
        $("#tituloGenero").textContent = aprendidos.length
            ? `Porque viste ${generoFav}`
            : `Porque te gusta ${generoFav}`;
        $("#gridGenero").innerHTML = delGenero.map(p => tarjeta(p)).join("");
    } else {
        $("#bloqueGenero").classList.add("oculto");
    }

    // Populares aptas para su edad
    const populares = estado.peliculas
        .filter(edadApta)
        .sort((a, b) => (a.puesto ?? 999) - (b.puesto ?? 999))
        .slice(0, 10);
    $("#gridPopulares").innerHTML = populares.map(p => tarjeta(p)).join("");
}

// =================================================================== explorar e historial

function pintarCatalogo() {
    const q = $("#buscarPelicula").value.trim().toLowerCase();
    const g = $("#filtroGenero").value;
    const orden = $("#ordenCatalogo").value;
    let lista = estado.peliculas.filter(p =>
        edadApta(p) &&
        (!q || p.titulo.toLowerCase().includes(q)) &&
        (!g || p.generos.includes(g))
    );
    const cmp = {
        puesto: (a, b) => (a.puesto ?? 999) - (b.puesto ?? 999),
        estrellas: (a, b) => b.promedioEstrellas - a.promedioEstrellas,
        anio: (a, b) => b.anio - a.anio,
        titulo: (a, b) => a.titulo.localeCompare(b.titulo)
    }[orden];
    lista = [...lista].sort(cmp);
    $("#conteoCatalogo").textContent = `${lista.length} títulos disponibles para tu perfil`;
    $("#gridCatalogo").innerHTML = lista.map(p => tarjeta(p)).join("")
        || `<div class="vacio">No se encontraron títulos con esos filtros.</div>`;
}

function pintarHistorial() {
    const h = estado.historial;
    $("#conteoHistorial").textContent = h.length
        ? `${h.length} ${h.length === 1 ? "película vista" : "películas vistas"}`
        : "Aún no has visto películas en este perfil";
    $("#gridHistorial").innerHTML = h.map(p => tarjeta(p, { historial: true })).join("")
        || `<div class="vacio">Todavía no hay títulos en tu historial. Elige una película en Inicio o Explorar para comenzar.</div>`;
}

// =================================================================== modal película

async function abrirPelicula(titulo, enfocarCalificar = false) {
    await conCarga("Cargando título…", async () => {
        const r = await api("predecir", { ...paramsPerfil(), titulo });
        estado.peliAbierta = r;
        const p = r.pelicula;
        const prob = r.j48.probabilidad;

        $("#peliHero").setAttribute("style", fondoPoster(p));
        $("#peliHero").innerHTML = `<h2>${esc(p.titulo)}</h2>`;

        const match = prob >= 0.5 ? `<span class="badge match">${pct(prob)} para ti</span>` : "";
        const vista = r.yaVista ? `<span class="badge vista">Vista (${r.interaccion.porcentaje} %)</span>` : "";
        $("#peliMeta").innerHTML = `
            ${match}
            <span>${p.anio}</span>
            <span>${p.duracion} min</span>
            <span class="badge edad">${p.califEdad ? "+" + p.califEdad : "ATP"}</span>
            ${vista}`;
        $("#peliSinopsis").textContent = p.sinopsis || "Sin sinopsis disponible.";
        $("#peliExtra").innerHTML = `
            <span><b>Géneros:</b> ${esc(p.generos.join(", "))}</span>
            <span><b>Comunidad:</b> ${p.calificaciones ? `★ ${p.promedioEstrellas.toFixed(1)} (${p.vistas} vistas)` : "Sin valoraciones aún"}</span>`;

        // Preseleccionar si ya la calificó
        estado.porcentaje = r.yaVista ? r.interaccion.porcentaje : 100;
        estado.estrellas = r.yaVista && r.interaccion.estrellas ? r.interaccion.estrellas : 0;
        $$("#porcentaje button").forEach(b => b.classList.toggle("activo", +b.dataset.v === estado.porcentaje));
        pintarEstrellas();

        $("#textoCalificar").textContent = r.yaVista
            ? "Ya calificaste este título. Puedes actualizar tu valoración cuando quieras."
            : "Indica cuánto viste y tu valoración para afinar tus recomendaciones.";
        $("#cajaCalificar").classList.toggle("oculto", !r.apta);

        $("#modalPelicula").classList.remove("oculto");
        if (enfocarCalificar) {
            $("#cajaCalificar").scrollIntoView({ behavior: "smooth", block: "nearest" });
        }
    });
}

function cerrarModalPelicula() {
    $("#modalPelicula").classList.add("oculto");
}

function pintarEstrellas() {
    $$("#estrellas span").forEach(s => s.classList.toggle("on", +s.dataset.v <= estado.estrellas));
    $("#cajaEstrellas").style.opacity = estado.porcentaje === 100 ? 1 : .35;
}

async function guardarCalificacion() {
    const r = estado.peliAbierta;
    if (!r) return;
    if (estado.porcentaje === 100 && !estado.estrellas) {
        return aviso("Selecciona una valoración de 1 a 5 estrellas", true);
    }
    await conCarga("Guardando tu calificación…", async () => {
        await api("calificar", {
            ...paramsPerfil(),
            titulo: r.pelicula.titulo,
            porcentaje: estado.porcentaje,
            estrellas: estado.porcentaje === 100 ? estado.estrellas : ""
        }, true);
        cerrarModalPelicula();
        await actualizarDatosPerfil();
        aviso("Calificación guardada. Tus recomendaciones se actualizaron.");
    });
}

// =================================================================== perfil

function pintarPerfilActivo() {
    const p = estado.perfil;
    if (!p) return;
    const nombre = p.tipo === "dataset" ? p.nombre : `Perfil (${p.edad} años)`;
    $("#perfilNombre").textContent = nombre;
    $("#perfilAvatar").textContent = p.tipo === "dataset" ? iniciales(p.nombre) : "P";
}

function pintarUsuarios() {
    const q = $("#buscarUsuario").value.trim().toLowerCase();
    const lista = estado.usuarios.filter(u => !q || (u.nombre + " " + u.nombreUsuario).toLowerCase().includes(q));
    $("#listaUsuarios").innerHTML = lista.map(u => `
        <div class="usuario ${estado.perfil?.usuario === u.nombreUsuario ? "activo" : ""}" data-u="${esc(u.nombreUsuario)}">
            <span class="avatar">${esc(iniciales(u.nombre))}</span>
            <div><b>${esc(u.nombre)}</b><small>${u.edad} años · ${esc(u.generos.join(", "))}</small></div>
        </div>`).join("") || `<p class="tenue">No se encontraron perfiles.</p>`;
}

function pintarChipsGeneros() {
    const cont = $("#chipsGeneros");
    const sel = estado.perfilNuevo.generos;
    cont.innerHTML = estado.generos.map(g => `<span class="chip ${sel.includes(g) ? "activo" : ""}" data-g="${esc(g)}">${esc(g)}</span>`).join("");
    cont.onclick = e => {
        const c = e.target.closest(".chip"); if (!c) return;
        const g = c.dataset.g, i = sel.indexOf(g);
        if (i >= 0) sel.splice(i, 1); else sel.push(g);
        c.classList.toggle("activo");
    };
}

async function elegirUsuario(alias) {
    const u = estado.usuarios.find(x => x.nombreUsuario === alias);
    if (!u) return;
    estado.perfil = { tipo: "dataset", usuario: u.nombreUsuario, nombre: u.nombre, edad: u.edad, generos: u.generos };
    $("#modalPerfil").classList.add("oculto");
    pintarPerfilActivo();
    pintarUsuarios();
    await actualizarDatosPerfil();
}

async function usarPerfilNuevo() {
    const pn = estado.perfilNuevo;
    if (!pn.generos.length) return aviso("Elige al menos un género favorito", true);
    estado.perfil = { tipo: "nuevo", edad: pn.edad, generos: [...pn.generos] };
    $("#modalPerfil").classList.add("oculto");
    pintarPerfilActivo();
    pintarUsuarios();
    await actualizarDatosPerfil();
}

async function actualizarDatosPerfil() {
    await conCarga("Actualizando tu selección…", async () => {
        const [rec, hist] = await Promise.all([
            api("recomendar", { ...paramsPerfil(), n: 16 }),
            api("mi-historial", paramsPerfil())
        ]);
        estado.recomendadas = rec.lista;
        estado.generosAprendidos = rec.usuario.generosAprendidos || [];
        estado.historial = hist;
        pintarInicio();
        pintarCatalogo();
        pintarHistorial();
    });
}

// =================================================================== eventos

function eventos() {
    // Click en cualquier tarjeta de película
    document.addEventListener("click", e => {
        const card = e.target.closest(".peli");
        if (card) abrirPelicula(card.dataset.titulo);
    });

    // Búsqueda rápida en barra superior
    $("#busquedaRapida").addEventListener("input", e => {
        $("#buscarPelicula").value = e.target.value;
        if (e.target.value.trim() && location.hash !== "#explorar") location.hash = "explorar";
        pintarCatalogo();
    });

    $("#buscarPelicula").oninput = pintarCatalogo;
    $("#filtroGenero").onchange = pintarCatalogo;
    $("#ordenCatalogo").onchange = pintarCatalogo;

    // Modal película
    $("#cerrarPeli").onclick = cerrarModalPelicula;
    $("#modalPelicula").onclick = e => { if (e.target.id === "modalPelicula") cerrarModalPelicula(); };
    $("#porcentaje").onclick = e => {
        const b = e.target.closest("button"); if (!b) return;
        estado.porcentaje = +b.dataset.v;
        $$("#porcentaje button").forEach(x => x.classList.toggle("activo", x === b));
        pintarEstrellas();
    };
    $("#estrellas").onclick = e => { const s = e.target.closest("span"); if (s) { estado.estrellas = +s.dataset.v; pintarEstrellas(); } };
    $("#btnCalificar").onclick = guardarCalificacion;

    // Modal perfil
    $("#btnAbrirPerfil").onclick = () => { pintarUsuarios(); $("#modalPerfil").classList.remove("oculto"); };
    $("#cerrarPerfil").onclick = () => $("#modalPerfil").classList.add("oculto");
    $("#modalPerfil").onclick = e => { if (e.target.id === "modalPerfil") $("#modalPerfil").classList.add("oculto"); };
    $("#tipoPerfil").onclick = e => {
        const b = e.target.closest(".pestana"); if (!b) return;
        $$("#tipoPerfil .pestana").forEach(x => x.classList.toggle("activa", x === b));
        $("#perfilDataset").classList.toggle("oculto", b.dataset.tipo !== "dataset");
        $("#perfilNuevo").classList.toggle("oculto", b.dataset.tipo !== "nuevo");
    };
    $("#buscarUsuario").oninput = pintarUsuarios;
    $("#listaUsuarios").onclick = e => { const u = e.target.closest(".usuario"); if (u) elegirUsuario(u.dataset.u); };
    $("#edad").oninput = e => { estado.perfilNuevo.edad = +e.target.value; $("#edadValor").textContent = e.target.value; };
    $("#btnUsarPerfil").onclick = usarPerfilNuevo;

    document.addEventListener("keydown", e => {
        if (e.key === "Escape") {
            cerrarModalPelicula();
            $("#modalPerfil").classList.add("oculto");
        }
    });
}

// =================================================================== inicio

(async function iniciar() {
    eventos();
    irA(location.hash.slice(1) || "inicio");
    try {
        const [usuarios, peliculas, generos] = await Promise.all([api("usuarios"), api("peliculas"), api("generos")]);
        Object.assign(estado, { usuarios, peliculas, generos });
        $("#filtroGenero").innerHTML = `<option value="">Todos los géneros</option>` + generos.map(g => `<option>${esc(g)}</option>`).join("");
        pintarChipsGeneros();
        const inicial = usuarios.find(u => u.nombreUsuario === "ana.quispe") || usuarios[0];
        await elegirUsuario(inicial.nombreUsuario);
    } catch (e) {
        aviso("No se pudo conectar con el servidor: " + e.message, true);
    }
})();
