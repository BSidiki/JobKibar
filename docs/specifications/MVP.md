# Spécification fonctionnelle et technique du MVP

## 1. Périmètre pays et langue

Pays de lancement : Burkina Faso (BF), Mali (ML) et Niger (NE). Les trois sont sélectionnés par défaut. Les interfaces sont disponibles en français et en anglais. Le français est la langue initiale.

## 2. Consultation publique

Un visiteur sans compte peut :
- consulter la liste des avis publiés ;
- rechercher par mots-clés ;
- filtrer par pays, organisme, catégorie, niveau, localité et dates lorsque ces données existent ;
- consulter le détail d'un avis ;
- accéder aux documents publics et au lien de candidature ;
- signaler une information incorrecte.

Les avis en brouillon, à vérifier, validés mais non publiés, suspendus ou rejetés ne sont pas visibles dans la consultation publique.

## 3. Comptes candidats

Un compte est requis pour :
- gérer les favoris ;
- enregistrer des recherches ;
- recevoir des alertes personnalisées ;
- souscrire à Premium.

## 4. Avis de recrutement

Champs minimaux à la publication : titre, organisme, pays, catégorie, description suffisante, date de publication, source vérifiable et administrateur validateur. La date limite, le nombre de postes, le niveau, la localité et les pièces complémentaires sont renseignés uniquement s'ils sont communiqués par la source.

Statuts : BROUILLON, A_VERIFIER, VALIDE, PUBLIE, SUSPENDU, EXPIRE, ARCHIVE, REJETE.

Workflow : collecte/saisie → brouillon → vérification humaine → validation → publication → expiration/archivage éventuels. Un administrateur habilité peut réaliser la vérification et la publication. Toutes les transitions sensibles sont auditées.

## 5. Documents et traductions

Le document original est conservé. Une traduction ne remplace jamais l'original. En l'absence de traduction vérifiée, afficher le contenu original et sa langue. Les fichiers sont stockés en S3-compatible et les métadonnées en PostgreSQL.

## 6. Collecte assistée

Le service détecte des avis sur des sources préalablement autorisées, extrait des données et préremplit une fiche. Il signale les doublons possibles. Aucun traitement automatique ne publie un avis. Toute publication est précédée d'une vérification humaine.

## 7. Modèle économique

Offre gratuite : consultation, recherche, filtres et documents publics. Les favoris et alertes nécessitent un compte. Premium : suppression des publicités, alertes avancées et recherches enregistrées selon les options retenues.

Publicité : AdMob et campagnes directes. Les campagnes directes sont identifiées comme Publicité/Sponsorisé. Aucun contenu publicitaire ne doit être confondu avec un avis officiel. Les utilisateurs Premium ne voient aucune publicité dans l'application.

## 8. Paiement

Paiement Mobile Money via un agrégateur. Le fournisseur doit confirmer la couverture des trois pays, les opérateurs, XOF, webhooks authentifiables, vérification de transaction, sandbox et remboursements.

Le backend crée une référence unique, vérifie le montant et la devise, valide l'événement côté serveur et traite chaque événement une seule fois. Un paiement en attente ne déclenche pas Premium.

## 9. Rôles administratifs

- SUPER_ADMIN : administration générale et rôles.
- ADMIN_RECRUTEMENT : gestion, vérification et publication des avis.
- ADMIN_COMMERCIAL : gestion des annonceurs et campagnes directes.

Les permissions sont contrôlées côté backend et les actions sont journalisées.

## 10. Critères d'acceptation prioritaires

1. Un visiteur consulte les avis sans compte.
2. Les trois pays sont sélectionnés par défaut.
3. Un avis non publié n'est pas accessible publiquement.
4. Un avis ne peut pas être publié sans validation humaine.
5. La source et le document original sont conservés.
6. Une traduction absente n'est pas inventée.
7. Un paiement en attente ne donne pas Premium.
8. Un webhook répété ne crée pas une seconde activation.
9. Un utilisateur Premium ne reçoit aucune publicité.
10. Les campagnes directes sont clairement identifiées.
11. Les actions administratives importantes sont auditables.
12. Les sauvegardes peuvent être restaurées.
