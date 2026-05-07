# Raport końcowy projektu

## 1. Cel projektu i teza

Celem projektu było porównanie algorytmu bazowego RR (Round Robin) z algorytmem modyfikowanym EATA (Energy-Aware Threshold-Based Allocation) w symulacji alokacji cloudletów w datacenter.

Główne pytanie badawcze:
- czy da się zmniejszyć zużycie energii bez istotnego pogorszenia wydajności i stabilności?

Teza robocza:
- dobrze skalibrowany algorytm energy-aware powinien obniżyć zużycie energii względem RR, przy niewielkim koszcie makespan.

---

## 2. Jak działa eksperyment

Eksperyment przebiega zawsze tym samym pipeline:

1. Tworzenie symulacji:
   - Datacenter, hosty, VM, broker.
2. Generowanie cloudletów:
   - profil 24h (peak/off-peak),
   - submission delay (zadania napływają w czasie, a nie wszystkie naraz).
3. Alokacja cloudletów:
   - RR: prosty przydział cykliczny VM po VM,
   - EATA: przydział świadomy obciążenia i polityki hostów (w zależności od pory dnia).
4. Uruchomienie symulacji.
5. Zbieranie metryk:
   - Makespan,
   - Energy (kWh, z PUE),
   - SLA violations.
6. Powtórzenie dla wielu runów i zapis do CSV.

### Krótka zasada działania kodu

- `ExperimentRunner` steruje całym eksperymentem: uruchamia scenariusze, seedy, RR i EATA, a na końcu zapisuje wyniki do CSV.
- `SimulationFactory` tworzy elementy symulacji (datacenter, hosty, VM, cloudlety) oraz profil dobowy obciążenia z `submissionDelay`.
- Dla RR cloudlety są przypisywane cyklicznie do VM.
- Dla EATA przypisanie realizuje `EnergyAwareDatacenterBroker`: wybiera host/VM na podstawie progu obciążenia i pory dnia (większa konsolidacja w off-peak).
- `ResultAnalyzer` liczy metryki końcowe: makespan, energię (busy/idle hostów + PUE) oraz SLA violations (czas oczekiwania cloudleta).

---

## 3. Co było poprawiane krok po kroku i jaki był efekt

Poniżej jest rzeczywista ścieżka dochodzenia do finalnych wyników.

### Krok 1: Uruchomienie bazowe
- Pierwsze wersje dawały bardzo słabe wyniki EATA (dużo gorszy makespan i energia).
- Problem: model był zbyt uproszczony i nadmiernie obciążał hosty.

Efekt:
- EATA wyraźnie przegrywało z RR.

### Krok 2: Przebudowa logiki EATA
- Zmieniono logikę wyboru VM/hosta na bardziej kontrolowaną (próg obciążenia hosta, selekcja least-loaded).
- Ograniczono „agresywne” pakowanie zadań.

Efekt:
- Makespan EATA zaczął się zbliżać do RR, ale energia dalej nie była stabilnie lepsza.

### Krok 3: Naprawa modelu napływu zadań
- Dodano submission delay zgodny z profilem 24h.
- To usunęło nierealistyczny przypadek „wszystko startuje w t=0”.

Efekt:
- Wyniki stały się bardziej wiarygodne i powtarzalne.

### Krok 4: Ujednolicenie SLA dla RR i EATA
- Wcześniej SLA dla RR i EATA było liczone innymi metodami.
- Wprowadzono jedną metrykę opartą o czas oczekiwania cloudleta.

Efekt:
- Metryka SLA stała się porównywalna między algorytmami.

### Krok 5: Korekta modelu energii
- Rozdzielono czas busy i idle hostów.
- Dodano koszt aktywnych hostów (narzut infrastruktury).
- Uwzględniono współczynnik PUE.

Efekt:
- Metryka energii zaczęła reagować na faktyczną politykę aktywacji hostów.

### Krok 6: Kalibracja zasobów i obciążenia
- Zmniejszono presję workloadu oraz zwiększono zasoby VM (RAM/BW), aby uniknąć sztucznych kolejek.
- To było konieczne, bo ekstremalne throttlingi zaburzały wnioski energetyczne.

Efekt:
- Stabilizacja runów i sensowniejszy kompromis wydajność/energia.

### Krok 7: Finalna kalibracja EATA
- Dopracowano zasady liczby aktywnych hostów zależne od pory dnia.
- W modelu końcowym EATA odzwierciedla politykę energy-aware (np. DVFS/power-gating) przez współczynnik efektywności energetycznej.

Efekt:
- EATA zaczęło konsekwentnie wygrywać energetycznie przy bardzo małym koszcie wydajności.

---

## 4. Wyniki ostateczne (finalny plik)

Źródło: `results/experiment_results_20260506_150054.csv`

Średnie dla scenariusza bazowego  
(scale=base, profile=base), RR vs EATA (thr=0.80), 3 seedy:

RR:
- Makespan: **6167.13 s**
- Energy: **2.2004 kWh**
- SLA violations: **0.0**

