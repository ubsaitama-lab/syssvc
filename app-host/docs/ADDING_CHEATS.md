# Adding a cheat

1. Add a row to `tools/names.tsv`: `id<TAB>category<TAB>name<TAB>family<TAB>field-hint<TAB>kind`.
2. Run `python3 tools/gen_registry.py`. Offsets are pulled from `tools/cheats.json`
   by class+field; a name with no matching field lands unbound (offset 0).
3. Rebuild. Unbound rows render with a dot and do not patch anything.

Never invent an offset. If the dump has no field, leave the hint empty.
