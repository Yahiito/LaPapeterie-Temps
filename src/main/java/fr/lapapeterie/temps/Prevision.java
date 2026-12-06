package fr.lapapeterie.temps;

/**
 * Une période de météo prévue, de {@code start} à {@code end} en instants d'horloge (voir {@link Horloge}).
 * La liste des prévisions ({@link Meteo#previsions()}) se suit sans trou : la fin de l'une est le début de la suivante.
 */
public record Prevision(Type type, double start, double end) {
    public enum Type {
        CLAIR("Beau temps"), PLUIE("Pluie"), ORAGE("Orage");

        public final String nom;

        Type(String nom) {
            this.nom = nom;
        }
    }

    /** Début et fin en instant du monde (getDayTime) : à passer à WorldCalendar.ofTime, Horloge.text… */
    public long debut() {
        return Math.round(Horloge.dayTimeOf(start));
    }

    public long fin() {
        return Math.round(Horloge.dayTimeOf(end));
    }

    /** Jour du calendrier du début / de la fin. */
    public WorldCalendar.Date jourDebut() {
        return WorldCalendar.ofTime(debut());
    }

    public WorldCalendar.Date jourFin() {
        return WorldCalendar.ofTime(fin());
    }

    /** « Pluie : Mar. 22 Juin 14:00 → 18:30 » (date de fin répétée seulement si elle change). */
    public String texte() {
        WorldCalendar.Date a = jourDebut(), b = jourFin();
        return type.nom + " : " + a.shortText() + " " + Horloge.text(debut()) + " → "
                + (a.index() == b.index() ? "" : b.shortText() + " ") + Horloge.text(fin());
    }

    /** Durée en heures de jeu. */
    public double heures() {
        return (end - start) / 1000;
    }
}
