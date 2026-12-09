package streamflix;

import java.util.List;

public class AnalizadorCorrelaciones {
    public double correlacionPearson(List<Double> x, List<Double> y) {
        if (x.size() != y.size() || x.isEmpty()) {
            return Double.NaN;
        }

        double sumaX = 0.0;
        double sumaY = 0.0;
        for (int i = 0; i < x.size(); i++) {
            sumaX += x.get(i);
            sumaY += y.get(i);
        }
        double mediaX = sumaX / x.size();
        double mediaY = sumaY / y.size();

        double numerador = 0.0;
        double sumaXX = 0.0;
        double sumaYY = 0.0;
        for (int i = 0; i < x.size(); i++) {
            double diferenciaX = x.get(i) - mediaX;
            double diferenciaY = y.get(i) - mediaY;
            numerador += diferenciaX * diferenciaY;
            sumaXX += diferenciaX * diferenciaX;
            sumaYY += diferenciaY * diferenciaY;
        }

        double denominador = Math.sqrt(sumaXX * sumaYY);
        return denominador == 0.0 ? 0.0 : numerador / denominador;
    }

    public ResultadoCorrelacion analizar(
            List<Usuario> usuarios,
            List<Pelicula> peliculas,
            List<Interaccion> interacciones) {

        java.util.Map<Integer, Usuario> usuariosPorId = new java.util.HashMap<>();
        java.util.Map<Integer, Pelicula> peliculasPorId = new java.util.HashMap<>();
        for (Usuario usuario : usuarios) {
            usuariosPorId.put(usuario.getId(), usuario);
        }
        for (Pelicula pelicula : peliculas) {
            peliculasPorId.put(pelicula.getId(), pelicula);
        }

        List<Double> calificaciones = new java.util.ArrayList<>();
        List<Double> finalizaciones = new java.util.ArrayList<>();
        int finalizadasCalificadas = 0;
        int calificacionAlta = 0;
        int coincidenciasPerfil = 0;

        for (Interaccion interaccion : interacciones) {
            calificaciones.add(interaccion.getCalificacion());
            finalizaciones.add(interaccion.getFinalizacion());

            if (interaccion.getCalificacion() >= 4.0) {
                calificacionAlta++;
                if (interaccion.getFinalizacion() > 0.80) {
                    finalizadasCalificadas++;
                }
            }

            Usuario usuario = usuariosPorId.get(interaccion.getUsuarioId());
            Pelicula pelicula = peliculasPorId.get(interaccion.getPeliculaId());
            if (usuario.getPerfilLatente() == pelicula.getPerfilPrincipal()) {
                coincidenciasPerfil++;
            }
        }

        double correlacion =
            correlacionPearson(calificaciones, finalizaciones);

        return new ResultadoCorrelacion(
            correlacion,
            finalizadasCalificadas,
            calificacionAlta,
            coincidenciasPerfil,
            interacciones.size()
        );
    }

    public static class ResultadoCorrelacion {
        private final double calificacionFinalizacion;
        private final int finalizadasConCalificacionAlta;
        private final int interaccionesCalificacionAlta;
        private final int coincidenciasPerfil;
        private final int totalInteracciones;

        public ResultadoCorrelacion(double calificacionFinalizacion,
                                    int finalizadasConCalificacionAlta,
                                    int interaccionesCalificacionAlta,
                                    int coincidenciasPerfil,
                                    int totalInteracciones) {
            this.calificacionFinalizacion = calificacionFinalizacion;
            this.finalizadasConCalificacionAlta = finalizadasConCalificacionAlta;
            this.interaccionesCalificacionAlta = interaccionesCalificacionAlta;
            this.coincidenciasPerfil = coincidenciasPerfil;
            this.totalInteracciones = totalInteracciones;
        }

        public double getCalificacionFinalizacion() {
            return calificacionFinalizacion;
        }

        public int getFinalizadasConCalificacionAlta() {
            return finalizadasConCalificacionAlta;
        }

        public int getInteraccionesCalificacionAlta() {
            return interaccionesCalificacionAlta;
        }

        public int getCoincidenciasPerfil() {
            return coincidenciasPerfil;
        }

        public int getTotalInteracciones() {
            return totalInteracciones;
        }

        public double getPorcentajeCalificacionAltaFinalizada() {
            if (interaccionesCalificacionAlta == 0) {
                return 0.0;
            }
            return finalizadasConCalificacionAlta * 100.0
                / interaccionesCalificacionAlta;
        }

        public double getPorcentajeCoincidenciasPerfil() {
            return coincidenciasPerfil * 100.0 / totalInteracciones;
        }
    }
}
