# Informe del proyecto StreamFlix

## Artificial Intelligence with Machine Learning in Java

> Nota: todos los datos utilizados son sintéticos y contienen patrones inducidos
> por construcción. Las pruebas locales no representan ni deben extrapolarse
> directamente a los más de 15 millones de usuarios reales de una plataforma de
> producción.

## 1. Diagnóstico del caso práctico

StreamFlix utiliza actualmente recomendaciones por géneros populares y rankings
generales. Este enfoque no considera de manera suficiente el historial individual,
las características de las películas, las decisiones temporales ni las diferencias
entre grupos de usuarios.

La propuesta reemplaza el ranking global por un pipeline híbrido. El objetivo es
generar una lista personalizada de diez películas y comprobar si mejora las
métricas respecto del sistema actual.

## 2. Dataset sintético y patrones observados

El generador utiliza la semilla aleatoria 42 y produce:

| Tipo de dato | Cantidad |
|---|---:|
| Usuarios | 2.000 |
| Películas | 500 |
| Interacciones | 60.000 |
| Perfiles latentes | 5 |
| Ruido de calificación | desviación estándar 0,8 |

Los perfiles sintéticos son fan de acción, cinéfilo de drama, familiar,
comedia/romance y ciencia ficción/terror.

Cada usuario interactúa principalmente con películas compatibles con su perfil,
mientras que aproximadamente el 30 % de las selecciones permite introducir
variación. La calificación se calcula a partir del perfil, idioma y ruido gaussiano.

### Tipos de datos

| Entidad | Campos principales |
|---|---|
| Usuario | ID, perfil latente, nombre del perfil, idioma, edad |
| Película | ID, título, género, director, idioma, año, duración, perfil principal, grupo de secuela |
| Interacción | usuario, película, calificación, tiempo visto y finalización |

### Correlaciones obtenidas

| Medición | Resultado real |
|---|---:|
| Pearson calificación/finalización | 0,8026 |
| Interacciones calificadas altas con finalización >80 % | 99,54 % |
| Interacciones que coinciden con el perfil | 74,00 % |

La correlación positiva indica que las calificaciones altas suelen acompañarse de
una finalización elevada. La coincidencia de perfil confirma que el generador
introduce una relación verificable entre gusto y metadatos.

### Etiqueta de decisión

Una interacción se considera positiva cuando:

```text
calificacion >= 4.0 OR finalizacion >= 80%
```

## 3. Modelo híbrido

El modelo combina dos enfoques.

### Filtrado colaborativo

El filtrado colaborativo representa a cada usuario mediante un vector de
calificaciones por película y compara usuarios con similitud coseno. Predice una
película usando la calificación ponderada de usuarios vecinos.

Ventajas:

- Descubre preferencias implícitas.
- Considera usuarios con comportamientos parecidos.
- Puede recomendar opciones fuera del género declarado.

Limitaciones:

- Presenta problemas de arranque en frío.
- Puede ser poco efectivo con usuarios sin interacciones.
- Depende de la densidad de la matriz usuario-película.

### Análisis de contenido

El modelo de contenido construye perfiles usando género, director, idioma,
perfil latente, actores y palabras clave de las películas gustadas.

Ventajas:

- Funciona con usuarios nuevos si existe onboarding.
- Permite explicar las coincidencias.
- Puede utilizar metadatos aunque haya pocas calificaciones.

Limitaciones:

- Puede ofrecer poca variedad.
- Requiere metadatos consistentes.
- Puede sobreenfocar géneros ya consumidos.

### Combinación dinámica

El peso colaborativo se calcula como:

```text
alpha = n / (n + k)
```

En el estudio se seleccionó `k = 30` mediante validación cruzada. Para un usuario
sin interacciones, `alpha` se considera cero y el ranking utiliza perfil declarado,
idioma y popularidad segmentada.

## 4. Árbol de decisión y explicabilidad

El árbol utiliza Gini y los siguientes atributos:

- Perfil coincide.
- Calificación mayor o igual a 4.
- Finalización mayor o igual a 80 %.
- Duración entre 90 y 150 minutos.
- Idioma coincide.

Se utiliza una profundidad máxima de cinco. La etiqueta de entrenamiento es
positiva si la calificación es al menos cuatro o si la finalización alcanza el
80 %.

### Resultado obtenido

```text
└── finalizacion >= 80%
    ├── GUSTO
    └── calificacion >= 4
        ├── GUSTO
        └── NO GUSTO
```

Importancia acumulada por ganancia Gini:

| Atributo | Ganancia normalizada |
|---|---:|
| Finalización alta | 98,85 % |
| Calificación alta | 1,15 % |
| Perfil coincide | 0,00 % |
| Duración apta | 0,00 % |
| Idioma coincide | 0,00 % |

El ejemplo clasificado fue **RECOMENDADA** porque tuvo calificación de 4,5,
finalización de 90 %, duración apta e idioma coincidente.

## 5. Recursión, grafo y complejidad

El grafo contiene 500 películas y 89.500 aristas. Las relaciones se construyen
mediante sagas, secuelas, mismo director, género y palabras clave comunes.

