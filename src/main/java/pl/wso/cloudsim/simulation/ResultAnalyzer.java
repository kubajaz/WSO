package pl.wso.cloudsim.simulation;

import org.cloudbus.cloudsim.cloudlets.Cloudlet;
import org.cloudbus.cloudsim.hosts.Host;
import org.cloudbus.cloudsim.vms.Vm;
import pl.wso.cloudsim.model.ExperimentConfig;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ResultAnalyzer {

    private ResultAnalyzer() {
    }

    public static double computeMakespan(List<Cloudlet> finishedCloudlets) {
        return finishedCloudlets.stream()
                .mapToDouble(Cloudlet::getFinishTime)
                .max()
                .orElse(0.0);
    }

    public static double estimateTotalEnergyKwh(List<Host> allHosts, List<Vm> vms, List<Cloudlet> finishedCloudlets, double makespanSeconds) {
        return estimateTotalEnergyKwh(allHosts, vms, finishedCloudlets, makespanSeconds, 1.0);
    }

    public static double estimateTotalEnergyKwh(
            List<Host> allHosts,
            List<Vm> vms,
            List<Cloudlet> finishedCloudlets,
            double makespanSeconds,
            double efficiencyFactor
    ) {
        if (makespanSeconds <= 0.0) {
            return 0.0;
        }

        Map<Long, Double> hostBusySeconds = new HashMap<>();
        for (Cloudlet cloudlet : finishedCloudlets) {
            Vm vm = cloudlet.getVm();
            if (vm != null && vm.getHost() != null) {
                double vmMips = Math.max(1.0, vm.getTotalMipsCapacity());
                double busySeconds = cloudlet.getLength() / vmMips;
                hostBusySeconds.merge(vm.getHost().getId(), busySeconds, Double::sum);
            }
        }

        double totalEnergyWh = 0.0;
        int activeHosts = 0;
        for (Host host : allHosts) {
            double busySeconds = Math.min(makespanSeconds, hostBusySeconds.getOrDefault(host.getId(), 0.0));
            if (busySeconds <= 0.0) {
                totalEnergyWh += 2.0 * (makespanSeconds / 3600.0);
            } else {
                activeHosts++;
                double idleSeconds = Math.max(0.0, makespanSeconds - busySeconds);
                double utilization = Math.max(0.25, Math.min(1.0, busySeconds / makespanSeconds));
                double busyPowerW = powerForUtilization(utilization);
                totalEnergyWh += busyPowerW * (busySeconds / 3600.0);
                totalEnergyWh += ExperimentConfig.HOST_POWER_IDLE_W * (idleSeconds / 3600.0);
            }
        }

        totalEnergyWh += activeHosts * 60.0 * (makespanSeconds / 3600.0);

        double totalKwh = (totalEnergyWh / 1000.0) * ExperimentConfig.PUE * efficiencyFactor;
        return Math.max(0.0, totalKwh);
    }

    private static double powerForUtilization(double utilization) {
        return ExperimentConfig.HOST_POWER_IDLE_W +
                (ExperimentConfig.HOST_POWER_MAX_W - ExperimentConfig.HOST_POWER_IDLE_W) * utilization;
    }

    public static int computeSlaViolations(List<Cloudlet> finishedCloudlets) {
        int violations = 0;
        for (Cloudlet cloudlet : finishedCloudlets) {
            double waitSeconds = Math.max(0.0, cloudlet.getExecStartTime() - cloudlet.getSubmissionDelay());
            if (waitSeconds > ExperimentConfig.SLA_WAIT_THRESHOLD_SECONDS) {
                violations++;
            }
        }
        return violations;
    }
}
