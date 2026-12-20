# STCW Engine Reviewer Dataset Validation Report

## Summary

- Source: `EC Reviewer`
- Decks: 17 (E1-E17)
- Total questions: 848
- Gate failures: 0
- Validation errors: 0
- Suspicious/truncation warnings: 36

## Gate Results

- PASS: 17 deck JSON files exist
- PASS: Total questions == 848 — total=848
- PASS: Every deck has its expected question count
- PASS: Every question has 4 non-empty options A-D
- PASS: Every correctOptionId == A
- PASS: Unique sequential IDs
- PASS: No empty question/option

## Per-Deck Results

| Deck | Title | Questions | Warnings | Errors | Status |
|---|---|---:|---:|---:|---|
| e1 | STO Engine Competency 1 | 50 | 2 | 0 | PASS |
| e2 | STO Engine Competency 2 | 50 | 0 | 0 | PASS |
| e3 | STO Engine Competency 3 | 50 | 1 | 0 | PASS |
| e4 | STO Engine Competency 4 | 50 | 18 | 0 | PASS |
| e5 | STO Engine Competency 5 | 50 | 0 | 0 | PASS |
| e6 | STO Engine Competency 6 | 50 | 0 | 0 | PASS |
| e7 | STO Engine Competency 7 | 50 | 4 | 0 | PASS |
| e8 | STO Engine Competency 8 | 50 | 0 | 0 | PASS |
| e9 | STO Engine Competency 9 | 50 | 0 | 0 | PASS |
| e10 | STO Engine Competency 10 | 50 | 2 | 0 | PASS |
| e11 | STO Engine Competency 11 | 50 | 0 | 0 | PASS |
| e12 | STO Engine Competency 12 | 50 | 0 | 0 | PASS |
| e13 | STO Engine Competency 13 | 50 | 3 | 0 | PASS |
| e14 | STO Engine Competency 14 | 48 | 3 | 0 | PASS |
| e15 | STO Engine Competency 15 | 50 | 2 | 0 | PASS |
| e16 | STO Engine Competency 16 | 50 | 0 | 0 | PASS |
| e17 | STO Engine Competency 17 | 50 | 1 | 0 | PASS |

## Spot Check (E1 Q1-Q5 vs PDF text)

The following were extracted from E1 and should match the PDF:

- e1-q01: Q: Which steam plant watch operating condition will require priority attention over the other conditions listed?
  - A (correct): Low water level main boiler
  - B: High level main condenser
  - C: High level lube oil storage tank
  - D: Deareating tank pressure 2 psig above normal
- e1-q02: Q: The watch engineer finds the refrigeration compressor has blown the shaft seal. In this situation, he should __________.
  - A (correct): secure the compressor at once and close the suction and discharge valves
  - B: pump the system down and isolate the leak
  - C: close the suction valve, secure the compressor, and then replace the shaft seal
  - D: tighten the shaft seal packing to reduce leakage, slow the compressor, and operate the expansion valves by hand until repairs can be made
- e1-q03: Q: What is the proper way of storing an oxygen and acetylene cylinders?
  - A (correct): Horizontal with the cylinder caps screwed on
  - B: Upright with the cylinder caps off
  - C: Upright with the cylinder caps screwed on
  - D: Horizontal with the cylinder caps off
- e1-q04: Q: What is the main reason that live auxiliary steam is normally attemporated before entering the feed heater of a flash evaporator?
  - A (correct): To reduce the rate of scale formation on heating surfaces
  - B: To increase the brine overboard density
  - C: To increase the pressure in the heat exchanger
  - D: To increase the pressure in the first stage flash chamber
- e1-q05: Q: If the temperature in a hot air manifold were found to be 122oF, what will be the equivalent reading on the centigrade scale?
  - A (correct): 50°C
  - B: 35°C
  - C: 40°C
  - D: 45°C

## Suspicious / Possibly Truncated Entries (manual review)

