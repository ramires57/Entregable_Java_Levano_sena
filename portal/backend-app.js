const profileNames = [
    "Fan de acción",
    "Cinéfilo de drama",
    "Familiar",
    "Comedia/Romance",
    "Ciencia ficción/Terror"
];

const genresByProfile = [
    [28],
    [18],
    [10751],
    [35, 10749],
    [878, 27]
];

const genreNames = {
    12: "Aventura",
    14: "Fantasía",
    16: "Animación",
    18: "Drama",
    27: "Terror",
    28: "Acción",
    35: "Comedia",
    36: "Historia",
    37: "Western",
    53: "Suspenso",
    80: "Crimen",
    99: "Documental",
    878: "Ciencia ficción",
    9648: "Misterio",
    10402: "Música",
    10749: "Romance",
    10751: "Familiar",
    10752: "Bélica",
    10770: "Película de TV"
};

const languages = {
    Espanol: "es",
    Ingles: "en",
    Portugues: "pt"
};

let movies = [];
let recommendationRequest = 0;

async function requestApi(path, options) {
    const response = await fetch(path, options);
    const result = await response.json();
    if (!response.ok) {
        throw new Error(result.error || `Error HTTP ${response.status}`);
    }
    return result;
}

async function loadData() {
    try {
        const status = await requestApi("/api/status");
        await refreshCatalog(status);
    } catch (error) {
        console.error("No se pudo cargar StreamFlix:", error);
        showCatalogMessage(`No se pudo cargar el catálogo: ${error.message}`);
        document.getElementById("dataset-status").textContent =
            "Error al cargar";
    }
}

async function refreshCatalog(status) {
    const topViewed = await requestApi("/api/top-viewed");
    document.getElementById("dataset-status").textContent =
        status.catalogReady
            ? `${status.movieCount.toLocaleString("es")} películas · TMDB CSV`
            : status.datasetAvailable
                ? "Catálogo sin importar"
                : "CSV pendiente";
    document.getElementById("catalog-source").textContent =
        status.datasetAvailable || status.catalogReady
            ? "TMDB CSV"
            : "CSV pendiente";
    document.getElementById("hero-movies").textContent =
        status.movieCount.toLocaleString("es");
    document.getElementById("catalog-count").textContent =
        status.movieCount.toLocaleString("es");
    document.getElementById("catalog-entry-count").textContent =
        status.datasetRows.toLocaleString("es");
    document.getElementById("hero-view-count").textContent =
        status.totalViews.toLocaleString("es");
    document.getElementById("catalog-views").textContent =
        status.totalViews.toLocaleString("es");

    renderTopViewed(topViewed);
    if (!status.catalogReady) {
        showCatalogMessage(status.datasetAvailable
            ? "El catálogo aún no tiene películas importadas. Reinicia el servicio para iniciar la importación."
            : "Falta el CSV de TMDB. Cárgalo en la ruta configurada para STREAMFLIX_CSV_PATH y reinicia el servicio.");
        return;
    }
    await generateRecommendations();
}

function showCatalogMessage(message) {
    const grid = document.getElementById("recommendation-grid");
    grid.replaceChildren();
    const notice = document.createElement("p");
    notice.className = "empty-state";
    notice.textContent = message;
    grid.appendChild(notice);
    document.getElementById("recommendation-count").textContent = "No disponible";
}

function setupNavigation() {
    const titleMap = {
        inicio: "Bienvenido a StreamFlix",
        recomendador: "Recomendador interactivo",
        vistas: "Las 10 más vistas",
        datos: "Catálogo y base de datos",
        modelo: "Modelos de recomendación",
        resultados: "Resultados y validación",
        arquitectura: "Arquitectura tecnológica"
    };

    document.querySelectorAll(".nav-item").forEach(button => {
        button.addEventListener("click", () => {
            document.querySelectorAll(".nav-item").forEach(item =>
                item.classList.remove("active")
            );
            document.querySelectorAll(".view").forEach(view =>
                view.classList.remove("active")
            );
            button.classList.add("active");
            const view = button.dataset.view;
            document.getElementById(`view-${view}`).classList.add("active");
            document.getElementById("view-title").textContent = titleMap[view];
        });
    });

    document.querySelector("[data-open-recommender]").addEventListener("click", () => {
        document.querySelector('[data-view="recomendador"]').click();
    });
}

