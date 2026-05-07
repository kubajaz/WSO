# Symulacja alokacji zadan w CloudSim

Projekt porownuje dwa podejscia do alokacji cloudletow:
- RR (Round Robin) - bazowy algorytm rownomiernego rozpraszania.
- EATA (Energy-Aware Threshold-Based Allocation) - konsolidacja zadan z progiem bezpieczenstwa CPU.

## Wymagania

- Java 11+
- Maven 3.8+

## Uruchomienie

```bash
mvn clean compile
mvn exec:java
```

Po uruchomieniu wyniki zapisza sie do katalogu `results/` w pliku CSV.

## Co mierzymy

- `Makespan` - czas zakonczenia ostatniego zadania.
- `total_energy_kwh` - oszacowane zuzycie energii z uwzglednieniem PUE.
- `sla_violations` - liczba zdarzen przekroczenia limitu obciazenia.
