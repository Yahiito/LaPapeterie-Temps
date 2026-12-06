<div align="center">

# 🕰️ La Papeterie - Temps

**Choisissez la durée d'une journée, laissez le soleil suivre les saisons, et partagez un seul calendrier entre tous les mods La Papeterie.**

![Minecraft](https://img.shields.io/badge/Minecraft-1.20.1-62B47A)
![Forge](https://img.shields.io/badge/Forge-47.x-E04E14)
![Fabric](https://img.shields.io/badge/Fabric-0.16-DBD0B4)
![Java](https://img.shields.io/badge/Java-17-007396)
![Langue](https://img.shields.io/badge/langue-fran%C3%A7ais-1F3E8C)

</div>

---

## Sommaire

- [Fonctionnalités](#-fonctionnalités)
- [Installation](#-installation)
- [Prise en main](#-prise-en-main)
- [Commandes et configuration](#-commandes-et-configuration)
- [Fonctionnement technique](#-fonctionnement-technique)
- [Compiler depuis les sources](#-compiler-depuis-les-sources)
- [La suite La Papeterie](#-la-suite-la-papeterie)
- [Crédits et licence](#-crédits-et-licence)

## ✨ Fonctionnalités

### ⏱️ Durée des journées
- Une journée complète (24 h dans le jeu) dure le temps réel que vous choisissez : `/temps 48` = 48 minutes réelles (72 par défaut, contre 20 dans Minecraft).
- Le temps avance en douceur, sans saut d'heure.
- **Pause** et reprise du temps en une commande.
- `/time set` ne remonte jamais le temps : il avance jusqu'à la prochaine heure demandée, le calendrier continue.

### 🌅 Saisons
- Le soleil se lève et se couche **selon la période de l'année** : en été il fait jour de **6h à 22h**, en hiver de **8h30 à 18h** (réglable).
- Entre les deux, la longueur du jour change un peu chaque jour, comme dans la réalité.
- Le jour le plus long tombe le **21 juin** par défaut. Les saisons suivent les solstices et équinoxes : été au 21 juin, automne trois mois plus tard, hiver au 21 décembre, printemps au 21 mars.

### 🌦️ Météo
- **Météo planifiée par saison** : Temps décide lui-même du beau temps, de la pluie et des orages (plus d'orages l'été, longues pluies l'automne et l'hiver), et connaît la météo **environ 5 jours à l'avance**.
- **Prévisions** : début et fin de chaque pluie, orage ou éclaircie, en heure et en jour du calendrier (`/meteo`, et dans l'API pour MinePhone).
- Un `/weather` reste possible : il devient la météo en cours et les prévisions sont recalculées à partir de sa fin.
- **Neige d'hiver** : en hiver, la pluie tombe en neige même dans les biomes tempérés (plaine, forêt…), mais **rien ne reste au sol** : ni couche de neige, ni glace. Les biomes chauds (jungle, savane) gardent la pluie. Désactivable (`winterSnow`).
- Température qui suit l'heure **et la saison** (plus chaud l'été, plus froid l'hiver), état du ciel (ensoleillé, pluie, neige, orage, nuit claire), pour MinePhone et les autres mods.

### 📅 Calendrier du monde
- Un seul calendrier pour tout le serveur : un jour du jeu = un jour du calendrier, le jour change à **minuit**.
- Mois, jours de la semaine, longueur des mois et année de départ réglables.
- Annonce de la date dans le chat à chaque nouveau jour (« Bonne année » au 1er janvier).
- C'est ce calendrier que MinePhone et les autres mods de la suite utilisent (repris de MinePhone : ses réglages sont importés automatiquement).

### 🛏️ Sommeil
- Dormir passe la nuit jusqu'au **lever du soleil du jour**, quelle que soit la saison (règle `playersSleepingPercentage` respectée).

## 📦 Installation

Le mod existe pour **Forge** et pour **Fabric** (Minecraft 1.20.1), avec les mêmes fonctionnalités.

**Forge**
1. Installer **Minecraft Forge 1.20.1** (47.x).
2. Placer `lapapeterie_temps-1.0.0.jar` dans le dossier `mods/` **du serveur et des clients** (les clients en ont besoin pour afficher la bonne heure et la date).

**Fabric**
1. Installer **Fabric Loader** pour Minecraft 1.20.1 et **Fabric API**.
2. Placer `lapapeterie_temps-fabric-1.0.0.jar` dans le dossier `mods/` **du serveur et des clients**.

Dans les deux cas :  Ne pas installer d'autre mod qui change la durée des journées (ex. Time System Overclocked) : ils se gêneraient.

## 🎮 Prise en main

1. Tapez `/date` : la date, l'heure et les heures de lever et de coucher du soleil s'affichent.
2. Un admin règle la durée d'une journée : `/temps 48` (une journée = 48 minutes réelles).
3. Pour choisir la date du jour : `/temps date set 21 6 2010`.
4. Les autres réglages (heures du soleil en été et en hiver, noms des mois…) se font dans `config/lapapeterie-temps.json`, puis `/temps reload`.

## 💬 Commandes et configuration

| Commande | Qui | Effet |
|---|---|---|
| `/date` | Tous | Date, heure, lever et coucher du soleil du jour. |
| `/meteo` | Tous | Prévisions météo : prochaines périodes avec début et fin. |
| `/temps` ou `/temps info` | Admin | Résumé : date, soleil, durée d'une journée, réglages été/hiver. |
| `/temps <minutes>` (ou `/temps duree <minutes>`) | Admin | Durée réelle d'une journée complète (1 à 10000). |
| `/temps pause` / `/temps reprendre` | Admin | Arrête ou relance le temps. |
| `/temps date set <jour> <mois> <année>` | Admin | Choisit la date du jour. |
| `/temps reload` | Admin | Relit `config/lapapeterie-temps.json`. |
| `/time set <heure>` | Admin | Avance jusqu'à la prochaine heure demandée (ne remonte jamais le temps, le calendrier continue). |

`config/lapapeterie-temps.json` :

| Clé | Défaut | Rôle |
|---|---|---|
| `dayLengthMinutes` | `72` | Durée réelle d'une journée de 24 h. |
| `paused` | `false` | Temps arrêté. |
| `summerSunrise` / `summerSunset` | `6.0` / `22.0` | Lever et coucher au jour le plus long (heures, `8.5` = 8h30). |
| `winterSunrise` / `winterSunset` | `8.5` / `18.0` | Lever et coucher au jour le plus court. |
| `summerDay` / `summerMonth` | `21` / `6` | Date du jour le plus long. |
| `startYear`, `monthsPerYear`, `daysPerMonth` | `2010`, `12`, `30` | Calendrier. |
| `months`, `weekdays`, `firstWeekday` | noms français, `0` | Noms des mois et des jours. |
| `offsetDays` | `0` | Décalage de date (réglé par `/temps date set`). |
| `announce` | `true` | Annonce du nouveau jour dans le chat. |
| `seasonTempAmplitude` | `8` | Écart de température (°C) entre la moyenne et le plein été / plein hiver. |
| `winterSnow` | `true` | Neige d'hiver dans les biomes tempérés (affichage seulement). |
| `weatherForecast` | `true` | Météo planifiée par Temps avec prévisions (coupe `doWeatherCycle`). |

## 🔧 Fonctionnement technique

- Le mod coupe `doDaylightCycle` et fait avancer lui-même le temps du monde.
- Il tient une **horloge** (1000 ticks = 1 h, 0 = 6h) : le lever du soleil est placé à l'instant Minecraft 0 et le coucher à 12000, donc le soleil avance plus lentement le jour en été et plus vite en hiver.
- Pour les autres mods, l'heure se lit avec `fr.lapapeterie.temps.Horloge` (`text(level)`, `hour(dayTime)`, `minuteOfDay(dayTime)`) et la date avec `fr.lapapeterie.temps.WorldCalendar` (même API que l'ancien calendrier de MinePhone). Ne pas calculer l'heure directement depuis `getDayTime()`.
- Saison : `fr.lapapeterie.temps.Saison.of(dayTime)` (`PRINTEMPS`, `ETE`, `AUTOMNE`, `HIVER`, champ `nom`). Météo : `fr.lapapeterie.temps.Meteo` (`temperature(level, pos)`, `temperature(base, dayTime, pluie)`, `ciel(level, pos)`, `snow`, `isDay`).
- Lever et coucher du soleil du jour : `Horloge.sunriseMinute(dayTime)` / `sunsetMinute(dayTime)` (minute de la journée), `sunriseText` / `sunsetText` (« 06:00 »).
- Prévisions : `Meteo.previsions()` (liste de `Prevision` : `type()` CLAIR/PLUIE/ORAGE, `debut()` / `fin()` en dayTime, `jourDebut()` / `jourFin()`, `texte()`), `Meteo.actuelle(dayTime)`, `Meteo.prochainePluie(dayTime)`, `Meteo.prochaine(dayTime, type)`, `Meteo.typeA(dayTime)`. Synchronisées aux clients.
- Météo : le mod coupe `doWeatherCycle` et applique la période prévue. Il remet les compteurs vanilla à 0 : un compteur non nul (ou un changement de pluie/orage) signale un `/weather`, dont la durée remplace la période en cours.
- Neige d'hiver : un mixin client sur `Biome#getPrecipitationAt` renvoie la neige au lieu de la pluie, uniquement sur le fil de rendu. Le serveur (même intégré en solo) voit toujours de la pluie : `shouldSnow` / `shouldFreeze` ne sont pas touchés, donc aucune neige ni glace ne se forme.
- Le serveur envoie ses réglages aux clients à la connexion et à chaque changement.

## 🛠️ Compiler depuis les sources

Prérequis : un JDK 17 ou plus récent (Gradle télécharge automatiquement un JDK 17 si besoin).

```bash
./gradlew build       # → build/libs/lapapeterie_temps-1.0.0.jar (Forge)
./gradlew -p fabric build   # → fabric/build/libs/lapapeterie_temps-fabric-1.0.0.jar (Fabric)
./gradlew runClient   # lancer un client de test
```

Le code commun (horloge, calendrier, saisons, météo, commandes) est dans `src/main/java` et sert aux deux versions. Seuls l'entrée du mod et le réseau sont propres à chaque loader : `src/main/java` pour Forge, `fabric/src/main/java` pour Fabric (`/time set` y est intercepté par un mixin, Fabric n'ayant pas d'événement de commande).

## 🧩 La suite La Papeterie

La Papeterie est une suite de mods développée par **Bready**, en collaboration avec **Yahiito**. Les projets restent indépendants : leurs dépendances sont indiquées dans chaque dépôt.

| Mod | Auteur | Description |
|---|---|---|
| [La Papeterie - ArchitectureCraft](https://github.com/Bready214/LaPapeterie-ArchitectureCraft) | Bready | Portage 1.20.1 d'ArchitectureCraft : toits, colonnes, arches, fenêtres, escaliers… |
| [La Papeterie - Casino](https://github.com/Bready214/LaPapeterie-Casino) | Bready | Jetons de casino et caisse de change pour MineVegas Casino. |
| [La Papeterie - CinemaTV](https://github.com/Bready214/LaPapeterie-CinemaTV) | Bready | Écrans de cinéma et télévisions avec un OS intégré et un navigateur web. |
| [La Papeterie - ColonyLife](https://github.com/Bready214/LaPapeterie-ColonyLife) | Bready | Citoyens MineColonies vivants : discussions par IA, mémoire, affinité. |
| [La Papeterie - EarthHudFix](https://github.com/Bready214/LaPapeterie-EarthHudFix) | Bready | Masque les lignes de debug d'Earth Platform quand l'écran F3 est fermé. |
| [La Papeterie - Économie](https://github.com/Yahiito/LaPapeterie-Economie) | Yahiito | Euros, comptes bancaires, cartes bancaires avec code, distributeurs. |
| [La Papeterie - Electricity](https://github.com/Bready214/LaPapeterie-Electricity) | Bready | Électricité réaliste : volts, ampères, câbles, générateurs, batteries et machines. |
| [La Papeterie - EssentialsX](https://github.com/Yahiito/LaPapeterie-EssentialsX) | Yahiito | Commandes essentielles (téléportation, admin, chat, modération) avec rôles et permissions. |
| [La Papeterie - FlenixRoads](https://github.com/Bready214/LaPapeterie-FlenixRoads) | Bready | Portage 1.20.1 de FlenixRoads : routes à hauteur variable, peintures au sol, trottoirs. |
| [La Papeterie - MalisisDoors](https://github.com/Bready214/LaPapeterie-MalisisDoors) | Bready | Portage 1.20.1 de MalisisDoors : portes animées et coulissantes, rideaux, digicode… |
| [La Papeterie - MinePhone](https://github.com/Bready214/LaPapeterie-MinePhone) | Bready | Téléphones fonctionnels : carte SIM, appels, messages, photos, store d'applications, MineChats. |
| [La Papeterie - MTR](https://github.com/Yahiito/LaPapeterie-MTR) | Yahiito | Addon Minecraft Transit Railway : rails tout droit et rapides, styles de voie, rames, écrans et annonces de gare. |
| [La Papeterie - NoCraft](https://github.com/Yahiito/LaPapeterie-NoCraft) | Yahiito | Désactivation des recettes de craft en jeu, par recette ou par mod. |
| [La Papeterie - PersoManager](https://github.com/Bready214/LaPapeterie-PersoManager) | Bready | Création et personnalisation du personnage (taille, carrure, tête, couleur, nom RP). |
| [La Papeterie - Qualité](https://github.com/Yahiito/LaPapeterie-Qualite) | Yahiito | Un seul écran pour choisir la qualité des textures de chaque mod, de 16x16 à 512x512. |
| [La Papeterie - Temps](https://github.com/Yahiito/LaPapeterie-Temps) | Yahiito | Durée des journées réglable, soleil qui se couche plus tard l'été, calendrier du monde commun aux mods. |
| [La Papeterie - Véhicules](https://github.com/Yahiito/LaPapeterie-Vehicules) | Yahiito | Addon Immersive Vehicles : stations-service, radars, avis de contravention, cartes grises. |
| [La Papeterie - WorldGuard](https://github.com/Yahiito/LaPapeterie-WorldGuard) | Yahiito | Régions protégées avec flags, membres et règles pour chaque mod installé. |

## 📄 Crédits et licence

Mod développé par **Yahiito** pour la suite La Papeterie.

© Yahiito — Tous droits réservés.
