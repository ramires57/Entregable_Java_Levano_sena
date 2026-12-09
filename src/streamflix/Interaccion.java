package streamflix;

public class Interaccion {
    private final int usuarioId;
    private final int peliculaId;
    private final double calificacion;
    private final double tiempoVisto;
    private final double finalizacion;
    private final boolean gusto;

    public Interaccion(int usuarioId, int peliculaId, double calificacion,
                       double tiempoVisto, double finalizacion) {
        this.usuarioId = usuarioId;
        this.peliculaId = peliculaId;
        this.calificacion = calificacion;
        this.tiempoVisto = tiempoVisto;
        this.finalizacion = finalizacion;
        this.gusto = calificacion >= 4.0 || finalizacion >= 0.80;
    }

    public int getUsuarioId() {
        return usuarioId;
    }

    public int getPeliculaId() {
        return peliculaId;
    }

    public double getCalificacion() {
        return calificacion;
    }

    public double getTiempoVisto() {
        return tiempoVisto;
    }

    public double getFinalizacion() {
        return finalizacion;
    }

    public boolean isGusto() {
        return gusto;
    }
}
