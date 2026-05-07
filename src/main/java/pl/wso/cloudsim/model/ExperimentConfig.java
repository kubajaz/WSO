package pl.wso.cloudsim.model;

public final class ExperimentConfig {
    public static final int HOSTS = 6;
    public static final int HOST_PES = 16;
    public static final int VM_COUNT = 18;
    public static final int VM_PES = 2;
    public static final int CLOUDLETS = 180;

    public static final int HOST_MIPS_PER_PE = 3200;
    public static final int VM_MIPS = 2000;
    public static final long HOST_RAM_MB = 65536;
    public static final long VM_RAM_MB = 8192;

    public static final double EATA_CPU_THRESHOLD = 0.85;
    public static final double SIM_SECONDS_PER_HOUR = 60.0;
    public static final double SLA_WAIT_THRESHOLD_SECONDS = 90.0;

    public static final double HOST_POWER_IDLE_W = 95.0;
    public static final double HOST_POWER_MAX_W = 225.0;
    public static final double PUE = 1.35;
    public static final double SAMPLE_INTERVAL_SECONDS = 30.0;

    private ExperimentConfig() {
    }
}
