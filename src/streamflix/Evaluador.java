package streamflix;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class Evaluador {
    private final List<Usuario> usuarios;
    private final List<Pelicula> peliculas;

    public Evaluador(List<Usuario> usuarios, List<Pelicula> peliculas) {
        this.usuarios = usuarios;
        this.peliculas = peliculas;
    }

    public ResultadoEvaluacion evaluar(
            List<Interaccion> entrenamiento,
            List<Interaccion> prueba,
            BaselinePopularidad baseline) {

        Map<Integer, Usuario> usuariosPorId = crearIndiceUsuarios();
        Map<Integer, Pelicula> peliculasPorId = crearIndicePeliculas();
        Map<Integer, Set<Integer>> vistasEntrenamiento =
            agruparVistas(entrenamiento);
        Map<Integer, Set<Integer>> relevantesPrueba =
            agruparRelevantes(prueba);

        double sumaPrecision = 0.0;
        double sumaRecall = 0.0;
        double sumaNdcg = 0.0;
        double sumaRmse = 0.0;
        double sumaMae = 0.0;
        int contadorRmseMae = 0;
        double sumaDiversidad = 0.0;
        int usuariosEvaluados = 0;

        Set<Integer> peliculasRecomendadasUnicas = new HashSet<>();

        for (Usuario usuario : usuarios) {
            Set<Integer> relevantes =
                relevantesPrueba.getOrDefault(usuario.getId(), new HashSet<>());
            if (relevantes.isEmpty()) {
                continue;
            }

            Set<Integer> vistas =
                vistasEntrenamiento.getOrDefault(usuario.getId(), new HashSet<>());
            List<PeliculaRecomendada> ranking = baseline.recomendar(
                usuario,
                peliculas,
                vistas,
                Config.TOP_N
            );

            List<Integer> ids = ranking.stream()
                .map(recomendacion -> recomendacion.getPelicula().getId())
                .toList();

            int aciertos = 0;
            double dcg = 0.0;
            for (int i = 0; i < ids.size(); i++) {
                if (relevantes.contains(ids.get(i))) {
                    aciertos++;
                    dcg += 1.0 / (Math.log(i + 2.0) / Math.log(2.0));
                }
            }

            double precision = aciertos / (double) Config.TOP_N;
            double recall = aciertos / (double) relevantes.size();

            int idealAciertos =
                Math.min(relevantes.size(), Config.TOP_N);
            double idcg = 0.0;
            for (int i = 0; i < idealAciertos; i++) {
                idcg += 1.0 / (Math.log(i + 2.0) / Math.log(2.0));
            }
            double ndcg = idcg == 0.0 ? 0.0 : dcg / idcg;

            sumaPrecision += precision;
            sumaRecall += recall;
            sumaNdcg += ndcg;
            sumaDiversidad += calcularDiversidad(ranking, peliculasPorId);
            usuariosEvaluados++;
            peliculasRecomendadasUnicas.addAll(ids);

            for (Interaccion interaccion : prueba) {
                if (interaccion.getUsuarioId() == usuario.getId()
                        && ids.contains(interaccion.getPeliculaId())) {
                    double prediccion =
                        baseline.predecirCalificacion(interaccion.getPeliculaId());
                    double error =
                        prediccion - interaccion.getCalificacion();
                    sumaRmse += error * error;
                    sumaMae += Math.abs(error);
                    contadorRmseMae++;
                }
            }
        }

        double precision = usuariosEvaluados == 0
            ? 0.0 : sumaPrecision / usuariosEvaluados;
        double recall = usuariosEvaluados == 0
            ? 0.0 : sumaRecall / usuariosEvaluados;
        double ndcg = usuariosEvaluados == 0
            ? 0.0 : sumaNdcg / usuariosEvaluados;
        double rmse = contadorRmseMae == 0
            ? 0.0 : Math.sqrt(sumaRmse / contadorRmseMae);
        double mae = contadorRmseMae == 0
            ? 0.0 : sumaMae / contadorRmseMae;
        double diversidad = usuariosEvaluados == 0
            ? 0.0 : sumaDiversidad / usuariosEvaluados;
        double cobertura =
            peliculas.isEmpty()
                ? 0.0
                : peliculasRecomendadasUnicas.size() * 100.0 / peliculas.size();

        double[] negocios = calcularMetricasNegocio(prueba);

        return new ResultadoEvaluacion(
            precision,
            recall,
            ndcg,
            rmse,
            mae,
            diversidad,
            cobertura,
            negocios[0],
            negocios[1],
            negocios[2]
        );
    }

    private double calcularDiversidad(
            List<PeliculaRecomendada> ranking,
            Map<Integer, Pelicula> peliculasPorId) {
        if (ranking.size() < 2) {
            return 1.0;
        }

        int pares = 0;
        int paresDiferentes = 0;
        for (int i = 0; i < ranking.size(); i++) {
            Pelicula primera =
                ranking.get(i).getPelicula();
            for (int j = i + 1; j < ranking.size(); j++) {
                Pelicula segunda =
                    ranking.get(j).getPelicula();
                pares++;
                if (!primera.getGenero().equals(segunda.getGenero())) {
                    paresDiferentes++;
                }
            }
        }
        return pares == 0 ? 0.0 : paresDiferentes / (double) pares;
    }

    private double[] calcularMetricasNegocio(List<Interaccion> prueba) {
        if (prueba.isEmpty()) {
            return new double[]{0.0, 0.0, 0.0};
        }

        double sumaTiempo = 0.0;
        double sumaFinalizacion = 0.0;
        int reproduccionesRelevantes = 0;
        for (Interaccion interaccion : prueba) {
            sumaTiempo += interaccion.getTiempoVisto();
            sumaFinalizacion += interaccion.getFinalizacion();
            if (interaccion.isGusto()) {
                reproduccionesRelevantes++;
            }
        }

        return new double[]{
            sumaTiempo / prueba.size(),
            sumaFinalizacion / prueba.size(),
            reproduccionesRelevantes * 100.0 / prueba.size()
        };
    }

    private Map<Integer, Usuario> crearIndiceUsuarios() {
        Map<Integer, Usuario> indice = new HashMap<>();
        for (Usuario usuario : usuarios) {
            indice.put(usuario.getId(), usuario);
        }
        return indice;
    }

    private Map<Integer, Pelicula> crearIndicePeliculas() {
        Map<Integer, Pelicula> indice = new HashMap<>();
        for (Pelicula pelicula : peliculas) {
            indice.put(pelicula.getId(), pelicula);
        }
        return indice;
    }

    private Map<Integer, Set<Integer>> agruparVistas(
            List<Interaccion> interacciones) {
        Map<Integer, Set<Integer>> vistas = new HashMap<>();
        for (Interaccion interaccion : interacciones) {
            vistas.computeIfAbsent(
                    interaccion.getUsuarioId(), id -> new HashSet<>())
                .add(interaccion.getPeliculaId());
        }
        return vistas;
    }

    private Map<Integer, Set<Integer>> agruparRelevantes(
            List<Interaccion> interacciones) {
        Map<Integer, Set<Integer>> relevantes = new HashMap<>();
        for (Interaccion interaccion : interacciones) {
            if (interaccion.isGusto()) {
                relevantes.computeIfAbsent(
                        interaccion.getUsuarioId(), id -> new HashSet<>())
                    .add(interaccion.getPeliculaId());
            }
        }
        return relevantes;
    }
}
