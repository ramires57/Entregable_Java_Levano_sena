# StreamFlix

Recomendador de películas con Java 17 y SQLite. Importa
`TMDB_movie_dataset_v11.csv`, consulta películas por género e idioma, muestra
sus pósteres y registra las fichas abiertas para crear un Top 10 de vistas.

## Ejecutar localmente en Windows

Desde la raíz del proyecto, abre PowerShell:

```powershell
.\mvnw.cmd clean verify
java -jar target\streamflix-1.0.0.jar
```

La primera ejecución importa el CSV a `data\streamflix.db`; con el dataset
completo puede tardar varios minutos. Abre <http://127.0.0.1:4173>. En los
siguientes inicios se reutiliza la importación si el tamaño y la fecha del CSV
no han cambiado.

Si el CSV está en otra ruta, configura `STREAMFLIX_CSV_PATH`. También puedes
cambiar `STREAMFLIX_DB_PATH` y `PORT`.

## Desplegar en Render

El proyecto incluye un `Dockerfile` y un Blueprint en `render.yaml`. El Blueprint
crea un servicio Docker de pago y un disco persistente de 2 GB montado en
`/var/data`. El CSV y SQLite viven en ese disco; el CSV grande no se incluye en
Git ni en la imagen Docker.

1. Confirma los cambios y sube el proyecto a un repositorio remoto **sin** el
   archivo `TMDB_movie_dataset_v11.csv`. El archivo ahora está excluido por
   `.gitignore` y `.dockerignore`.
2. En Render, crea un Blueprint y selecciona el repositorio. Revisa el plan y
   los costos del servicio y del disco antes de confirmar el despliegue.
3. En el primer despliegue, StreamFlix inicia y muestra que el CSV está
   pendiente. Configura SSH para el servicio siguiendo la
   [guía de Render](https://render.com/docs/ssh).
4. Desde PowerShell, copia el CSV al disco persistente usando el host y usuario
   SSH que Render muestra para tu servicio:

   ```powershell
   scp -s .\TMDB_movie_dataset_v11.csv SERVICE@ssh.REGION.render.com:/var/data/TMDB_movie_dataset_v11.csv
   ```

5. Reinicia el servicio desde Render. StreamFlix importará el dataset en
   `/var/data/streamflix.db`; revisa el progreso en los logs. Cuando termine,
   abre el dominio `onrender.com` del servicio.

El servidor escucha en `0.0.0.0` y usa el puerto `PORT` que Render proporciona.
El endpoint `/api/status` se configura como chequeo de salud. La importación se
ejecuta solo cuando el CSV está disponible; si falta, el sitio sigue levantado
y muestra cómo completar la carga.

El plan Free no conserva los archivos locales al suspender o reiniciar el
servicio. Para mantener el catálogo y las vistas, usa el servicio con disco
persistente configurado en `render.yaml`.

## Funcionalidades

- Recomendaciones por perfil, género, idioma y popularidad.
- El perfil Familiar solo muestra películas etiquetadas como Family y excluye
  registros marcados como adultos.
- Pósteres, sinopsis, fecha, calificación, votos y duración cuando están
  disponibles en el dataset.
- Sección con las 10 películas más vistas; una vista se registra al abrir una
  ficha.
- Catálogo, estado de importación y vistas persistidos en SQLite.
- Los datos sintéticos del proyecto académico permanecen en `output/`.

Los datos del catálogo provienen de TMDB; este producto no está respaldado ni
certificado por TMDB.

## Estructura

- `src/streamflix`: implementación Java, importador CSV y API local.
- `portal`: interfaz web interactiva.
- `TMDB_movie_dataset_v11.csv`: dataset local, no incluido en Git.
- `data/streamflix.db`: base SQLite local; en Render se guarda en `/var/data`.
- `output/fase1`: datos sintéticos exportados.
- `output/fase4`, `output/fase6`, `output/fase7`: resultados y diagramas del
  proyecto académico.
- `INFORME_STREAMFLIX.md`: informe académico.
