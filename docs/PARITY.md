# Parité avec le launcher Fire TV

Objectif : chaque fonction utile de `com.amazon.tv.launcher` est disponible dans WaterOS, sans pub, sans télémétrie et pour moins de ressources. Le launcher Amazon est désactivé (`waterstick launcher replace`), donc il ne consomme aucune RAM.

Sources : décompilés de `com.amazon.tv.launcher`, `com.amazon.firehomestarter` et `com.amazon.vizzini` (Fire OS 8, `karat`), plus des tests sur l'appareil.

## Principe

WaterOS ne réimplémente jamais ce qu'un autre paquet système fait déjà. Il reprend les **points d'entrée** que le launcher détenait : intents, actions et réglages. Il les renvoie vers les écrans système qui existent toujours, ou vers les mécanismes standard d'Android TV.

## État

| Fonction | Fournie par | État avec le launcher Amazon désactivé | WaterOS |
|---|---|---|---|
| Accueil, touche Home, démarrage | Rôle HOME | WaterOS est seul candidat après la désactivation de firehomestarter | Fait |
| Apps, favoris, récents, réorganisation, masquage | WaterOS | – | Fait |
| Toutes les apps (`android.intent.action.ALL_APPS`) | Launcher | Redirigé | Fait : ouvre l'accueil WaterOS |
| Récents (`com.amazon.tv.action.NAVIGATE_TO_RECENTS`) | Launcher | Redirigé | Fait : ouvre l'accueil WaterOS |
| Menu Paramètres (`amazon.intent.action.MAINSETTINGS`) | Launcher (`MainSettingsActivity`) | Plus de cible ; le bouton Paramètres du menu rapide ne mène nulle part | Fait : `FireSettingsActivity` ouvre les pages de `com.amazon.tv.settings.v2`. Fire OS 8.1.8.6 réserve Affichage et sons, Préférences, Compte et la recherche de réglages aux apps Amazon (`LAUNCHER_SETTINGS`, signature) : Affichage, audio et accessibilité restent dans le menu rapide, le reste demande `waterstick launcher stock` |
| Menu rapide (appui long sur Home) : veille, duplication d'écran, réglages | `com.amazon.tv.quicksettings.ui` | Intact | – |
| Recherche vocale Alexa (« cherche… ») | vizzini → `SHOW_SEARCH_RESULTS` vers le paquet de `NF_SEARCH_PACKAGE` / `FF_SEARCH_PACKAGE` | Redirigée vers WaterOS par `launcher replace` | **Ne marche pas sur Fire OS 8.1.8.6** (testé à la voix) : Alexa envoie un `RouteDirective` à `com.amazon.tv.launcher`, même désactivé, sans lire ces clés. `SearchActivity` ne marche qu'avec un intent simulé |
| Recherche texte (`com.amazon.intent.action.SHOW_TEXT_SEARCH`) | vizzini, implicite si le paquet NF sait la traiter | Redirigée | Fait : `SearchActivity`, clavier ouvert d'office |
| Résultats dans les apps (vidéos SmartTube, émissions Pluto…) | Fournisseurs de recherche globale Android TV (`searchable.xml`, `includeInGlobalSearch`) | Accessibles | Fait : SmartTube (vidéos, lecture directe vérifiée), Crunchyroll (séries, affiches), Pluto |
| « Chercher dans <app> » | `ACTION_SEARCH` (SmartTube, Crunchyroll, Spotify, Jellyfin, Pluto, Silk, Photos) | Accessible | Fait : rangée « Chercher dans » |
| Résultats du catalogue Amazon (Prime, achats) | JSON `data`/`searchPayload` dans l'intent vocal | Rien n'arrive à WaterOS sur Fire OS 8.1.8.6 (voir la recherche vocale) | Plus tard : capturer une vraie requête vocale pour décider |
| « Alexa, ouvre <app> » | vizzini lance l'app | À vérifier à la voix | – |
| « Alexa, lance <film> » (lecture auto) | vizzini `RemoteVideoPlayer.SearchAndPlay` → service `com.amazon.tv.launcher.AUTOPLAY` sur le paquet de `AUTO_PLAY_BACK_SERVICE_PACKAGE`, extra `com.amazon.tv.launcher.autoplay.ITEM_REFERENCE` (ref `MEDIA_BROWSER_ID` du catalogue Amazon, sans le titre) | Non résolu : seul le launcher traduisait la ref en lien vers l'app ; « … sur Netflix » passe par `RouteDirective` vers l'app (à vérifier) | En attente, voir « Pistes : lecture auto » |
| Profils | `com.amazon.ftv.profilepicker/.ui.PickerActivity` | Intact, mais `PickerActivity` exige `com.amazon.profilepicker.permission.LAUNCH` (signature) | Impossible pour une app tierce ; profils gérables via Paramètres › Compte et profils |
| Notifications | Liste affichée par le launcher | Perdue (seuls les réglages restent dans `com.amazon.tv.notificationcenter`) | Option : `NotificationListenerService`, accès accordé par WaterStick |
| Cast (YouTube/Netflix depuis un téléphone) | DIAL / whisperplay (Tier 0) | Indépendant du launcher, à vérifier | – |
| Duplication d'écran (Miracast) | `com.amazon.cast.sink` via le menu rapide | Intact | – |
| TV en direct, guide | `com.amazon.tv.livetv` | Intact, onglet perdu | À faire si des chaînes sont configurées |
| Rangées Prime, pubs, bannières vidéo | Launcher + `com.amazon.firebat` | Supprimées volontairement | – |
| Économiseur d'écran | Dream système | Amazon désactivé par WaterStick ; Fire OS quitte aussitôt le dream WaterOS | À investiguer |
| Profils enfants (`CHILD_HOME`) | firehomestarter | Perdu tant qu'il est désactivé | Documenté |

## Pistes : lecture auto (« Alexa, lance <film> »)

À reprendre plus tard. Les pistes sont classées par coût.

1. **Capturer.** Pointer `settings put global AUTO_PLAY_BACK_SERVICE_PACKAGE com.medcy1.wateros.launcher` vers un service WaterOS exporté sur l'action `com.amazon.tv.launcher.AUTOPLAY`, qui journalise ses extras. Faire dire « Alexa, lance <film Prime> », puis lire `ITEM_REFERENCE`.
2. **Prime Video.** Si la ref contient un identifiant Prime (GTI/ASIN, par exemple `amzn1.dv.gti…`), ouvrir la fiche dans `com.amazon.firebat` par lien profond.
3. **Repli.** Si la ref est opaque, ouvrir la recherche WaterOS. Le nom n'est pas transmis au service, mais `SearchAndDisplayResults` arrive déjà par `SHOW_SEARCH_RESULTS`.
4. **Écartée.** Réactiver le launcher Amazon pour ce seul service : ça va contre l'objectif de zéro ressource.

Code de référence : `amazon/speech/sim/capabilityagent/remotevideoplayer/RemoteVideoPlayer.java` et `.../utils/launcher/LauncherSearchUtils.java`, dans le décompilé de `research/apks/vizzini.apk` (`jadx`).

## Coût

- Le launcher Amazon pèse environ 123 Mo (PSS) et tourne en `oom adj 600` (processus d'accueil protégé).
- Une fois remplacé, il n'a plus aucun processus. Après redémarrage, `MemAvailable` passe de 464 à 577 Mo.
- WaterOS n'ajoute aucune dépendance pour la recherche : `ContentResolver`, `HttpURLConnection` et un cache LRU de 12 Mo pour les vignettes.
