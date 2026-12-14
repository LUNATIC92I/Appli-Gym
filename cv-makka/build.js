// Génère les CV Word (FR/EN) : version modifiable avec la rubrique projets à compléter,
// et version « envoi » (sans rubrique à compléter) convertie ensuite en PDF.
// Usage : node build.js
const fs = require("fs");
const path = require("path");
const {
  Document, Packer, Paragraph, TextRun, AlignmentType, LevelFormat, BorderStyle,
  ShadingType, HighlightColor,
} = require("docx");
const contenu = require("./contenu");

const NAVY = "0F172A", BLUE = "1D4ED8", CYAN = "06B6D4", GRAY = "F1F5F9", MUTED = "475569";
const FONT = "Calibri";
const OUT = path.join(__dirname, "sortie");

// "**gras** normal" -> TextRun[]
function runs(text, base = {}) {
  return text.split(/(\*\*[^*]+\*\*)/).filter(Boolean).map((part) =>
    part.startsWith("**")
      ? new TextRun({ text: part.slice(2, -2), bold: true, ...base })
      : new TextRun({ text: part, ...base }));
}

const section = (titre) => new Paragraph({
  children: [new TextRun({ text: titre.toUpperCase(), bold: true, color: BLUE, size: 22, characterSpacing: 20 })],
  spacing: { before: 200, after: 80 },
  keepNext: true,
  border: { bottom: { style: BorderStyle.SINGLE, size: 8, color: CYAN, space: 2 } },
});

const sousTitre = (titre) => new Paragraph({
  children: [new TextRun({ text: titre, bold: true, color: NAVY, size: 21 })],
  spacing: { before: 90, after: 30 },
  keepNext: true,
});

const puce = (text) => new Paragraph({
  numbering: { reference: "puces", level: 0 },
  children: runs(text),
  spacing: { after: 30 },
});

const texte = (children, opts = {}) => new Paragraph({ children, spacing: { after: 40 }, ...opts });

