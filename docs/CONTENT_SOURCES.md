# Content sources and limits

Research date2026-11-16. Midad is free and offline. IBM Plex Sans Arabic is UI typography; Aref Ruqaa (Arabic designed by Abdullah Aref) is a visual Ruqah reference; Reem Kufi is early Mushafi/Fatimid-grid display Kufic, not square Kufic. Primary projects: https://github.com/IBM/plex , https://github.com/aliftype/aref-ruqaa , https://github.com/aliftype/reem-kufi . Exact matching licenses/download hashes are in LICENSES_CONTENT.md.

The historical Izzet reference and Calliar are linked reading only. Static outlines do not encode correct temporal pen order, nib angle or lift count. No third-party image/font outline/dataset is used to generate original guides.

Implemented inventory:112 templates/script,224 total:7drills,28isolated,22initial,22medial,28final,1lam-alif,4word compositions قلم سلام نور مداد. Contextual bodies are separately authored, with no initial/medial for nonjoining ا د ذ ر ز و. Original Kufic paths are angular; Ruqah-inspired paths have separate curved control vertices, interpolated deterministically. Neither is expert reviewed. Joins are provisional explicit strokes, not canonical lift counts. Practice units are not measured historical proportions. UI must state unreviewed practice guide and call scoring guide match/مطابقة الدليل, never artistic quality.

Each reference has original project provenance,own marker,date2026-11-16,null reviewer,unreviewed status. Fonts establish legal reuse of typography, not expert approval of geometry. Real-user calibration and a qualified calligrapher review remain external release gates. Words place contextual forms in RTL order and provide actual body baseline anchors for experimental baseline/spacing. Dot strokes carry role dot and are scored once.

Reproduce: python3 tools/generate_templates.py . Validate: python3 tools/validate_templates.py --self-test . Validation verifies integrity/schema/inventory/finite geometry/RTL metadata/roles/provenance; it does not certify traditional calligraphy.
