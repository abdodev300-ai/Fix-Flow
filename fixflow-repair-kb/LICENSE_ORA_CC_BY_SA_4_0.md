# Open Repair Alliance Data Layer — Licensing & Attribution Notice (CC BY-SA 4.0)

## Mandatory Attribution
- **Data source:** Open Repair Alliance.
- **Dataset:** Open Repair Data v0.3 (`OpenRepairData_v0.3_aggregate_202607`, data to end of July 2026; updated October 2026).
- **License:** Creative Commons Attribution-ShareAlike 4.0 International (**CC BY-SA 4.0**).
- **Source URL:** https://openrepair.org/open-data/downloads/
- **License URL:** https://creativecommons.org/licenses/by-sa/4.0/
- **Data Standard:** Open Repair Data Standard (ORDS v0.3) — https://standard.openrepair.org

## Scope & ShareAlike Separation Boundary
1. **Isolated Data Layer (`open_repair_kb.sqlite`):**
   - All Open Repair Alliance repair records (`416,282` EEE + `203,591` Non-EEE = `619,873` rows), FTS5 search indexes, and derived ORA analytics live strictly inside the isolated `open_repair_kb.sqlite` database and dedicated ORA modules (`kb_engine/ora_*.py`, Android `com.example.data.ora.*`).
   - Any modified or derivative datasets built from ORA records are licensed under **CC BY-SA 4.0** and must retain full attribution to Open Repair Alliance.
2. **Separation from FixFlow Proprietary Data & Code:**
   - FixFlow does **NOT** claim ownership of Open Repair Alliance data.
   - ORA records are **never** merged or written into FixFlow's proprietary workshop operational database (`fixflow_workshop.db`), customer accounts, repair tickets, inventory, invoices, or `fixflow_kb.sqlite`.
   - FixFlow's proprietary workshop management software, UI components, and independent workshop data remain separate from the CC BY-SA 4.0 ORA data artifact.
3. **Strict Separation of EEE vs Non-EEE:**
   - Powered electrical/electronic repair records (`ora_eee_repairs`) and unpowered non-electrical records (`ora_non_eee_repairs`, such as textiles, bicycles, furniture, jewellery) are stored, indexed (separate FTS5 tables), queried, and analyzed independently so categories never contaminate electronics diagnostics.
4. **Epistemic / Diagnostic Guardrail:**
   - ORA records reflect aggregate historical community repair attempts and reported faults/outcomes. They serve strictly as statistical/historical evidence and are **never** guaranteed repair instructions or manufacturer-certified procedures.
