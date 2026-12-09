package streamflix;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ArbolDecision {
    public enum Atributo {
        PERFIL_COINCIDE,
        CALIFICACION_ALTA,
        FINALIZACION_ALTA,
        DURACION_APTA,
        IDIOMA_COINCIDE
    }

    private final Nodo raiz;
    private final Map<Atributo, Double> importancia;

    public ArbolDecision(List<Interaccion> interacciones,
                         List<Usuario> usuarios,
                         List<Pelicula> peliculas,
                         int profundidadMaxima) {
        Map<Integer, Usuario> usuariosPorId = new HashMap<>();
        Map<Integer, Pelicula> peliculasPorId = new HashMap<>();
        for (Usuario usuario : usuarios) {
            usuariosPorId.put(usuario.getId(), usuario);
        }
        for (Pelicula pelicula : peliculas) {
            peliculasPorId.put(pelicula.getId(), pelicula);
        }

        List<EjemploArbol> ejemplos = new ArrayList<>();
        for (Interaccion interaccion : interacciones) {
            Usuario usuario = usuariosPorId.get(interaccion.getUsuarioId());
            Pelicula pelicula =
                peliculasPorId.get(interaccion.getPeliculaId());
            if (usuario == null || pelicula == null) {
                continue;
            }
            ejemplos.add(crearEjemplo(usuario, pelicula, interaccion));
        }

        this.importancia = new HashMap<>();
        for (Atributo atributo : Atributo.values()) {
            importancia.put(atributo, 0.0);
        }

        this.raiz = construir(
            ejemplos,
            0,
            profundidadMaxima,
            Arrays.asList(Atributo.values())
        );
    }

    public ResultadoClasificacion clasificar(Usuario usuario,
                                             Pelicula pelicula,
                                             Interaccion interaccion) {
        EjemploArbol ejemplo =
            crearEjemplo(usuario, pelicula, interaccion);
        Nodo nodo = raiz;
        List<String> reglas = new ArrayList<>();

        while (!nodo.esHoja()) {
            boolean valor = ejemplo.valor(nodo.atributo);
            String descripcion = descripcionCondicion(
                nodo.atributo,
                valor
            );
            reglas.add(descripcion);
            nodo = valor ? nodo.hijoVerdadero : nodo.hijoFalso;
        }

        return new ResultadoClasificacion(
            nodo.gusto,
            nodo.gusto ? "RECOMENDADA" : "NO_RECOMENDADA",
            String.join("; ", reglas),
            crearRazonLegible(nodo.gusto, ejemplo)
        );
    }

    public Map<Atributo, Double> getImportancia() {
        return Collections.unmodifiableMap(importancia);
    }

    public String toTextTree() {
        StringBuilder resultado = new StringBuilder();
        escribirNodo(raiz, "", true, resultado);
        return resultado.toString();
    }

    private Nodo construir(List<EjemploArbol> ejemplos,
                           int profundidad,
                           int profundidadMaxima,
                           List<Atributo> disponibles) {
        int positivos = contarPositivos(ejemplos);
        int negativos = ejemplos.size() - positivos;

        if (ejemplos.isEmpty()) {
            return Nodo.hoja(false);
        }
        if (positivos == ejemplos.size()) {
            return Nodo.hoja(true);
        }
        if (negativos == ejemplos.size()) {
            return Nodo.hoja(false);
        }
        if (profundidad >= profundidadMaxima || disponibles.isEmpty()) {
            return Nodo.hoja(positivos >= negativos);
        }

        double giniPadre = gini(positivos, ejemplos.size());
        Atributo mejorAtributo = null;
        double mejorGanancia = -1.0;
        List<EjemploArbol> mejorVerdadero = new ArrayList<>();
        List<EjemploArbol> mejorFalso = new ArrayList<>();

        for (Atributo atributo : disponibles) {
            List<EjemploArbol> verdadero = new ArrayList<>();
            List<EjemploArbol> falso = new ArrayList<>();
            dividir(ejemplos, atributo, verdadero, falso);

            if (verdadero.isEmpty() || falso.isEmpty()) {
                continue;
            }

            double giniVerdadero =
                gini(contarPositivos(verdadero), verdadero.size());
            double giniFalso =
                gini(contarPositivos(falso), falso.size());
            double ponderado =
                giniVerdadero * verdadero.size() / ejemplos.size()
                + giniFalso * falso.size() / ejemplos.size();
            double ganancia = giniPadre - ponderado;

            if (ganancia > mejorGanancia) {
                mejorGanancia = ganancia;
                mejorAtributo = atributo;
                mejorVerdadero = verdadero;
                mejorFalso = falso;
            }
        }

        if (mejorAtributo == null) {
            return Nodo.hoja(positivos >= negativos);
        }

        importancia.put(
            mejorAtributo,
            importancia.get(mejorAtributo) + mejorGanancia
        );

        List<Atributo> restantes = new ArrayList<>(disponibles);
        restantes.remove(mejorAtributo);

        Nodo nodo = new Nodo(mejorAtributo);
        nodo.hijoVerdadero = construir(
            mejorVerdadero,
            profundidad + 1,
            profundidadMaxima,
            restantes
        );
        nodo.hijoFalso = construir(
            mejorFalso,
            profundidad + 1,
            profundidadMaxima,
            restantes
        );
        return nodo;
    }

    private EjemploArbol crearEjemplo(Usuario usuario,
                                      Pelicula pelicula,
                                      Interaccion interaccion) {
        boolean perfilCoincide =
            usuario.getPerfilLatente() == pelicula.getPerfilPrincipal();
        boolean calificacionAlta =
            interaccion.getCalificacion() >= 4.0;
        boolean finalizacionAlta =
            interaccion.getFinalizacion() >= 0.80;
        boolean duracionApta =
            pelicula.getDuracionMinutos() >= 90
            && pelicula.getDuracionMinutos() <= 150;
        boolean idiomaCoincide =
            usuario.getIdiomaPreferido().equals(pelicula.getIdioma());

        return new EjemploArbol(
            perfilCoincide,
            calificacionAlta,
            finalizacionAlta,
            duracionApta,
            idiomaCoincide,
            interaccion.isGusto()
        );
    }

    private void dividir(List<EjemploArbol> ejemplos,
                         Atributo atributo,
                         List<EjemploArbol> verdadero,
                         List<EjemploArbol> falso) {
        for (EjemploArbol ejemplo : ejemplos) {
            if (ejemplo.valor(atributo)) {
                verdadero.add(ejemplo);
            } else {
                falso.add(ejemplo);
            }
        }
    }

    private int contarPositivos(List<EjemploArbol> ejemplos) {
        int positivos = 0;
        for (EjemploArbol ejemplo : ejemplos) {
            if (ejemplo.gusto) {
                positivos++;
            }
        }
        return positivos;
    }

    private double gini(int positivos, int total) {
        if (total == 0) {
            return 0.0;
        }
        double proporcionPositiva = positivos / (double) total;
        double proporcionNegativa = 1.0 - proporcionPositiva;
        return 1.0 - proporcionPositiva * proporcionPositiva
            - proporcionNegativa * proporcionNegativa;
    }

    private void escribirNodo(Nodo nodo, String prefijo,
                              boolean esUltimo, StringBuilder salida) {
        if (nodo.esHoja()) {
            salida.append(prefijo)
                .append(esUltimo ? "└── " : "├── ")
                .append(nodo.gusto ? "GUSTO" : "NO GUSTO")
                .append("\n");
            return;
        }

        salida.append(prefijo)
            .append(esUltimo ? "└── " : "├── ")
            .append(nombreAtributo(nodo.atributo))
            .append("\n");

        String nuevoPrefijo = prefijo + (esUltimo ? "    " : "│   ");
        escribirNodo(nodo.hijoVerdadero,
            nuevoPrefijo,
            false,
            salida);
        escribirNodo(nodo.hijoFalso,
            nuevoPrefijo,
            true,
            salida);
    }

    private String nombreAtributo(Atributo atributo) {
        switch (atributo) {
            case PERFIL_COINCIDE:
                return "perfil coincide";
            case CALIFICACION_ALTA:
                return "calificacion >= 4";
            case FINALIZACION_ALTA:
                return "finalizacion >= 80%";
            case DURACION_APTA:
                return "duracion entre 90 y 150 minutos";
            case IDIOMA_COINCIDE:
                return "idioma coincide";
            default:
                return atributo.name();
        }
    }

    private String descripcionCondicion(Atributo atributo, boolean valor) {
        String nombre = nombreAtributo(atributo);
        return nombre + (valor ? " = si" : " = no");
    }

    private String crearRazonLegible(boolean gusto,
                                     EjemploArbol ejemplo) {
        if (!gusto) {
            return "No cumple suficientes condiciones de preferencia "
                + "para recomendar esta pelicula.";
        }

        List<String> razones = new ArrayList<>();
        if (ejemplo.perfilCoincide) {
            razones.add("coincide con el perfil latente");
        }
        if (ejemplo.calificacionAlta) {
            razones.add("la calificacion es de al menos 4");
        }
        if (ejemplo.finalizacionAlta) {
            razones.add("la finalizacion supera el 80%");
        }
        if (ejemplo.duracionApta) {
            razones.add("la duracion esta dentro del rango esperado");
        }
        if (ejemplo.idiomaCoincide) {
            razones.add("el idioma coincide");
        }

        if (razones.isEmpty()) {
            return "El modelo clasifica la pelicula como gustada.";
        }
        return "Porque " + String.join(", ", razones) + ".";
    }

    private static class Nodo {
        private final Atributo atributo;
        private final boolean gusto;
        private Nodo hijoVerdadero;
        private Nodo hijoFalso;

        private Nodo(Atributo atributo) {
            this.atributo = atributo;
            this.gusto = false;
        }

        private Nodo(boolean gusto) {
            this.atributo = null;
            this.gusto = gusto;
        }

        static Nodo hoja(boolean gusto) {
            return new Nodo(gusto);
        }

        boolean esHoja() {
            return atributo == null;
        }
    }

    private static class EjemploArbol {
        private final boolean perfilCoincide;
        private final boolean calificacionAlta;
        private final boolean finalizacionAlta;
        private final boolean duracionApta;
        private final boolean idiomaCoincide;
        private final boolean gusto;

        private EjemploArbol(boolean perfilCoincide,
                             boolean calificacionAlta,
                             boolean finalizacionAlta,
                             boolean duracionApta,
                             boolean idiomaCoincide,
                             boolean gusto) {
            this.perfilCoincide = perfilCoincide;
            this.calificacionAlta = calificacionAlta;
            this.finalizacionAlta = finalizacionAlta;
            this.duracionApta = duracionApta;
            this.idiomaCoincide = idiomaCoincide;
            this.gusto = gusto;
        }

        boolean valor(Atributo atributo) {
            switch (atributo) {
                case PERFIL_COINCIDE:
                    return perfilCoincide;
                case CALIFICACION_ALTA:
                    return calificacionAlta;
                case FINALIZACION_ALTA:
                    return finalizacionAlta;
                case DURACION_APTA:
                    return duracionApta;
                case IDIOMA_COINCIDE:
                    return idiomaCoincide;
                default:
                    return false;
            }
        }
    }

    public static class ResultadoClasificacion {
        private final boolean recomendada;
        private final String etiqueta;
        private final String reglasRecorridas;
        private final String razonLegible;

        public ResultadoClasificacion(boolean recomendada,
                                      String etiqueta,
                                      String reglasRecorridas,
                                      String razonLegible) {
            this.recomendada = recomendada;
            this.etiqueta = etiqueta;
            this.reglasRecorridas = reglasRecorridas;
            this.razonLegible = razonLegible;
        }

        public boolean isRecomendada() {
            return recomendada;
        }

        public String getEtiqueta() {
            return etiqueta;
        }

        public String getReglasRecorridas() {
            return reglasRecorridas;
        }

        public String getRazonLegible() {
            return razonLegible;
        }
    }
}
