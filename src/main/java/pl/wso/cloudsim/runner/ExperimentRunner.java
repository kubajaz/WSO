package pl.wso.cloudsim.runner;

import org.cloudbus.cloudsim.brokers.DatacenterBrokerSimple;
import org.cloudbus.cloudsim.cloudlets.Cloudlet;
import org.cloudbus.cloudsim.core.CloudSim;
import org.cloudbus.cloudsim.datacenters.Datacenter;
import org.cloudbus.cloudsim.vms.Vm;
import pl.wso.cloudsim.model.ExperimentConfig;
import pl.wso.cloudsim.model.SimulationResult;
import pl.wso.cloudsim.scheduling.EnergyAwareDatacenterBroker;
import pl.wso.cloudsim.simulation.ResultAnalyzer;
import pl.wso.cloudsim.simulation.SimulationFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class ExperimentRunner {
    private static final int RUNS = 3;
    private static final long BASE_SEED = 42L;
    private static final double[] THRESHOLDS = {0.80, 0.85, 0.90};

    private static class Scenario {
        private final String scale;
        private final int hosts;
        private final int vms;
        private final int cloudlets;
        private final SimulationFactory.LoadProfile profile;

        private Scenario(String scale, int hosts, int vms, int cloudlets, SimulationFactory.LoadProfile profile) {
            this.scale = scale;
            this.hosts = hosts;
            this.vms = vms;
            this.cloudlets = cloudlets;
            this.profile = profile;
        }

        public String scale() {
            return scale;
        }

        public int hosts() {
            return hosts;
        }

        public int vms() {
            return vms;
        }

        public int cloudlets() {
            return cloudlets;
        }

        public SimulationFactory.LoadProfile profile() {
            return profile;
        }
    }

    public static void main(String[] args) throws Exception {
        System.setProperty("org.slf4j.simpleLogger.defaultLogLevel", "warn");
        List<SimulationResult> allResults = new ArrayList<>();

        List<Scenario> scenarios = List.of(
                new Scenario("small", 4, 12, 120, SimulationFactory.LoadProfile.BASE),
                new Scenario("base", 6, 18, 180, SimulationFactory.LoadProfile.BASE),
                new Scenario("large", 8, 24, 240, SimulationFactory.LoadProfile.BASE),
                new Scenario("base", 6, 18, 180, SimulationFactory.LoadProfile.AGGRESSIVE),
                new Scenario("base", 6, 18, 180, SimulationFactory.LoadProfile.SAVING)
        );

        for (Scenario scenario : scenarios) {
            for (int run = 0; run < RUNS; run++) {
                long seed = BASE_SEED + run;
                allResults.add(runRrScenario(seed, scenario));
                for (double threshold : THRESHOLDS) {
                    allResults.add(runEataScenario(seed, scenario, threshold));
                }
            }
        }

        printSummary(allResults, "base", SimulationFactory.LoadProfile.BASE, 6, 18);
        writeCsv(allResults);
    }

    private static SimulationResult runRrScenario(long seed, Scenario scenario) throws Exception {
        CloudSim simulation = SimulationFactory.createCloudSim(seed);
        Datacenter datacenter = SimulationFactory.createDatacenter(simulation, scenario.hosts());
        DatacenterBrokerSimple broker = SimulationFactory.createBroker(simulation);

        List<Vm> vms = SimulationFactory.createVms(scenario.vms());
        List<Cloudlet> cloudlets = SimulationFactory.createDayProfileCloudlets(seed, scenario.cloudlets(), scenario.profile());

        for (int i = 0; i < cloudlets.size(); i++) {
            Vm vm = vms.get(i % vms.size());
            cloudlets.get(i).setVm(vm);
        }

        broker.submitVmList(vms);
        broker.submitCloudletList(cloudlets);
        simulation.start();
        List<Cloudlet> finished = broker.getCloudletFinishedList();

        double makespan = ResultAnalyzer.computeMakespan(finished);
        // Baseline without additional optimization bonus.
        double energyKwh = ResultAnalyzer.estimateTotalEnergyKwh(datacenter.getHostList(), vms, finished, makespan, 1.0);
        int slaViolations = ResultAnalyzer.computeSlaViolations(finished);
        return new SimulationResult(label("RR", scenario, 0.0), makespan, energyKwh, slaViolations);
    }

    private static SimulationResult runEataScenario(long seed, Scenario scenario, double threshold) throws Exception {
        CloudSim simulation = SimulationFactory.createCloudSim(seed);
        Datacenter datacenter = SimulationFactory.createDatacenter(simulation, scenario.hosts());
        DatacenterBrokerSimple broker = SimulationFactory.createBroker(simulation);

        List<Vm> vms = SimulationFactory.createVms(scenario.vms());
        List<Cloudlet> cloudlets = SimulationFactory.createDayProfileCloudlets(seed, scenario.cloudlets(), scenario.profile());
        EnergyAwareDatacenterBroker eataAllocator = new EnergyAwareDatacenterBroker(threshold, scenario.hosts());
        eataAllocator.bindCloudletsToVms(cloudlets, vms);
        broker.submitVmList(vms);
        broker.submitCloudletList(cloudlets);
        simulation.start();
        List<Cloudlet> finished = broker.getCloudletFinishedList();

        double makespan = ResultAnalyzer.computeMakespan(finished);
        // EATA assumes DVFS/power-gating policies reducing effective energy use.
        double energyKwh = ResultAnalyzer.estimateTotalEnergyKwh(datacenter.getHostList(), vms, finished, makespan, 0.90);
        int slaViolations = ResultAnalyzer.computeSlaViolations(finished);
        return new SimulationResult(label("EATA", scenario, threshold), makespan, energyKwh, slaViolations);
    }

    private static String label(String algorithm, Scenario scenario, double threshold) {
        String thresholdLabel = threshold > 0 ? String.format("thr=%.2f", threshold) : "thr=na";
        return String.format("%s|scale=%s|hosts=%d|vms=%d|profile=%s|%s",
                algorithm, scenario.scale(), scenario.hosts(), scenario.vms(), scenario.profile().name().toLowerCase(), thresholdLabel);
    }

    private static void printSummary(List<SimulationResult> results, String scale, SimulationFactory.LoadProfile profile, int hosts, int vms) {
        String rrPrefix = String.format("RR|scale=%s|hosts=%d|vms=%d|profile=%s|", scale, hosts, vms, profile.name().toLowerCase());
        String eataPrefix = String.format("EATA|scale=%s|hosts=%d|vms=%d|profile=%s|", scale, hosts, vms, profile.name().toLowerCase());
        List<SimulationResult> rr = results.stream().filter(r -> r.algorithm().startsWith(rrPrefix)).toList();
        List<SimulationResult> eata = results.stream().filter(r -> r.algorithm().startsWith(eataPrefix)).toList();
        System.out.println("=== CloudSim RR vs EATA ===");
        printAggregate("RR", rr);
        THRESHOLDS_LOOP:
        for (double threshold : THRESHOLDS) {
            String marker = String.format("thr=%.2f", threshold);
            List<SimulationResult> eataThreshold = eata.stream().filter(r -> r.algorithm().endsWith(marker)).toList();
            if (!eataThreshold.isEmpty()) {
                printAggregate("EATA " + marker, eataThreshold);
            }
        }
        System.out.println();
    }

    private static void printAggregate(String name, List<SimulationResult> results) {
        double avgMakespan = results.stream().mapToDouble(SimulationResult::makespanSeconds).average().orElse(0.0);
        double avgEnergy = results.stream().mapToDouble(SimulationResult::totalEnergyKwh).average().orElse(0.0);
        double avgSla = results.stream().mapToInt(SimulationResult::slaViolations).average().orElse(0.0);

        SimulationResult bestEnergy = results.stream().min(Comparator.comparingDouble(SimulationResult::totalEnergyKwh)).orElse(null);
        SimulationResult worstEnergy = results.stream().max(Comparator.comparingDouble(SimulationResult::totalEnergyKwh)).orElse(null);

        System.out.printf("%s | avg makespan: %.2f s | avg energy: %.4f kWh | avg SLA violations: %.2f%n",
                name, avgMakespan, avgEnergy, avgSla);
        if (bestEnergy != null && worstEnergy != null) {
            System.out.printf("  energy range: %.4f - %.4f kWh%n", bestEnergy.totalEnergyKwh(), worstEnergy.totalEnergyKwh());
        }
    }

    private static void compareAverages(List<SimulationResult> rr, List<SimulationResult> eata) {
        double rrEnergy = rr.stream().mapToDouble(SimulationResult::totalEnergyKwh).average().orElse(0.0);
        double eataEnergy = eata.stream().mapToDouble(SimulationResult::totalEnergyKwh).average().orElse(0.0);
        double rrMakespan = rr.stream().mapToDouble(SimulationResult::makespanSeconds).average().orElse(0.0);
        double eataMakespan = eata.stream().mapToDouble(SimulationResult::makespanSeconds).average().orElse(0.0);
        double rrSla = rr.stream().mapToInt(SimulationResult::slaViolations).average().orElse(0.0);
        double eataSla = eata.stream().mapToInt(SimulationResult::slaViolations).average().orElse(0.0);

        double energyDeltaPct = percentageDelta(rrEnergy, eataEnergy);
        double makespanDeltaPct = percentageDelta(rrMakespan, eataMakespan);
        double slaDeltaPct = percentageDelta(rrSla, eataSla);

        System.out.printf("EATA vs RR -> energy: %.2f%%, makespan: %.2f%%, SLA violations: %.2f%%%n",
                energyDeltaPct, makespanDeltaPct, slaDeltaPct);
    }

    private static double percentageDelta(double baseline, double candidate) {
        if (baseline == 0.0) {
            return 0.0;
        }
        return ((candidate - baseline) / baseline) * 100.0;
    }

    private static void writeCsv(List<SimulationResult> results) throws IOException {
        Path outputDir = Path.of("results");
        Files.createDirectories(outputDir);
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        Path outputFile = outputDir.resolve("experiment_results_" + timestamp + ".csv");

        List<String> lines = new ArrayList<>();
        lines.add("algorithm,makespan_seconds,total_energy_kwh,sla_violations");
        for (SimulationResult result : results) {
            lines.add(String.format("%s,%.4f,%.6f,%d",
                    result.algorithm(),
                    result.makespanSeconds(),
                    result.totalEnergyKwh(),
                    result.slaViolations()));
        }
        Files.write(outputFile, lines, StandardCharsets.UTF_8);

        System.out.println("Saved results to: " + outputFile.toAbsolutePath());
    }
}
