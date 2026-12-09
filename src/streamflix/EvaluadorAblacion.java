package streamflix;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class EvaluadorAblacion {
    private final List<Usuario> usuarios;
    private final List<Pelicula> peliculas;

    public EvaluadorAblacion(List<Usuario> usuarios,
                             List<Pelicula> peliculas) {
        this.usuarios = usuarios;
        this.peliculas = peliculas;
    }

    public ResultadoEvaluacion evaluar(
            List<Interaccion> entrenamiento,
            List<Interaccion> prueba,
            String modelo,
            BaselinePopularidad baseline,
            ModeloColaborativo colaborativo,
            ModeloContenido contenido,
            ModeloHibrido hibrido,
            ArbolDecision arbol,
            GrafoPeliculas grafo) {

        Map<Integer, Set<Integer>> vistasEntrenamiento =
            agruparVistas(entrenamiento);
        Map<Integer, Set<Integer>> relevantesPrueba =
            agruparRelevantes(prueba);

        double sumaPrecision = 0.0;
        double sumaRecall = 0.0;
        double sumaNdcg = 0.0;
        double sumaRmse = 0.0;
        double sumaMae = 0.0;
        double sumaDiversidad = 0.0;
        int usuariosEvaluados = 0;
        int predicciones = 0;
        Set<Integer> peliculasRecomendadas = new HashSet<>();

        for (Usuario usuario : usuarios) {
            Set<Integer> relevantes =
                relevantesPrueba.getOrDefault(usuario.getId(), new HashSet<>());
            if (relevantes.isEmpty()) {
                continue;
            }

            Set<Integer> vistas =
                vistasEntrenamiento.getOrDefault(usuario.getId(), new HashSet<>());
            int numeroInteracciones = vistas.size();

            List<PeliculaRecomendada> ranking =
                crearRanking(
                    modelo,
                    usuario,
                    vistas,
                    numeroInteracciones,
                    baseline,
                    colaborativo,
                    contenido,
                    hibrido,
                    arbol,
                    grafo
                );

            List<Integer> ids = new ArrayList<>();
            for (PeliculaRecomendada recomendacion : ranking) {
                ids.add(recomendacion.getPelicula().getId());
                peliculasRecomendadas.add(recomendacion.getPelicula().getId());
            }

            int aciertos = 0;
            double dcg = 0.0;
            for (int i = 0; i < ids.size(); i++) {
                if (relevantes.contains(ids.get(i))) {
                    aciertos++;
                    dcg += 1.0 / (Math.log(i + 2.0) / Math.log(2.0));
                }
            }

            int ideal = Math.min(relevantes.size(), Config.TOP_N);
            double idcg = 0.0;
            for (int i = 0; i < ideal; i++) {
                idcg += 1.0 / (Math.log(i + 2.0) / Math.log(2.0));
            }

            sumaPrecision += aciertos / (double) Config.TOP_N;
            sumaRecall += aciertos / (double) relevantes.size();
            sumaNdcg += idcg == 0.0 ? 0.0 : dcg / idcg;
            sumaDiversidad += diversidad(ranking);
            usuariosEvaluados++;

            for (Interaccion interaccion : prueba) {
                if (interaccion.getUsuarioId() != usuario.getId()
                        || !ids.contains(interaccion.getPeliculaId())) {
                    continue;
                }
                double prediccion =
                    predecirCalificacion(
                        modelo,
                        interaccion.getPeliculaId(),
                        usuario,
                        baseline,
                        colaborativo,
                        contenido
                    );
                double error =
                    prediccion - interaccion.getCalificacion();
                sumaRmse += error * error;
                sumaMae += Math.abs(error);
                predicciones++;
            }
        }

        double precision = usuariosEvaluados == 0
            ? 0.0 : sumaPrecision / usuariosEvaluados;
        double recall = usuariosEvaluados == 0
            ? 0.0 : sumaRecall / usuariosEvaluados;
        double ndcg = usuariosEvaluados == 0
            ? 0.0 : sumaNdcg / usuariosEvaluados;
        double rmse = predicciones == 0
            ? 0.0 : Math.sqrt(sumaRmse / predicciones);
        double mae = predicciones == 0
            ? 0.0 : sumaMae / predicciones;
        double diversidad = usuariosEvaluados == 0
            ? 0.0 : sumaDiversidad / usuariosEvaluados;
        double cobertura = peliculas.isEmpty()
            ? 0.0
            : peliculasRecomendadas.size() * 100.0 / peliculas.size();

        double sumaTiempo = 0.0;
        double sumaFinalizacion = 0.0;
        int relevantesNegocio = 0;
        for (Interaccion interaccion : prueba) {
            sumaTiempo += interaccion.getTiempoVisto();
            sumaFinalizacion += interaccion.getFinalizacion();
            if (interaccion.isGusto()) {
                relevantesNegocio++;
            }
        }
        double tiempo = prueba.isEmpty()
            ? 0.0 : sumaTiempo / prueba.size();
        double finalizacion = prueba.isEmpty()
            ? 0.0 : sumaFinalizacion / prueba.size();
        double reproduccion = prueba.isEmpty()
            ? 0.0 : relevantesNegocio * 100.0 / prueba.size();

        return new ResultadoEvaluacion(
            precision,
            recall,
            ndcg,
            rmse,
            mae,
            diversidad,
            cobertura,
            tiempo,
            finalizacion,
            reproduccion
        );
    }

    private List<PeliculaRecomendada> crearRanking(
            String modelo,
            Usuario usuario,
            Set<Integer> vistas,
            int numeroInteracciones,
            BaselinePopularidad baseline,
            ModeloColaborativo colaborativo,
            ModeloContenido contenido,
            ModeloHibrido hibrido,
            ArbolDecision arbol,
            GrafoPeliculas grafo) {

        List<PeliculaRecomendada> ranking;

        switch (modelo) {
            case "Solo colaborativo":
                ranking = colaborativo.recomendar(
                    usuario, peliculas, vistas, Config.TOP_N);
                break;
            case "Solo contenido":
                ranking = contenido.recomendar(
                    usuario, peliculas, vistas, Config.TOP_N);
                break;
            case "Hibrido":
                ranking = hibrido.recomendar(
                    usuario,
                    peliculas,
                    vistas,
                    Config.TOP_N,
                    numeroInteracciones
                );
                break;
            case "Hibrido + arbol + recursion":
                ranking = hibrido.recomendar(
                    usuario,
                    peliculas,
                    vistas,
                    100,
                    numeroInteracciones
                );
                List<PeliculaRecomendada> rankingAmpliado =
                    new ArrayList<>();
                for (PeliculaRecomendada recomendacion : ranking) {
                    Pelicula pelicula = recomendacion.getPelicula();
                    double puntajeRecursion = 0.0;
                    if (grafo != null) {
                        Map<Integer, Double> expandido =
                            grafo.expandirConMemoizacion(
                                pelicula.getId(),
                                1.0,
                                Config.MAX_GRAPH_DEPTH
                            );
                        puntajeRecursion =
                            expandido.entrySet().stream()
                                .mapToDouble(Map.Entry::getValue)
                                .sum();
                    }

                    Interaccion ejemplo =
                        new Interaccion(
                            usuario.getId(),
                            pelicula.getId(),
                            4.0,
                            pelicula.getDuracionMinutos() * 0.85,
                            0.85
                        );
                    ArbolDecision.ResultadoClasificacion clasificacion =
                        arbol.clasificar(usuario, pelicula, ejemplo);

                    double puntajeFinal =
                        clasificacion.isRecomendada()
                            ? recomendacion.getPuntaje()
                                + puntajeRecursion * 0.05
                            : -100.0;
                    rankingAmpliado.add(
                        new PeliculaRecomendada(pelicula, puntajeFinal)
                    );
                }
                rankingAmpliado.sort((a, b) ->
                    Double.compare(b.getPuntaje(), a.getPuntaje()));
                ranking = rankingAmpliado;
                if (ranking.size() > Config.TOP_N) {
                    ranking = new ArrayList<>(
                        ranking.subList(0, Config.TOP_N));
                }
                break;
            default:
                ranking = baseline.recomendar(
                    usuario, peliculas, vistas, Config.TOP_N);
        }
        return ranking;
    }

    private double predecirCalificacion(
            String modelo,
            int peliculaId,
            Usuario usuario,
            BaselinePopularidad baseline,
            ModeloColaborativo colaborativo,
            ModeloContenido contenido) {

        if ("Solo colaborativo".equals(modelo)
                || "Hibrido".equals(modelo)
                || "Hibrido + arbol + recursion".equals(modelo)) {
            Map<Integer, Double> promedio =
                colaborativo.predecirCatalogo(
                    usuario.getId(),
                    new HashSet<>()
                );
            if (promedio.containsKey(peliculaId)) {
                return promedio.get(peliculaId);
            }
        }
        if ("Solo contenido".equals(modelo)) {
            return 3.0;
        }
        return baseline.predecirCalificacion(peliculaId);
    }

    private double diversidad(List<PeliculaRecomendada> ranking) {
        if (ranking.size() < 2) {
            return 1.0;
        }
        int pares = 0;
        int diferentes = 0;
        for (int i = 0; i < ranking.size(); i++) {
            for (int j = i + 1; j < ranking.size(); j++) {
                pares++;
                if (!ranking.get(i).getPelicula().getGenero().equals(
                        ranking.get(j).getPelicula().getGenero())) {
                    diferentes++;
                }
            }
        }
        return pares == 0 ? 0.0 : diferentes / (double) pares;
    }

    private Map<Integer, Set<Integer>> agruparVistas(
            List<Interaccion> interacciones) {
        Map<Integer, Set<Integer>> resultado = new HashMap<>();
        for (Interaccion interaccion : interacciones) {
            resultado.computeIfAbsent(
                interaccion.getUsuarioId(),
                id -> new HashSet<>()
            ).add(interaccion.getPeliculaId());
        }
        return resultado;
    }

    private Map<Integer, Set<Integer>> agruparRelevantes(
            List<Interaccion> interacciones) {
        Map<Integer, Set<Integer>> resultado = new HashMap<>();
        for (Interaccion interaccion : interacciones) {
            if (interaccion.isGusto()) {
                resultado.computeIfAbsent(
                    interaccion.getUsuarioId(),
                    id -> new HashSet<>()
                ).add(interaccion.getPeliculaId());
            }
        }
        return resultado;
    }
}
