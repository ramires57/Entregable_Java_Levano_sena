# StreamFlix

StreamFlix es un recomendador académico de películas con dos formas de uso:

- **GitHub Pages:** demostración estática, gratuita y pública con un catálogo
  compacto de 150 películas seleccionadas del dataset TMDB. No requiere
  servidor ni base de datos.
- **Java local:** aplicación con API y SQLite que puede importar el CSV TMDB
  disponible en tu computador.

## Publicar la demostración gratuita en GitHub Pages

El workflow de GitHub Actions en `.github/workflows/pages.yml` publica la
carpeta `portal/` cada vez que se actualiza la rama `main`.

1. En GitHub, abre **Settings → Pages** del repositorio.
2. En **Build and deployment**, selecciona **GitHub Actions** como fuente.
3. Sube los cambios a `main` o ejecuta manualmente **Deploy StreamFlix to
   GitHub Pages** desde la pestaña **Actions**.
4. Cuando termine el workflow, abre la URL que aparece en **Settings → Pages**
   o en el despliegue de Actions.

Pages solo sirve HTML, CSS, JavaScript y JSON; no ejecuta Java ni SQLite. La
publicación incluye únicamente una selección compacta de metadatos y rutas de
póster extraídos del CSV local; no incluye el CSV completo ni archivos de
imagen. Las portadas se solicitan directamente a `image.tmdb.org`, por lo que
requieren conexión a Internet y dependen de la disponibilidad de TMDB. El
catálogo es público, pero el contador de vistas se guarda en `localStorage` del
navegador de cada visitante y no se comparte ni sincroniza entre personas o
dispositivos. El visitante puede borrar su historial en **Más vistas**.

Para probar la versión estática en el computador, desde la raíz del proyecto
ejecuta:

```powershell
python -m http.server 8000 --directory portal
```

Abre <http://localhost:8000/?static=1>. Usa un servidor local en lugar de abrir
el HTML directamente como archivo, porque el navegador debe poder cargar el
catálogo JSON.

## Ejecutar el backend Java local

Necesitas Java 17 o superior. Desde PowerShell, en la raíz del proyecto:

```powershell
.\mvnw.cmd clean verify
java -jar target\streamflix-1.0.0.jar
```

Abre <http://127.0.0.1:4173>. El backend busca
`TMDB_movie_dataset_v11.csv` en la raíz y crea la base en
`data\streamflix.db`. El CSV y la base de datos están excluidos de Git.
La primera importación puede tardar varios minutos.

Si el CSV está en otra ruta, configura `STREAMFLIX_CSV_PATH`. También puedes
cambiar `STREAMFLIX_DB_PATH` y `PORT`. Si el CSV no está disponible, el
servidor inicia igualmente y la interfaz indica que el catálogo está pendiente.
Las vistas del backend se guardan en SQLite y son compartidas por quienes usan
esa misma instalación.

## Render (opcional)

El proyecto conserva `Dockerfile` y `render.yaml` para un despliegue con
almacenamiento persistente. Render Free no conserva de forma fiable la base
SQLite al reiniciar o suspender el servicio; el servicio y el disco persistente
pueden generar cargos. No despliegues allí si necesitas una opción sin costo.
El CSV grande no debe subirse al repositorio ni incluirse en la imagen Docker.

## Funcionalidades

- Recomendaciones por perfil, género, idioma y popularidad.
- El perfil Familiar solo incluye películas con género familiar y excluye
  registros marcados como adultos.
- Portadas TMDB remotas en tamaño `w342`, con carga diferida y respaldo SVG;
  el backend Java puede mostrar los pósteres disponibles en el CSV.
- Fichas con detalles y un Top 10 de películas vistas.
- En Pages, las vistas son locales al navegador; en Java, se almacenan en
  SQLite.
- Los datos sintéticos del proyecto académico permanecen en `output/`.

`portal/catalog.json` contiene 150 películas seleccionadas con sus metadatos y
rutas `poster_path`; las imágenes no se almacenan en el repositorio. El CSV
TMDB debe obtenerse y utilizarse de acuerdo con sus condiciones y licencias.
StreamFlix no está respaldado ni certificado por TMDB.

## Estructura

- `src/streamflix`: servidor Java, importador CSV y API.
- `portal`: interfaz compartida con modos Java y GitHub Pages.
- `portal/catalog.json`: catálogo compacto para la demostración estática.
- `TMDB_movie_dataset_v11.csv`: dataset local, no incluido en Git.
- `data/streamflix.db`: base SQLite local, no incluida en Git.
- `output/`: datos y resultados sintéticos del proyecto académico.
- `INFORME_STREAMFLIX.md`: informe académico.