function setupControls() {
    const range = document.getElementById("interactions-range");
    range.addEventListener("input", () => {
        document.getElementById("interaction-value").textContent = range.value;
        const count = Number(range.value);
        document.getElementById("alpha-value").textContent =
            `${(count / (count + 30) * 100).toFixed(2)}%`;
        generateRecommendations();
    });
    document.getElementById("profile-select").addEventListener("change",
        generateRecommendations);
    document.getElementById("language-select").addEventListener("change",
        generateRecommendations);
    document.getElementById("generate-button").addEventListener("click",
        generateRecommendations);
}

async function generateRecommendations() {
    const profile = Number(document.getElementById("profile-select").value);
    const language = languages[
        document.getElementById("language-select").value
    ];
    const interactionCount =
        Number(document.getElementById("interactions-range").value);
    const alpha = interactionCount === 0
        ? 0
        : interactionCount / (interactionCount + 30);
    const requestId = ++recommendationRequest;
    const query = new URLSearchParams({
        genreIds: genresByProfile[profile].join(","),
        language,
        limit: "250",
        familyOnly: String(profile === 2)
    });

    try {
        const candidates = await requestApi(`/api/movies?${query}`);
        if (requestId !== recommendationRequest) return;
        const maxPopularity = Math.max(
            ...candidates.map(movie => movie.popularity),
            1
        );
        const ranked = candidates.map(movie => {
            const profileMatch = movie.genreIds.some(
                genreId => genresByProfile[profile].includes(genreId)
            );
            const languageMatch = movie.originalLanguage === language;
            const popularity = Math.log1p(movie.popularity)
                / Math.log1p(maxPopularity);
            const contentScore =
                (profileMatch ? 3 : 0)
                + (languageMatch ? 0.8 : 0)
                + popularity;
            const popularityScore = popularity * 2
                + (profileMatch ? 0.7 : 0);
            const score = alpha * popularityScore
                + (1 - alpha) * contentScore;

            return {
                ...movie,
                score,
                profileMatch,
                languageMatch,
                likedByTree: profileMatch && languageMatch
            };
        }).filter(movie => movie.profileMatch)
            .sort((first, second) => second.score - first.score)
            .slice(0, 10);
        renderRecommendations(ranked, profile, language, interactionCount);
    } catch (error) {
        if (requestId !== recommendationRequest) return;
        console.error("No se pudieron cargar las recomendaciones:", error);
        showCatalogMessage(`No se pudieron cargar las películas: ${error.message}`);
    }
}

function renderRecommendations(ranked, profile, language, interactionCount) {
    const grid = document.getElementById("recommendation-grid");
    grid.replaceChildren();
    if (!ranked.length) {
        const notice = document.createElement("p");
        notice.className = "empty-state";
        notice.textContent =
            "No hay películas con póster de esta categoría en el catálogo.";
        grid.appendChild(notice);
    }
    ranked.forEach((movie, index) => {
        const card = createMovieCard(movie, index + 1, profile);
        card.addEventListener("click", () =>
            openMovieModal(movie, profile, language, interactionCount)
        );
        grid.appendChild(card);
    });
    document.getElementById("recommendation-count").textContent =
        `${ranked.length} películas`;
}

function renderTopViewed(topViewed) {
    const grid = document.getElementById("top-viewed-grid");
    const count = document.getElementById("top-viewed-count");
    grid.replaceChildren();
    if (!topViewed.length) {
        const notice = document.createElement("p");
        notice.className = "empty-state";
        notice.textContent =
            "Aún no hay vistas. Abre la ficha de una película para empezar a crear el ranking.";
        grid.appendChild(notice);
        count.textContent = "Sin vistas todavía";
        return;
    }

    topViewed.forEach((movie, index) => {
        const card = createMovieCard(movie, index + 1);
        card.querySelector(".movie-info span").textContent =
            `${movie.viewCount.toLocaleString("es")} vistas`;
        card.addEventListener("click", () =>
            openMovieModal(movie, 0, "es", 0)
        );
        grid.appendChild(card);
    });
    count.textContent = `${topViewed.length} películas`;
}

