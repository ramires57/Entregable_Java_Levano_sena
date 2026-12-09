const staticMode = window.STREAMFLIX_STATIC_MODE === true
    || new URLSearchParams(window.location.search).get("static") === "1";
const appScript = document.createElement("script");
const appUrl = new URL(
    staticMode ? "static-app.js" : "backend-app.js",
    document.baseURI
);
appUrl.searchParams.set("v", Date.now().toString());
appScript.src = appUrl.href;
appScript.onerror = () => {
    const status = document.getElementById("dataset-status");
    status.textContent = "No se pudo cargar la aplicación";
};
document.body.appendChild(appScript);
