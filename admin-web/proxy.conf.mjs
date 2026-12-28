// En développement, `ng serve` relaie /api vers le backend : le navigateur ne voit qu'une seule
// origine, comme en production derrière le reverse proxy. Aucune configuration CORS n'est nécessaire.
const port = process.env.JOBKIBAR_SERVER_PORT || '8080';

export default {
  '/api': { target: `http://localhost:${port}`, secure: false },
};
