# Content licenses and provenance

Checked: 2026-11-16. Font outlines are visual references, not pen trajectories. All fonts are unmodified Google Fonts binaries with matching licenses and original notices. They may be embedded with the accompanying OFL copyright/license notices, not sold by themselves. No font author endorses Midad.

### IBM Plex Sans Arabic

- Author notice: Copyright © 2017 IBM Corp.. Reserved font name: Plex.
- License: SIL Open Font License 1.1, bundled byte-for-byte in `app/src/main/assets/licenses/ibm_plex_arabic_ofl.txt`.
- Font source: https://raw.githubusercontent.com/google/fonts/main/ofl/ibmplexsansarabic/IBMPlexSansArabic-Regular.ttf
- License source: https://raw.githubusercontent.com/google/fonts/main/ofl/ibmplexsansarabic/OFL.txt
- Font SHA-256: `6f611412270a132bbac838da9259d4c68569b4175f3b3b8fa3fa36a30b56dab9`.
- License SHA-256: `7e6b2818edbd8f6a01ae80641cc8f16a51080d08fb4e532be3a0b6f74adb07da`.
- Downloaded/checked: 2026-11-16. Font binary unmodified; only filesystem name changed.

### Aref Ruqaa

- Author notice: Copyright 2015–2020 The Aref Ruqaa Project Authors. Reserved font name: EURM10.
- License: SIL Open Font License 1.1, bundled byte-for-byte in `app/src/main/assets/licenses/aref_ruqaa_ofl.txt`.
- Font source: https://raw.githubusercontent.com/google/fonts/main/ofl/arefruqaa/ArefRuqaa-Regular.ttf
- License source: https://raw.githubusercontent.com/google/fonts/main/ofl/arefruqaa/OFL.txt
- Font SHA-256: `ceb786d83ba92f35e96efcd8623c2858d288e0c543c8761ba35b1020989464f9`.
- License SHA-256: `41ac14451a624c69490e24b9aaaaa1f65dc9dc17c3f6f38172fc43d5ba654a1b`.
- Downloaded/checked: 2026-11-16. Font binary unmodified; only filesystem name changed.

### Reem Kufi

- Author notice: Copyright 2015–2022 The Reem Kufi Project Authors. Reserved font name: Josefin Sans.
- License: SIL Open Font License 1.1, bundled byte-for-byte in `app/src/main/assets/licenses/reem_kufi_ofl.txt`.
- Font source: https://raw.githubusercontent.com/google/fonts/main/ofl/reemkufi/ReemKufi%5Bwght%5D.ttf
- License source: https://raw.githubusercontent.com/google/fonts/main/ofl/reemkufi/OFL.txt
- Font SHA-256: `33ead1986cd48c138c4d906c9e5a6341877268461f97623409a2014de1cd4aa4`.
- License SHA-256: `3e1dea8822e6e4008fe0ebd2f65f88579683cfee198c0089407fa197535dbe65`.
- Downloaded/checked: 2026-11-16. Font binary unmodified; only filesystem name changed.

## Original practice paths

All 224 templates (112 per script) are original practice geometry from `tools/generate_templates.py`, not extracted from fonts or copied from existing artworks. Author: Midad project — original practice geometry. Source: generator control vertices. Date: 2026-11-16. License/ownership marker: own. reviewedBy: null. reviewStatus: unreviewed. These are simplified geometric Kufic and curved Ruqah-inspired practice guides, not a certified curriculum.

The per-reference inventory is each `app/src/main/assets/packs/<script>/pack.json` and its individually provenanced JSON files. Per script: seven drills,28 isolated,22 initial,22 medial,28 final,one lam-alif,four experimental word compositions. No initial/medial forms for ا د ذ ر ز و. Every dot is a short scored stroke with role dot; other strokes carry role body. The separate dots array is empty to prevent double scoring. Words include RTL contextual selection and baseline anchors.

Templates: `<script>.drill.{dot,horizontal,vertical,diagonal,corner,circle,zigzag}`, `<script>.<letterName>.{isolated,initial,medial,final}` (valid forms only), `<script>.lam_alif.ligature`, `<script>.word.{qalam,salam,nur,midad}`. Letter names: alif,ba,ta,tha,jim,ha,kha,dal,dhal,ra,zay,sin,shin,sad,dad,tah,zah,ayn,ghayn,fa,qaf,kaf,lam,mim,nun,heh,waw,ya. ha denotes ح; heh denotes ه.

## Reading and research sources — not bundled

- https://commons.wikimedia.org/wiki/File:Izzet_27.png — Riq'a from Hutut-i Osmaniye, Istanbul1892,p27, Mehmed Izzet Efendi(1841–1904). Source marks it public domain/PDM1.0. Historical shape reference only; no image copied and no temporal stroke order asserted. Checked2026-11-16.
- https://github.com/ARBML/Calliar — research dataset by Zaid Alyafeai,Maged S.Al-shaibani,Mustafa Ghaleb,Yousif Ahmed Al-Wajih;2500 annotated JSON sentences. Repository LICENSE: MIT,Copyright(c)2023ARBML. https://raw.githubusercontent.com/ARBML/Calliar/main/LICENSE . No data/artwork bundled; pedagogical correctness and source artwork provenance require separate review. Checked2026-11-16.

No human review is claimed. Preserve null reviewer/unreviewed status until each guide is actually reviewed. Schema/geometry validation does not certify calligraphy.

## Original launcher asset

`app/src/main/res/drawable/ic_midad_foreground.xml`: original Midad pen/nib vector authored by this project during implementation, no external artwork. Ownership marker own. Date2026-11-16. This decorative launcher asset is not calligraphy instruction.