function construire(c, avecProjets) {
  const enfants = [];

  // En-tête : bandeau bleu nuit
  const bandeau = { type: ShadingType.CLEAR, color: "auto", fill: NAVY };
  const cotes = { left: { style: BorderStyle.SINGLE, size: 6, color: NAVY, space: 10 }, right: { style: BorderStyle.SINGLE, size: 6, color: NAVY, space: 10 } };
  enfants.push(new Paragraph({
    children: [new TextRun({ text: "\u2002" + c.nom, bold: true, color: "FFFFFF", size: 44 })],
    shading: bandeau, spacing: { after: 0 }, indent: { left: 0 },
    border: { top: { style: BorderStyle.SINGLE, size: 24, color: NAVY, space: 6 } },
  }));
  enfants.push(new Paragraph({
    children: [new TextRun({ text: "\u2002\u2002" + c.titre, color: CYAN, size: 24, bold: true })],
    shading: bandeau, spacing: { after: 0 },
  }));
  enfants.push(new Paragraph({
    children: [new TextRun({ text: "\u2002\u2002\u2002" + c.contact, color: "E2E8F0", size: 18 })],
    shading: bandeau, spacing: { after: 0 },
    border: { bottom: { style: BorderStyle.SINGLE, size: 24, color: NAVY, space: 6 } },
  }));
  enfants.push(new Paragraph({
    children: [new TextRun({ text: c.motsCles, color: MUTED, size: 17 })],
    spacing: { before: 120, after: 0 }, alignment: AlignmentType.CENTER,
  }));

  // Profil
  enfants.push(section(c.h.profil));
  enfants.push(texte(runs(c.profil)));

  // Badges : bloc gris clair
  enfants.push(section(c.h.badges));
  enfants.push(texte(runs(c.badgesIntro, { color: MUTED })));
  const gris = { type: ShadingType.CLEAR, color: "auto", fill: GRAY };
  c.badges.forEach(([nom, niveau, domaine], i) => {
    enfants.push(new Paragraph({
      children: [
        new TextRun({ text: nom, bold: true, color: NAVY }),
        new TextRun({ text: "  —  " + niveau, color: BLUE, bold: true }),
        new TextRun({ text: "  —  " + domaine }),
      ],
      shading: gris,
      spacing: { after: 0 },
      indent: { left: 120, right: 120 },
      border: Object.assign(
        i === 0 ? { top: { style: BorderStyle.SINGLE, size: 6, color: GRAY, space: 4 } } : {},
        { left: { style: BorderStyle.SINGLE, size: 18, color: CYAN, space: 6 } },
        {}),
    }));
  });

  // Compétences
  enfants.push(section(c.h.competences));
  for (const cat of c.competences) {
    enfants.push(sousTitre(cat.titre));
    cat.items.forEach((i) => enfants.push(puce(i)));
  }

  // Certifications
  enfants.push(section(c.h.certifs));
  for (const [titre, org, domaines] of c.certifs) {
    enfants.push(new Paragraph({
      children: [new TextRun({ text: titre, bold: true, color: NAVY }), new TextRun({ text: "  —  " + org, color: BLUE })],
      spacing: { before: 50, after: 0 }, keepNext: true,
    }));
    enfants.push(texte([new TextRun({ text: domaines, color: MUTED, italics: true })], { indent: { left: 200 } }));
  }

  // Formation
  enfants.push(section(c.h.formation));
  for (const [diplome, ecole] of c.formation) {
    const r = [new TextRun({ text: diplome, bold: true, color: NAVY })];
    if (ecole) r.push(new TextRun({ text: "  —  " + ecole }));
    enfants.push(texte(r));
  }

  // Projets (version modifiable uniquement)
  if (avecProjets) {
    enfants.push(section(c.h.projets));
    enfants.push(texte([new TextRun({ text: c.projetsNote, italics: true, color: "B91C1C", size: 18 })]));
    for (const p of c.projets) {
      enfants.push(new Paragraph({ children: [new TextRun({ text: p, bold: true, color: NAVY })], spacing: { before: 50, after: 0 }, keepNext: true }));
      for (const paire of [c.projetsChamps.slice(0, 2), c.projetsChamps.slice(2)]) {
        const champs = [];
        paire.forEach((ch, k) => {
          if (k) champs.push(new TextRun({ text: "     ·     " }));
          champs.push(new TextRun({ text: ch + " : ", bold: true, color: MUTED }));
          champs.push(new TextRun({ text: c.aCompleter, shading: { type: ShadingType.CLEAR, color: "auto", fill: "FEF08A" } }));
        });
        enfants.push(new Paragraph({ children: champs, spacing: { after: 0 }, indent: { left: 200 } }));
      }
    }
  }

  // Langues et qualités
  enfants.push(section(c.h.langues));
  enfants.push(texte(c.langues.flatMap((l, i) => (i ? [new TextRun("     ·     ")] : []).concat(runs(l)))));
  enfants.push(section(c.h.qualites));
  c.qualites.forEach((q) => enfants.push(puce(q)));

  return new Document({
    creator: c.nom,
    title: `CV – ${c.nom} – ${c.titre}`,
    description: c.motsCles,
    styles: { default: { document: { run: { font: FONT, size: 20, color: NAVY, language: { value: c.lang } } } } },
    numbering: { config: [{ reference: "puces", levels: [{
      level: 0, format: LevelFormat.BULLET, text: "▪", alignment: AlignmentType.LEFT,
      style: { run: { color: CYAN }, paragraph: { indent: { left: 300, hanging: 200 } } },
    }] }] },
    sections: [{
      properties: { page: { size: { width: 11906, height: 16838 }, margin: { top: 900, bottom: 900, left: 1080, right: 1080 } } },
      children: enfants,
    }],
  });
}

(async () => {
  fs.mkdirSync(OUT, { recursive: true });
  for (const [code, c] of Object.entries(contenu)) {
    const L = code.toUpperCase();
    const modifiable = await Packer.toBuffer(construire(c, true));
    fs.writeFileSync(path.join(OUT, `CV_Makka_Ahmat_Hachim_${L}_modifiable.docx`), modifiable);
    const envoi = await Packer.toBuffer(construire(c, false));
    fs.writeFileSync(path.join(OUT, `CV_Makka_Ahmat_Hachim_${L}_envoi.docx`), envoi);
  }
  console.log("ok");
})();
