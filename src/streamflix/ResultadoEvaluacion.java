package streamflix;

public class ResultadoEvaluacion {
    private final double precisionAt10;
    private final double recallAt10;
    private final double ndcgAt10;
    private final double rmse;
    private final double mae;
    private final double diversidad;
    private final double cobertura;
    private final double tiempoVisualizacionPromedio;
    private final double finalizacionPromedio;
    private final double tasaReproduccion;

    public ResultadoEvaluacion(double precisionAt10, double recallAt10,
                               double ndcgAt10, double rmse, double mae,
                               double diversidad, double cobertura,
                               double tiempoVisualizacionPromedio,
                               double finalizacionPromedio,
                               double tasaReproduccion) {
        this.precisionAt10 = precisionAt10;
        this.recallAt10 = recallAt10;
        this.ndcgAt10 = ndcgAt10;
        this.rmse = rmse;
        this.mae = mae;
        this.diversidad = diversidad;
        this.cobertura = cobertura;
        this.tiempoVisualizacionPromedio = tiempoVisualizacionPromedio;
        this.finalizacionPromedio = finalizacionPromedio;
        this.tasaReproduccion = tasaReproduccion;
    }

    public double getPrecisionAt10() {
        return precisionAt10;
    }

    public double getRecallAt10() {
        return recallAt10;
    }

    public double getNdcgAt10() {
        return ndcgAt10;
    }

    public double getRmse() {
        return rmse;
    }

    public double getMae() {
        return mae;
    }

    public double getDiversidad() {
        return diversidad;
    }

    public double getCobertura() {
        return cobertura;
    }

    public double getTiempoVisualizacionPromedio() {
        return tiempoVisualizacionPromedio;
    }

    public double getFinalizacionPromedio() {
        return finalizacionPromedio;
    }

    public double getTasaReproduccion() {
        return tasaReproduccion;
    }
}
