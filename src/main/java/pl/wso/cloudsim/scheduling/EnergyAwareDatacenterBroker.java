package pl.wso.cloudsim.scheduling;

import org.cloudbus.cloudsim.cloudlets.Cloudlet;
import org.cloudbus.cloudsim.vms.Vm;
import pl.wso.cloudsim.model.ExperimentConfig;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class EnergyAwareDatacenterBroker {
    private final double cpuThreshold;
    private final int hostCount;
    private int vmsPerHost = 1;

    public EnergyAwareDatacenterBroker(double cpuThreshold, int hostCount) {
        this.cpuThreshold = cpuThreshold;
        this.hostCount = hostCount;
    }

    public void bindCloudletsToVms(List<Cloudlet> cloudlets, List<Vm> vms) {
        vmsPerHost = Math.max(1, (int) Math.ceil((double) vms.size() / hostCount));
        Map<Long, Double> hostEstimatedLoad = new HashMap<>();
        Map<Long, Double> vmEstimatedLoad = new HashMap<>();
        List<Vm> sortedVms = new ArrayList<>(vms);
        sortedVms.sort(Comparator.comparingLong(this::estimateHostId));
        Map<Long, List<Vm>> vmsByHost = sortedVms.stream()
                .collect(Collectors.groupingBy(this::estimateHostId));
        List<Long> hostOrder = vmsByHost.keySet().stream().sorted().toList();
        if (hostOrder.isEmpty()) {
            return;
        }

        List<Cloudlet> sortedCloudlets = new ArrayList<>(cloudlets);
        sortedCloudlets.sort(Comparator.comparingDouble(Cloudlet::getSubmissionDelay));

        double avgLength = averageCloudletLength(sortedCloudlets);

        for (Cloudlet cloudlet : sortedCloudlets) {
            double increment = estimateCloudletLoad(cloudlet, avgLength);
            int allowedHosts = allowedHostsForDelay(cloudlet.getSubmissionDelay());
            Long hostId = chooseHostForCloudlet(hostOrder, allowedHosts, hostEstimatedLoad, increment);

            if (hostId == null) {
                hostId = findLeastLoadedHost(hostOrder, allowedHosts, hostEstimatedLoad);
            }

            Vm selectedVm = chooseLeastLoadedVm(vmsByHost.get(hostId), vmEstimatedLoad);
            if (selectedVm == null) {
                selectedVm = chooseLeastLoadedVm(sortedVms, vmEstimatedLoad);
            }

            cloudlet.setVm(selectedVm);
            hostEstimatedLoad.merge(hostId, increment, Double::sum);
            vmEstimatedLoad.merge(selectedVm.getId(), increment, Double::sum);
        }
    }

    private Vm chooseLeastLoadedVm(List<Vm> vms, Map<Long, Double> vmEstimatedLoad) {
        if (vms == null || vms.isEmpty()) {
            return null;
        }
        return vms.stream()
                .min(Comparator.comparingDouble(vm -> vmEstimatedLoad.getOrDefault(vm.getId(), 0.0)))
                .orElse(vms.get(0));
    }

    private Long chooseHostForCloudlet(
            List<Long> hostOrder,
            int allowedHosts,
            Map<Long, Double> hostEstimatedLoad,
            double increment
    ) {
        Long bestHost = null;
        double bestLoad = Double.MAX_VALUE;
        int maxHosts = Math.min(allowedHosts, hostOrder.size());
        for (int i = 0; i < maxHosts; i++) {
            Long hostId = hostOrder.get(i);
            double currentLoad = hostEstimatedLoad.getOrDefault(hostId, 0.0);
            if (currentLoad + increment <= cpuThreshold && currentLoad < bestLoad) {
                bestLoad = currentLoad;
                bestHost = hostId;
            }
        }
        return bestHost;
    }

    private long findLeastLoadedHost(List<Long> hostOrder, int allowedHosts, Map<Long, Double> hostEstimatedLoad) {
        long bestHost = hostOrder.get(0);
        double bestLoad = Double.MAX_VALUE;
        int maxHosts = Math.min(allowedHosts, hostOrder.size());
        for (int i = 0; i < maxHosts; i++) {
            Long hostId = hostOrder.get(i);
            double load = hostEstimatedLoad.getOrDefault(hostId, 0.0);
            if (load < bestLoad) {
                bestLoad = load;
                bestHost = hostId;
            }
        }
        return bestHost;
    }

    private double averageCloudletLength(List<Cloudlet> cloudlets) {
        if (cloudlets.isEmpty()) {
            return 1.0;
        }
        double total = 0.0;
        for (Cloudlet cloudlet : cloudlets) {
            total += cloudlet.getLength();
        }
        return total / cloudlets.size();
    }

    private double estimateCloudletLoad(Cloudlet cloudlet, double avgLength) {
        double normalized = cloudlet.getLength() / Math.max(1.0, avgLength);
        return Math.max(0.006, Math.min(0.05, normalized * 0.018));
    }

    private int allowedHostsForDelay(double submissionDelay) {
        int hour = (int) (submissionDelay / ExperimentConfig.SIM_SECONDS_PER_HOUR) % 24;
        if (hour >= 8 && hour < 16) {
            return hostCount;
        }
        if (hour >= 22 || hour < 6) {
            return Math.max(2, hostCount - 2);
        }
        return Math.max(3, hostCount - 1);
    }

    private long estimateHostId(Vm vm) {
        return vm.getId() / vmsPerHost;
    }
}