function createMovieCard(movie, rank, profile) {
    const card = document.createElement("article");
    card.className = "movie-card";

    const cover = document.createElement("div");
    cover.className = "movie-cover";
    const image = document.createElement("img");
    image.src = movie.posterUrl || "";
    image.alt = `Póster de ${movie.title}`;
    image.loading = "lazy";
    image.addEventListener("error", () => {
        image.remove();
        cover.classList.add("movie-cover-fallback");
    });
    cover.appendChild(image);

    const title = document.createElement("strong");
    title.textContent = movie.title;
    cover.appendChild(title);

    const rankLabel = document.createElement("span");
    rankLabel.className = "movie-rank";
    rankLabel.textContent = rank;
    card.append(rankLabel, cover);

    const info = document.createElement("div");
    info.className = "movie-info";
    const metadata = document.createElement("p");
    const year = movie.releaseDate
        ? movie.releaseDate.slice(0, 4)
        : "Año desconocido";
    const preferredGenres = profile === undefined
        ? []
        : genresByProfile[profile];
    const sortedGenres = [
        ...movie.genreIds.filter(id => preferredGenres.includes(id)),
        ...movie.genreIds.filter(id => !preferredGenres.includes(id))
    ];
    metadata.textContent =
        `${getGenreNames(sortedGenres).slice(0, 2).join(" · ") || "Película"} · ${year}`;
    const status = document.createElement("span");
    status.textContent = movie.likedByTree ? "RECOMENDADA" : "Ver detalles";
    info.append(metadata, status);
    card.appendChild(info);
    return card;
}

function getGenreNames(ids) {
    return ids.map(id => genreNames[id]).filter(Boolean);
}

async function openMovieModal(movie, profile, language, interactionCount) {
    const modal = document.getElementById("movie-modal");
    const poster = document.getElementById("modal-poster");
    poster.src = movie.posterUrl || "";
    poster.alt = `Póster de ${movie.title}`;
    poster.hidden = !movie.posterUrl;
    poster.onerror = () => {
        poster.hidden = true;
    };
    document.getElementById("modal-title").textContent = movie.title;
    document.getElementById("modal-overview").textContent =
        movie.overview || "TMDB no proporciona una sinopsis para esta película.";
    const genres = getGenreNames(movie.genreIds);
    const matchesProfile = movie.genreIds.some(
        genreId => genresByProfile[profile].includes(genreId)
    );
    const matchesLanguage = movie.originalLanguage === language;
    document.getElementById("modal-reason").textContent =
        `Géneros: ${genres.join(", ") || "No especificados"}. `
        + `${matchesProfile ? "Coincide" : "No coincide"} con el perfil `
        + `${profileNames[profile]}; `
        + `${matchesLanguage ? "coincide" : "no coincide"} con el idioma elegido.`;
    if (movie.tagline) {
        document.getElementById("modal-overview").textContent =
            `${movie.tagline}\n\n${movie.overview || "Sin sinopsis disponible."}`;
    }

    const alpha = interactionCount === 0
        ? 0
        : interactionCount / (interactionCount + 30);
    const details = document.getElementById("modal-details");
    details.replaceChildren();
    addMovieDetail(
        details,
        "Idioma",
        (movie.originalLanguage || "—").toUpperCase()
    );
    addMovieDetail(details, "Estreno", movie.releaseDate || "Sin fecha");
    addMovieDetail(details, "Calificación TMDB", `${movie.voteAverage.toFixed(1)} / 10`);
    addMovieDetail(details, "Votos", movie.voteCount.toLocaleString("es"));
    addMovieDetail(
        details,
        "Duración",
        movie.runtimeMinutes > 0 ? `${movie.runtimeMinutes} min` : "No disponible"
    );
    addMovieDetail(details, "Popularidad TMDB", movie.popularity.toFixed(1));
    addMovieDetail(
        details,
        "Vistas locales",
        movie.viewCount.toLocaleString("es"),
        "views"
    );
    addMovieDetail(details, "Peso popularidad", `${(alpha * 100).toFixed(2)}%`);

    modal.classList.add("open");
    modal.setAttribute("aria-hidden", "false");
    document.getElementById("close-modal").focus();
    try {
        const topViewed = await requestApi("/api/views", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ movieId: movie.id })
        });
        movie.viewCount += 1;
        details.querySelector('[data-detail="views"] strong').textContent =
            movie.viewCount.toLocaleString("es");
        renderTopViewed(topViewed);
        const status = await requestApi("/api/status");
        document.getElementById("hero-view-count").textContent =
            status.totalViews.toLocaleString("es");
        document.getElementById("catalog-views").textContent =
            status.totalViews.toLocaleString("es");
    } catch (error) {
        console.error("No se pudo registrar la vista:", error);
        document.getElementById("dataset-status").textContent =
            `Error al guardar vista: ${error.message}`;
    }
}