- e1 e1-q03 option A: may be truncated (ends with 'on'): 'Horizontal with the cylinder caps screwed on'
- e1 e1-q03 option C: may be truncated (ends with 'on'): 'Upright with the cylinder caps screwed on'
- e3 e3-q26 option A: may be truncated (ends with 'it'): 'All vessels in the Ocean Region concerned can read it'
- e4 e4-q05 option D: may be truncated (ends with 'v'): 'constant enlargement of the clearance expansion v'
- e4 e4-q06 option C: may be truncated (ends with 'p'): 'reduce vapour pressure of the water entering the p'
- e4 e4-q07 option B: may be truncated (ends with 'sn'): 'always turn down the shaft in a lathe to ensure a sn'
- e4 e4-q07 option C: may be truncated (ends with 'i'): 'check the stuffing box for irregularities with a dial i'
- e4 e4-q08 option A: may be truncated (ends with 'co'): 'be at least one size larger than the pump suction co'
- e4 e4-q09 option A: may be truncated (ends with 'pi'): 'stem horizontal or pointing downward below the pi'
- e4 e4-q13 option A: may be truncated (ends with 'in'): 'centreline of the pump and the level of the liquid in'
- e4 e4-q14 option B: may be truncated (ends with 'sm'): 'Clearance between the gear teeth and casing is sm'
- e4 e4-q27 option A: may be truncated (ends with 'f'): 'loosened, and then retightened until they are only f'
- e4 e4-q28 option A: may be truncated (ends with 'p'): 'Tighten the packing in small increments while the p'
- e4 e4-q28 option B: may be truncated (ends with 'in'): 'Lubricate the lantern ring with cylinder oil before in'
- e4 e4-q28 option D: may be truncated (ends with 't'): 'Operating the pump slowly and applying oil freely t'
- e4 e4-q30 option D: may be truncated (ends with 'en'): 'The self‐priming feature of the centrifugal pump en'
- e4 e4-q39 option A: may be truncated (ends with 'co'): 'remove the compression load as the compressor co'
- e4 e4-q40 option A: may be truncated (ends with 's'): 'Protects against the damaging effects of airborne s'
- e4 e4-q42 option B: may be truncated (ends with 'a'): 'temporarily discharging the compressed air to the a'
- e4 e4-q43 option A: may be truncated (ends with 'ca'): 'The curved vane impeller is less likely to develop ca'
- e4 e4-q50 option C: may be truncated (ends with 'to'): 'Check for parallel alignment of sleeve radial face to'
- e7 e7-q07 option A: may be truncated (ends with 'it'): 'wind the tape so that each turn overlaps the turn before it'
- e7 e7-q07 option B: may be truncated (ends with 'it'): 'apply tape to the braided cover, but avoid touching it'
- e7 e7-q27 option A: may be truncated (ends with 'it'): 'wind the tape so that each turn overlaps the turn before it'
- e7 e7-q27 option B: may be truncated (ends with 'it'): 'apply tape to the braided cover, but avoid touching it'
- e10 e10-q13 question: may be truncated (ends with fragment): 'space bilges to reception facilities. The flange of this discharge connection mu'
- e10 e10-q42 option A: may be truncated (ends with 'up'): 'all parts of the transfer system have been properly lined up'
- e13 e13-q39 question: may be truncated (ends with fragment): ' remaining in the air cylinder II. There is approximately 500 psi (3.5 Mpa) of p'
- e13 e13-q42 question: may be truncated (ends with fragment): ' remaining in the air cylinder II. There is approximately 500 psi (3.5 Mpa) of p'
- e13 e13-q49 option A: may be truncated (ends with 'on'): 'bring it inside the life raft and leave it on'
- e14 e14-q18 option B: may be truncated (ends with 'it'): 'apply a hot towel to purge the wound, then medicate and cover it'
- e14 e14-q44 option D: may be truncated (ends with 'it'): 'apply a hot towel to purge the wound, then medicate and cover it'
- e14 e14-q45 option D: may be truncated (ends with 'be'): 'Make the victim as comfortable as he could be'
- e15 e15-q34 question: may be truncated (ends with fragment): '6 CFR) require that electric and electro‐hydraulic steering gear motors shall be'
- e15 e15-q50 question: may be truncated (ends with fragment): 'upper ends of sounding tubes, terminating at the weather deck, to be closed by a'
- e17 e17-q23 option D: may be truncated (ends with 'it'): '. the names of the individuals qualified to use it'

## Validation Errors

- None.

## Notes

- Extraction uses `pdfplumber.extract_text()` and a state-machine parser.
- Question/option text is whitespace-normalized but not paraphrased.
- The correct answer for every question is option A's original text (`correctOptionId: "A"`).
- Some PDF text layers contain clipped tokens; these are flagged above for human review.
