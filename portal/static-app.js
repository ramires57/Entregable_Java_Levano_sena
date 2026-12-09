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

const VIEW_STORAGE_KEY = "streamflix.pages.views.v1";
const TMDB_IMAGE_BASE_URL = "https://image.tmdb.org/t/p";
let movies = [];
let viewCounts = Object.create(null);
let recommendationRequest = 0;

async function loadData() {
    try {
        const catalogUrl = new URL("./catalog.json", document.baseURI);
        const response = await fetch(catalogUrl, { cache: "no-cache" });
        if (!response.ok) {
            throw new Error(`No se pudo cargar el catálogo (${response.status}).`);
        }

        const catalog = await response.json();
        if (!catalog
                || typeof catalog.name !== "string"
                || typeof catalog.disclaimer !== "string"
                || !Array.isArray(catalog.movies)
                || !catalog.movies.length) {
            throw new Error("El archivo del catálogo no contiene películas.");
        }
        validateCatalog(catalog.movies);
        movies = catalog.movies.map(movie => ({ ...movie, viewCount: 0 }));

        try {
            viewCounts = readStoredViewCounts();
        } catch (error) {
            console.error("No se pudieron leer las vistas locales:", error);
            showStorageWarning(
                "El navegador no pudo leer el historial guardado. Las vistas solo durarán hasta cerrar esta pestaña."
            );
        }

        movies.forEach(movie => {
            movie.viewCount = viewCounts[movie.id] || 0;
        });
        document.getElementById("clear-view-history").hidden = false;
        document.getElementById("dataset-status").textContent =
            `${catalog.name} · ${movies.length} títulos`;
        document.getElementById("catalog-source").textContent = catalog.name;
        document.getElementById("catalog-disclaimer").textContent =
            catalog.disclaimer;
        updateCatalogMetrics();
        renderTopViewed();
        await generateRecommendations();
    } catch (error) {
        console.error("No se pudo iniciar StreamFlix:", error);
        showCatalogMessage(`No se pudo cargar el catálogo: ${error.message}`);
        document.getElementById("dataset-status").textContent =
            "Error al cargar";
    }
}

function validateCatalog(catalogMovies) {
    const seenIds = new Set();
    for (const movie of catalogMovies) {
        if (!movie || typeof movie.id !== "string" || !movie.id.trim()
                || seenIds.has(movie.id)
                || typeof movie.title !== "string" || !movie.title.trim()
                || !Array.isArray(movie.genreIds)
                || movie.genreIds.some(id => !Number.isInteger(id) || id <= 0)
                || (movie.posterPath !== null
                    && movie.posterPath !== undefined
                    && (typeof movie.posterPath !== "string"
                        || !/^\/[A-Za-z0-9._-]+$/.test(movie.posterPath)
                        || movie.posterPath.includes("..")))
                || typeof movie.originalLanguage !== "string"
                || typeof movie.adult !== "boolean"
                || !Number.isFinite(movie.popularity)
                || !Number.isFinite(movie.voteAverage)
                || !Number.isFinite(movie.voteCount)
                || !Number.isFinite(movie.runtimeMinutes)) {
            throw new Error("El catálogo contiene un registro incompleto o inválido.");
        }
        seenIds.add(movie.id);
    }
}

function readStoredViewCounts() {
    const saved = localStorage.getItem(VIEW_STORAGE_KEY);
    if (saved === null) return Object.create(null);

    const parsed = JSON.parse(saved);
    if (!parsed || typeof parsed !== "object" || Array.isArray(parsed)) {
        throw new Error("El historial guardado no tiene el formato esperado.");
    }

    const validCounts = Object.create(null);
    const knownIds = new Set(movies.map(movie => movie.id));
    for (const [movieId, count] of Object.entries(parsed)) {
        if (!knownIds.has(movieId)) continue;
        if (!Number.isSafeInteger(count) || count < 0) {
            throw new Error("El historial contiene un contador inválido.");
        }
        validCounts[movieId] = count;
    }
    return validCounts;
}

