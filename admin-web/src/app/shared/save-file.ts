/** Enregistre ce contenu sur l'ordinateur. */
export function saveFile(content: Blob, name: string): void {
  const link = document.createElement('a');
  link.href = URL.createObjectURL(content);
  link.download = name;
  link.click();
  // Laisse au navigateur le temps de lire le contenu.
  setTimeout(() => URL.revokeObjectURL(link.href), 60_000);
}

/** Tableau lisible par Excel en français. Les textes sont protégés : aucun ne peut devenir une formule. */
export function toCsv(rows: (string | number)[][]): Blob {
  const cell = (value: string | number) =>
    typeof value === 'number'
      ? String(value)
      : `"${(/^[=+\-@\t\r]/.test(value) ? `'${value}` : value).replaceAll('"', '""')}"`;
  const text = rows.map((row) => row.map(cell).join(';')).join('\r\n');
  return new Blob([`\uFEFF${text}\r\n`], { type: 'text/csv;charset=utf-8' });
}