El recorrido recursivo recibe `maxDepth = 2`, mantiene un conjunto de visitados
para evitar ciclos y aplica:

```text
puntaje(vecino) = puntaje(origen) * peso_arista * 0.5^profundidad
```

Se añadió una caché del resultado por nodo y profundidad. En la medición de cinco
corridas:

| Variante | Tiempo promedio |
|---|---:|
| Sin memoización | 11,192240 ms |
| Con memoización | 15,475240 ms |

Ambas variantes encontraron 499 vecinos y generaron los mismos diez mayores
puntajes. En este tamaño, la memoización fue 38,27 % más lenta debido a su
sobrecarga. El objetivo es demostrar su uso y permitir que el sistema conserve
el caché al crecer.

## 6. Arquitectura tecnológica

```text
Datos sintéticos
  -> división entrenamiento/prueba
  -> candidatos colaborativos y de contenido
  -> combinación con peso dinámico
  -> árbol de decisión
  -> expansión recursiva
  -> ranking Top 10
  -> API Java
  -> cliente StreamFlix
```

Para una plataforma real se recomienda:

- Aplicación Java en contenedores.
- PostgreSQL para perfiles y metadatos.
- Redis para caché.
- Pre-cálculo de vecinos y similitudes.
- Kafka o un sistema similar para eventos.
- Balanceadores de carga por región.
- particionamiento por usuario.
- Métricas y registros sin identificar a usuarios.

La implementación local utiliza Java 17 y la biblioteca estándar.

## 7. Pruebas y validación

Se produjo una partición reproducible con semilla 42:

| Conjunto | Interacciones |
|---|---:|
| Entrenamiento | 48.000 |
| Prueba | 12.000 |

No se utilizaron datos de prueba para calcular similitudes ni promedios.

### Validación cruzada de cinco particiones

| k | NDCG@10 | RMSE |
|---:|---:|---:|
| 10 | 0.068219 | 0.753328 |
| 20 | 0.068495 | 0.752751 |
| 30 | 0.068660 | 0.752285 |

El valor seleccionado fue `k = 30`.

### Tabla de ablación final

| Modelo | Precision@10 | Recall@10 | NDCG@10 | RMSE | MAE | Diversidad | Cobertura | Tiempo min | Finalización | Reproducción |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| Baseline | 0,030839 | 0,113201 | 0,069530 | 0,806884 | 0,667703 | 0,000000 | 19,60 % | 79,877949 | 67,987083 % | 43,75 % |
| Solo colaborativo | 0,029663 | 0,107533 | 0,065382 | 0,755305 | 0,611914 | 0,096906 | 59,00 % | 79,877949 | 67,987083 % | 43,75 % |
| Solo contenido | 0,033779 | 0,122611 | 0,073285 | 1,254674 | 1,095023 | 0,000475 | 100,00 % | 79,877949 | 67,987083 % | 43,75 % |
| Híbrido | 0,030999 | 0,111574 | 0,068684 | 0,748379 | 0,607145 | 0,003017 | 62,20 % | 79,877949 | 67,987083 % | 43,75 % |
| Híbrido + árbol + recursión | 0,030572 | 0,107897 | 0,065822 | 0,747700 | 0,619488 | 0,120399 | 20,20 % | 79,877949 | 67,987083 % | 43,75 % |

Los resultados muestran que el contenido tuvo el mejor NDCG@10 y Recall@10.
El modelo ampliado obtuvo el menor RMSE, mientras que el híbrido tuvo el mejor
MAE. Ningún modelo debe considerarse globalmente ganador sin evaluar el producto
junto con diversidad y cobertura.

El híbrido no superó al baseline en NDCG@10 ni Precision@10. Esta diferencia
debe conservarse en el informe: no se debe ocultar una reducción. El modelo
ampliado obtuvo diversidad 0,120399 frente a 0,000000 del baseline y cobertura
20,20 % frente a 19,60 %. Sin embargo, no superó el Recall@10 del baseline en
esta ejecución. En producción se deben realizar pruebas adicionales.

## 8. Comparación y piloto A/B

Se recomienda una prueba controlada:

| Grupo | Sistema |
|---|---|
| A | Popularidad y género más visto |
| B | Modelo híbrido |

Asignación: aleatoria, sin mezclar hogares o perfiles. Duración mínima propuesta:
dos semanas. Métricas principales:

- Tasa de reproducción.
- Tiempo promedio de visualización.
- Finalización.
- Calificación.
- Encuesta de satisfacción.
- Precision@10 y NDCG@10 offline.

Interrupción anticipada si aumenta significativamente el uso de funciones
inadecuadas o disminuyen la finalización y satisfacción.

Las métricas empresariales locales son simuladas y no representan usuarios reales.
Todas registraron 79,877949 minutos de tiempo promedio, 67,987083 % de
finalización y 43,75 % de reproducción relevante en la prueba.

## 9. Casos de éxito

### Netflix

Gomez-Uribe y Hunt describieron en 2015 un ecosistema de recomendación que
combina múltiples señales y personaliza filas completas. Netflix Prize demostró
el interés académico y industrial en mejorar el RMSE de predicciones, pero no
garantiza por sí solo satisfacción o tiempo de visualización. Fuentes: reseñar
antes de publicar.

