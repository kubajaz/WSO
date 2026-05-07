package pl.wso.cloudsim.simulation;

import org.cloudbus.cloudsim.brokers.DatacenterBrokerSimple;
import org.cloudbus.cloudsim.cloudlets.Cloudlet;
import org.cloudbus.cloudsim.cloudlets.CloudletSimple;
import org.cloudbus.cloudsim.core.CloudSim;
import org.cloudbus.cloudsim.datacenters.Datacenter;
import org.cloudbus.cloudsim.datacenters.DatacenterSimple;
import org.cloudbus.cloudsim.hosts.Host;
import org.cloudbus.cloudsim.hosts.HostSimple;
import org.cloudbus.cloudsim.resources.Pe;
import org.cloudbus.cloudsim.resources.PeSimple;
import org.cloudbus.cloudsim.schedulers.cloudlet.CloudletSchedulerTimeShared;
import org.cloudbus.cloudsim.schedulers.vm.VmSchedulerTimeShared;
import org.cloudbus.cloudsim.utilizationmodels.UtilizationModelDynamic;
import org.cloudbus.cloudsim.vms.Vm;
import org.cloudbus.cloudsim.vms.VmSimple;
import pl.wso.cloudsim.model.ExperimentConfig;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class SimulationFactory {
    public enum LoadProfile {
        BASE,
        AGGRESSIVE,
        SAVING
    }

    private SimulationFactory() {
    }

    public static CloudSim createCloudSim(long seed) {
        return new CloudSim();
    }

    public static Datacenter createDatacenter(CloudSim simulation, int hostCount) {
        List<Host> hostList = new ArrayList<>();

        for (int hostId = 0; hostId < hostCount; hostId++) {
            List<Pe> peList = new ArrayList<>();
            for (int peId = 0; peId < ExperimentConfig.HOST_PES; peId++) {
                peList.add(new PeSimple(ExperimentConfig.HOST_MIPS_PER_PE));
            }

            Host host = new HostSimple(ExperimentConfig.HOST_RAM_MB, 100_000, 1_000_000, peList)
                    .setVmScheduler(new VmSchedulerTimeShared());
            hostList.add(host);
        }

        Datacenter datacenter = new DatacenterSimple(simulation, hostList);
        datacenter.setSchedulingInterval(ExperimentConfig.SAMPLE_INTERVAL_SECONDS);
        return datacenter;
    }

    public static DatacenterBrokerSimple createBroker(CloudSim simulation) {
        return new DatacenterBrokerSimple(simulation);
    }

    public static List<Vm> createVms(int vmCount) {
        List<Vm> vmList = new ArrayList<>();
        for (int vmId = 0; vmId < vmCount; vmId++) {
            Vm vm = new VmSimple(ExperimentConfig.VM_MIPS, ExperimentConfig.VM_PES)
                    .setRam(ExperimentConfig.VM_RAM_MB)
                    .setBw(10_000)
                    .setSize(10_000)
                    .setCloudletScheduler(new CloudletSchedulerTimeShared());
            vm.setId(vmId);
            vmList.add(vm);
        }
        return vmList;
    }

    public static List<Cloudlet> createDayProfileCloudlets(long seed, int cloudletTarget, LoadProfile profile) {
        Random random = new Random(seed);
        List<Cloudlet> cloudlets = new ArrayList<>();
        UtilizationModelDynamic utilizationModel = new UtilizationModelDynamic(0.05);

        int generated = 0;
        for (int hour = 0; hour < 24 && generated < cloudletTarget; hour++) {
            int cloudletsInHour = cloudletsForHour(hour, random, profile);
            for (int i = 0; i < cloudletsInHour && generated < cloudletTarget; i++) {
                long length = cloudletLengthForHour(hour, random, profile);
                Cloudlet cloudlet = new CloudletSimple(length, 1, utilizationModel)
                        .setSizes(300);
                double delay = hour * ExperimentConfig.SIM_SECONDS_PER_HOUR + random.nextDouble() * ExperimentConfig.SIM_SECONDS_PER_HOUR;
                cloudlet.setSubmissionDelay(delay);
                cloudlet.setId(generated);
                cloudlets.add(cloudlet);
                generated++;
            }
        }

        while (generated < cloudletTarget) {
            int syntheticHour = 12;
            long length = cloudletLengthForHour(syntheticHour, random, profile);
            Cloudlet cloudlet = new CloudletSimple(length, 1, utilizationModel)
                    .setSizes(300);
            double delay = syntheticHour * ExperimentConfig.SIM_SECONDS_PER_HOUR + random.nextDouble() * ExperimentConfig.SIM_SECONDS_PER_HOUR;
            cloudlet.setSubmissionDelay(delay);
            cloudlet.setId(generated);
            cloudlets.add(cloudlet);
            generated++;
        }

        return cloudlets;
    }

    private static int cloudletsForHour(int hour, Random random, LoadProfile profile) {
        int value;
        if (hour >= 8 && hour < 16) {
            value = 20 + random.nextInt(9);
        } else if (hour >= 22 || hour < 6) {
            value = 6 + random.nextInt(5);
        } else {
            value = 12 + random.nextInt(6);
        }
        if (profile == LoadProfile.AGGRESSIVE) {
            return (int) Math.round(value * 1.35);
        }
        if (profile == LoadProfile.SAVING) {
            return Math.max(1, (int) Math.round(value * 0.70));
        }
        return value;
    }

    private static long cloudletLengthForHour(int hour, Random random, LoadProfile profile) {
        long value;
        if (hour >= 8 && hour < 16) {
            value = 80_000 + random.nextInt(80_000);
        } else if (hour >= 22 || hour < 6) {
            value = 20_000 + random.nextInt(35_000);
        } else {
            value = 45_000 + random.nextInt(55_000);
        }
        if (profile == LoadProfile.AGGRESSIVE) {
            return (long) (value * 1.20);
        }
        if (profile == LoadProfile.SAVING) {
            return (long) (value * 0.85);
        }
        return value;
    }
}