function updateCatalogMetrics() {
    const totalViews = movies.reduce(
        (total, movie) => total + movie.viewCount,
        0
    );
    document.getElementById("hero-movies").textContent =
        movies.length.toLocaleString("es");
    document.getElementById("catalog-count").textContent =
        movies.length.toLocaleString("es");
    document.getElementById("catalog-entry-count").textContent =
        movies.length.toLocaleString("es");
    document.getElementById("hero-view-count").textContent =
        totalViews.toLocaleString("es");
    document.getElementById("catalog-views").textContent =
        totalViews.toLocaleString("es");
}

function showStorageWarning(message) {
    const warning = document.getElementById("storage-warning");
    warning.textContent = message;
    warning.hidden = false;
}

function showCatalogMessage(message) {
    const grid = document.getElementById("recommendation-grid");
    grid.replaceChildren();
    const notice = document.createElement("p");
    notice.className = "empty-state";
    notice.textContent = message;
    grid.appendChild(notice);
    document.getElementById("recommendation-count").textContent =
        "No disponible";
}

function setupNavigation() {
    const titleMap = {
        inicio: "Bienvenido a StreamFlix",
        recomendador: "Recomendador interactivo",
        vistas: "Las 10 más vistas",
        datos: "Catálogo y datos",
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
    document.getElementById("clear-view-history").addEventListener("click",
        clearViewHistory);
}

async function generateRecommendations() {
    if (!movies.length) return;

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
    const profileGenres = genresByProfile[profile];
    const candidates = movies.filter(movie => {
        const matchesGenre = movie.genreIds.some(
            genreId => profileGenres.includes(genreId)
        );
        const allowedForFamily = profile !== 2
            || (!movie.adult && movie.genreIds.includes(10751));
        return matchesGenre && allowedForFamily;
    });

    if (requestId !== recommendationRequest) return;
    const maxPopularity = Math.max(
        ...candidates.map(movie => movie.popularity),
        1
    );
    const ranked = candidates.map(movie => {
        const profileMatch = movie.genreIds.some(
            genreId => profileGenres.includes(genreId)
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
}

function renderRecommendations(ranked, profile, language, interactionCount) {
    const grid = document.getElementById("recommendation-grid");
    grid.replaceChildren();
    if (!ranked.length) {
        const notice = document.createElement("p");
        notice.className = "empty-state";
        notice.textContent =
            "No hay películas disponibles para esta combinación de perfil e idioma.";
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
        `${ranked.length} ${ranked.length === 1 ? "película" : "películas"}`;
}

function getTopViewed() {
    return movies.filter(movie => movie.viewCount > 0)
        .sort((first, second) => second.viewCount - first.viewCount)
        .slice(0, 10);
}

function renderTopViewed() {
    const topViewed = getTopViewed();
    const grid = document.getElementById("top-viewed-grid");
    const count = document.getElementById("top-viewed-count");
    grid.replaceChildren();
    if (!topViewed.length) {
        const notice = document.createElement("p");
        notice.className = "empty-state";
        notice.textContent =
            "Aún no hay vistas en este navegador. Abre una ficha para empezar el ranking.";
        grid.appendChild(notice);
        count.textContent = "Sin vistas todavía";
        return;
    }

    topViewed.forEach((movie, index) => {
        const card = createMovieCard(movie, index + 1);
        card.querySelector(".movie-info span").textContent =
            `${movie.viewCount.toLocaleString("es")} vistas`;
        card.addEventListener("click", () =>
            openMovieModal(movie, null, null, 0)
        );
        grid.appendChild(card);
    });
    count.textContent =
        `${topViewed.length} ${topViewed.length === 1 ? "película" : "películas"} · solo aquí`;
}

function createMovieCard(movie, rank, profile) {
    const card = document.createElement("article");
    card.className = "movie-card";

    const cover = document.createElement("div");
    cover.className = "movie-cover";
    const image = document.createElement("img");
    image.src = createPosterUrl(movie);
    image.alt = `Póster de ${movie.title}`;
    image.loading = "lazy";
    image.decoding = "async";
    image.referrerPolicy = "no-referrer";
    image.onerror = () => {
        image.onerror = null;
        image.src = createFallbackPosterUrl(movie);
        image.alt = `Afiche de respaldo de ${movie.title}`;
    };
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
        : "Año no disponible";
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

function createPosterUrl(movie, size = "w342") {
    if (typeof movie.posterPath === "string"
            && /^\/[A-Za-z0-9._-]+$/.test(movie.posterPath)
            && !movie.posterPath.includes("..")) {
        return `${TMDB_IMAGE_BASE_URL}/${size}${movie.posterPath}`;
    }
    return createFallbackPosterUrl(movie);
}

function createFallbackPosterUrl(movie) {
    const palettes = {
        28: ["#441a39", "#f45160", "#f8b446"],
        18: ["#182840", "#4d83bd", "#d9c596"],
        10751: ["#173d3a", "#42b995", "#e7d578"],
        35: ["#462646", "#ec7d75", "#f1c276"],
        10749: ["#462646", "#ec7d75", "#f1c276"],
        878: ["#172d55", "#5484d8", "#8ce6dc"],
        27: ["#251d3d", "#8b5bb4", "#e46c72"]
    };
    const [background, foreground, accent] =
        palettes[movie.genreIds[0]] || ["#283040", "#647da7", "#e4b86a"];
    const titleLines = wrapTitle(movie.title)
        .map((line, index) =>
            `<tspan x="24" dy="${index === 0 ? 0 : 25}">${escapeXml(line)}</tspan>`
        )
        .join("");
    const svg = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 300 450">
<defs><linearGradient id="bg" x2="1" y2="1"><stop stop-color="${background}"/><stop offset="1" stop-color="${foreground}"/></linearGradient><radialGradient id="glow"><stop stop-color="${accent}" stop-opacity=".85"/><stop offset="1" stop-color="${accent}" stop-opacity="0"/></radialGradient></defs>
<rect width="300" height="450" fill="url(#bg)"/><circle cx="221" cy="145" r="118" fill="url(#glow)"/>
<path d="M0 315 Q76 235 146 316 T300 295 V450 H0Z" fill="#080b12" fill-opacity=".52"/>
<path d="M26 220 79 119l42 70 36-49 90 132H26Z" fill="#fff" fill-opacity=".13"/>
<circle cx="73" cy="90" r="3" fill="#fff"/><circle cx="250" cy="68" r="2" fill="#fff"/><circle cx="187" cy="235" r="2" fill="#fff"/>
<text x="24" y="350" fill="#fff" font-family="Arial,sans-serif" font-size="21" font-weight="700">${titleLines}</text>
<text x="25" y="420" fill="${accent}" font-family="Arial,sans-serif" font-size="10" letter-spacing="3">PORTADA NO DISPONIBLE</text>
</svg>`;
    return `data:image/svg+xml;charset=UTF-8,${encodeURIComponent(svg)}`;
}

function wrapTitle(title) {
    const words = title.split(/\s+/);
    const lines = [];
    let line = "";
    words.forEach(word => {
        const candidate = line ? `${line} ${word}` : word;
        if (candidate.length > 19 && line) {
            lines.push(line);
            line = word;
        } else {
            line = candidate;
        }
    });
    if (line) lines.push(line);
    return lines.slice(0, 3);
}

function escapeXml(value) {
    return value.replace(/[&<>"']/g, character => ({
        "&": "&amp;",
        "<": "&lt;",
        ">": "&gt;",
        "\"": "&quot;",
        "'": "&apos;"
    })[character]);
}

function getGenreNames(ids) {
    return ids.map(id => genreNames[id]).filter(Boolean);
}

function openMovieModal(movie, profile, language, interactionCount) {
    const modal = document.getElementById("movie-modal");
    const poster = document.getElementById("modal-poster");
    poster.src = createPosterUrl(movie, "w500");
    poster.alt = `Póster de ${movie.title}`;
    poster.hidden = false;
    poster.referrerPolicy = "no-referrer";
    poster.onerror = () => {
        poster.onerror = null;
        poster.src = createFallbackPosterUrl(movie);
        poster.alt = `Afiche de respaldo de ${movie.title}`;
    };
    document.getElementById("modal-title").textContent = movie.title;
    document.getElementById("modal-overview").textContent =
        movie.overview || "Esta película no tiene sinopsis disponible.";
    const genres = getGenreNames(movie.genreIds);
    const matchesProfile = profile === null
        ? null
        : movie.genreIds.some(
            genreId => genresByProfile[profile].includes(genreId)
        );
    const matchesLanguage = language === null
        ? null
        : movie.originalLanguage === language;
    const reason = [`Géneros: ${genres.join(", ") || "No especificados"}.`];
    if (matchesProfile !== null) {
        reason.push(
            `${matchesProfile ? "Coincide" : "No coincide"} con el perfil ${profileNames[profile]}.`
        );
    }
    if (matchesLanguage !== null) {
        reason.push(
            `${matchesLanguage ? "Coincide" : "No coincide"} con el idioma elegido.`
        );
    }
    document.getElementById("modal-reason").textContent = reason.join(" ");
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
        "Idioma original",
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
        "Vistas en este navegador",
        movie.viewCount.toLocaleString("es"),
        "views"
    );
    addMovieDetail(details, "Peso popularidad", `${(alpha * 100).toFixed(2)}%`);

    modal.classList.add("open");
    modal.setAttribute("aria-hidden", "false");
    document.getElementById("close-modal").focus();
    recordView(movie, details);
}

function recordView(movie, details) {
    const catalogMovie = movies.find(item => item.id === movie.id);
    if (!catalogMovie) {
        throw new Error(`No se encontró la película ${movie.id} en el catálogo.`);
    }
    catalogMovie.viewCount += 1;
    movie.viewCount = catalogMovie.viewCount;
    viewCounts[movie.id] = catalogMovie.viewCount;
    try {
        localStorage.setItem(VIEW_STORAGE_KEY, JSON.stringify(viewCounts));
    } catch (error) {
        console.error("No se pudo guardar la vista en este navegador:", error);
        showStorageWarning(
            "El navegador no permitió guardar las vistas. Se conservarán solo mientras esta pestaña siga abierta."
        );
    }
    details.querySelector('[data-detail="views"] strong').textContent =
        movie.viewCount.toLocaleString("es");
    updateCatalogMetrics();
    renderTopViewed();
}

function clearViewHistory() {
    try {
        localStorage.removeItem(VIEW_STORAGE_KEY);
        viewCounts = Object.create(null);
        movies.forEach(movie => {
            movie.viewCount = 0;
        });
        document.getElementById("storage-warning").hidden = true;
        updateCatalogMetrics();
        renderTopViewed();
    } catch (error) {
        console.error("No se pudo borrar el historial local:", error);
        showStorageWarning(
            "El navegador no permitió borrar el historial guardado."
        );
    }
}

function handleStorageChange(event) {
    if (event.key !== VIEW_STORAGE_KEY) return;
    try {
        viewCounts = readStoredViewCounts();
        movies.forEach(movie => {
            movie.viewCount = viewCounts[movie.id] || 0;
        });
        updateCatalogMetrics();
        renderTopViewed();
    } catch (error) {
        console.error("No se pudo actualizar el historial entre pestañas:", error);
        showStorageWarning(
            "No se pudo sincronizar el historial entre pestañas."
        );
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

window.addEventListener("storage", handleStorageChange);
setupNavigation();
setupControls();
setupModal();
renderResults();
loadData();
