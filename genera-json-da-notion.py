#!/usr/bin/env python3
"""Genera school-data.json dai dati Notion esportati da Muse (nessuna credenziale).

Uso: Muse legge Student OS su Notion (Verifiche, Task, Orario, Bigliettini, Voti/medie, Flashcard),
salva un file intermedio notion-export.json con le stesse chiavi, poi:
    python3 genera-json-da-notion.py notion-export.json school-data.json
Lo script valida lo schema, ordina le verifiche e aggiorna aggiornato_il.
Poi pubblica school-data.json all'URL DATA_URL dell'app (es. push su GitHub):
l'app Wear OS lo scarica da sola ogni 3 ore. Nessun token Notion nell'APK.
"""
import json, sys, datetime
src = sys.argv[1] if len(sys.argv) > 1 else "notion-export.json"
dst = sys.argv[2] if len(sys.argv) > 2 else "school-data.json"
d = json.load(open(src, encoding="utf-8"))
out = {
    "aggiornato_il": datetime.date.today().isoformat(),
    "orario": d.get("orario", {}),
    "verifiche": sorted(d.get("verifiche", []), key=lambda v: v.get("data", "")),
    "task": d.get("task", []),
    "bigliettini": d.get("bigliettini", []),
    "voti": d.get("voti", []),
    "flashcard": d.get("flashcard", []),
}
assert set(out["orario"]) <= {"lun","mar","mer","gio","ven"}, "chiavi orario: lun mar mer gio ven"
for v in out["verifiche"]:
    assert v.get("materia") and v.get("data"), "verifica senza materia/data"
json.dump(out, open(dst, "w", encoding="utf-8"), ensure_ascii=False, indent=2)
for v in out["voti"]:
    assert v.get("materia") and isinstance(v.get("media"), (int, float)), "voto senza materia/media"
for f in out["flashcard"]:
    assert f.get("domanda") and f.get("risposta"), "flashcard senza domanda/risposta"
print(f"Scritto {dst}: {len(out['verifiche'])} verifiche, {len(out['task'])} task, "
      f"{len(out['bigliettini'])} bigliettini, {len(out['voti'])} medie, {len(out['flashcard'])} flashcard")