function addMovieDetail(container, label, value, key) {
    const item = document.createElement("span");
    if (key) item.dataset.detail = key;
    item.append(`${label} `);
    const strong = document.createElement("strong");
    strong.textContent = value || "No disponible";
    item.appendChild(strong);
    container.appendChild(item);
}

function setupModal() {
    const modal = document.getElementById("movie-modal");
    document.getElementById("close-modal").addEventListener("click",
        closeModal);
    modal.querySelector(".modal-backdrop").addEventListener("click",
        closeModal);
    document.addEventListener("keydown", event => {
        if (event.key === "Escape") closeModal();
    });
}

function closeModal() {
    const modal = document.getElementById("movie-modal");
    const focusedElement = document.activeElement;
    if (modal.contains(focusedElement)) focusedElement.blur();
    modal.classList.remove("open");
    modal.setAttribute("aria-hidden", "true");
    requestAnimationFrame(() =>
        document.getElementById("view-title").focus()
    );
}

const results = [
    ["Baseline", 0.030839, 0.113201, 0.069530, 0.806884, 0.667703, 0.000000, 19.600000],
    ["Solo colaborativo", 0.029663, 0.107533, 0.065382, 0.755305, 0.611914, 0.096906, 59.000000],
    ["Solo contenido", 0.033779, 0.122611, 0.073285, 1.254674, 1.095023, 0.000475, 100.000000],
    ["Híbrido", 0.030999, 0.111574, 0.068684, 0.748379, 0.607145, 0.003017, 62.200000],
    ["Híbrido + árbol + recursión", 0.030572, 0.107897, 0.065822, 0.747700, 0.619488, 0.120399, 20.200000]
];

function renderResults() {
    const tbody = document.querySelector("#results-table tbody");
    tbody.innerHTML = results.map(row => `
        <tr class="${row[3] === Math.max(...results.map(item => item[3])) ? "best-row" : ""}">
            <td><strong>${row[0]}</strong></td>
            <td>${row[1].toFixed(6)}</td>
            <td>${row[2].toFixed(6)}</td>
            <td>${row[3].toFixed(6)}</td>
            <td>${row[4].toFixed(6)}</td>
            <td>${row[5].toFixed(6)}</td>
            <td>${row[6].toFixed(6)}</td>
            <td>${row[7].toFixed(2)}%</td>
        </tr>
    `).join("");
    renderBars("ndcg-chart", results.map(row => [row[0], row[3]]), 0.08);
    renderBars("rmse-chart", results.map(row => [row[0], row[4]]), 1.4);
}

