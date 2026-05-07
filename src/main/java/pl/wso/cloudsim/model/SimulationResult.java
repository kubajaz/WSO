package pl.wso.cloudsim.model;

public class SimulationResult {
    private final String algorithm;
    private final double makespanSeconds;
    private final double totalEnergyKwh;
    private final int slaViolations;

    public SimulationResult(String algorithm, double makespanSeconds, double totalEnergyKwh, int slaViolations) {
        this.algorithm = algorithm;
        this.makespanSeconds = makespanSeconds;
        this.totalEnergyKwh = totalEnergyKwh;
        this.slaViolations = slaViolations;
    }

    public String algorithm() {
        return algorithm;
    }

    public double makespanSeconds() {
        return makespanSeconds;
    }

    public double totalEnergyKwh() {
        return totalEnergyKwh;
    }

    public int slaViolations() {
        return slaViolations;
    }
}
