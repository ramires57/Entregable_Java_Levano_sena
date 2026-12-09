const staticMode = window.STREAMFLIX_STATIC_MODE === true
    || new URLSearchParams(window.location.search).get("static") === "1";
const appScript = document.createElement("script");
appScript.src = new URL(
    staticMode ? "static-app.js" : "backend-app.js",
    document.baseURI
).href;
appScript.onerror = () => {
    const status = document.getElementById("dataset-status");
    status.textContent = "No se pudo cargar la aplicación";
};
document.body.appendChild(appScript);
