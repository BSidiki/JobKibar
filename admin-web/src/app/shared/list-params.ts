/** Page de l'adresse, à partir de 1, convertie pour l'API, à partir de 0. */
export function pageIndex(page: string | undefined): number {
  const value = Number(page ?? 1);
  return Number.isInteger(value) && value > 0 ? value - 1 : 0;
}

export function withoutEmpty(params: Record<string, string | number | boolean | undefined>) {
  return Object.fromEntries(
    Object.entries(params).filter((entry): entry is [string, string | number | boolean] => {
      return entry[1] !== undefined && entry[1] !== '';
    }),
  );
}