### Spotify

Spotify combina preferencia histórica, características de audio y fuentes
colaborativas. Es una referencia útil para el uso de modelos híbridos, aunque
no se debe afirmar que utiliza exactamente el mismo modelo sin verificar.

### YouTube

YouTube evalúa señales como tiempo de visualización, abandono, interacción y
historial. Para StreamFlix, las métricas de finalización y tiempo visto son
más relevantes que únicamente las calificaciones.

Los datos cuantitativos específicos de Netflix, Spotify o YouTube deben marcarse
como `verificar` hasta consultar las fuentes oficiales o publicaciones completas.

## 10. Encuesta de satisfacción Likert 1-5

| Pregunta | Escala |
|---|---|
| Las recomendaciones se ajustan a mis gustos | 1 nada - 5 totalmente |
| Encuentro películas interesantes | 1 nada - 5 totalmente |
| Las recomendaciones son variadas | 1 nada - 5 totalmente |
| Entiendo por qué se recomienda una película | 1 nada - 5 totalmente |
| Paso menos tiempo buscando qué ver | 1 nada - 5 totalmente |

Se recomienda calcular media, mediana, desviación estándar y porcentaje
de respuestas 4-5. El sistema puede compararse con una encuesta similar aplicada
al baseline.

## 11. Infraestructura, costos, normativa, SST y ambiente

### Infraestructura estimada

| Componente | Supuesto mensual |
|---|---:|
| Servidor de aplicación | 300-800 USD |
| Base de datos | 200-600 USD |
| Caché y almacenamiento | 100-300 USD |
| Desarrollo inicial | 8.000-15.000 USD |
| Mantenimiento anual | 20-30 % del desarrollo |

Los costos son supuestos; deben validarse con cotizaciones y carga real.

### Normativa y buenas prácticas

- Cumplimiento de la Ley N.º 29733 y su reglamento.
- Consentimiento informado.
- Minimización y anonimización.
- Control de acceso y cifrado.
- Registro de uso y conservación limitada.
- Eliminación o revocación de datos personales.
- Revisión de sesgos por perfil, edad, idioma o género.

### Seguridad y salud en el trabajo

En el desarrollo se deben aplicar pausas activas, ajustes ergonómicos de
pantalla, teclado y silla, iluminación adecuada y prevención de fatiga visual.
Los servidores se administran con reglas de acceso y permisos mínimos.

### Responsabilidad ambiental

La eficiencia algorítmica reduce CPU, memoria y consumo eléctrico. El sistema
debe usar caché, procesar lotes fuera de horas críticas, apagar recursos o
instancias no utilizadas y preferir proveedores con uso energético transparente
y energías renovables.

## 12. Conclusiones y respuestas a las cinco preguntas guía

| Pregunta guía | Respuesta |
|---|---|
| 1. ¿Cómo mejora la IA la personalización? | Aprende de interacciones, perfiles, metadatos y usuarios similares. Permite adaptar el ranking, explicar decisiones y manejar usuarios nuevos con onboarding. |
| 2. ¿Filtrado colaborativo o análisis de contenido? | El colaborativo descubre patrones sociales y novedades; el contenido usa metadatos y funciona mejor ante poca historia. El híbrido evita depender de uno solo. En esta ejecución, contenido obtuvo el mejor NDCG@10: 0,073285. |
| 3. ¿Cómo identifica el árbol las características relevantes? | Divide los ejemplos usando Gini y conserva los atributos con mayor ganancia. En el resultado real, finalización alta tuvo 98,85 % de importancia y calificación alta 1,15 %. |
| 4. ¿Cómo ayuda la recursividad? | Recorre relaciones de sagas, directores y géneros con profundidad limitada y visitados para evitar ciclos. Con memoización se persisten resultados repetidos. En este dataset pequeño fue 38,27 % más lenta por sobrecarga. |
| 5. ¿Qué métricas comparan el éxito? | Precision@10, Recall@10, NDCG@10, RMSE, MAE, diversidad y cobertura, junto con tiempo, finalización, reproducción y encuesta. Los resultados reales son una comparación offline y no garantizan mejora en 15 millones de usuarios. |

### Conclusión general

La propuesta cumple el objetivo técnico al incorporar datos sintéticos,
filtrado colaborativo, análisis de contenido, híbrido dinámico, árbol Gini,
recursión, validación cruzada y comparación con el baseline.

En la corrida final, el híbrido obtuvo RMSE 0,748379 y MAE 0,607145. El modelo
híbrido con árbol y recursión obtuvo el menor RMSE: 0,747700. Sin embargo, el
modelo de contenido obtuvo el mayor NDCG@10: 0,073285. No se recomienda realizar
un despliegue masivo solamente con estos datos sintéticos.

Los próximos pasos son calibrar las señales reales, medir satisfacción y tiempo
de visualización con A/B, revisar sesgos y privacidad, y ejecutar pruebas de carga
antes de cualquier implementación a escala.
