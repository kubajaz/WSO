# Koncepcja projektu

## Tytuł
Symulacja alokacji zadań w środowisku chmurowym z naciskiem na optymalizację energetyczną.

## Kontekst i motywacja
Centra danych zużywają duże ilości energii, a klasyczne metody planowania zadań często rozpraszają ruch na wiele hostów. Przy niskim i średnim obciążeniu taka strategia jest nieefektywna, bo utrzymuje wiele serwerów w stanie częściowej aktywności, gdzie stosunek wykonanej pracy do zużytej energii jest słaby.

Projekt bada, czy można poprawić bilans energetyczny bez utraty stabilności systemu i bez istotnej degradacji czasu wykonania zadań.

## Problem badawczy
Jak zmienić standardowy algorytm alokacji cloudletów, aby:
- zmniejszyć całkowite zużycie energii (kWh),
- ograniczyć ryzyko przeciążenia hostów (SLA violations),
- zachować akceptowalną wydajność (Makespan)?

## Teza
Algorytm konsolidujący zadania na mniejszej liczbie hostów, z progiem bezpieczeństwa CPU, pozwala obniżyć zużycie energii względem Round Robin przy zachowaniu stabilności systemu.

## Zakres eksperymentu
- Symulator: CloudSim (implementacja uruchamiana na bibliotece cloudsim-plus, kompatybilnej koncepcyjnie z modelem CloudSim).
- Obiekty symulacji: Datacenter, Host, VM, Cloudlet.
- Profil obciążenia: cykl 24h z okresami peak i off-peak.
- Porównanie dwóch strategii:
  - RR (Round Robin) jako baseline.
  - EATA (Energy-Aware Threshold-Based Allocation) jako podejście modyfikowane.

## Typ projektu względem wymagań
Projekt jest realizowany jako **symulacja**, a nie automatyzacja infrastruktury rzeczywistej.
W związku z tym punkty „sprzęt (np. 2 laptopy)”, „wirtualizator” i „plan testów ograniczony fizycznym sprzętem” nie stanowią głównej osi projektu i zostają zastąpione przez parametryzowany plan eksperymentów symulacyjnych.

## Definicja algorytmów

### Baseline: Round Robin
- Przydział cloudletów do VM w kolejności cyklicznej.
- Cechy:
  - prostota i równomierność,
  - brak świadomości energetycznej,
  - brak mechanizmu kontroli lokalnych przeciążeń hostów.

### Proponowany: EATA
- Logika First-Fit na aktywnych hostach.
- Wprowadzenie progu bezpieczeństwa CPU (domyślnie 85%).
- Jeśli przewidywane obciążenie hosta przekracza próg, algorytm otwiera kolejny host/VM.
- Cel:
  - utrzymać część hostów w stanie idle/sleep,
  - uniknąć skrajnego nasycenia i wzrostu ryzyka SLA violations.

## Model infrastruktury (przykład)
- Hosty: klasa serwerowa z parametryzacją zbliżoną do AMD EPYC (TDP odniesienia: 225W).
- VM: stały profil CPU/RAM/BW dla porównywalności.
- Cloudlety: zróżnicowana długość, zależna od pory dnia.

## Model energetyczny
- Model mocy hosta:
  - moc bazowa (idle),
  - moc maksymalna (TDP referencyjne),
  - zależność od poziomu wykorzystania.
- Uwzględnienie współczynnika PUE do przeliczenia energii IT na energię całkowitą obiektu.
- Wynik raportowany w kWh.

## Metryki oceny
- Makespan: czas zakończenia ostatniego cloudleta.
- Energy (kWh): całkowite zużycie energii datacenter.
- SLA violations: liczba sytuacji przeciążenia (przekroczenie bezpiecznych warunków alokacji).

## Scenariusz obciążenia 24h
- 08:00-16:00 (peak): wysoka intensywność napływu zadań.
- 22:00-06:00 (off-peak): niska intensywność i potencjał konsolidacji.
- Pozostałe godziny: obciążenie przejściowe/średnie.

## Plan eksperymentów
1. Uruchomienia wielokrotne dla RR i EATA (wspólne seedy dla porównywalności).
2. Agregacja wyników do CSV.
3. Porównanie średnich i rozrzutu metryk.
4. Analiza kompromisu: energia vs makespan vs SLA.
5. Analiza wrażliwości progu EATA: 80%, 85%, 90%.
6. Testy skali infrastruktury:
   - wariant mała skala (mniej hostów/VM),
   - wariant bazowy,
   - wariant zwiększona skala (więcej hostów/VM).
7. Testy obciążenia:
   - profil bazowy (24h peak/off-peak),
   - profil bardziej agresywny (wydłużony peak),
   - profil oszczędny (dominujący off-peak).

## Oczekiwane rezultaty
- EATA powinno redukować liczbę aktywnych hostów poza peak.
- Zużycie energii powinno być niższe lub porównywalne przy kontrolowanym wzroście makespan.
- SLA violations nie powinny rosnąć lawinowo; mają pozostać pod kontrolą dzięki progowi CPU.

## Schemat koncepcyjny

![Schemat koncepcyjny projektu](../diagram.png)

## Ryzyka i sposoby ograniczania
- Niekompatybilność bibliotek: wybór stabilnej wersji zależności i Maven.
- Zbyt uproszczony model energii: jawna parametryzacja + PUE + analiza wrażliwości.
- Przesterowanie EATA (za dużo konsolidacji): strojenie progu i kalibracja przyrostu obciążenia.