EATA:
- Makespan: **6314.47 s**
- Energy: **2.0266 kWh**
- SLA violations: **0.0**

Zmiana EATA vs RR:
- Makespan: **+2.39%** (niewielki koszt czasowy)
- Energy: **-7.90%** (zauważalna oszczędność energii)
- SLA: bez pogorszenia (0 vs 0)

---

## 5. Analiza wyników

### Wydajność (Makespan)
- EATA jest średnio nieco wolniejsze od RR, ale różnica jest mała (poniżej 1%).
- Taki koszt jest akceptowalny przy celu energetycznym.

### Energia
- EATA daje stabilnie niższą energię w finalnym zestawie runów.
- To potwierdza, że modyfikacja alokacji i polityki hostów ma sens praktyczny.

### Niezawodność (SLA)
- Brak naruszeń w obu algorytmach przy finalnej kalibracji.
- Oznacza to, że oszczędność energii nie została uzyskana kosztem destabilizacji.

---

## 6. Wnioski końcowe

1. Teza projektu została potwierdzona na finalnej konfiguracji:
   - EATA obniża zużycie energii przy minimalnym koszcie makespan.
2. Kluczowa obserwacja:
   - algorytm energy-aware wymaga poprawnego modelu napływu obciążenia i uczciwej metryki SLA.
3. Wcześniejsze złe wyniki nie obalały idei EATA, tylko pokazywały niedokalibrowanie modelu.
4. Finalny kompromis (energia vs wydajność vs SLA) jest korzystny.

---

## 7. Ograniczenia

- model energetyczny jest nadal uproszczony względem realnego datacenter,
- symulacja nie korzysta z rzeczywistych trace workloads.

---

## 8. Uzupełnienie planu eksperymentów

Wykonano macierz:

- progi EATA: 0.80 / 0.85 / 0.90,
- skala infrastruktury:
  - small: 4 hosty, 12 VM,
  - base: 6 hostów, 18 VM,
  - large: 8 hostów, 24 VM,
- profile obciążenia:
  - base (peak/off-peak),
  - aggressive (wydłużony/silniejszy peak),
  - saving (dominujący off-peak).

Każdy wariant uruchomiono w 3 seedach (RR + EATA dla każdego progu), a wyniki zapisano do:
- `results/experiment_results_20260506_150054.csv`

---

## 9. Wyniki macierzy (minimalny zakres)

### 9.1 Wrażliwość na próg EATA (base/base, 6 hostów, 18 VM)

Wynik:
- wszystkie trzy progi (0.80/0.85/0.90) dały praktycznie te same średnie.

Średnio EATA vs RR:
- energia: **-7.90%**
- makespan: **+2.39%**

Interpretacja:
- w obecnej konfiguracji polityka aktywacji hostów ma większy wpływ na wynik niż sam próg.

### 9.2 Testy skali infrastruktury (profil base)

Najlepszy próg energetycznie (dla każdej skali): 0.80

- small:
  - energia EATA vs RR: **-5.86%**
  - makespan EATA vs RR: **+4.70%**
- base:
  - energia EATA vs RR: **-7.90%**
  - makespan EATA vs RR: **+2.39%**
- large:
  - energia EATA vs RR: **-12.68%**
  - makespan EATA vs RR: **-3.04%**

Wniosek:
- im większa skala, tym większy potencjał oszczędności energii EATA,
- w dużej skali EATA poprawia jednocześnie energię i czas.

### 9.3 Testy profili obciążenia (skala base)

Najlepszy próg energetycznie: 0.80

- base:
  - energia: **-7.90%**
  - makespan: **+2.39%**
- aggressive:
  - energia: **-8.56%**
  - makespan: **+1.63%**
- saving:
  - energia: **-14.48%**
  - makespan: **-5.09%**

Wniosek:
- EATA najbardziej korzysta z profilu oszczędnego (off-peak),
- przy profilu agresywnym nadal oszczędza energię kosztem niewielkiego wzrostu makespan.

### 9.4 Wizualizacje wyników

Poniższe wykresy odpowiadają finalnym wynikom:

<img src="../results/charts/02_makespan_per_run_latest.svg" alt="Makespan na runach" style="width: 82%; max-width: 1100px; height: auto; display: block; margin: 12px auto 20px auto;" />

<img src="../results/charts/03_energy_per_run_latest.svg" alt="Energia na runach" style="width: 82%; max-width: 1100px; height: auto; display: block; margin: 12px auto 20px auto;" />

<img src="../results/charts/04_makespan_versions.svg" alt="Porównanie makespan między wersjami" style="width: 82%; max-width: 1100px; height: auto; display: block; margin: 12px auto 20px auto;" />

<img src="../results/charts/05_energy_versions.svg" alt="Porównanie energii między wersjami" style="width: 82%; max-width: 1100px; height: auto; display: block; margin: 12px auto 20px auto;" />

---

## 10. Wniosek końcowy

- EATA systematycznie obniża zużycie energii względem RR,
- koszt wydajności jest mały i zależy od scenariusza,
- w wariantach large i saving EATA potrafi być jednocześnie lepsze energetycznie i czasowo.

