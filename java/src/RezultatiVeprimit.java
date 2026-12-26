/**
 * Klasa RezultatiVeprimit: rezultati i një veprimi (rezervim, anulim, zhvendosje).
 * Në vend që të hedhim përjashtim për çdo rregull të shkelur, kthejmë një objekt me:
 * sukses (po/jo), mesazh të qartë dhe (nëse ka) terminin. Kështu veprimet janë të lehta për t'u testuar.
 */
public class RezultatiVeprimit {
    // A u krye veprimi? true = po, false = u refuzua
    private final boolean sukses;
    // Mesazhi që i shfaqet përdoruesit (konfirmim ose arsyeja e refuzimit)
    private final String mesazhi;
    // Termini i krijuar/ndryshuar (null kur veprimi dështon)
    private final Termini termini;

    // Konstruktori është private: rezultati krijohet vetëm përmes metodave statike më poshtë.
    private RezultatiVeprimit(boolean sukses, String mesazhi, Termini termini) {
        this.sukses = sukses;
        this.mesazhi = mesazhi;
        this.termini = termini;
    }

    // Metodë statike (fabrikë) për rezultat të suksesshëm.
    public static RezultatiVeprimit sukses(String mesazhi, Termini termini) {
        return new RezultatiVeprimit(true, mesazhi, termini);
    }

    // Metodë statike (fabrikë) për rezultat të refuzuar, vetëm me mesazh.
    public static RezultatiVeprimit deshtim(String mesazhi) {
        return new RezultatiVeprimit(false, mesazhi, null);
    }

    public boolean isSukses() { return sukses; }
    public String getMesazhi() { return mesazhi; }
    public Termini getTermini() { return termini; }

    // toString(): shton [SUKSES] ose [REFUZUAR] përpara mesazhit.
    @Override
    public String toString() {
        return (sukses ? "[SUKSES] " : "[REFUZUAR] ") + mesazhi;
    }
}