function renderBars(containerId, values, maxValue) {
    const container = document.getElementById(containerId);
    container.innerHTML = values.map(([name, value]) => `
        <div class="bar-item">
            <span>${name.replace("Híbrido + árbol + recursión", "Híbrido ampliado")}</span>
            <div class="bar-track">
                <div class="bar-fill" style="width:${Math.min(100, value / maxValue * 100)}%"></div>
            </div>
            <strong>${value.toFixed(6)}</strong>
        </div>
    `).join("");
}

function configureBackendCopy() {
    const text = {
        "sidebar-status-label": "Servidor Java activo",
        "hero-title": "Explora el catálogo de películas",
        "hero-description": "Elige un perfil e idioma. StreamFlix consulta el catálogo TMDB importado a SQLite y combina género, idioma, popularidad e interacciones registradas por el servidor.",
        "hero-movie-label": "películas en el catálogo",
        "hero-view-label": "vistas registradas",
        "hero-data-label": "Catálogo TMDB",
        "step-signals": "Género, idioma, popularidad y vistas almacenadas en SQLite.",
        "step-explore": "Consulta pósteres y detalles disponibles en el catálogo TMDB.",
        "step-views": "Las vistas se comparten mediante la base SQLite del servidor.",
        "views-description": "El contador aumenta cuando alguien abre la ficha de una película. En este modo, el ranking proviene de la base SQLite del servidor.",
        "catalog-eyebrow": "Datos importados",
        "catalog-title": "Catálogo TMDB en SQLite",
        "catalog-movie-label": "Películas importadas",
        "catalog-view-label": "Vistas registradas",
        "catalog-source-label": "Fuente del catálogo",
        "catalog-entry-label": "Filas examinadas del CSV",
        "catalog-movie-fields": "Título, sinopsis, fecha, idioma, géneros y datos TMDB",
        "catalog-image-fields": "Pósteres de TMDB cuando están disponibles en el CSV",
        "catalog-view-fields": "Contador persistido en SQLite",
        "catalog-recommendation-description": "El recomendador consulta el catálogo importado, prioriza el género elegido y combina popularidad e idioma. Al abrir una ficha, el servidor registra la vista en SQLite.",
        "catalog-disclaimer": "Los datos y las imágenes proceden del CSV de TMDB que proporciona quien ejecuta este proyecto. El archivo completo no se incluye en el repositorio.",
        "model-description": "Estos componentes pertenecen al experimento académico existente. El recomendador consulta las películas importadas desde el CSV mediante el servidor Java.",
        "results-eyebrow": "Evaluación académica del proyecto",
        "architecture-title": "Arquitectura Java con SQLite",
        "architecture-1-title": "Servidor Java",
        "architecture-1-description": "Expone la interfaz y la API de películas",
        "architecture-2-title": "CSV de TMDB",
        "architecture-2-description": "Se importa localmente; no se publica en GitHub",
        "architecture-3-title": "SQLite",
        "architecture-3-description": "Almacena el catálogo y el contador de vistas",
        "architecture-4-title": "Portal web",
        "architecture-4-description": "Consulta la API desde el navegador",
        "limits-title": "Requisitos de este modo",
        "limit-1": "Necesita un servidor Java y SQLite; GitHub Pages no ejecuta ninguno.",
        "limit-2": "El CSV debe estar disponible en la ruta STREAMFLIX_CSV_PATH.",
        "limit-3": "No subas el CSV ni la base de datos al repositorio público.",
        "limit-4": "Render requiere almacenamiento persistente de pago para conservar SQLite.",
        "privacy-1": "No se crea una cuenta; abrir una ficha registra una vista en el servidor.",
        "privacy-2": "Las vistas se guardan en la base de datos SQLite del servidor.",
        "privacy-3": "El historial es compartido por los visitantes de la misma instalación.",
        "privacy-4": "No incluyas información personal en el catálogo."
    };

    Object.entries(text).forEach(([id, value]) => {
        const element = document.getElementById(id);
        if (element) element.textContent = value;
    });
    document.getElementById("clear-view-history").hidden = true;
    document.getElementById("storage-warning").hidden = true;
}

configureBackendCopy();
setupNavigation();
setupControls();
setupModal();
renderResults();
loadData();
